package com.africa.dinthialma_backend.notification.service;

import com.africa.dinthialma_backend.common.util.Fuseau;
import com.africa.dinthialma_backend.notification.repository.QuotaSmsRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Compteurs quotidiens des SMS (table {@code sms_quotas}) : plafond global et 3 SMS par numéro
 * (conditions d'Orange). Chaque réservation est validée aussitôt dans sa propre transaction :
 * visible des autres instances, indépendante de l'opération en cours.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class QuotasSms {

  /** Clé du plafond quotidien global. */
  public static final String GLOBAL = "GLOBAL";

  private final QuotaSmsRepository repository;

  /**
   * Réserve un SMS sur le compteur ({@code jour}, {@code cle}) s'il reste sous {@code limite}.
   *
   * @return true si l'envoi peut partir
   */
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public boolean reserver(LocalDate jour, String cle, int limite) {
    if (limite <= 0) {
      return false;
    }
    return repository.reserver(UUID.randomUUID(), jour, cle, limite, Fuseau.maintenant()) == 1;
  }

  /** Rend une réservation dont le SMS n'est pas parti. */
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void liberer(LocalDate jour, String cle) {
    repository.liberer(jour, cle);
  }

  /** Clé d'un numéro : empreinte SHA-256, jamais le numéro en clair (B59, R10). */
  public static String cleNumero(String telephone) {
    try {
      byte[] empreinte =
          MessageDigest.getInstance("SHA-256").digest(telephone.getBytes(StandardCharsets.UTF_8));
      return "N:" + HexFormat.of().formatHex(empreinte);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 indisponible", e);
    }
  }

  /** Chaque nuit à 3h40 (heure de Dakar) : compteurs antérieurs à la veille supprimés. */
  @Scheduled(cron = "0 40 3 * * *", zone = Fuseau.NOM)
  @Transactional
  public int purger() {
    int supprimes = repository.purgerAvant(Fuseau.maintenant().toLocalDate().minusDays(1));
    log.info("Compteurs SMS purgés : {}", supprimes);
    return supprimes;
  }
}
