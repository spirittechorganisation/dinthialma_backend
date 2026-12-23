package com.africa.dinthialma_backend.tontine.service.impl;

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
import com.africa.dinthialma_backend.common.util.Fuseau;
import com.africa.dinthialma_backend.common.util.Montants;
import com.africa.dinthialma_backend.common.util.PhoneUtils;
import com.africa.dinthialma_backend.contribution.codeList.CotisationStatut;
import com.africa.dinthialma_backend.contribution.codeList.Ponctualite;
import com.africa.dinthialma_backend.contribution.dto.EtatTour;
import com.africa.dinthialma_backend.contribution.entity.Cotisation;
import com.africa.dinthialma_backend.contribution.repository.CotisationRepository;
import com.africa.dinthialma_backend.contribution.service.interfaces.RepriseService;
import com.africa.dinthialma_backend.contribution.service.interfaces.SuiviTourService;
import com.africa.dinthialma_backend.epargne.calcul.SoldeEpargne;
import com.africa.dinthialma_backend.epargne.repository.RetraitEpargneRepository;
import com.africa.dinthialma_backend.epargne.service.interfaces.RetraitEpargneService;
import com.africa.dinthialma_backend.jackpot.service.interfaces.PrioriteJackpotService;
import com.africa.dinthialma_backend.member.codeList.MembreStatut;
import com.africa.dinthialma_backend.member.entity.TontineMembre;
import com.africa.dinthialma_backend.member.repository.TontineMembreRepository;
import com.africa.dinthialma_backend.notification.codeList.NotificationType;
import com.africa.dinthialma_backend.notification.dto.NotificationLiens;
import com.africa.dinthialma_backend.notification.service.SchedulerService;
import com.africa.dinthialma_backend.notification.service.WhatsappService;
import com.africa.dinthialma_backend.notification.service.interfaces.NotificationService;
import com.africa.dinthialma_backend.paiement.calcul.Versement;
import com.africa.dinthialma_backend.paiement.codeList.MoyenPaiement;
import com.africa.dinthialma_backend.paiement.service.interfaces.FraisPaiementService;
import com.africa.dinthialma_backend.tontine.calendrier.CalendrierTours;
import com.africa.dinthialma_backend.tontine.codeList.CycleStatut;
import com.africa.dinthialma_backend.tontine.codeList.DeclenchementJackpot;
import com.africa.dinthialma_backend.tontine.codeList.ModeCycle;
import com.africa.dinthialma_backend.tontine.codeList.ModeRemise;
import com.africa.dinthialma_backend.tontine.codeList.OrdreBeneficiaire;
import com.africa.dinthialma_backend.tontine.codeList.OuvertureTours;
import com.africa.dinthialma_backend.tontine.codeList.TontineStatut;
import com.africa.dinthialma_backend.tontine.codeList.TontineType;
import com.africa.dinthialma_backend.tontine.dto.BeneficiaireHistoriqueResponse;
import com.africa.dinthialma_backend.tontine.dto.CloturerCycleRequest;
import com.africa.dinthialma_backend.tontine.dto.CycleResponse;
import com.africa.dinthialma_backend.tontine.dto.CycleResponse.MembreDistributionInfo;
import com.africa.dinthialma_backend.tontine.dto.OpenCycleRequest;
import com.africa.dinthialma_backend.tontine.dto.PropositionTourResponse;
import com.africa.dinthialma_backend.tontine.dto.SelectionnerBeneficiaireRequest;
import com.africa.dinthialma_backend.tontine.entity.CycleGagnant;
import com.africa.dinthialma_backend.tontine.entity.CycleTontine;
import com.africa.dinthialma_backend.tontine.entity.DistributionEvenementielle;
import com.africa.dinthialma_backend.tontine.entity.Tontine;
import com.africa.dinthialma_backend.tontine.entity.TontineCommission;
import com.africa.dinthialma_backend.tontine.mapper.CycleMapper;
import com.africa.dinthialma_backend.tontine.remise.CalculRemise;
import com.africa.dinthialma_backend.tontine.repository.CycleGagnantRepository;
import com.africa.dinthialma_backend.tontine.repository.CycleTontineRepository;
import com.africa.dinthialma_backend.tontine.repository.DistributionEvenementielleRepository;
import com.africa.dinthialma_backend.tontine.repository.TontineCommissionRepository;
import com.africa.dinthialma_backend.tontine.repository.TontineRepository;
import com.africa.dinthialma_backend.tontine.service.interfaces.CycleService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class CycleServiceImpl implements CycleService {

  private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

  private final CycleTontineRepository cycleRepository;
  private final CycleMapper cycleMapper;
  private final CycleGagnantRepository cycleGagnantRepository;
  private final TontineRepository tontineRepository;
  private final TontineMembreRepository membreRepository;
  private final CotisationRepository cotisationRepository;
  private final TontineCommissionRepository commissionRepository;
  private final UserRepository userRepository;
  private final UserRoleAssignmentRepository roleAssignmentRepository;
  private final AuditService auditService;
  private final SchedulerService schedulerService;
  private final WhatsappService whatsappService;
  private final NotificationService notificationService;
  private final DistributionEvenementielleRepository distributionRepository;
  private final PrioriteJackpotService prioriteService;
  private final SuiviTourService suiviTour;
  private final RetraitEpargneRepository retraitRepository;
  private final RepriseService repriseService;
  private final RetraitEpargneService retraitService;
  private final FraisPaiementService fraisPaiementService;
  private final JournalCaisse journalCaisse;

  // ─── Lecture ─────────────────────────────────────────────────────────────

  @Override
  @Transactional(readOnly = true)
  public Page<CycleResponse> listCycles(String keycloakId, UUID tontineId, Pageable pageable)
      throws CustomException {
    User caller = findUserByKeycloakId(keycloakId);
    Tontine tontine = findTontineById(tontineId);
    assertCanAccess(caller, tontine);

    return cycleRepository
        .findByTontine_IdAndDeletedAtIsNull(tontineId, pageable)
        .map(this::reponse);
  }

  @Override
  @Transactional(readOnly = true)
  public Page<BeneficiaireHistoriqueResponse> listBeneficiaires(
      String keycloakId, UUID tontineId, Pageable pageable) throws CustomException {
    User caller = findUserByKeycloakId(keycloakId);
    Tontine tontine = findTontineById(tontineId);
    assertCanAccess(caller, tontine);

    return cycleRepository
        .findTerminesAvecGagnants(tontineId, CycleStatut.TERMINE, pageable)
        .map(cycleMapper::toHistorique);
  }

  @Override
  @Transactional(readOnly = true)
  public CycleResponse getCycle(String keycloakId, UUID tontineId, UUID cycleId)
      throws CustomException {
    User caller = findUserByKeycloakId(keycloakId);
    Tontine tontine = findTontineById(tontineId);
    assertCanAccess(caller, tontine);

    CycleTontine cycle = findCycleById(tontineId, cycleId);
    return reponse(cycle).toBuilder()
        .distributionParMembre(distributionRelue(caller, tontine, cycle))
        .build();
  }

  /**
   * Répartition enregistrée à la clôture de ce sous-cycle (B51), relue : toutes les parts pour le
   * gestionnaire et le SUPER_ADMIN, sa seule part pour un membre. Null pour un tour rotatif ou un
   * sous-cycle qui n'a pas fait la distribution finale.
   */
  private List<MembreDistributionInfo> distributionRelue(
      User caller, Tontine tontine, CycleTontine cycle) {
    if (tontine.getTontineType() != TontineType.EVENEMENTIELLE
        || cycle.getStatut() != CycleStatut.TERMINE) {
      return null;
    }
    List<DistributionEvenementielle> parts =
        distributionRepository.findByCycleAvecMembres(cycle.getId());
    if (parts.isEmpty()) {
      return null;
    }
    boolean gestionnaire =
        isSuperAdmin(caller) || tontine.getCreePar().getId().equals(caller.getId());
    return parts.stream()
        .filter(d -> gestionnaire || d.getMembre().getUser().getId().equals(caller.getId()))
        .map(cycleMapper::toDistributionInfo)
        .toList();
  }

  // ─── Ouverture manuelle ──────────────────────────────────────────────────

  @Override
  @Transactional(readOnly = true)
  public PropositionTourResponse proposerTour(
      String keycloakId, UUID tontineId, LocalDate dateDebut) throws CustomException {
    User caller = findUserByKeycloakId(keycloakId);
    Tontine tontine = findTontineById(tontineId);
    assertIsCreatorOrSuperAdmin(caller, tontine);
    if (tontine.getTontineType() != TontineType.ROTATIVE
        || tontine.getModeCycle() != ModeCycle.MANUEL) {
      throw new BadRequestException(
          "La proposition de tour concerne les tontines rotatives en mode MANUEL");
    }
    LocalDate debut = dateDebut != null ? dateDebut : LocalDate.now();
    List<CalendrierTours.PeriodeTour> echeances =
        CalendrierTours.echeancesDuTour(
            tontine.getRythme(),
            tontine.getCotisationsParTourEffectif(),
            debut,
            null,
            cycleRepository
                .findTopByTontine_IdAndDeletedAtIsNullOrderByNumeroCycleDesc(tontineId)
                .map(CycleTontine::getDateFin)
                .orElse(null));
    return PropositionTourResponse.builder()
        .dateDebut(debut)
        .dateFin(echeances.get(echeances.size() - 1).fin())
        .nombreEcheances(echeances.size())
        .echeances(echeances.stream().map(e -> Fuseau.versOffset(e.echeanceAt())).toList())
        .build();
  }

  @Override
  public CycleResponse openCycle(String keycloakId, UUID tontineId, OpenCycleRequest request)
      throws CustomException {

    User caller = findUserByKeycloakId(keycloakId);
    Tontine tontine = findTontineById(tontineId);
    assertIsCreatorOrSuperAdmin(caller, tontine);

    if (tontine.getTontineType() == TontineType.EVENEMENTIELLE) {
      throw new BadRequestException(
          "Une tontine événementielle gère ses cycles automatiquement – l'ouverture manuelle n'est pas disponible");
    }
    if (tontine.getModeCycle() != ModeCycle.MANUEL) {
      throw new BadRequestException("L'ouverture manuelle n'est possible qu'en mode MANUEL");
    }
    if (tontine.getStatut() != TontineStatut.ACTIVE) {
      throw new BadRequestException("La tontine doit être ACTIVE pour ouvrir un cycle");
    }
    if (request.getDateFin() != null && request.getDateFin().isBefore(request.getDateDebut())) {
      throw new BadRequestException("La date de fin doit être postérieure à la date de début");
    }

    verifierOuverturePossible(tontine, request.getDateDebut());

    Optional<CycleTontine> precedent =
        cycleRepository.findTopByTontine_IdAndDeletedAtIsNullOrderByNumeroCycleDesc(tontineId);
    int nextNum = precedent.map(c -> c.getNumeroCycle() + 1).orElse(1);

    // Sans date de fin : les N échéances du rythme (B26/B32) ; date choisie : les échéances qui
    // tombent avant, la dernière ramenée sur cette date
    CycleTontine cycle =
        CalendrierTours.tour(
            tontine,
            nextNum,
            CalendrierTours.echeancesDuTour(
                tontine.getRythme(),
                tontine.getCotisationsParTourEffectif(),
                request.getDateDebut(),
                request.getDateFin(),
                precedent.map(CycleTontine::getDateFin).orElse(null)),
            CycleStatut.EN_COURS);

    CycleTontine saved = cycleRepository.save(cycle);
    auditService.logCreate(caller, "cycles_tontine", saved.getId());
    log.info(
        "Cycle manuel ouvert – tontineId={} cycleId={} num={}", tontineId, saved.getId(), nextNum);

    // Notification in-app à tous les membres actifs
    membreRepository
        .findByTontine_IdAndStatutAndDeletedAtIsNull(tontineId, MembreStatut.ACTIF)
        .forEach(
            m ->
                notificationService.notify(
                    m.getUser().getId(),
                    NotificationType.CYCLE_OUVERT,
                    "Cycle #" + nextNum + " ouvert",
                    "Le cycle #"
                        + nextNum
                        + " de la tontine "
                        + tontine.getNom()
                        + " est ouvert. Vous pouvez enregistrer votre cotisation.",
                    tontineId,
                    NotificationLiens.cycle(saved.getId(), m.getId())));

    return reponse(saved);
  }

  /**
   * Un seul tour EN_COURS à la fois en ouverture A_LA_REMISE ; en A_LA_DATE (B33, lot 3), le
   * nouveau tour peut s'ouvrir sans que les précédents soient remis, mais pas sur leur période.
   */
  private void verifierOuverturePossible(Tontine tontine, LocalDate dateDebut)
      throws CustomException {
    List<CycleTontine> ouverts =
        cycleRepository.findByTontine_IdAndStatutAndDeletedAtIsNullOrderByNumeroCycleAsc(
            tontine.getId(), CycleStatut.EN_COURS);
    if (ouverts.isEmpty()) {
      return;
    }
    if (tontine.getOuvertureToursEffectif() == OuvertureTours.A_LA_REMISE) {
      throw new BadRequestException(
          "Un cycle est déjà en cours. Clôturez-le avant d'en ouvrir un nouveau",
          ErrorCode.CYCLE_ALREADY_IN_PROGRESS);
    }
    LocalDate finDernier = ouverts.get(ouverts.size() - 1).getDateFin();
    if (!dateDebut.isAfter(finDernier)) {
      throw new BadRequestException(
          "Un tour est en cours jusqu'au "
              + JOUR.format(finDernier)
              + " : le nouveau tour doit commencer après",
          ErrorCode.CYCLE_ALREADY_IN_PROGRESS);
    }
  }

  // ─── Clôture ─────────────────────────────────────────────────────────────

  @Override
  public CycleResponse closeCycle(
      String keycloakId, UUID tontineId, UUID cycleId, CloturerCycleRequest request)
      throws CustomException {

    User caller = findUserByKeycloakId(keycloakId);
    Tontine tontine = findTontineById(tontineId);
    assertIsCreatorOrSuperAdmin(caller, tontine);

    // Une seule remise à la fois par tontine : gestionnaire, remise automatique, TOUS_PAYES (B33)
    tontineRepository.verrouiller(tontineId);
    CycleTontine cycle = findCycleById(tontineId, cycleId);

    if (cycle.getStatut() != CycleStatut.EN_COURS) {
      throw new BadRequestException("Seul un cycle EN_COURS peut être clôturé");
    }
    verifierDateCloture(tontine, cycle);

    CycleResponse reponse;
    if (tontine.getTontineType() == TontineType.EVENEMENTIELLE) {
      reponse = closeCycleEvenementielle(caller, tontine, tontineId, cycle);
    } else {
      ModeRemise mode =
          request != null && request.getModeRemise() != null
              ? request.getModeRemise()
              : tontine.getModeRemiseEffectif();
      reponse = closeCycleRotative(caller, tontine, tontineId, cycle, mode);
    }
    suggererCloture(tontine);
    return reponse;
  }

  /**
   * Garde-fou de date (B45, heure de Dakar).
   *
   * <ul>
   *   <li>tour pas encore commencé : refusé ({@code TOUR_NON_COMMENCE}), sauf en rotative quand
   *       tous les membres actifs ont déjà payé toutes les échéances du tour (remise anticipée,
   *       B32) ;
   *   <li>dernier sous-cycle d'une événementielle : refusé avant son dernier jour ({@code
   *       CLOTURE_FINALE_PREMATUREE}), la distribution finale étant irréversible ; la fin anticipée
   *       passe par la clôture de la tontine (confirmation {@code forcer}).
   * </ul>
   *
   * Une rotative commencée se clôture toujours avant son échéance (remise anticipée, options B33).
   */
  private void verifierDateCloture(Tontine tontine, CycleTontine cycle) throws CustomException {
    LocalDate aujourdHui = Fuseau.maintenant().toLocalDate();
    boolean commence = !cycle.getDateDebut().isAfter(aujourdHui);
    if (tontine.getTontineType() == TontineType.ROTATIVE) {
      if (!commence && !suiviTour.etat(cycle).tousPayes()) {
        throw new BadRequestException(
            "Ce tour commence le "
                + JOUR.format(cycle.getDateDebut())
                + " : il ne peut pas être clôturé avant, sauf si tous les membres ont déjà payé",
            ErrorCode.TOUR_NON_COMMENCE);
      }
      return;
    }
    if (!commence) {
      throw new BadRequestException(
          "Ce sous-cycle commence le "
              + JOUR.format(cycle.getDateDebut())
              + " : il ne peut pas être clôturé avant",
          ErrorCode.TOUR_NON_COMMENCE);
    }
    boolean dernier =
        cycleRepository
            .findByTontine_IdAndDeletedAtIsNullOrderByNumeroCycleAsc(tontine.getId())
            .stream()
            .noneMatch(c -> c.getStatut() == CycleStatut.EN_ATTENTE);
    if (dernier && cycle.getDateFin() != null && cycle.getDateFin().isAfter(aujourdHui)) {
      throw new BadRequestException(
          "C'est le dernier sous-cycle : sa clôture fait la distribution finale, qui ne peut pas"
              + " être faite avant le "
              + JOUR.format(cycle.getDateFin())
              + ". Pour arrêter la tontine plus tôt, utilisez « Clôturer la tontine » (une"
              + " confirmation vous sera demandée).",
          ErrorCode.CLOTURE_FINALE_PREMATUREE);
    }
  }

  // ─── Clôture de la tontine (B33) ─────────────────────────────────────────

  @Override
  public List<MembreDistributionInfo> distribuerMaintenant(User caller, Tontine tontine) {
    if (tontine.getTontineType() != TontineType.EVENEMENTIELLE) {
      return List.of();
    }
    UUID tontineId = tontine.getId();
    List<CycleTontine> tours =
        cycleRepository.findByTontine_IdAndDeletedAtIsNullOrderByNumeroCycleAsc(tontineId);
    LocalDateTime maintenant = LocalDateTime.now();
    tours.stream()
        .filter(tour -> tour.getStatut() == CycleStatut.EN_ATTENTE)
        .forEach(
            tour -> {
              tour.setDeletedAt(maintenant);
              tour.getEcheances().forEach(e -> e.setDeletedAt(maintenant));
              cycleRepository.save(tour);
            });
    // Plus aucun sous-cycle à venir : la clôture du sous-cycle en cours fait la distribution finale
    return tours.stream()
        .filter(tour -> tour.getStatut() == CycleStatut.EN_COURS)
        .findFirst()
        .map(enCours -> closeCycleEvenementielle(caller, tontine, tontineId, enCours))
        .map(CycleResponse::getDistributionParMembre)
        .orElse(List.of());
  }

  /**
   * Suggère la clôture de la tontine au gestionnaire quand plus rien ne reste à remettre. L'app ne
   * clôture jamais d'elle-même.
   */
  private void suggererCloture(Tontine tontine) {
    if (tontine.getStatut() == TontineStatut.TERMINEE || resteARemettre(tontine)) {
      return;
    }
    notificationService.notify(
        tontine.getCreePar().getId(),
        NotificationType.TONTINE_PRETE_A_CLOTURER,
        "Tontine prête à être clôturée",
        (tontine.getTontineType() == TontineType.EVENEMENTIELLE
                ? "La distribution finale de "
                : "Le dernier tour de ")
            + tontine.getNom()
            + (tontine.getTontineType() == TontineType.EVENEMENTIELLE ? " est faite" : " est remis")
            + " : vous pouvez clôturer la tontine.",
        tontine.getId());
  }

  /**
   * Vrai tant qu'un tour reste à remettre : tour en cours ou à venir ; en rotative, des membres
   * attendent encore leur jackpot (tour à ouvrir en mode MANUEL, ou gagnants à désigner).
   */
  private boolean resteARemettre(Tontine tontine) {
    UUID tontineId = tontine.getId();
    boolean tourRestant =
        cycleRepository.findByTontine_IdAndDeletedAtIsNullOrderByNumeroCycleAsc(tontineId).stream()
            .anyMatch(c -> c.getStatut() != CycleStatut.TERMINE);
    if (tourRestant || tontine.getTontineType() != TontineType.ROTATIVE) {
      return tourRestant;
    }
    return !eligibles(tontineId).isEmpty()
        && (tontine.getModeCycle() == ModeCycle.MANUEL
            || cycleRepository.existsTermineSansGagnant(tontineId));
  }

  // ─── Remise TOUS_PAYES (B32) ─────────────────────────────────────────────

  @Override
  public Optional<CycleResponse> remettreSiTousPayes(
      String keycloakId, UUID tontineId, UUID cycleId) throws CustomException {
    Tontine tontine = findTontineById(tontineId);
    if (tontine.getTontineType() != TontineType.ROTATIVE
        || tontine.getDeclenchementJackpot() != DeclenchementJackpot.TOUS_PAYES
        || tontine.getStatut() != TontineStatut.ACTIVE) {
      return Optional.empty();
    }
    CycleTontine cycle = findCycleById(tontineId, cycleId);
    if (cycle.getStatut() != CycleStatut.EN_COURS || !suiviTour.etat(cycle).tousPayes()) {
      return Optional.empty();
    }
    if (tontine.getModeCycle() == ModeCycle.AUTOMATIQUE) {
      log.info(
          "Remise automatique (TOUS_PAYES) – tontineId={} cycleId={} num={}",
          tontineId,
          cycleId,
          cycle.getNumeroCycle());
      return Optional.of(closeCycle(keycloakId, tontineId, cycleId));
    }
    // Mode MANUEL : le gestionnaire garde la main sur la remise, il est seulement prévenu
    notificationService.notify(
        tontine.getCreePar().getId(),
        NotificationType.JACKPOT_PRET,
        "Jackpot prêt à être remis",
        "Tous les membres ont payé le tour #"
            + cycle.getNumeroCycle()
            + " · "
            + tontine.getNom()
            + ". Vous pouvez remettre le jackpot.",
        tontineId,
        NotificationLiens.cycle(cycleId, null));
    return Optional.empty();
  }

  // ─── Ouverture à la date et remise automatique (B33, lot 3) ──────────────

  @Override
  public int ouvrirToursArrives(UUID tontineId, LocalDate aujourdHui) {
    Optional<Tontine> verrouillee = tontineRepository.verrouiller(tontineId);
    if (verrouillee.isEmpty()
        || verrouillee.get().getStatut() != TontineStatut.ACTIVE
        || verrouillee.get().getOuvertureToursEffectif() != OuvertureTours.A_LA_DATE) {
      return 0;
    }
    Tontine tontine = verrouillee.get();
    List<CycleTontine> tours =
        cycleRepository.findByTontine_IdAndDeletedAtIsNullOrderByNumeroCycleAsc(tontineId);
    List<CycleTontine> arrives =
        tours.stream()
            .filter(
                c ->
                    c.getStatut() == CycleStatut.EN_ATTENTE
                        && !c.getDateDebut().isAfter(aujourdHui))
            .toList();
    if (arrives.isEmpty()) {
      return 0;
    }
    if (tontine.getTontineType() == TontineType.EVENEMENTIELLE) {
      basculerSousCycles(tontine, tours, arrives.get(arrives.size() - 1));
    } else {
      arrives.forEach(tour -> ouvrirALaDate(tontine, tour));
    }
    return arrives.size();
  }

  /**
   * Tour rotatif ouvert à sa date, remis ou non le précédent : les membres actifs sont prévenus.
   */
  private void ouvrirALaDate(Tontine tontine, CycleTontine tour) {
    tour.setStatut(CycleStatut.EN_COURS);
    cycleRepository.save(tour);
    auditService.log(
        tontine.getCreePar(),
        "cycles_tontine",
        tour.getId(),
        "statut",
        CycleStatut.EN_ATTENTE.name(),
        CycleStatut.EN_COURS.name());
    log.info(
        "Tour ouvert à sa date – tontineId={} cycleId={} num={}",
        tontine.getId(),
        tour.getId(),
        tour.getNumeroCycle());
    membreRepository
        .findByTontine_IdAndStatutAndDeletedAtIsNull(tontine.getId(), MembreStatut.ACTIF)
        .forEach(
            m ->
                notificationService.notify(
                    m.getUser().getId(),
                    NotificationType.CYCLE_OUVERT,
                    "Tour #" + tour.getNumeroCycle() + " ouvert",
                    "Le tour #"
                        + tour.getNumeroCycle()
                        + " de la tontine "
                        + tontine.getNom()
                        + " est ouvert. Vous pouvez enregistrer votre cotisation.",
                    tontine.getId(),
                    NotificationLiens.cycle(tour.getId(), m.getId())));
  }

  /**
   * Événementielle A_LA_DATE : le sous-cycle arrivé à sa date s'ouvre et les précédents sont
   * clôturés (simple écriture, rien n'est remis), y compris ceux sautés si le traitement n'est pas
   * passé. Le sous-cycle ouvert étant postérieur, aucune de ces clôtures n'est la distribution
   * finale, qui reste manuelle.
   */
  private void basculerSousCycles(Tontine tontine, List<CycleTontine> tours, CycleTontine cible) {
    for (CycleTontine tour : tours) {
      if (tour.getNumeroCycle() < cible.getNumeroCycle()
          && tour.getStatut() != CycleStatut.TERMINE) {
        // ouvre le sous-cycle suivant au passage
        closeCycleEvenementielle(tontine.getCreePar(), tontine, tontine.getId(), tour);
      }
    }
    if (cible.getStatut() == CycleStatut.EN_ATTENTE) {
      cible.setStatut(CycleStatut.EN_COURS);
      cycleRepository.save(cible);
    }
    log.info(
        "Sous-cycle ouvert à sa date – tontineId={} cycleId={} num={}",
        tontine.getId(),
        cible.getId(),
        cible.getNumeroCycle());
  }

  @Override
  public boolean remettreAEcheance(UUID tontineId, UUID cycleId, LocalDateTime maintenant) {
    Optional<Tontine> verrouillee = tontineRepository.verrouiller(tontineId);
    if (verrouillee.isEmpty()) {
      return false;
    }
    Tontine tontine = verrouillee.get();
    Optional<CycleTontine> trouve =
        cycleRepository.findByIdAndTontine_IdAndDeletedAtIsNull(cycleId, tontineId);
    if (trouve.isEmpty() || !remiseAutomatiqueDue(tontine, trouve.get(), maintenant)) {
      return false;
    }
    CycleTontine cycle = trouve.get();
    ModeRemise mode = tontine.getModeRemiseEffectif();
    RemiseTour calcul = calculerRemise(tontineId, cycle, mode);
    if (!calcul.resultat().possible()) {
      signalerRemiseImpossible(tontine, cycle, mode, calcul, maintenant);
      return false;
    }
    log.info(
        "Remise automatique à l'échéance – tontineId={} cycleId={} num={} mode={}",
        tontineId,
        cycleId,
        cycle.getNumeroCycle(),
        mode);
    try {
      closeCycleRotative(tontine.getCreePar(), tontine, tontineId, cycle, mode);
    } catch (CustomException e) {
      // calcul vérifié juste avant : ne se produit pas
      throw new IllegalStateException(e);
    }
    suggererCloture(tontine);
    return true;
  }

  @Override
  public boolean retenterRemiseAutomatique(UUID tontineId, UUID cycleId) {
    return cycleRepository
        .findByIdAndTontine_IdAndDeletedAtIsNull(cycleId, tontineId)
        .filter(c -> c.getStatut() == CycleStatut.EN_COURS && c.getRemiseAutoSignaleeAt() != null)
        .map(c -> remettreAEcheance(tontineId, cycleId, Fuseau.maintenant()))
        .orElse(false);
  }

  /** Rotative ACTIVE avec la remise automatique, tour EN_COURS dont l'échéance est passée. */
  private static boolean remiseAutomatiqueDue(
      Tontine tontine, CycleTontine cycle, LocalDateTime maintenant) {
    return tontine.getTontineType() == TontineType.ROTATIVE
        && tontine.getStatut() == TontineStatut.ACTIVE
        && tontine.isRemiseAutomatique()
        && cycle.getStatut() == CycleStatut.EN_COURS
        && cycle.getEcheanceAt() != null
        && !maintenant.isBefore(cycle.getEcheanceAt());
  }

  /** Remise automatique impossible : le gestionnaire est prévenu une fois par tour. */
  private void signalerRemiseImpossible(
      Tontine tontine,
      CycleTontine cycle,
      ModeRemise mode,
      RemiseTour calcul,
      LocalDateTime maintenant) {
    if (cycle.getRemiseAutoSignaleeAt() != null) {
      return;
    }
    cycle.setRemiseAutoSignaleeAt(maintenant);
    cycleRepository.save(cycle);
    String raison =
        mode == ModeRemise.ATTENDRE
            ? "il manque "
                + CalculRemise.manquant(calcul.prevu(), calcul.collecte()).toPlainString()
                + " FCFA (option « attendre »). Elle se fera dès que le jackpot sera réuni."
            : "l'option de remise par défaut ("
                + mode.name()
                + ") ne s'applique pas. Remettez le jackpot vous-même en choisissant une option.";
    notificationService.notify(
        tontine.getCreePar().getId(),
        NotificationType.REMISE_AUTO_IMPOSSIBLE,
        "Remise automatique impossible",
        "Le tour #"
            + cycle.getNumeroCycle()
            + " de "
            + tontine.getNom()
            + " n'a pas pu être remis à l'échéance : "
            + raison,
        tontine.getId(),
        NotificationLiens.cycle(cycle.getId(), null));
    log.info(
        "Remise automatique impossible – tontineId={} cycleId={} mode={}",
        tontine.getId(),
        cycle.getId(),
        mode);
  }

  /** Collecte VALIDÉE du tour, jackpot prévu et résultat de l'option de remise (B33). */
  private record RemiseTour(
      BigDecimal collecte, BigDecimal prevu, CalculRemise.Resultat resultat) {}

  private RemiseTour calculerRemise(UUID tontineId, CycleTontine cycle, ModeRemise mode) {
    BigDecimal collecte =
        cotisationRepository
            .findByCycle_IdAndStatutAndDeletedAtIsNull(cycle.getId(), CotisationStatut.VALIDE)
            .stream()
            .map(c -> c.getMontant() != null ? c.getMontant() : BigDecimal.ZERO)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    List<TontineCommission> commissions =
        commissionRepository.findByTontine_IdAndDeletedAtIsNull(tontineId);
    // Option de remise (B33) : DISPONIBLE = ce qui est validé (fonctionnement historique)
    BigDecimal prevu = suiviTour.etat(cycle).montantJackpotPrevu();
    if (prevu == null) {
      prevu = collecte;
    }
    return new RemiseTour(collecte, prevu, CalculRemise.remise(mode, prevu, collecte, commissions));
  }

  // ─── Clôture ROTATIVE ────────────────────────────────────────────────────

  private CycleResponse closeCycleRotative(
      User caller, Tontine tontine, UUID tontineId, CycleTontine cycle, ModeRemise mode)
      throws CustomException {

    UUID cycleId = cycle.getId();

    RemiseTour calcul = calculerRemise(tontineId, cycle, mode);
    BigDecimal jackpot = calcul.collecte();
    BigDecimal prevu = calcul.prevu();
    CalculRemise.Resultat remise = calcul.resultat();
    if (!remise.possible()) {
      throw remiseRefusee(mode, prevu, jackpot);
    }
    BigDecimal totalCommission = remise.commission();

    cycle.setStatut(CycleStatut.TERMINE);
    cycle.setMontantJackpot(jackpot);
    cycle.setMontantCommission(totalCommission);
    cycle.setMontantNet(remise.montantNet());
    cycle.setModeRemise(mode);
    cycle.setMontantPrevu(prevu);
    cycle.setMontantNetPrevu(remise.montantNet().add(remise.resteARecevoir()));
    cycle.setMontantAvance(remise.avanceGestionnaire());
    cycle.setDateRemise(LocalDate.now());

    cycleRepository.save(cycle);
    auditService.log(
        caller,
        "cycles_tontine",
        cycleId,
        "statut",
        CycleStatut.EN_COURS.name(),
        CycleStatut.TERMINE.name());
    // B29 : commission du gestionnaire et avance éventuelle (B33), dans la même transaction
    journalCaisse.tourRemis(cycle, caller);

    List<TontineMembre> gagnantsMembres = resolveGagnants(tontine, tontineId);
    List<CycleGagnant> savedGagnants = new ArrayList<>();

    if (!gagnantsMembres.isEmpty()) {
      savedGagnants.addAll(enregistrerGagnants(cycle, gagnantsMembres, caller));

      cycle.setGagnants(savedGagnants);
      prioriteService.marquerServies(cycle, gagnantsMembres);
      schedulerService.annoncerGagnants(cycle, savedGagnants);

      // Notification in-app jackpot : gagnant(s) + admin
      for (CycleGagnant g : savedGagnants) {
        String winnerName =
            g.getMembre().getUser().getFirstName() + " " + g.getMembre().getUser().getLastName();
        String montantStr = versement(g);
        notificationService.notify(
            g.getMembre().getUser().getId(),
            NotificationType.JACKPOT_DISTRIBUE,
            "Jackpot distribué 🎉",
            "Félicitations ! Vous recevez " + montantStr + " · " + tontine.getNom(),
            tontineId,
            NotificationLiens.cycle(cycle.getId(), g.getMembre().getId()));
        notificationService.notify(
            tontine.getCreePar().getId(),
            NotificationType.JACKPOT_DISTRIBUE,
            "Jackpot distribué",
            winnerName + " a reçu " + montantStr + " · " + tontine.getNom(),
            tontineId,
            NotificationLiens.cycle(cycle.getId(), g.getMembre().getId()));
      }
    }

    if (savedGagnants.isEmpty()) {
      notifierGagnantsADesigner(tontine, cycle);
    }

    cotisationRepository
        .findByCycle_IdAndStatutAndDeletedAtIsNull(cycleId, CotisationStatut.EN_ATTENTE)
        .forEach(
            c -> {
              c.setStatut(CotisationStatut.EN_RETARD);
              cotisationRepository.save(c);
              // Notification in-app admin — paiement en retard
              notificationService.notify(
                  tontine.getCreePar().getId(),
                  NotificationType.PAIEMENT_EN_RETARD,
                  "Paiement en retard",
                  c.getMembre().getUser().getFirstName()
                      + " "
                      + c.getMembre().getUser().getLastName()
                      + (Ponctualite.de(c) == Ponctualite.A_TEMPS
                          ? " a déclaré son paiement à temps, non validé avant la clôture · "
                          : " n'a pas cotisé · ")
                      + tontine.getNom(),
                  tontineId,
                  NotificationLiens.cotisation(c));
            });

    // Tontine clôturée (B33) : le tour se remet encore, mais plus aucun tour ne s'ouvre
    if (tontine.getModeCycle() == ModeCycle.AUTOMATIQUE
        && tontine.getStatut() != TontineStatut.TERMINEE) {
      activateNextCycle(tontineId, cycle.getNumeroCycle() + 1);
    }

    log.info(
        "Cycle ROTATIVE clôturé – tontineId={} cycleId={} jackpot={} commission={} net={}",
        tontineId,
        cycleId,
        jackpot,
        totalCommission,
        remise.montantNet());
    return reponse(cycle);
  }

  // ─── Clôture EVENEMENTIELLE ──────────────────────────────────────────────

  private CycleResponse closeCycleEvenementielle(
      User caller, Tontine tontine, UUID tontineId, CycleTontine cycle) {

    UUID cycleId = cycle.getId();

    BigDecimal jackpotCycle =
        cotisationRepository
            .findByCycle_IdAndStatutAndDeletedAtIsNull(cycleId, CotisationStatut.VALIDE)
            .stream()
            .map(c -> c.getMontant() != null ? c.getMontant() : BigDecimal.ZERO)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

    cycle.setStatut(CycleStatut.TERMINE);
    cycle.setMontantJackpot(jackpotCycle);
    cycle.setMontantCommission(BigDecimal.ZERO);
    cycle.setMontantNet(jackpotCycle);
    cycle.setDateRemise(LocalDate.now());

    cycleRepository.save(cycle);
    auditService.log(
        caller,
        "cycles_tontine",
        cycleId,
        "statut",
        CycleStatut.EN_COURS.name(),
        CycleStatut.TERMINE.name());

    cotisationRepository
        .findByCycle_IdAndStatutAndDeletedAtIsNull(cycleId, CotisationStatut.EN_ATTENTE)
        .forEach(
            c -> {
              c.setStatut(CotisationStatut.EN_RETARD);
              cotisationRepository.save(c);
            });

    // Vérifier s'il reste des cycles EN_ATTENTE
    boolean isLastCycle =
        cycleRepository.findByTontine_IdAndDeletedAtIsNullOrderByNumeroCycleAsc(tontineId).stream()
            .noneMatch(c -> c.getStatut() == CycleStatut.EN_ATTENTE);

    List<MembreDistributionInfo> distribution;

    if (isLastCycle) {
      // L'argent sort : les soldes de départ repris du cahier ne bougent plus (B41)
      repriseService.figerSiOuverte(caller, tontine);
      // Clôture finale : calcul de la distribution totale par membre
      List<TontineCommission> commissions =
          commissionRepository.findByTontine_IdAndDeletedAtIsNull(tontineId);
      distribution = computeFinalDistribution(tontine, commissions);

      if (!distribution.isEmpty()) {
        BigDecimal totalCagnotte =
            distribution.stream()
                .map(MembreDistributionInfo::getMontantCotise)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalCommission =
            distribution.stream()
                .map(MembreDistributionInfo::getMontantCommission)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalNet =
            distribution.stream()
                .map(MembreDistributionInfo::getMontantNet)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        // Dernier cycle : brut = toute la collecte ; net = ce qui est remis à la distribution
        // (collecte − commission − retraits déjà remis, B42)
        cycle.setMontantJackpot(totalCagnotte);
        cycle.setMontantCommission(totalCommission);
        cycle.setMontantNet(totalNet);
        cycleRepository.save(cycle);
      }

      enregistrerDistribution(tontine, cycle, distribution, caller);
      // Plus aucun retrait possible : les demandes encore en cours sont annulées (B42)
      retraitService.annulerDemandesEnCours(caller, tontine);
      notifyFinalDistribution(tontine, distribution);

      // Notifications in-app distribution finale (pas aux membres soldés, qui n'ont rien à
      // recevoir)
      for (MembreDistributionInfo dist : distribution) {
        if (!aRecevoir(dist)) {
          continue;
        }
        notificationService.notify(
            dist.getUserId(),
            NotificationType.DISTRIBUTION_FINALE,
            "Distribution finale 🎉",
            "Vous avez reçu "
                + Versement.texte(
                    dist.getMontantVerse(), dist.getMoyenRemise(), dist.getFraisRemise())
                + " · "
                + tontine.getNom(),
            tontineId,
            NotificationLiens.cycle(cycle.getId(), dist.getMembreId()));
      }
      BigDecimal cagnotteFinale =
          distribution.stream()
              .map(MembreDistributionInfo::getMontantCotise)
              .reduce(BigDecimal.ZERO, BigDecimal::add);
      notificationService.notify(
          tontine.getCreePar().getId(),
          NotificationType.DISTRIBUTION_FINALE,
          "Distribution finale terminée",
          "La tontine *"
              + tontine.getNom()
              + "* est clôturée. Cagnotte totale : "
              + cagnotteFinale.toPlainString()
              + " FCFA",
          tontineId,
          NotificationLiens.cycle(cycle.getId(), null));

      log.info(
          "Clôture finale EVENEMENTIELLE – tontineId={} membres={} cagnotte={}",
          tontineId,
          distribution.size(),
          distribution.stream()
              .map(MembreDistributionInfo::getMontantCotise)
              .reduce(BigDecimal.ZERO, BigDecimal::add));
    } else {
      activateNextCycle(tontineId, cycle.getNumeroCycle() + 1);
      distribution = null;
      log.info(
          "Sous-cycle EVENEMENTIELLE clôturé – tontineId={} cycleId={} num={}",
          tontineId,
          cycleId,
          cycle.getNumeroCycle());
    }

    return reponse(cycle).toBuilder().distributionParMembre(distribution).build();
  }

  /**
   * Calcule la distribution finale par membre sur l'ensemble des cycles d'une tontine
   * événementielle.
   *
   * <p>Pour chaque membre ayant au moins une cotisation VALIDE (tout statut, B43) : montantNet =
   * somme cotisations VALIDEES - quote-part commission. La commission POURCENTAGE_JACKPOT est
   * distribuée proportionnellement. La FRAIS_FIXES_PAR_CYCLE est répartie proportionnellement à la
   * mise. FRAIS_ADHESION est exclue du calcul de jackpot.
   */
  private List<MembreDistributionInfo> computeFinalDistribution(
      Tontine tontine, List<TontineCommission> commissions) {
    UUID tontineId = tontine.getId();

    // B43 : chaque cotisation VALIDE revient à son membre, quel que soit son statut (SORTI,
    // SUSPENDU) ou sa suppression logique : le membre est lu sur la cotisation elle-même.
    Map<UUID, BigDecimal> totalParMembre = new LinkedHashMap<>();
    Map<UUID, TontineMembre> membreMap = new LinkedHashMap<>();
    for (Cotisation c :
        cotisationRepository.findByTontine_IdAndStatutAndDeletedAtIsNull(
            tontineId, CotisationStatut.VALIDE)) {
      totalParMembre.merge(c.getMembre().getId(), c.getMontant(), BigDecimal::add);
      membreMap.putIfAbsent(c.getMembre().getId(), c.getMembre());
    }
    if (totalParMembre.isEmpty()) return List.of();

    // B42 : les retraits déjà remis sont déduits ; la commission porte sur ce qui reste réellement
    // à distribuer (cotisé − retiré), au prorata. Un membre soldé garde une ligne à 0.
    Map<UUID, BigDecimal> retraitParMembre = new HashMap<>();
    for (Object[] row : retraitRepository.sumRemisGroupByMembre(tontineId)) {
      retraitParMembre.put((UUID) row[0], (BigDecimal) row[1]);
    }
    List<UUID> membreIds = new ArrayList<>(totalParMembre.keySet());
    List<BigDecimal> mises = membreIds.stream().map(totalParMembre::get).toList();
    List<BigDecimal> retraits =
        membreIds.stream().map(id -> retraitParMembre.getOrDefault(id, BigDecimal.ZERO)).toList();
    BigDecimal base = SoldeEpargne.baseDistribuable(mises, retraits);
    List<SoldeEpargne.Part> parts =
        SoldeEpargne.parts(mises, retraits, commissionTotale(commissions, base));

    List<MembreDistributionInfo> result = new ArrayList<>();
    for (int i = 0; i < membreIds.size(); i++) {
      TontineMembre m = membreMap.get(membreIds.get(i));
      SoldeEpargne.Part part = parts.get(i);
      // B57 : la part part par le moyen préféré du membre, frais de l'opérateur retirés
      MoyenPaiement moyen =
          part.net().signum() > 0 ? tontine.moyenRemisePour(m.getMoyenRemisePrefere()) : null;
      BigDecimal frais = fraisPaiementService.fraisRemise(moyen, part.net());
      result.add(
          MembreDistributionInfo.builder()
              .membreId(m.getId())
              .userId(m.getUser().getId())
              .firstName(m.getUser().getFirstName())
              .lastName(m.getUser().getLastName())
              .phone(m.getUser().getPhone())
              .montantCotise(part.cotise())
              .montantCommission(part.commission())
              .montantRetire(part.retire())
              .montantNet(part.net())
              .moyenRemise(moyen)
              .fraisRemise(frais)
              .montantVerse(part.net().subtract(frais))
              .build());
    }
    return result;
  }

  /** Membre qui n'a plus rien à recevoir parce qu'il a déjà tout retiré (B42) : pas de message. */
  private static boolean aRecevoir(MembreDistributionInfo part) {
    return part.getMontantNet().signum() > 0 || part.getMontantRetire().signum() == 0;
  }

  /**
   * Commission totale de la tontine événementielle : POURCENTAGE_JACKPOT sur la cagnotte (arrondi
   * au franc) + FRAIS_FIXES_PAR_CYCLE ; FRAIS_ADHESION ignorés.
   */
  private static BigDecimal commissionTotale(
      List<TontineCommission> commissions, BigDecimal cagnotte) {
    BigDecimal total = BigDecimal.ZERO;
    for (TontineCommission comm : commissions) {
      switch (comm.getType()) {
        case POURCENTAGE_JACKPOT ->
            total = total.add(Montants.pourcentage(cagnotte, comm.getValeur()));
        case FRAIS_FIXES_PAR_CYCLE -> total = total.add(comm.getValeur());
        case FRAIS_ADHESION -> {
          /* ignoré : ne touche pas la cagnotte */
        }
      }
    }
    return total;
  }

  /**
   * Conserve la part de chaque membre (V034) ; une seule distribution par tontine. Les parts et la
   * commission sortent de la caisse commune (B29).
   */
  private void enregistrerDistribution(
      Tontine tontine, CycleTontine cycle, List<MembreDistributionInfo> distribution, User caller) {
    if (distribution.isEmpty()
        || distributionRepository.existsByTontine_IdAndDeletedAtIsNull(tontine.getId())) {
      return;
    }
    List<DistributionEvenementielle> parts =
        distributionRepository.saveAll(
            distribution.stream()
                .<DistributionEvenementielle>map(
                    d ->
                        DistributionEvenementielle.builder()
                            .tontine(tontine)
                            .cycle(cycle)
                            .membre(membreRepository.getReferenceById(d.getMembreId()))
                            .montantCotise(d.getMontantCotise())
                            .montantCommission(d.getMontantCommission())
                            .montantRetire(d.getMontantRetire())
                            .montantNet(d.getMontantNet())
                            .moyenRemise(d.getMoyenRemise())
                            .fraisRemise(d.getFraisRemise())
                            .montantVerse(d.getMontantVerse())
                            .build())
                .toList());
    journalCaisse.distributionFinale(cycle, parts, caller);
  }

  private void notifyFinalDistribution(Tontine tontine, List<MembreDistributionInfo> distribution) {
    for (MembreDistributionInfo dist : distribution) {
      if (!aRecevoir(dist)) {
        continue;
      }
      try {
        whatsappService.sendDistributionFinale(
            dist.getPhone(),
            tontine.getNom(),
            dist.getMontantVerse().toPlainString(),
            dist.getMontantCotise().toPlainString());
      } catch (Exception e) {
        log.warn(
            "Notif WA distribution finale non envoyée pour {} : {}",
            PhoneUtils.masquer(dist.getPhone()),
            e.getMessage());
      }
    }
    // Notif admin : résumé de la clôture
    try {
      BigDecimal cagnotteTotal =
          distribution.stream()
              .map(MembreDistributionInfo::getMontantCotise)
              .reduce(BigDecimal.ZERO, BigDecimal::add);
      whatsappService.sendDistributionFinaleAdmin(
          tontine.getCreePar().getPhone(),
          tontine.getNom(),
          cagnotteTotal.toPlainString(),
          distribution.size());
    } catch (Exception e) {
      log.warn("Notif WA admin (clôture finale) non envoyée : {}", e.getMessage());
    }
  }

  // ─── Sélection bénéficiaire jackpot ──────────────────────────────────────

  @Override
  public CycleResponse selectionnerBeneficiaire(
      String keycloakId, UUID tontineId, UUID cycleId, SelectionnerBeneficiaireRequest request)
      throws CustomException {

    User caller = findUserByKeycloakId(keycloakId);
    Tontine tontine = findTontineById(tontineId);
    assertIsCreatorOrSuperAdmin(caller, tontine);

    // B59, R3 : une seule désignation à la fois par tontine (double clic sur « tirage ») ; le
    // contrôle « tour sans gagnant » et les éligibles sont lus après le verrou, donc à jour
    tontineRepository.verrouiller(tontineId);
    CycleTontine cycle = cycleOuvertALaDesignation(tontine, cycleId);

    List<TontineMembre> eligibles = eligibles(tontineId);
    if (eligibles.isEmpty()) {
      throw new BadRequestException(
          "Aucun membre éligible : tous les membres actifs ont déjà reçu un jackpot");
    }

    List<UUID> membreIds = request.getMembreIds();
    List<TontineMembre> choisis =
        membreIds == null || membreIds.isEmpty()
            ? prioritairesPuis(tontineId, melanger(eligibles), tontine.getNombreGagnants())
            : membresDesignes(tontineId, membreIds);

    List<CycleGagnant> savedGagnants = enregistrerGagnants(cycle, choisis, caller);
    for (TontineMembre membre : choisis) {
      auditService.log(
          caller, "cycles_tontine", cycleId, "gagnant_ajoute", null, membre.getId().toString());
    }

    cycle.setGagnants(savedGagnants);
    prioriteService.marquerServies(cycle, choisis);

    log.info(
        "Gagnants jackpot désignés (MANUEL) – cycleId={} nb={} tontineId={}",
        cycleId,
        choisis.size(),
        tontineId);

    schedulerService.annoncerGagnants(cycle, savedGagnants);

    try {
      String noms =
          choisis.stream()
              .map(m -> m.getUser().getFirstName() + " " + m.getUser().getLastName())
              .reduce((a, b) -> a + ", " + b)
              .orElse("");
      whatsappService.sendJackpotManuelAdmin(
          tontine.getCreePar().getPhone(), noms, cycle.getNumeroCycle(), tontine.getNom());
    } catch (Exception e) {
      log.warn("Notif WA admin (jackpot manuel) non envoyée : {}", e.getMessage());
    }

    suggererCloture(tontine);
    return reponse(cycle);
  }

  // ─── Helpers ─────────────────────────────────────────────────────────────

  /**
   * Tour enrichi du suivi par échéance : jackpot prévu (celui retenu à la remise pour un tour remis
   * depuis B33), « tous payés » (B32) et reste à recevoir des bénéficiaires (B33).
   */
  private CycleResponse reponse(CycleTontine cycle) {
    EtatTour etat = suiviTour.etat(cycle);
    BigDecimal reste =
        cycle.getMontantNetPrevu() != null && cycle.getMontantNet() != null
            ? cycle.getMontantNetPrevu().subtract(cycle.getMontantNet()).max(BigDecimal.ZERO)
            : null;
    return cycleMapper.toResponse(cycle).toBuilder()
        .montantJackpotPrevu(
            cycle.getMontantPrevu() != null ? cycle.getMontantPrevu() : etat.montantJackpotPrevu())
        .tousPayes(etat.tousPayes())
        .resteARecevoir(reste)
        .build();
  }

  /** « 49500 FCFA par Wave (500 F de frais) » : somme versée et moyen retenu (B57). */
  private static String versement(CycleGagnant g) {
    BigDecimal verse = g.getMontantVerse() != null ? g.getMontantVerse() : g.getMontantRecu();
    return Versement.texte(verse, g.getMoyenRemise(), g.getFraisRemise());
  }

  @Override
  public CycleResponse changerMoyenRemise(
      String keycloakId, UUID tontineId, UUID cycleId, UUID membreId, MoyenPaiement moyen)
      throws CustomException {
    User caller = findUserByKeycloakId(keycloakId);
    Tontine tontine = findTontineById(tontineId);
    assertIsCreatorOrSuperAdmin(caller, tontine);
    CycleTontine cycle = findCycleById(tontineId, cycleId);
    if (!tontine.getMoyensRemiseEffectifs().contains(moyen)) {
      throw new BadRequestException(
          "Ce moyen de réception n'est pas proposé pour cette tontine",
          ErrorCode.MOYEN_REMISE_NON_ACCEPTE,
          Map.of("moyensAcceptes", tontine.getMoyensRemiseEffectifs()));
    }
    CycleGagnant gagnant =
        cycleGagnantRepository.findByCycle_IdAndDeletedAtIsNull(cycleId).stream()
            .filter(g -> g.getMembre().getId().equals(membreId))
            .findFirst()
            .orElseThrow(() -> new NotFoundException(ResponseMessageConstants.MEMBER_NOT_FOUND));
    BigDecimal recu = gagnant.getMontantRecu() != null ? gagnant.getMontantRecu() : BigDecimal.ZERO;
    BigDecimal frais = fraisPaiementService.fraisRemise(moyen, recu);
    auditService.log(
        caller,
        "cycle_gagnants",
        gagnant.getId(),
        "moyen_remise",
        gagnant.getMoyenRemise() != null ? gagnant.getMoyenRemise().name() : null,
        moyen.name());
    gagnant.setMoyenRemise(moyen);
    gagnant.setFraisRemise(frais);
    gagnant.setMontantVerse(recu.subtract(frais));
    cycleGagnantRepository.save(gagnant);
    return reponse(cycle);
  }

  /** ATTENDRE avec un jackpot incomplet → 409 ; option inapplicable → 400. */
  private static CustomException remiseRefusee(
      ModeRemise mode, BigDecimal prevu, BigDecimal collecte) {
    if (mode == ModeRemise.ATTENDRE) {
      return new ConflictException(
          "Le jackpot prévu n'est pas réuni : il manque "
              + CalculRemise.manquant(prevu, collecte).toPlainString()
              + " FCFA. Choisissez une autre option de remise ou attendez les retardataires",
          ErrorCode.REMISE_JACKPOT_INCOMPLETE);
    }
    return new BadRequestException(
        mode == ModeRemise.CAISSE
            ? "La remise sur la caisse commune n'est pas encore disponible"
            : "La commission du tour ne couvre pas le manque : choisissez AVANCE_GESTIONNAIRE",
        ErrorCode.MODE_REMISE_INDISPONIBLE);
  }

  /** Tontine ROTATIVE à désignation après clôture, cycle TERMINE et encore sans gagnant. */
  private CycleTontine cycleOuvertALaDesignation(Tontine tontine, UUID cycleId)
      throws CustomException {
    if (tontine.getTontineType() == TontineType.EVENEMENTIELLE) {
      throw new BadRequestException(
          "Les tontines événementielles n'ont pas de bénéficiaire unique – chaque membre récupère sa mise");
    }
    CycleTontine cycle = findCycleById(tontine.getId(), cycleId);
    if (cycle.getStatut() != CycleStatut.TERMINE) {
      throw new BadRequestException(
          "La sélection du bénéficiaire n'est possible que sur un cycle TERMINE");
    }
    if (!OrdreBeneficiaire.designationApresCloture(tontine.getOrdreBeneficiaire())) {
      throw new BadRequestException(
          "La désignation des gagnants après clôture n'est disponible que pour les tontines"
              + " avec ordreBeneficiaire = MANUEL ou HYBRIDE");
    }
    if (cycleGagnantRepository.existsByCycle_IdAndDeletedAtIsNull(cycle.getId())) {
      throw new BadRequestException("Les gagnants ont déjà été désignés pour ce cycle");
    }
    return cycle;
  }

  /**
   * Enregistre les gagnants du tour : le net est partagé en francs entiers, somme exacte (le franc
   * de reste va aux premiers désignés), et chaque membre est marqué comme servi. Chaque part sort
   * de la caisse commune (B29, montant brut).
   */
  private List<CycleGagnant> enregistrerGagnants(
      CycleTontine cycle, List<TontineMembre> gagnants, User caller) {
    List<BigDecimal> parts = Montants.repartir(cycle.getMontantNet(), gagnants.size());
    List<CycleGagnant> enregistres = new ArrayList<>();
    for (int i = 0; i < gagnants.size(); i++) {
      TontineMembre membre = gagnants.get(i);
      // B57 : moyen préféré du membre (sinon espèces, sinon le premier proposé), frais retirés
      MoyenPaiement moyen = cycle.getTontine().moyenRemisePour(membre.getMoyenRemisePrefere());
      BigDecimal frais = fraisPaiementService.fraisRemise(moyen, parts.get(i));
      CycleGagnant gagnant =
          cycleGagnantRepository.save(
              CycleGagnant.builder()
                  .cycle(cycle)
                  .membre(membre)
                  .montantRecu(parts.get(i))
                  .moyenRemise(moyen)
                  .fraisRemise(frais)
                  .montantVerse(parts.get(i).subtract(frais))
                  .build());
      enregistres.add(gagnant);
      journalCaisse.jackpotRemis(gagnant, parts.get(i), false, caller);
      membre.setARecuJackpot(true);
      membre.setDateJackpot(LocalDateTime.now());
      membreRepository.save(membre);
    }
    return enregistres;
  }

  /** Membres ACTIFS n'ayant pas encore reçu de jackpot. */
  private List<TontineMembre> eligibles(UUID tontineId) {
    return membreRepository
        .findByTontine_IdAndStatutAndDeletedAtIsNull(tontineId, MembreStatut.ACTIF)
        .stream()
        .filter(m -> !m.isARecuJackpot())
        .toList();
  }

  private static List<TontineMembre> melanger(List<TontineMembre> membres) {
    List<TontineMembre> melanges = new ArrayList<>(membres);
    Collections.shuffle(melanges);
    return melanges;
  }

  private static List<TontineMembre> parOrdreDePassage(List<TontineMembre> membres) {
    return membres.stream()
        .sorted(
            Comparator.comparingInt(
                    (TontineMembre m) ->
                        m.getOrdreJackpot() != null ? m.getOrdreJackpot() : Integer.MAX_VALUE)
                .thenComparing(TontineMembre::getCreatedAt))
        .toList();
  }

  /**
   * Les {@code nombre} premiers gagnants : priorités accordées d'abord (ordre d'acceptation), puis
   * les autres éligibles dans l'ordre de la règle convenue.
   */
  private List<TontineMembre> prioritairesPuis(
      UUID tontineId, List<TontineMembre> selonRegle, int nombre) {
    List<TontineMembre> file = new ArrayList<>(prioriteService.prioritairesEligibles(tontineId));
    Set<UUID> prioritaires = file.stream().map(TontineMembre::getId).collect(Collectors.toSet());
    selonRegle.stream().filter(m -> !prioritaires.contains(m.getId())).forEach(file::add);
    return file.stream().limit(nombre).toList();
  }

  /** Tour clôturé en MANUEL / HYBRIDE avec des éligibles : le gestionnaire doit désigner. */
  private void notifierGagnantsADesigner(Tontine tontine, CycleTontine cycle) {
    if (!OrdreBeneficiaire.designationApresCloture(tontine.getOrdreBeneficiaire())
        || eligibles(tontine.getId()).isEmpty()) {
      return;
    }
    notificationService.notify(
        tontine.getCreePar().getId(),
        NotificationType.GAGNANTS_A_DESIGNER,
        "Gagnants à désigner",
        "Le tour #"
            + cycle.getNumeroCycle()
            + " de "
            + tontine.getNom()
            + " est clôturé : désignez le ou les gagnants (tirage au sort ou choix).",
        tontine.getId(),
        NotificationLiens.cycle(cycle.getId(), null));
  }

  /** Membres choisis par le gestionnaire : sans doublon, ACTIF et sans jackpot déjà reçu. */
  private List<TontineMembre> membresDesignes(UUID tontineId, List<UUID> membreIds)
      throws CustomException {
    if (new HashSet<>(membreIds).size() != membreIds.size()) {
      throw new BadRequestException("Un même membre ne peut pas être désigné deux fois");
    }
    List<TontineMembre> choisis = new ArrayList<>();
    for (UUID membreId : membreIds) {
      choisis.add(membreDesignable(tontineId, membreId));
    }
    return choisis;
  }

  private TontineMembre membreDesignable(UUID tontineId, UUID membreId) throws CustomException {
    TontineMembre m =
        membreRepository
            .findByIdAndTontine_IdAndDeletedAtIsNull(membreId, tontineId)
            .orElseThrow(() -> new NotFoundException(ResponseMessageConstants.MEMBER_NOT_FOUND));
    if (m.getStatut() != MembreStatut.ACTIF) {
      throw new BadRequestException(
          m.getUser().getFirstName() + " n'est pas un membre actif de cette tontine");
    }
    if (m.isARecuJackpot()) {
      throw new BadRequestException(
          m.getUser().getFirstName() + " a déjà reçu un jackpot dans cette tontine");
    }
    return m;
  }

  /**
   * Gagnants désignés automatiquement à la clôture : priorités accordées d'abord, puis la règle
   * (ROTATION : ordre de passage ; ALEATOIRE : tirage). MANUEL / HYBRIDE : aucun, le gestionnaire
   * désigne ensuite.
   */
  private List<TontineMembre> resolveGagnants(Tontine tontine, UUID tontineId) {
    String ordre = tontine.getOrdreBeneficiaire();
    boolean automatique = "ROTATION".equals(ordre) || "ALEATOIRE".equals(ordre);
    if (!automatique) {
      return List.of();
    }
    List<TontineMembre> eligibles = eligibles(tontineId);
    if (eligibles.isEmpty()) {
      return List.of();
    }
    List<TontineMembre> selonRegle =
        "ROTATION".equals(ordre) ? parOrdreDePassage(eligibles) : melanger(eligibles);
    return prioritairesPuis(tontineId, selonRegle, tontine.getNombreGagnants());
  }

  private void activateNextCycle(UUID tontineId, int nextNum) {
    cycleRepository.findByTontine_IdAndDeletedAtIsNullOrderByNumeroCycleAsc(tontineId).stream()
        .filter(c -> c.getNumeroCycle() == nextNum && c.getStatut() == CycleStatut.EN_ATTENTE)
        .findFirst()
        .ifPresent(
            next -> {
              next.setStatut(CycleStatut.EN_COURS);
              cycleRepository.save(next);
              log.info("Cycle suivant activé – cycleId={} num={}", next.getId(), nextNum);
            });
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

  private void assertCanAccess(User caller, Tontine tontine) throws CustomException {
    if (isSuperAdmin(caller)) return;
    if (tontine.getCreePar().getId().equals(caller.getId())) return;
    if (membreRepository.existsByTontine_IdAndUser_IdAndDeletedAtIsNull(
        tontine.getId(), caller.getId())) return;
    throw new ForbiddenException(ResponseMessageConstants.TONTINE_ACCESS_DENIED);
  }

  private boolean isSuperAdmin(User user) {
    return roleAssignmentRepository.existsByUserIdAndRole(user.getId(), UserRole.SUPER_ADMIN);
  }
}
