package com.africa.dinthialma_backend.caisse.service.impl;

import com.africa.dinthialma_backend.auth.entity.User;
import com.africa.dinthialma_backend.caisse.codeList.SensMouvement;
import com.africa.dinthialma_backend.caisse.codeList.TypeMouvement;
import com.africa.dinthialma_backend.caisse.codeList.VisibiliteCaisse;
import com.africa.dinthialma_backend.caisse.dto.AjustementCaisseRequest;
import com.africa.dinthialma_backend.caisse.dto.CaisseResponse;
import com.africa.dinthialma_backend.caisse.dto.MouvementCaisseResponse;
import com.africa.dinthialma_backend.caisse.entity.MouvementCaisse;
import com.africa.dinthialma_backend.caisse.mapper.MouvementCaisseMapper;
import com.africa.dinthialma_backend.caisse.repository.MouvementCaisseRepository;
import com.africa.dinthialma_backend.caisse.repository.MouvementCaisseSpecifications;
import com.africa.dinthialma_backend.caisse.service.interfaces.CaisseService;
import com.africa.dinthialma_backend.caisse.service.interfaces.JournalCaisse;
import com.africa.dinthialma_backend.common.audit.AuditService;
import com.africa.dinthialma_backend.common.constants.ResponseMessageConstants;
import com.africa.dinthialma_backend.common.exception.BadRequestException;
import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.common.exception.ErrorCode;
import com.africa.dinthialma_backend.common.exception.ForbiddenException;
import com.africa.dinthialma_backend.common.exception.NotFoundException;
import com.africa.dinthialma_backend.common.security.AccessControl;
import com.africa.dinthialma_backend.common.util.CsvExport;
import com.africa.dinthialma_backend.common.util.CsvWriter;
import com.africa.dinthialma_backend.common.util.FichierExport;
import com.africa.dinthialma_backend.member.repository.TontineMembreRepository;
import com.africa.dinthialma_backend.tontine.entity.Tontine;
import com.africa.dinthialma_backend.tontine.repository.TontineRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CaisseServiceImpl implements CaisseService {

  private static final Sort ORDRE =
      Sort.by(Sort.Order.desc("dateMouvement"), Sort.Order.desc("createdAt"));

  private final MouvementCaisseRepository repository;
  private final MouvementCaisseMapper mapper;
  private final JournalCaisse journalCaisse;
  private final TontineRepository tontineRepository;
  private final TontineMembreRepository membreRepository;
  private final AccessControl accessControl;
  private final AuditService auditService;

  // ─── Lecture ─────────────────────────────────────────────────────────────

  @Override
  public CaisseResponse lire(String keycloakId, UUID tontineId) throws CustomException {
    Tontine tontine = tontineVisible(keycloakId, tontineId);
    BigDecimal entrees = repository.totalParSens(tontineId, SensMouvement.ENTREE);
    BigDecimal sorties = repository.totalParSens(tontineId, SensMouvement.SORTIE);
    return CaisseResponse.builder()
        .commune(
            CaisseResponse.SoldeCaisse.builder()
                .solde(entrees.subtract(sorties))
                .totalEntrees(entrees)
                .totalSorties(sorties)
                .build())
        .repriseEnCours(tontine.getDateDebutReelle() != null && tontine.getRepriseFigeeLe() == null)
        .visibilite(tontine.getVisibiliteCaisseEffectif())
        .build();
  }

  @Override
  public Page<MouvementCaisseResponse> mouvements(
      String keycloakId,
      UUID tontineId,
      List<TypeMouvement> types,
      LocalDate du,
      LocalDate au,
      Pageable pageable)
      throws CustomException {
    tontineVisible(keycloakId, tontineId);
    return repository.findAll(filtres(tontineId, types, du, au), pageable).map(mapper::toResponse);
  }

  @Override
  public FichierExport exporter(
      String keycloakId,
      UUID tontineId,
      List<TypeMouvement> types,
      LocalDate du,
      LocalDate au,
      String format)
      throws CustomException {
    CsvExport.verifierFormat(format);
    tontineVisible(keycloakId, tontineId);
    CsvWriter csv =
        new CsvWriter()
            .ligne(
                "Date",
                "Sens",
                "Type",
                "Montant (FCFA)",
                "Membre",
                "Libellé",
                "Référence",
                "Mouvement corrigé",
                "Reconstitué");
    List<MouvementCaisse> lignes =
        repository
            .findAll(
                filtres(tontineId, types, du, au), PageRequest.of(0, CsvWriter.MAX_LIGNES, ORDRE))
            .getContent();
    for (MouvementCaisse m : lignes) {
      csv.ligne(
          m.getDateMouvement(),
          m.getSens(),
          m.getType(),
          m.getMontant().stripTrailingZeros().toPlainString(),
          m.getMembre() != null
              ? (m.getMembre().getUser().getFirstName()
                      + " "
                      + m.getMembre().getUser().getLastName())
                  .trim()
              : null,
          m.getLibelle(),
          m.getReferenceId(),
          m.getInverseDe(),
          m.isReconstitue() ? "oui" : "non");
    }
    return FichierExport.csv("caisse-" + tontineId + ".csv", csv.toBytes());
  }

  private static Specification<MouvementCaisse> filtres(
      UUID tontineId, List<TypeMouvement> types, LocalDate du, LocalDate au)
      throws CustomException {
    if (du != null && au != null && du.isAfter(au)) {
      throw new BadRequestException(
          "La date de début doit précéder la date de fin", ErrorCode.INVALID_PARAMETER);
    }
    return Specification.allOf(
        MouvementCaisseSpecifications.deTontine(tontineId),
        MouvementCaisseSpecifications.typeParmi(types),
        MouvementCaisseSpecifications.depuis(du),
        MouvementCaisseSpecifications.jusquA(au));
  }

  /**
   * Tontine dont l'appelant peut voir la caisse : gestionnaire, super-admin, ou membre (non
   * supprimé, quel que soit son statut) si la caisse est ouverte aux membres.
   */
  private Tontine tontineVisible(String keycloakId, UUID tontineId) throws CustomException {
    User caller = accessControl.utilisateur(keycloakId);
    Tontine tontine = tontine(tontineId);
    if (accessControl.estSuperAdmin(caller)
        || tontine.getCreePar().getId().equals(caller.getId())) {
      return tontine;
    }
    if (!membreRepository.existsByTontine_IdAndUser_IdAndDeletedAtIsNull(
        tontineId, caller.getId())) {
      throw new ForbiddenException(ResponseMessageConstants.TONTINE_ACCESS_DENIED);
    }
    if (tontine.getVisibiliteCaisseEffectif() != VisibiliteCaisse.MEMBRES) {
      throw new ForbiddenException(
          ResponseMessageConstants.CAISSE_NON_VISIBLE, ErrorCode.CAISSE_NON_VISIBLE);
    }
    return tontine;
  }

  // ─── Ajustement ──────────────────────────────────────────────────────────

  @Override
  @Transactional
  public MouvementCaisseResponse ajuster(
      String keycloakId, UUID tontineId, AjustementCaisseRequest request) throws CustomException {
    User caller = accessControl.utilisateur(keycloakId);
    if (!accessControl.estSuperAdmin(caller)) {
      throw new ForbiddenException("Seul le super-admin ajuste une caisse");
    }
    if (request.getMontant().stripTrailingZeros().scale() > 0) {
      throw new BadRequestException(
          "Le montant s'exprime en francs entiers", ErrorCode.INVALID_PARAMETER);
    }
    tontineRepository.verrouiller(tontineId);
    Tontine tontine = tontine(tontineId);
    String motif = request.getMotif().trim();
    MouvementCaisse mouvement =
        journalCaisse.ajustement(tontine, request.getSens(), request.getMontant(), motif, caller);
    auditService.logCreate(caller, "mouvements_caisse", mouvement.getId());
    auditService.log(
        caller,
        "mouvements_caisse",
        mouvement.getId(),
        "ajustement",
        null,
        request.getSens() + " " + request.getMontant().toPlainString() + " F : " + motif);
    log.info(
        "Ajustement de caisse – tontineId={} sens={} montant={}",
        tontineId,
        request.getSens(),
        request.getMontant());
    return mapper.toResponse(mouvement);
  }

  private Tontine tontine(UUID tontineId) throws CustomException {
    return tontineRepository
        .findByIdAndDeletedAtIsNull(tontineId)
        .orElseThrow(() -> new NotFoundException(ResponseMessageConstants.TONTINE_NOT_FOUND));
  }
}
