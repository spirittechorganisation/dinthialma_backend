package com.africa.dinthialma_backend.contribution.service.impl;

import com.africa.dinthialma_backend.auth.codeList.AccountStatus;
import com.africa.dinthialma_backend.auth.codeList.UserRole;
import com.africa.dinthialma_backend.auth.entity.User;
import com.africa.dinthialma_backend.auth.repository.UserRepository;
import com.africa.dinthialma_backend.auth.repository.UserRoleAssignmentRepository;
import com.africa.dinthialma_backend.caisse.service.interfaces.JournalCaisse;
import com.africa.dinthialma_backend.common.audit.AuditService;
import com.africa.dinthialma_backend.common.constants.ResponseMessageConstants;
import com.africa.dinthialma_backend.common.exception.BadRequestException;
import com.africa.dinthialma_backend.common.exception.ConflictException;
import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.common.exception.ErrorCode;
import com.africa.dinthialma_backend.common.exception.ForbiddenException;
import com.africa.dinthialma_backend.common.exception.NotFoundException;
import com.africa.dinthialma_backend.common.util.CsvExport;
import com.africa.dinthialma_backend.common.util.CsvWriter;
import com.africa.dinthialma_backend.common.util.FichierExport;
import com.africa.dinthialma_backend.common.util.Fuseau;
import com.africa.dinthialma_backend.contribution.codeList.CotisationStatut;
import com.africa.dinthialma_backend.contribution.codeList.OrigineCotisation;
import com.africa.dinthialma_backend.contribution.codeList.Ponctualite;
import com.africa.dinthialma_backend.contribution.dto.AdminRecordCotisationRequest;
import com.africa.dinthialma_backend.contribution.dto.CotisationResponse;
import com.africa.dinthialma_backend.contribution.dto.CycleRecapCotisationResponse;
import com.africa.dinthialma_backend.contribution.dto.MembreTotalCotisationResponse;
import com.africa.dinthialma_backend.contribution.dto.RecordCotisationRequest;
import com.africa.dinthialma_backend.contribution.dto.RefuseCotisationRequest;
import com.africa.dinthialma_backend.contribution.dto.UpdateCotisationRequest;
import com.africa.dinthialma_backend.contribution.entity.Cotisation;
import com.africa.dinthialma_backend.contribution.mapper.CotisationMapper;
import com.africa.dinthialma_backend.contribution.repository.CotisationRepository;
import com.africa.dinthialma_backend.contribution.repository.CotisationSpecifications;
import com.africa.dinthialma_backend.contribution.service.interfaces.CotisationService;
import com.africa.dinthialma_backend.epargne.calcul.SoldeEpargne;
import com.africa.dinthialma_backend.epargne.repository.RetraitEpargneRepository;
import com.africa.dinthialma_backend.member.codeList.MembreStatut;
import com.africa.dinthialma_backend.member.entity.TontineMembre;
import com.africa.dinthialma_backend.member.repository.TontineMembreRepository;
import com.africa.dinthialma_backend.member.repository.TontineMembreSpecifications;
import com.africa.dinthialma_backend.notification.codeList.NotificationType;
import com.africa.dinthialma_backend.notification.dto.NotificationLiens;
import com.africa.dinthialma_backend.notification.service.WhatsappService;
import com.africa.dinthialma_backend.notification.service.interfaces.NotificationService;
import com.africa.dinthialma_backend.paiement.codeList.MoyenPaiement;
import com.africa.dinthialma_backend.tontine.calendrier.EcheancesTour;
import com.africa.dinthialma_backend.tontine.codeList.CycleStatut;
import com.africa.dinthialma_backend.tontine.codeList.TontineType;
import com.africa.dinthialma_backend.tontine.entity.CycleTontine;
import com.africa.dinthialma_backend.tontine.entity.EcheanceCycle;
import com.africa.dinthialma_backend.tontine.entity.Tontine;
import com.africa.dinthialma_backend.tontine.repository.CycleTontineRepository;
import com.africa.dinthialma_backend.tontine.repository.DistributionEvenementielleRepository;
import com.africa.dinthialma_backend.tontine.repository.EcheanceCycleRepository;
import com.africa.dinthialma_backend.tontine.repository.TontineRepository;
import com.africa.dinthialma_backend.tontine.service.interfaces.CycleService;
import com.africa.dinthialma_backend.tontine.service.interfaces.RemiseService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation du service de gestion des cotisations. */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class CotisationServiceImpl implements CotisationService {

  private final CotisationRepository cotisationRepository;
  private final CotisationMapper cotisationMapper;
  private final TontineRepository tontineRepository;
  private final CycleTontineRepository cycleRepository;
  private final EcheanceCycleRepository echeanceRepository;
  private final TontineMembreRepository membreRepository;
  private final UserRepository userRepository;
  private final UserRoleAssignmentRepository roleAssignmentRepository;
  private final AuditService auditService;
  private final WhatsappService whatsappService;
  private final NotificationService notificationService;
  private final CycleService cycleService;
  private final RemiseService remiseService;
  private final DistributionEvenementielleRepository distributionRepository;
  private final RetraitEpargneRepository retraitRepository;
  private final JournalCaisse journalCaisse;

  // ─── Enregistrement ──────────────────────────────────────────────────────

  @Override
  public CotisationResponse recordCotisation(
      String keycloakId, UUID tontineId, RecordCotisationRequest request) throws CustomException {

    User caller = findUserByKeycloakId(keycloakId);
    Tontine tontine = findTontineById(tontineId);

    // L'appelant doit être cotisant dans cette tontine
    TontineMembre membre =
        membreRepository
            .findByTontine_IdAndUser_IdAndDeletedAtIsNull(tontineId, caller.getId())
            .orElseThrow(
                () -> new ForbiddenException("Vous n'êtes pas cotisant dans cette tontine"));
    verifierMembreActif(membre, true);

    CycleTontine cycle = findCycleById(tontineId, request.getCycleId());

    verifierTourPayable(tontine, cycle);

    EcheanceCycle echeance = echeancePayee(cycle, membre, request.getEcheanceId());
    verifierUnicite(
        cycle, echeance, membre, "Vous avez déjà enregistré une cotisation pour cette échéance");

    validateMontantCotisation(tontine, request.getMontant());
    verifierMethodeAcceptee(tontine, request.getMethodePaiement());

    Cotisation cotisation =
        Cotisation.builder()
            .tontine(tontine)
            .membre(membre)
            .cycle(cycle)
            .echeance(echeance)
            .montant(request.getMontant())
            .methodePaiement(request.getMethodePaiement())
            .referenceTransaction(request.getReferenceTransaction())
            .note(request.getNote())
            .enregistrePar(caller)
            .origine(OrigineCotisation.DECLARATION)
            .statut(CotisationStatut.EN_ATTENTE)
            .build();

    Cotisation saved = cotisationRepository.save(cotisation);
    auditService.logCreate(caller, "cotisations", saved.getId());
    log.info(
        "Cotisation enregistrée – tontineId={} cycleId={} membreId={} id={}",
        tontineId,
        cycle.getId(),
        membre.getId(),
        saved.getId());

    String montantStr = request.getMontant().toPlainString() + " FCFA";
    String tontineName = tontine.getNom();
    String numCycle = periode(cycle, echeance);

    // Notif membre — confirmation de soumission
    try {
      whatsappService.sendCotisation(
          caller.getPhone(),
          "📝 *Dinthialma* – Votre cotisation de "
              + montantStr
              + " pour la tontine *"
              + tontineName
              + "* ("
              + numCycle
              + ")"
              + " a bien été soumise. En attente de validation par votre gestionnaire.");
    } catch (Exception e) {
      log.warn("Notif WA membre (soumission) non envoyée : {}", e.getMessage());
    }

    // Notification in-app membre — confirmation de soumission
    notificationService.notify(
        caller.getId(),
        NotificationType.COTISATION_SOUMISE,
        "Cotisation soumise",
        "Votre paiement de " + montantStr + " est en attente de validation · " + tontineName,
        tontineId,
        NotificationLiens.cotisation(saved));

    // Notification in-app admin — paiement reçu
    notificationService.notify(
        tontine.getCreePar().getId(),
        NotificationType.PAIEMENT_RECU,
        "Paiement reçu",
        caller.getFirstName()
            + " "
            + caller.getLastName()
            + " a payé "
            + montantStr
            + " · "
            + tontineName,
        tontineId,
        NotificationLiens.cotisation(saved));

    // Notif admin — nouvelle cotisation à valider
    try {
      String adminPhone = tontine.getCreePar().getPhone();
      String membreNom = caller.getFirstName() + " " + caller.getLastName();
      whatsappService.sendCotisation(
          adminPhone,
          "💰 *Dinthialma* – "
              + membreNom
              + " ("
              + caller.getPhone()
              + ")"
              + " vient de déclarer une cotisation de "
              + montantStr
              + " pour la tontine *"
              + tontineName
              + "* ("
              + numCycle
              + ")."
              + " Veuillez valider.");
    } catch (Exception e) {
      log.warn("Notif WA admin (nouvelle cotisation) non envoyée : {}", e.getMessage());
    }

    return cotisationMapper.toResponse(saved);
  }

  // ─── Enregistrement admin (cash / PRE_ENROLLED) ──────────────────────────

  @Override
  public CotisationResponse adminRecordCotisation(
      String keycloakId, UUID tontineId, AdminRecordCotisationRequest request)
      throws CustomException {

    User admin = findUserByKeycloakId(keycloakId);
    Tontine tontine = findTontineById(tontineId);
    assertIsCreatorOrSuperAdmin(admin, tontine);

    TontineMembre membre =
        membreRepository
            .findByIdAndTontine_IdAndDeletedAtIsNull(request.getMembreId(), tontineId)
            .orElseThrow(() -> new NotFoundException("Membre introuvable dans cette tontine"));
    verifierMembreActif(membre, false);

    CycleTontine cycle = findCycleById(tontineId, request.getCycleId());

    verifierTourPayable(tontine, cycle);

    EcheanceCycle echeance = echeancePayee(cycle, membre, request.getEcheanceId());
    verifierUnicite(
        cycle, echeance, membre, "Une cotisation existe déjà pour ce membre sur cette échéance");

    validateMontantCotisation(tontine, request.getMontant());
    verifierMethodeAcceptee(tontine, request.getMethodePaiement());
    verifierDatePaiement(request.getDatePaiement(), cycle);

    Cotisation cotisation =
        Cotisation.builder()
            .tontine(tontine)
            .membre(membre)
            .cycle(cycle)
            .echeance(echeance)
            .montant(request.getMontant())
            .methodePaiement(request.getMethodePaiement())
            .referenceTransaction(request.getReferenceTransaction())
            .note(request.getNote())
            .datePaiement(request.getDatePaiement())
            .enregistrePar(admin)
            .origine(OrigineCotisation.SAISIE)
            .statut(CotisationStatut.VALIDE)
            .validePar(admin)
            .dateValidation(LocalDateTime.now())
            .build();

    Cotisation saved = cotisationRepository.save(cotisation);
    auditService.logCreate(admin, "cotisations", saved.getId());
    // B29 : l'argent entre dans la caisse commune, dans la même transaction
    journalCaisse.cotisationValidee(saved, admin);
    log.info(
        "Cotisation admin enregistrée+validée – tontineId={} cycleId={} membreId={} id={}",
        tontineId,
        cycle.getId(),
        membre.getId(),
        saved.getId());

    String membrePhone = membre.getUser().getPhone();
    String membreNom = membre.getUser().getFirstName() + " " + membre.getUser().getLastName();
    String montantStr = request.getMontant().toPlainString() + " FCFA";
    String tontineName = tontine.getNom();
    String ref = request.getReferenceTransaction();
    boolean isPreEnrolled = AccountStatus.PRE_ENROLLED == membre.getUser().getAccountStatus();
    String numCycle = periode(cycle, echeance);

    // Notification in-app membre — cotisation enregistrée et validée (sauf PRE_ENROLLED)
    if (!isPreEnrolled) {
      notificationService.notify(
          membre.getUser().getId(),
          NotificationType.COTISATION_VALIDEE,
          "Cotisation validée",
          "Votre cotisation de " + montantStr + " a été enregistrée · " + tontineName,
          tontineId,
          NotificationLiens.cotisation(saved));
    }

    // Notif membre — message adapté selon le statut du compte
    try {
      String membreMsg =
          isPreEnrolled
              ? "✅ *Dinthialma* – Votre gestionnaire a enregistré votre cotisation de "
                  + montantStr
                  + " pour la tontine *"
                  + tontineName
                  + "* ("
                  + numCycle
                  + ")."
                  + "\nInscrivez-vous sur Dinthialma pour suivre vos cotisations en temps réel."
              : ref != null && !ref.isBlank()
                  ? "✅ *Dinthialma* – Votre cotisation de "
                      + montantStr
                      + " pour la tontine *"
                      + tontineName
                      + "* ("
                      + numCycle
                      + ")"
                      + " a été enregistrée et validée.\nRéférence : "
                      + ref
                  : "✅ *Dinthialma* – Votre cotisation de "
                      + montantStr
                      + " pour la tontine *"
                      + tontineName
                      + "* ("
                      + numCycle
                      + ")"
                      + " a été enregistrée et validée.";
      whatsappService.sendCotisation(membrePhone, membreMsg);
    } catch (Exception e) {
      log.warn("Notif WA membre (admin-record) non envoyée : {}", e.getMessage());
    }

    // Notif admin — confirmation de l'enregistrement
    try {
      whatsappService.sendCotisation(
          tontine.getCreePar().getPhone(),
          "✅ *Dinthialma* – Vous avez enregistré la cotisation de "
              + montantStr
              + " de "
              + membreNom
              + " pour la tontine *"
              + tontineName
              + "* ("
              + numCycle
              + ").");
    } catch (Exception e) {
      log.warn("Notif WA admin (admin-record) non envoyée : {}", e.getMessage());
    }

    // Après les notifications : remise si tous ont payé (B32, TOUS_PAYES) ou si la remise
    // automatique attendait cette cotisation (B33 lot 3) ; sur un tour déjà remis, la
    // régularisation complète les bénéficiaires ou rembourse l'avance (B33)
    cycleService.remettreSiTousPayes(keycloakId, tontineId, cycle.getId());
    cycleService.retenterRemiseAutomatique(tontineId, cycle.getId());
    remiseService.regulariser(cycle);

    return cotisationMapper.toResponse(saved);
  }

  // ─── Validation ──────────────────────────────────────────────────────────

  @Override
  public CotisationResponse validateCotisation(String keycloakId, UUID tontineId, UUID cotisationId)
      throws CustomException {

    User caller = findUserByKeycloakId(keycloakId);
    Tontine tontine = findTontineById(tontineId);
    assertIsCreatorOrSuperAdmin(caller, tontine);

    // B59, R9 : deux validations simultanées de la même cotisation
    // passent l'une après l'autre ; la cotisation, lue après le verrou, a son statut à jour
    tontineRepository.verrouiller(tontineId);

    Cotisation cotisation =
        cotisationRepository
            .findByIdAndDeletedAtIsNull(cotisationId)
            .orElseThrow(
                () -> new NotFoundException(ResponseMessageConstants.CONTRIBUTION_NOT_FOUND));

    if (!cotisation.getTontine().getId().equals(tontineId)) {
      throw new NotFoundException(ResponseMessageConstants.CONTRIBUTION_NOT_FOUND);
    }

    CotisationStatut ancienStatut = cotisation.getStatut();
    if (!aTraiter(ancienStatut)) {
      throw new BadRequestException(
          "Seule une cotisation EN_ATTENTE ou EN_RETARD peut être validée (statut actuel : "
              + cotisation.getStatut()
              + ")",
          ErrorCode.COTISATION_NOT_PENDING);
    }

    cotisation.setStatut(CotisationStatut.VALIDE);
    cotisation.setValidePar(caller);
    cotisation.setDateValidation(LocalDateTime.now());

    Cotisation saved = cotisationRepository.save(cotisation);
    auditService.log(
        caller,
        "cotisations",
        cotisationId,
        "statut",
        ancienStatut.name(),
        CotisationStatut.VALIDE.name());
    // B29 : l'argent entre dans la caisse commune à la validation (pas à la déclaration)
    journalCaisse.cotisationValidee(saved, caller);
    log.info("Cotisation validée – cotisationId={} par userId={}", cotisationId, caller.getId());

    // Notification in-app membre — cotisation validée
    notificationService.notify(
        saved.getMembre().getUser().getId(),
        NotificationType.COTISATION_VALIDEE,
        "Cotisation validée",
        "Votre paiement de "
            + saved.getMontant().toPlainString()
            + " FCFA a été validé · "
            + saved.getTontine().getNom(),
        tontineId,
        NotificationLiens.cotisation(saved));

    String memberPhone = saved.getMembre().getUser().getPhone();
    String memberNom =
        saved.getMembre().getUser().getFirstName()
            + " "
            + saved.getMembre().getUser().getLastName();
    String montantStr = saved.getMontant().toPlainString() + " FCFA";
    String tontineName = saved.getTontine().getNom();
    String ref = saved.getReferenceTransaction();
    String numCycle = periode(saved.getCycle(), saved.getEcheance());

    // Notif membre — cotisation validée
    try {
      String msg =
          ref != null && !ref.isBlank()
              ? "✅ *Dinthialma* – Votre cotisation de "
                  + montantStr
                  + " pour la tontine *"
                  + tontineName
                  + "* ("
                  + numCycle
                  + ")"
                  + " a été validée.\nRéférence : "
                  + ref
              : "✅ *Dinthialma* – Votre cotisation de "
                  + montantStr
                  + " pour la tontine *"
                  + tontineName
                  + "* ("
                  + numCycle
                  + ")"
                  + " a été validée.";
      whatsappService.sendCotisation(memberPhone, msg);
    } catch (Exception e) {
      log.warn("Notif WA membre (validation) non envoyée : {}", e.getMessage());
    }

    // Notif admin — confirmation de validation
    try {
      whatsappService.sendCotisation(
          saved.getTontine().getCreePar().getPhone(),
          "✅ *Dinthialma* – Vous avez validé la cotisation de "
              + montantStr
              + " de "
              + memberNom
              + " pour la tontine *"
              + tontineName
              + "* ("
              + numCycle
              + ").");
    } catch (Exception e) {
      log.warn("Notif WA admin (validation) non envoyée : {}", e.getMessage());
    }

    // Après les notifications : remise si tous ont payé (B32, TOUS_PAYES) ou si la remise
    // automatique attendait cette cotisation (B33 lot 3) ; sur un tour déjà remis, la
    // régularisation complète les bénéficiaires ou rembourse l'avance (B33)
    cycleService.remettreSiTousPayes(keycloakId, tontineId, saved.getCycle().getId());
    cycleService.retenterRemiseAutomatique(tontineId, saved.getCycle().getId());
    remiseService.regulariser(saved.getCycle());

    return cotisationMapper.toResponse(saved);
  }

  // ─── Refus ───────────────────────────────────────────────────────────────

  @Override
  public CotisationResponse refuseCotisation(
      String keycloakId, UUID tontineId, UUID cotisationId, RefuseCotisationRequest request)
      throws CustomException {

    User caller = findUserByKeycloakId(keycloakId);
    Tontine tontine = findTontineById(tontineId);
    assertIsCreatorOrSuperAdmin(caller, tontine);

    // B59, R9 : un refus et une validation simultanés de la même cotisation
    // passent l'une après l'autre ; la cotisation, lue après le verrou, a son statut à jour
    tontineRepository.verrouiller(tontineId);

    Cotisation cotisation =
        cotisationRepository
            .findByIdAndDeletedAtIsNull(cotisationId)
            .orElseThrow(
                () -> new NotFoundException(ResponseMessageConstants.CONTRIBUTION_NOT_FOUND));

    if (!cotisation.getTontine().getId().equals(tontineId)) {
      throw new NotFoundException(ResponseMessageConstants.CONTRIBUTION_NOT_FOUND);
    }

    CotisationStatut ancienStatut = cotisation.getStatut();
    if (!aTraiter(ancienStatut)) {
      throw new BadRequestException(
          "Seule une cotisation EN_ATTENTE ou EN_RETARD peut être refusée (statut actuel : "
              + cotisation.getStatut()
              + ")",
          ErrorCode.COTISATION_NOT_PENDING);
    }

    String motif = request.getMotif().trim();
    cotisation.setStatut(CotisationStatut.REFUSE);
    cotisation.setMotifRefus(motif);
    cotisation.setRefusePar(caller);
    cotisation.setDateRefus(LocalDateTime.now());

    Cotisation saved = cotisationRepository.save(cotisation);
    auditService.log(
        caller,
        "cotisations",
        cotisationId,
        "statut",
        ancienStatut.name(),
        CotisationStatut.REFUSE.name());
    log.info("Cotisation refusée – cotisationId={} par userId={}", cotisationId, caller.getId());

    String montantStr = saved.getMontant().toPlainString() + " FCFA";
    String tontineName = saved.getTontine().getNom();
    String numCycle = periode(saved.getCycle(), saved.getEcheance());

    // Notification in-app membre — cotisation refusée (non bloquant)
    notificationService.notify(
        saved.getMembre().getUser().getId(),
        NotificationType.COTISATION_REFUSEE,
        "Cotisation refusée",
        "Votre paiement de "
            + montantStr
            + " a été refusé · "
            + tontineName
            + " · Motif : "
            + motif
            + ". Vous pouvez déclarer un nouveau paiement.",
        tontineId,
        NotificationLiens.cotisation(saved));

    // WhatsApp membre (non bloquant ; un pré-inscrit n'a pas forcément l'application)
    try {
      whatsappService.sendCotisation(
          saved.getMembre().getUser().getPhone(),
          "❌ *Dinthialma* – Votre cotisation de "
              + montantStr
              + " pour la tontine *"
              + tontineName
              + "* ("
              + numCycle
              + ") a été refusée.\nMotif : "
              + motif
              + "\nVous pouvez déclarer un nouveau paiement.");
    } catch (Exception e) {
      log.warn("Notif WA membre (refus) non envoyée : {}", e.getMessage());
    }

    return cotisationMapper.toResponse(saved);
  }

  // ─── Liste ───────────────────────────────────────────────────────────────

  @Override
  @Transactional(readOnly = true)
  public Page<CotisationResponse> listCotisations(
      String keycloakId,
      UUID tontineId,
      UUID cycleId,
      UUID membreId,
      List<CotisationStatut> statuts,
      String q,
      Pageable pageable)
      throws CustomException {

    User caller = findUserByKeycloakId(keycloakId);
    Tontine tontine = findTontineById(tontineId);

    boolean isAdminOrSuper =
        isSuperAdmin(caller) || tontine.getCreePar().getId().equals(caller.getId());

    // Un membre ne voit que ses propres cotisations : le filtre membreId est forcé sur lui
    UUID membreFiltre = membreId;
    if (!isAdminOrSuper) {
      TontineMembre membreCaller =
          membreRepository
              .findByTontine_IdAndUser_IdAndDeletedAtIsNull(tontineId, caller.getId())
              .orElseThrow(
                  () -> new ForbiddenException(ResponseMessageConstants.TONTINE_ACCESS_DENIED));
      membreFiltre = membreCaller.getId();
    }

    // Le filtre tontine est toujours appliqué : un cycleId d'une autre tontine ne renvoie rien
    Specification<Cotisation> spec =
        Specification.allOf(
            CotisationSpecifications.nonSupprimee(),
            CotisationSpecifications.deTontine(tontineId),
            CotisationSpecifications.deCycle(cycleId),
            CotisationSpecifications.deMembre(membreFiltre),
            CotisationSpecifications.statutParmi(statuts),
            CotisationSpecifications.recherche(q));

    return cotisationRepository.findAll(spec, pageable).map(cotisationMapper::toResponse);
  }

  // ─── Export CSV (B24) ─────────────────────────────────────────────────────

  @Override
  @Transactional(readOnly = true)
  public FichierExport exportCotisations(
      String keycloakId,
      UUID tontineId,
      String format,
      UUID cycleId,
      List<CotisationStatut> statuts)
      throws CustomException {
    CsvExport.verifierFormat(format);
    User caller = findUserByKeycloakId(keycloakId);
    Tontine tontine = findTontineById(tontineId);
    assertIsCreatorOrSuperAdmin(caller, tontine);

    Specification<Cotisation> spec =
        Specification.allOf(
            CotisationSpecifications.nonSupprimee(),
            CotisationSpecifications.deTontine(tontineId),
            CotisationSpecifications.deCycle(cycleId),
            CotisationSpecifications.statutParmi(statuts));
    List<Cotisation> cotisations =
        cotisationRepository
            .findAll(
                spec,
                PageRequest.of(
                    0, CsvWriter.MAX_LIGNES, Sort.by("cycle.numeroCycle", "createdAt").ascending()))
            .getContent();

    // Colonnes historiques inchangées (lecture par position), puis ajouts B26 / S01 en fin de
    // ligne : échéance du tour, ponctualité, date de paiement en main propre et rythme lisible
    // (même valeur sur chaque ligne, pour que le fichier reste un tableau réimportable), puis
    // l'origine (B41 : un solde de départ du cahier est au tour 0).
    String rythme = tontine.getRythme().libelle();
    CsvWriter csv =
        new CsvWriter()
            .ligne(
                "Tour",
                "Membre",
                "Téléphone",
                "Montant (FCFA)",
                "Statut",
                "Méthode",
                "Référence",
                "Déclarée le",
                "Validée le",
                "Motif refus",
                "Note",
                "Échéance du tour",
                "Ponctualité",
                "Payée le",
                "Rythme",
                "Origine");
    for (Cotisation c : cotisations) {
      var u = c.getMembre().getUser();
      csv.ligne(
          c.getCycle().getNumeroCycle(),
          (u.getFirstName() + " " + u.getLastName()).trim(),
          u.getPhone(),
          c.getMontant() != null ? c.getMontant().toPlainString() : null,
          c.getStatut(),
          c.getMethodePaiement(),
          c.getReferenceTransaction(),
          c.getCreatedAt(),
          c.getDateValidation(),
          c.getMotifRefus(),
          c.getNote(),
          c.getEcheance() != null ? c.getEcheance().getEcheanceAt() : c.getCycle().getEcheanceAt(),
          Ponctualite.de(c),
          c.getDatePaiement(),
          rythme,
          libelleOrigine(c.getOrigine()));
    }
    return FichierExport.csv("cotisations-" + tontineId + ".csv", csv.toBytes());
  }

  /**
   * Moyen de paiement accepté par le gestionnaire pour cette tontine (B57), sinon 400 {@code
   * METHODE_NON_ACCEPTEE} avec les moyens acceptés dans {@code data}.
   */
  private static void verifierMethodeAcceptee(Tontine tontine, String methode)
      throws CustomException {
    if (methode == null) {
      return;
    }
    List<MoyenPaiement> acceptes = tontine.getMoyensPaiementEffectifs();
    MoyenPaiement moyen = MoyenPaiement.deCode(methode.trim());
    if (moyen == null || !acceptes.contains(moyen)) {
      throw new BadRequestException(
          "Le gestionnaire n'accepte pas ce moyen de paiement pour cette tontine. Moyens acceptés : "
              + String.join(", ", acceptes.stream().map(Enum::name).toList()),
          ErrorCode.METHODE_NON_ACCEPTEE,
          Map.of("moyensAcceptes", acceptes));
    }
  }

  /** Origine lisible dans l'export (B41). */
  private static String libelleOrigine(OrigineCotisation origine) {
    if (origine == null) {
      return null;
    }
    return switch (origine) {
      case DECLARATION -> "Déclarée par le membre";
      case SAISIE -> "Saisie par le gestionnaire";
      case REPRISE -> "Reprise du cahier";
    };
  }

  // ─── Récupération unique ──────────────────────────────────────────────────

  @Override
  @Transactional(readOnly = true)
  public CotisationResponse getCotisation(String keycloakId, UUID tontineId, UUID cotisationId)
      throws CustomException {

    User caller = findUserByKeycloakId(keycloakId);
    Tontine tontine = findTontineById(tontineId);

    Cotisation cotisation =
        cotisationRepository
            .findByIdAndDeletedAtIsNull(cotisationId)
            .orElseThrow(
                () -> new NotFoundException(ResponseMessageConstants.CONTRIBUTION_NOT_FOUND));

    if (!cotisation.getTontine().getId().equals(tontineId)) {
      throw new NotFoundException(ResponseMessageConstants.CONTRIBUTION_NOT_FOUND);
    }

    boolean isAdminOrSuper =
        isSuperAdmin(caller) || tontine.getCreePar().getId().equals(caller.getId());

    if (!isAdminOrSuper) {
      // Le membre ne voit que sa propre cotisation
      TontineMembre membreCaller =
          membreRepository
              .findByTontine_IdAndUser_IdAndDeletedAtIsNull(tontineId, caller.getId())
              .orElseThrow(
                  () -> new ForbiddenException(ResponseMessageConstants.TONTINE_ACCESS_DENIED));

      if (!cotisation.getMembre().getId().equals(membreCaller.getId())) {
        throw new ForbiddenException(ResponseMessageConstants.TONTINE_ACCESS_DENIED);
      }
    }

    return cotisationMapper.toResponse(cotisation);
  }

  // ─── Modification ────────────────────────────────────────────────────────

  @Override
  public CotisationResponse updateCotisation(
      String keycloakId, UUID tontineId, UUID cotisationId, UpdateCotisationRequest request)
      throws CustomException {

    User caller = findUserByKeycloakId(keycloakId);
    Tontine tontine = findTontineById(tontineId);
    assertIsCreatorOrSuperAdmin(caller, tontine);

    // B59, R9 : une correction et une validation simultanées de la même cotisation
    // passent l'une après l'autre ; la cotisation, lue après le verrou, a son statut à jour
    tontineRepository.verrouiller(tontineId);

    Cotisation cotisation =
        cotisationRepository
            .findByIdAndDeletedAtIsNull(cotisationId)
            .orElseThrow(
                () -> new NotFoundException(ResponseMessageConstants.CONTRIBUTION_NOT_FOUND));

    if (!cotisation.getTontine().getId().equals(tontineId)) {
      throw new NotFoundException(ResponseMessageConstants.CONTRIBUTION_NOT_FOUND);
    }

    // REFUSE → statut final : modification interdite (EN_RETARD reste à valider, donc corrigeable)
    if (cotisation.getStatut() == CotisationStatut.REFUSE) {
      throw new BadRequestException(
          ResponseMessageConstants.CONTRIBUTION_CANNOT_EDIT, ErrorCode.COTISATION_NOT_EDITABLE);
    }

    // VALIDE + cycle TERMINE → jackpot déjà calculé, modification interdite
    if (cotisation.getStatut() == CotisationStatut.VALIDE
        && cotisation.getCycle().getStatut() == CycleStatut.TERMINE) {
      throw new BadRequestException(
          ResponseMessageConstants.CONTRIBUTION_CANNOT_EDIT, ErrorCode.COTISATION_NOT_EDITABLE);
    }

    BigDecimal ancienMontant = cotisation.getMontant();
    boolean montantCorrige =
        request.getMontant() != null && request.getMontant().compareTo(ancienMontant) != 0;
    if (montantCorrige) {
      validateMontantCotisation(tontine, request.getMontant());
      auditService.log(
          caller,
          "cotisations",
          cotisationId,
          "montant",
          cotisation.getMontant().toPlainString(),
          request.getMontant().toPlainString());
      cotisation.setMontant(request.getMontant());
    }

    if (request.getMethodePaiement() != null) {
      verifierMethodeAcceptee(tontine, request.getMethodePaiement());
      auditService.log(
          caller,
          "cotisations",
          cotisationId,
          "methode_paiement",
          cotisation.getMethodePaiement(),
          request.getMethodePaiement());
      cotisation.setMethodePaiement(request.getMethodePaiement());
    }

    if (request.getReferenceTransaction() != null) {
      auditService.log(
          caller,
          "cotisations",
          cotisationId,
          "reference_transaction",
          cotisation.getReferenceTransaction(),
          request.getReferenceTransaction());
      cotisation.setReferenceTransaction(request.getReferenceTransaction());
    }

    if (request.getNote() != null) {
      cotisation.setNote(request.getNote());
    }

    Cotisation saved = cotisationRepository.save(cotisation);
    // B29 : montant d'une cotisation déjà en caisse corrigé → inverse de l'entrée, puis nouvelle
    if (montantCorrige && saved.getStatut() == CotisationStatut.VALIDE) {
      journalCaisse.cotisationCorrigee(saved, ancienMontant, caller);
    }
    log.info(
        "Cotisation modifiée par admin – cotisationId={} par userId={}",
        cotisationId,
        caller.getId());

    return cotisationMapper.toResponse(saved);
  }

  // ─── Récapitulatif par membre ─────────────────────────────────────────────

  @Override
  @Transactional(readOnly = true)
  public Page<CycleRecapCotisationResponse> getCycleRecap(
      String keycloakId, UUID tontineId, UUID cycleId, UUID echeanceId, Pageable pageable)
      throws CustomException {
    return getCycleRecap(keycloakId, tontineId, cycleId, echeanceId, false, pageable);
  }

  @Override
  @Transactional(readOnly = true)
  public Page<CycleRecapCotisationResponse> getCycleRecap(
      String keycloakId,
      UUID tontineId,
      UUID cycleId,
      UUID echeanceId,
      boolean inclureSortis,
      Pageable pageable)
      throws CustomException {

    User caller = findUserByKeycloakId(keycloakId);
    Tontine tontine = findTontineById(tontineId);
    assertIsCreatorOrSuperAdmin(caller, tontine);

    // Vérifie que le cycle appartient bien à la tontine
    CycleTontine cycle = findCycleById(tontineId, cycleId);
    LocalDateTime maintenant = Fuseau.maintenant();
    List<EcheanceCycle> echeances = EcheancesTour.actives(cycle);
    EcheanceCycle reference =
        echeanceId == null
            ? EcheancesTour.courante(cycle, maintenant).orElse(null)
            : echeances.stream()
                .filter(e -> e.getId().equals(echeanceId))
                .findFirst()
                .orElseThrow(
                    () ->
                        new NotFoundException(
                            ResponseMessageConstants.ECHEANCE_NOT_FOUND,
                            ErrorCode.ECHEANCE_INTROUVABLE));

    Page<TontineMembre> membres =
        membresDuRecap(tontineId, inclureSortis, cycleId, STATUTS_COTISATION_DU_TOUR, pageable);
    if (membres.isEmpty()) {
      return membres.map(m -> cotisationMapper.toRecap(m, null));
    }

    List<UUID> membreIds = membres.getContent().stream().map(TontineMembre::getId).toList();
    List<Cotisation> cotisations =
        cotisationRepository.findByCycle_IdAndMembre_IdInAndDeletedAtIsNull(cycleId, membreIds);
    Map<UUID, Cotisation> parMembre =
        cotisations.stream()
            .collect(
                Collectors.toMap(c -> c.getMembre().getId(), c -> c, Cotisation::plusPertinente));
    Map<UUID, Map<UUID, Cotisation>> parMembreEtEcheance =
        cotisations.stream()
            .filter(c -> c.getEcheance() != null)
            .collect(
                Collectors.groupingBy(
                    c -> c.getMembre().getId(),
                    Collectors.toMap(
                        c -> c.getEcheance().getId(), c -> c, Cotisation::plusPertinente)));

    return membres.map(
        m ->
            cotisationMapper.toRecap(
                m,
                echeances,
                reference,
                parMembreEtEcheance.getOrDefault(m.getId(), Map.of()),
                parMembre.get(m.getId()),
                maintenant));
  }

  // ─── Récapitulatif total par membre ───────────────────────────────────────

  @Override
  @Transactional(readOnly = true)
  public Page<MembreTotalCotisationResponse> getTontineRecapTotal(
      String keycloakId, UUID tontineId, Pageable pageable) throws CustomException {
    return getTontineRecapTotal(keycloakId, tontineId, false, pageable);
  }

  @Override
  @Transactional(readOnly = true)
  public Page<MembreTotalCotisationResponse> getTontineRecapTotal(
      String keycloakId, UUID tontineId, boolean inclureSortis, Pageable pageable)
      throws CustomException {

    User caller = findUserByKeycloakId(keycloakId);
    Tontine tontine = findTontineById(tontineId);
    assertIsCreatorOrSuperAdmin(caller, tontine);

    Page<TontineMembre> membres =
        membresDuRecap(tontineId, inclureSortis, null, List.of(CotisationStatut.VALIDE), pageable);
    if (membres.isEmpty()) {
      return membres.map(m -> cotisationMapper.toTotal(m, BigDecimal.ZERO, 0L));
    }

    List<UUID> membreIds = membres.getContent().stream().map(TontineMembre::getId).toList();
    Map<UUID, Object[]> totauxByMembre =
        cotisationRepository.sumAndCountValideGroupByMembreIn(tontineId, membreIds).stream()
            .collect(Collectors.toMap(row -> (UUID) row[0], row -> row));
    // B42 : épargne événementielle → retraits remis et solde par membre ; rien en rotative
    boolean epargne = tontine.getTontineType() == TontineType.EVENEMENTIELLE;
    Map<UUID, BigDecimal> retraitsByMembre =
        epargne
            ? retraitRepository.sumRemisGroupByMembreIn(membreIds).stream()
                .collect(Collectors.toMap(row -> (UUID) row[0], row -> (BigDecimal) row[1]))
            : Map.of();

    return membres.map(
        m -> {
          Object[] row = totauxByMembre.get(m.getId());
          BigDecimal total = row != null ? (BigDecimal) row[1] : BigDecimal.ZERO;
          long nombre = row != null ? (Long) row[2] : 0L;
          MembreTotalCotisationResponse ligne = cotisationMapper.toTotal(m, total, nombre);
          if (!epargne) {
            return ligne;
          }
          BigDecimal retire = retraitsByMembre.getOrDefault(m.getId(), BigDecimal.ZERO);
          return ligne.toBuilder()
              .totalRetire(retire)
              .solde(SoldeEpargne.solde(total, retire))
              .build();
        });
  }

  // ─── Helpers ─────────────────────────────────────────────────────────────

  /** Cotisations qui font apparaître un membre SORTI dans le récap d'un tour (B48). */
  private static final List<CotisationStatut> STATUTS_COTISATION_DU_TOUR =
      List.of(CotisationStatut.EN_ATTENTE, CotisationStatut.VALIDE, CotisationStatut.EN_RETARD);

  /**
   * Membres d'un récapitulatif : membres non SORTI (historique) ; avec {@code inclureSortis} (B48),
   * plus les SORTI ayant une cotisation de ces statuts (sur le cycle, ou toute la tontine si null).
   * Membres retirés (suppression logique) toujours exclus.
   */
  private Page<TontineMembre> membresDuRecap(
      UUID tontineId,
      boolean inclureSortis,
      UUID cycleId,
      List<CotisationStatut> statuts,
      Pageable pageable) {
    if (!inclureSortis) {
      return membreRepository.findByTontine_IdAndStatutNotAndDeletedAtIsNull(
          tontineId, MembreStatut.SORTI, pageable);
    }
    return membreRepository.findAll(
        Specification.allOf(
            TontineMembreSpecifications.deTontine(tontineId),
            TontineMembreSpecifications.horsSortisSaufCotisants(cycleId, statuts)),
        pageable);
  }

  /**
   * Échéance payée (B32) : celle désignée (régularisation d'une échéance passée), sinon l'échéance
   * courante du tour. Null seulement pour un tour sans échéance enregistrée (donnée antérieure).
   */
  private EcheanceCycle echeancePayee(CycleTontine cycle, TontineMembre membre, UUID echeanceId)
      throws CustomException {
    LocalDateTime maintenant = Fuseau.maintenant();
    if (echeanceId == null) {
      return cycle.getStatut() == CycleStatut.TERMINE
          ? premiereARegulariser(cycle, membre, maintenant)
          : EcheancesTour.courante(cycle, maintenant).orElse(null);
    }
    EcheanceCycle echeance =
        echeanceRepository
            .findByIdAndCycle_IdAndDeletedAtIsNull(echeanceId, cycle.getId())
            .orElseThrow(
                () ->
                    new NotFoundException(
                        ResponseMessageConstants.ECHEANCE_NOT_FOUND,
                        ErrorCode.ECHEANCE_INTROUVABLE));
    if (!EcheancesTour.ouverte(echeance, maintenant)) {
      throw new BadRequestException(
          "Cette échéance n'est pas encore ouverte au paiement (à partir du "
              + echeance.getDateDebut()
              + ")",
          ErrorCode.ECHEANCE_NON_OUVERTE);
    }
    return echeance;
  }

  /**
   * Régularisation sur un tour clôturé sans échéance désignée (B33) : la première échéance ouverte
   * que le membre n'a pas payée ; s'il les a toutes payées, la dernière (l'unicité répond 409).
   */
  private EcheanceCycle premiereARegulariser(
      CycleTontine cycle, TontineMembre membre, LocalDateTime maintenant) {
    List<EcheanceCycle> ouvertes = EcheancesTour.ouvertes(cycle, maintenant);
    return ouvertes.stream()
        .filter(
            e -> !cotisationRepository.existsActiveByEcheanceAndMembre(e.getId(), membre.getId()))
        .findFirst()
        .orElse(ouvertes.isEmpty() ? null : ouvertes.get(ouvertes.size() - 1));
  }

  /**
   * Un paiement est accepté sur un tour EN_COURS, ou sur un tour TERMINE pour régulariser un retard
   * (B33), sauf une fois la distribution finale d'une tontine événementielle faite, et pas sur un
   * sous-cycle événementiel pas encore commencé (B47).
   */
  private void verifierTourPayable(Tontine tontine, CycleTontine cycle) throws CustomException {
    if (cycle.getNumeroCycle() == 0) {
      throw new BadRequestException(
          "Le tour de reprise ne reçoit que les soldes de départ recopiés du cahier : choisissez"
              + " un tour de la tontine",
          ErrorCode.TOUR_DE_REPRISE);
    }
    if (cycle.getStatut() == CycleStatut.EN_ATTENTE) {
      throw new BadRequestException(
          "Ce tour n'est pas encore ouvert aux cotisations", ErrorCode.NO_CYCLE_IN_PROGRESS);
    }
    // B47 : un sous-cycle événementiel ouvert par la clôture du précédent ne se paie qu'à partir
    // de son premier jour (heure de Dakar). Les rotatives gardent le paiement d'avance, qui permet
    // la remise anticipée quand tous ont payé (B45).
    if (tontine.getTontineType() == TontineType.EVENEMENTIELLE
        && cycle.getDateDebut() != null
        && cycle.getDateDebut().isAfter(Fuseau.maintenant().toLocalDate())) {
      throw new BadRequestException(
          "Cette période commence le "
              + DateTimeFormatter.ofPattern("dd/MM/yyyy").format(cycle.getDateDebut())
              + " : elle ne peut pas encore être payée",
          ErrorCode.ECHEANCE_NON_OUVERTE);
    }
    if (cycle.getStatut() == CycleStatut.TERMINE
        && tontine.getTontineType() == TontineType.EVENEMENTIELLE
        && distributionRepository.existsByTontine_IdAndDeletedAtIsNull(tontine.getId())) {
      throw new BadRequestException(
          "La distribution finale est faite : cette tontine n'accepte plus de cotisation",
          ErrorCode.REGULARISATION_IMPOSSIBLE);
    }
  }

  /**
   * Nouvelle cotisation (déclaration ou saisie, y compris la régularisation d'un tour remis) :
   * réservée aux membres ACTIF (B44). Les cotisations déjà enregistrées d'un membre suspendu ou
   * sorti entre-temps restent validables, refusables et corrigeables : l'argent a été remis avant.
   */
  private static void verifierMembreActif(TontineMembre membre, boolean parLeMembre)
      throws CustomException {
    // B42 : un membre qui a retiré toute son épargne ne cotise plus
    if (membre.getSoldeLe() != null) {
      throw new BadRequestException(
          parLeMembre
              ? "Vous avez retiré toute votre épargne : vous ne pouvez plus cotiser dans cette"
                  + " tontine"
              : "Ce membre a retiré toute son épargne : annulez son retrait total avant"
                  + " d'enregistrer une cotisation",
          ErrorCode.MEMBRE_SOLDE);
    }
    if (membre.getStatut() == MembreStatut.ACTIF) {
      return;
    }
    String etat = membre.getStatut() == MembreStatut.SUSPENDU ? "suspendue" : "terminée";
    throw new BadRequestException(
        parLeMembre
            ? "Votre participation à cette tontine est "
                + etat
                + " : vous ne pouvez pas enregistrer de cotisation"
            : "La participation de ce membre est "
                + etat
                + " : réactivez-le avant d'enregistrer une cotisation",
        ErrorCode.MEMBRE_INACTIF);
  }

  /** Statuts qu'un gestionnaire peut encore valider ou refuser (EN_RETARD depuis B33). */
  private static boolean aTraiter(CotisationStatut statut) {
    return statut == CotisationStatut.EN_ATTENTE || statut == CotisationStatut.EN_RETARD;
  }

  /** Une cotisation active max par membre et par échéance (par tour sans échéance enregistrée). */
  private void verifierUnicite(
      CycleTontine cycle, EcheanceCycle echeance, TontineMembre membre, String message)
      throws CustomException {
    boolean existe =
        echeance != null
            ? cotisationRepository.existsActiveByEcheanceAndMembre(echeance.getId(), membre.getId())
            : cotisationRepository.existsActiveByCycleAndMembre(cycle.getId(), membre.getId());
    if (existe) {
      throw new ConflictException(message, ErrorCode.COTISATION_ALREADY_EXISTS);
    }
  }

  /** Libellé du tour dans les messages : « cycle 3 », ou « tour 3, échéance 2/4 » (B32). */
  private static String periode(CycleTontine cycle, EcheanceCycle echeance) {
    int nombre = EcheancesTour.actives(cycle).size();
    if (echeance == null || nombre <= 1) {
      return "cycle " + cycle.getNumeroCycle();
    }
    return "tour " + cycle.getNumeroCycle() + ", échéance " + echeance.getNumero() + "/" + nombre;
  }

  private User findUserByKeycloakId(String keycloakId) throws CustomException {
    return userRepository
        .findByKeycloakId(keycloakId)
        .orElseThrow(() -> new NotFoundException(ResponseMessageConstants.AUTH_USER_NOT_FOUND));
  }

  private Tontine findTontineById(UUID id) throws CustomException {
    return tontineRepository
        .findByIdAndDeletedAtIsNull(id)
        .orElseThrow(() -> new NotFoundException(ResponseMessageConstants.TONTINE_NOT_FOUND));
  }

  private CycleTontine findCycleById(UUID tontineId, UUID cycleId) throws CustomException {
    return cycleRepository
        .findByIdAndTontine_IdAndDeletedAtIsNull(cycleId, tontineId)
        .orElseThrow(() -> new NotFoundException(ResponseMessageConstants.CYCLE_NOT_FOUND));
  }

  private void assertIsCreatorOrSuperAdmin(User caller, Tontine tontine) throws CustomException {
    if (isSuperAdmin(caller)) return;
    if (!tontine.getCreePar().getId().equals(caller.getId())) {
      throw new ForbiddenException(ResponseMessageConstants.TONTINE_ACCESS_DENIED);
    }
  }

  private boolean isSuperAdmin(User user) {
    return roleAssignmentRepository.existsByUserIdAndRole(user.getId(), UserRole.SUPER_ADMIN);
  }

  /**
   * Valide le montant d'une cotisation selon le type de tontine.
   *
   * <ul>
   *   <li>EVENEMENTIELLE + montantLibre=false → montant doit être exactement égal au montant fixe.
   *   <li>EVENEMENTIELLE + montantLibre=true → montant >= montantMinimum si défini.
   *   <li>ROTATIVE → aucune validation ici (montant libre en pratique).
   * </ul>
   */
  /**
   * Paiement remis en main propre : pas avant le début du tour (le futur est refusé par @Valid).
   */
  private static void verifierDatePaiement(LocalDateTime datePaiement, CycleTontine cycle)
      throws CustomException {
    if (datePaiement != null && datePaiement.isBefore(cycle.getDateDebut().atStartOfDay())) {
      throw new BadRequestException(
          "datePaiement ne peut pas précéder le début du tour", ErrorCode.INVALID_PARAMETER);
    }
  }

  private void validateMontantCotisation(Tontine tontine, BigDecimal montant)
      throws CustomException {
    if (tontine.getTontineType() != TontineType.EVENEMENTIELLE) return;

    if (!tontine.isMontantLibre()) {
      if (tontine.getMontant() != null && montant.compareTo(tontine.getMontant()) != 0) {
        throw new BadRequestException(
            "Le montant doit être exactement " + tontine.getMontant().toPlainString() + " FCFA",
            ErrorCode.AMOUNT_MISMATCH);
      }
    } else if (tontine.getMontantMinimum() != null
        && montant.compareTo(tontine.getMontantMinimum()) < 0) {
      throw new BadRequestException(
          "Le montant minimum de cotisation est "
              + tontine.getMontantMinimum().toPlainString()
              + " FCFA",
          ErrorCode.AMOUNT_BELOW_MINIMUM);
    }
  }
}
