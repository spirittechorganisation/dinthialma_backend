package com.africa.dinthialma_backend.paiement.service.impl;

import com.africa.dinthialma_backend.auth.codeList.UserRole;
import com.africa.dinthialma_backend.auth.entity.User;
import com.africa.dinthialma_backend.common.audit.AuditService;
import com.africa.dinthialma_backend.common.constants.ResponseMessageConstants;
import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.common.exception.NotFoundException;
import com.africa.dinthialma_backend.common.security.AccessControl;
import com.africa.dinthialma_backend.common.util.Montants;
import com.africa.dinthialma_backend.paiement.codeList.MoyenPaiement;
import com.africa.dinthialma_backend.paiement.codeList.OperationFrais;
import com.africa.dinthialma_backend.paiement.codeList.PayeurFrais;
import com.africa.dinthialma_backend.paiement.dto.FraisMoyenPaiementResponse;
import com.africa.dinthialma_backend.paiement.dto.ModifierFraisRequest;
import com.africa.dinthialma_backend.paiement.dto.RemiseParMoyen;
import com.africa.dinthialma_backend.paiement.dto.SimulationFraisRequest;
import com.africa.dinthialma_backend.paiement.dto.SimulationFraisResponse;
import com.africa.dinthialma_backend.paiement.entity.FraisMoyenPaiement;
import com.africa.dinthialma_backend.paiement.mapper.FraisPaiementMapper;
import com.africa.dinthialma_backend.paiement.repository.FraisMoyenPaiementRepository;
import com.africa.dinthialma_backend.paiement.service.interfaces.FraisPaiementService;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class FraisPaiementServiceImpl implements FraisPaiementService {

  private static final String TABLE = "frais_moyens_paiement";

  private final FraisMoyenPaiementRepository fraisRepository;
  private final FraisPaiementMapper fraisMapper;
  private final AccessControl accessControl;
  private final AuditService auditService;

  @Override
  @Transactional(readOnly = true)
  public List<FraisMoyenPaiementResponse> lister() {
    return fraisRepository.findByDeletedAtIsNullOrderByMoyenAscOperationAsc().stream()
        .map(fraisMapper::toResponse)
        .toList();
  }

  @Override
  public FraisMoyenPaiementResponse modifier(
      String keycloakId, UUID fraisId, ModifierFraisRequest request) throws CustomException {
    User admin = accessControl.exigerUnRole(keycloakId, UserRole.SUPER_ADMIN);
    FraisMoyenPaiement frais =
        fraisRepository
            .findByIdAndDeletedAtIsNull(fraisId)
            .orElseThrow(
                () -> new NotFoundException(ResponseMessageConstants.FRAIS_PAIEMENT_NOT_FOUND));
    if (frais.getTaux().compareTo(request.getTaux()) != 0) {
      auditService.log(
          admin,
          TABLE,
          fraisId,
          "taux",
          frais.getTaux().toPlainString(),
          request.getTaux().toPlainString());
      frais.setTaux(request.getTaux());
    }
    if (!memeMontant(frais.getPlafond(), request.getPlafond())) {
      auditService.log(
          admin, TABLE, fraisId, "plafond", texte(frais.getPlafond()), texte(request.getPlafond()));
      frais.setPlafond(request.getPlafond());
    }
    log.info(
        "Frais modifiés – {} {} taux={} plafond={}",
        frais.getMoyen(),
        frais.getOperation(),
        frais.getTaux(),
        frais.getPlafond());
    return fraisMapper.toResponse(fraisRepository.save(frais));
  }

  @Override
  @Transactional(readOnly = true)
  public Map<MoyenPaiement, BigDecimal> montantsAEnvoyer(
      BigDecimal cotisation, Collection<MoyenPaiement> moyens) {
    Map<MoyenPaiement, BigDecimal> montants = new LinkedHashMap<>();
    if (cotisation == null || moyens == null) {
      return montants;
    }
    for (MoyenPaiement moyen : moyens) {
      BigDecimal fraisRetrait =
          fraisRepository
              .findByMoyenAndOperationAndDeletedAtIsNull(moyen, OperationFrais.RETRAIT)
              .map(f -> frais(cotisation, f))
              .orElse(BigDecimal.ZERO);
      montants.put(moyen, cotisation.add(fraisRetrait));
    }
    return montants;
  }

  @Override
  @Transactional(readOnly = true)
  public BigDecimal fraisRemise(MoyenPaiement moyen, BigDecimal montant) {
    if (moyen == null || montant == null || montant.signum() <= 0) {
      return BigDecimal.ZERO;
    }
    return fraisRepository
        .findByMoyenAndOperationAndDeletedAtIsNull(moyen, OperationFrais.TRANSFERT)
        .filter(f -> f.getPayePar() == PayeurFrais.CELUI_QUI_ENVOIE)
        .map(f -> frais(montant, f))
        .orElse(BigDecimal.ZERO);
  }

  @Override
  @Transactional(readOnly = true)
  public List<RemiseParMoyen> remises(BigDecimal montant, Collection<MoyenPaiement> moyens) {
    if (montant == null || moyens == null) {
      return List.of();
    }
    return moyens.stream()
        .map(
            moyen -> {
              BigDecimal frais = fraisRemise(moyen, montant);
              BigDecimal verse = montant.subtract(frais);
              return RemiseParMoyen.builder()
                  .moyen(moyen)
                  .montantBrut(montant)
                  .frais(frais)
                  .montantVerse(verse)
                  .fraisRetraitMembre(
                      fraisRepository
                          .findByMoyenAndOperationAndDeletedAtIsNull(moyen, OperationFrais.RETRAIT)
                          .map(f -> frais(verse, f))
                          .orElse(BigDecimal.ZERO))
                  .build();
            })
        .toList();
  }

  @Override
  @Transactional(readOnly = true)
  public SimulationFraisResponse simuler(SimulationFraisRequest request) {
    List<MoyenPaiement> moyens =
        request.getMoyens() == null || request.getMoyens().isEmpty()
            ? List.of(MoyenPaiement.values())
            : request.getMoyens().stream().distinct().sorted().toList();
    BigDecimal montant = request.getMontant();
    return SimulationFraisResponse.builder()
        .montant(montant)
        .montantAEnvoyer(montantsAEnvoyer(montant, moyens))
        .remise(remises(montant, moyens))
        .build();
  }

  /**
   * Frais d'une opération : taux appliqué, arrondi au franc supérieur, dans la limite du plafond.
   */
  static BigDecimal frais(BigDecimal montant, FraisMoyenPaiement frais) {
    BigDecimal calcul = Montants.pourcentageArrondiSuperieur(montant, frais.getTaux());
    return frais.getPlafond() != null ? calcul.min(frais.getPlafond()) : calcul;
  }

  private static boolean memeMontant(BigDecimal a, BigDecimal b) {
    if (a == null || b == null) {
      return Objects.equals(a, b);
    }
    return a.compareTo(b) == 0;
  }

  private static String texte(BigDecimal montant) {
    return montant != null ? montant.toPlainString() : null;
  }
}
