package com.africa.dinthialma_backend.auth.service.impl;

import com.africa.dinthialma_backend.auth.entity.EnvoiOtp;
import com.africa.dinthialma_backend.auth.entity.OtpVerification;
import com.africa.dinthialma_backend.auth.entity.PhoneChangeRequestEntity;
import com.africa.dinthialma_backend.auth.repository.EnvoiOtpRepository;
import com.africa.dinthialma_backend.auth.repository.OtpVerificationRepository;
import com.africa.dinthialma_backend.auth.repository.PhoneChangeRequestRepository;
import com.africa.dinthialma_backend.auth.service.interfaces.OtpGardeService;
import com.africa.dinthialma_backend.common.constants.Constants;
import com.africa.dinthialma_backend.common.constants.ResponseMessageConstants;
import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.common.exception.ErrorCode;
import com.africa.dinthialma_backend.common.exception.TooManyRequestsException;
import com.africa.dinthialma_backend.common.security.AdresseClient;
import com.africa.dinthialma_backend.common.util.Empreintes;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class OtpGardeServiceImpl implements OtpGardeService {

  private final EnvoiOtpRepository envoiRepository;
  private final OtpVerificationRepository otpRepository;
  private final PhoneChangeRequestRepository phoneChangeRepository;
  private final Clock horloge;
  private final AdresseClient adresseClient;

  /**
   * Limite par adresse IP : désactivée par défaut tant que le proxy de production ne pose pas une
   * adresse fiable (IN42).
   */
  @Value("${dinthialma.otp.limite-par-ip.active:false}")
  private boolean limiteIpActive;

  /** Envois d'OTP au plus par adresse IP et par heure, tous numéros et motifs confondus. */
  @Value("${dinthialma.otp.limite-par-ip.par-heure:30}")
  private int maxParIpHeure;

  /** Envois d'OTP au plus par adresse IP sur 24 heures glissantes. */
  @Value("${dinthialma.otp.limite-par-ip.par-jour:100}")
  private int maxParIpJour;

  /** Clé de l'empreinte HMAC des adresses IP (jamais stockées en clair). */
  @Value("${dinthialma.otp.limite-par-ip.cle-empreinte:${app.security.token-encryption-key:}}")
  private String cleEmpreinteIp;

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public void autoriserEnvoi(String phone, String purpose) throws CustomException {
    // Deux demandes simultanées pour ce numéro sont comptées l'une après l'autre
    envoiRepository.verrouillerNumero(phone);
    LocalDateTime maintenant = LocalDateTime.now(horloge);
    LocalDateTime debutFenetre = maintenant.minusHours(1);
    long envois = envoiRepository.countByPhoneAndCreatedAtAfter(phone, debutFenetre);
    if (envois >= Constants.Otp.MAX_ENVOIS_PAR_HEURE) {
      long attente =
          envoiRepository
              .findTopByPhoneAndCreatedAtAfterOrderByCreatedAtAsc(phone, debutFenetre)
              .map(e -> Duration.between(maintenant, e.getCreatedAt().plusHours(1)).getSeconds())
              .orElse(3600L);
      log.warn("Envoi d'OTP refusé : limite horaire atteinte – motif={}", purpose);
      throw new TooManyRequestsException(
          ResponseMessageConstants.AUTH_OTP_RATE_LIMITED,
          ErrorCode.OTP_RATE_LIMITED,
          Math.max(1, attente));
    }
    String ip = empreinteIp();
    if (ip != null) {
      envoiRepository.verrouillerNumero("ip:" + ip);
      verifierLimiteIp(ip, maintenant, Duration.ofHours(1), maxParIpHeure, purpose);
      verifierLimiteIp(ip, maintenant, Duration.ofDays(1), maxParIpJour, purpose);
    }
    envoiRepository.save(EnvoiOtp.builder().phone(phone).purpose(purpose).ipEmpreinte(ip).build());
  }

  /**
   * Empreinte de l'adresse du demandeur ; {@code null} (aucune limite par IP) si la limite est
   * désactivée, hors requête HTTP, adresse inconnue ou sans clé configurée.
   */
  private String empreinteIp() {
    if (!limiteIpActive) {
      return null;
    }
    String adresse = adresseClient.courante();
    if (adresse == null || cleEmpreinteIp == null || cleEmpreinteIp.isBlank()) {
      return null;
    }
    return Empreintes.hmac(cleEmpreinteIp, adresse);
  }

  /**
   * Refuse (429 {@code OTP_RATE_LIMITED}) si cette adresse a atteint {@code limite} sur la fenêtre.
   */
  private void verifierLimiteIp(
      String ip, LocalDateTime maintenant, Duration fenetre, int limite, String purpose)
      throws TooManyRequestsException {
    LocalDateTime debut = maintenant.minus(fenetre);
    if (envoiRepository.countByIpEmpreinteAndCreatedAtAfter(ip, debut) < limite) {
      return;
    }
    long attente =
        envoiRepository
            .findTopByIpEmpreinteAndCreatedAtAfterOrderByCreatedAtAsc(ip, debut)
            .map(e -> Duration.between(maintenant, e.getCreatedAt().plus(fenetre)).getSeconds())
            .orElse(fenetre.getSeconds());
    log.warn(
        "Envoi d'OTP refusé : limite par adresse IP atteinte ({} / {}) – motif={}",
        limite,
        fenetre,
        purpose);
    throw new TooManyRequestsException(
        ResponseMessageConstants.AUTH_OTP_IP_RATE_LIMITED,
        ErrorCode.OTP_RATE_LIMITED,
        Math.max(1, attente));
  }

  @Override
  public boolean enregistrerEchec(OtpVerification otp) {
    otp.setTentatives(otp.getTentatives() + 1);
    boolean epuise = otp.getTentatives() >= Constants.Otp.MAX_ESSAIS_PAR_CODE;
    if (epuise) {
      otp.setUsed(true);
    }
    otpRepository.save(otp);
    return epuise;
  }

  @Override
  public boolean enregistrerEchec(PhoneChangeRequestEntity demande) {
    demande.setTentatives(demande.getTentatives() + 1);
    boolean epuise = demande.getTentatives() >= Constants.Otp.MAX_ESSAIS_PAR_CODE;
    if (epuise) {
      demande.setExpiresAt(LocalDateTime.now(horloge).minusSeconds(1));
    }
    phoneChangeRepository.save(demande);
    return epuise;
  }
}
