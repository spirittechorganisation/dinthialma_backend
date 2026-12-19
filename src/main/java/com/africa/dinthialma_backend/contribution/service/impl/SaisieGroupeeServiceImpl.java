package com.africa.dinthialma_backend.contribution.service.impl;

import com.africa.dinthialma_backend.auth.entity.User;
import com.africa.dinthialma_backend.common.constants.ResponseMessageConstants;
import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.common.exception.ErrorCode;
import com.africa.dinthialma_backend.common.exception.ForbiddenException;
import com.africa.dinthialma_backend.common.exception.NotFoundException;
import com.africa.dinthialma_backend.common.security.AccessControl;
import com.africa.dinthialma_backend.contribution.dto.AdminRecordCotisationRequest;
import com.africa.dinthialma_backend.contribution.dto.CotisationResponse;
import com.africa.dinthialma_backend.contribution.dto.SaisieGroupeeRequest;
import com.africa.dinthialma_backend.contribution.dto.SaisieGroupeeResponse;
import com.africa.dinthialma_backend.contribution.service.interfaces.CotisationService;
import com.africa.dinthialma_backend.contribution.service.interfaces.SaisieGroupeeService;
import com.africa.dinthialma_backend.tontine.entity.Tontine;
import com.africa.dinthialma_backend.tontine.repository.TontineRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Saisie groupée (B49). Volontairement <b>sans</b> {@code @Transactional} : chaque ligne passe par
 * {@link CotisationService#adminRecordCotisation} (proxy transactionnel), donc une transaction par
 * ligne, avec tous les effets d'une saisie unitaire (notification du membre, remise TOUS_PAYES,
 * régularisation d'un tour remis, remise automatique).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SaisieGroupeeServiceImpl implements SaisieGroupeeService {

  private final CotisationService cotisationService;
  private final TontineRepository tontineRepository;
  private final AccessControl accessControl;

  @Override
  public SaisieGroupeeResponse enregistrer(
      String keycloakId, UUID tontineId, SaisieGroupeeRequest request) throws CustomException {
    User caller = accessControl.utilisateur(keycloakId);
    Tontine tontine =
        tontineRepository
            .findByIdAndDeletedAtIsNull(tontineId)
            .orElseThrow(() -> new NotFoundException(ResponseMessageConstants.TONTINE_NOT_FOUND));
    if (!accessControl.estSuperAdmin(caller)
        && !tontine.getCreePar().getId().equals(caller.getId())) {
      throw new ForbiddenException(ResponseMessageConstants.TONTINE_ACCESS_DENIED);
    }

    List<SaisieGroupeeResponse.Resultat> resultats = new ArrayList<>();
    int rang = 0;
    for (SaisieGroupeeRequest.Ligne ligne : request.getLignes()) {
      resultats.add(enregistrerLigne(keycloakId, tontine, request, ligne, ++rang));
    }

    List<SaisieGroupeeResponse.Resultat> reussies =
        resultats.stream().filter(SaisieGroupeeResponse.Resultat::isSucces).toList();
    BigDecimal montantTotal =
        reussies.stream()
            .map(SaisieGroupeeResponse.Resultat::getMontant)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    log.info(
        "Saisie groupée – tontineId={} {} / {} lignes enregistrées, total={}",
        tontineId,
        reussies.size(),
        resultats.size(),
        montantTotal);
    return SaisieGroupeeResponse.builder()
        .total(resultats.size())
        .enregistrees(reussies.size())
        .echecs(resultats.size() - reussies.size())
        .montantTotal(montantTotal)
        .resultats(resultats)
        .build();
  }

  private SaisieGroupeeResponse.Resultat enregistrerLigne(
      String keycloakId,
      Tontine tontine,
      SaisieGroupeeRequest lot,
      SaisieGroupeeRequest.Ligne ligne,
      int rang) {
    BigDecimal montant = ligne.getMontant();
    if (montant == null && !tontine.isMontantLibre()) {
      montant = tontine.getMontant();
    }
    if (montant == null) {
      return echec(
          rang,
          ligne,
          ErrorCode.VALIDATION_ERROR,
          "Montant obligatoire : la tontine est à montant libre");
    }
    AdminRecordCotisationRequest saisie = new AdminRecordCotisationRequest();
    saisie.setMembreId(ligne.getMembreId());
    saisie.setCycleId(lot.getCycleId());
    saisie.setEcheanceId(lot.getEcheanceId());
    saisie.setMontant(montant);
    saisie.setMethodePaiement(
        ligne.getMethodePaiement() != null ? ligne.getMethodePaiement() : lot.getMethodePaiement());
    saisie.setReferenceTransaction(ligne.getReferenceTransaction());
    saisie.setNote(ligne.getNote());
    saisie.setDatePaiement(lot.getDatePaiement());
    try {
      CotisationResponse cotisation =
          cotisationService.adminRecordCotisation(keycloakId, tontine.getId(), saisie);
      return SaisieGroupeeResponse.Resultat.builder()
          .ligne(rang)
          .membreId(ligne.getMembreId())
          .succes(true)
          .cotisationId(cotisation.getId())
          .statut(cotisation.getStatut())
          .montant(cotisation.getMontant())
          .build();
    } catch (CustomException e) {
      return echec(
          rang,
          ligne,
          e.getCode() != null ? e.getCode() : ErrorCode.fromStatus(e.getStatus()),
          e.getMessage());
    } catch (Exception e) {
      log.error(
          "Saisie groupée : échec inattendu – tontineId={} ligne={}", tontine.getId(), rang, e);
      return echec(rang, ligne, ErrorCode.INTERNAL_ERROR, "Erreur interne du serveur");
    }
  }

  private static SaisieGroupeeResponse.Resultat echec(
      int rang, SaisieGroupeeRequest.Ligne ligne, ErrorCode code, String message) {
    return SaisieGroupeeResponse.Resultat.builder()
        .ligne(rang)
        .membreId(ligne.getMembreId())
        .succes(false)
        .code(code)
        .message(message)
        .build();
  }
}
