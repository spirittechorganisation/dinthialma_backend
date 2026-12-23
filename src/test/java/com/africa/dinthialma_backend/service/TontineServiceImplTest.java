package com.africa.dinthialma_backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.africa.dinthialma_backend.auth.codeList.UserRole;
import com.africa.dinthialma_backend.auth.entity.User;
import com.africa.dinthialma_backend.auth.entity.UserRoleAssignment;
import com.africa.dinthialma_backend.auth.repository.UserRepository;
import com.africa.dinthialma_backend.auth.repository.UserRoleAssignmentRepository;
import com.africa.dinthialma_backend.auth.service.interfaces.KeycloakAuthService;
import com.africa.dinthialma_backend.caisse.codeList.VisibiliteCaisse;
import com.africa.dinthialma_backend.common.audit.AuditService;
import com.africa.dinthialma_backend.common.exception.BadRequestException;
import com.africa.dinthialma_backend.common.exception.ConflictException;
import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.common.exception.ErrorCode;
import com.africa.dinthialma_backend.common.exception.ForbiddenException;
import com.africa.dinthialma_backend.common.exception.NotFoundException;
import com.africa.dinthialma_backend.member.codeList.MembreStatut;
import com.africa.dinthialma_backend.member.entity.TontineMembre;
import com.africa.dinthialma_backend.member.repository.TontineMembreRepository;
import com.africa.dinthialma_backend.notification.codeList.NotificationType;
import com.africa.dinthialma_backend.notification.service.interfaces.NotificationService;
import com.africa.dinthialma_backend.paiement.codeList.MoyenPaiement;
import com.africa.dinthialma_backend.paiement.service.interfaces.FraisPaiementService;
import com.africa.dinthialma_backend.support.Fixtures;
import com.africa.dinthialma_backend.tontine.calendrier.Rythme;
import com.africa.dinthialma_backend.tontine.codeList.CommissionType;
import com.africa.dinthialma_backend.tontine.codeList.CycleStatut;
import com.africa.dinthialma_backend.tontine.codeList.DeclenchementJackpot;
import com.africa.dinthialma_backend.tontine.codeList.ModeCycle;
import com.africa.dinthialma_backend.tontine.codeList.ModeRemise;
import com.africa.dinthialma_backend.tontine.codeList.MonRoleTontine;
import com.africa.dinthialma_backend.tontine.codeList.OuvertureTours;
import com.africa.dinthialma_backend.tontine.codeList.RegleRetrait;
import com.africa.dinthialma_backend.tontine.codeList.RoleFiltreTontine;
import com.africa.dinthialma_backend.tontine.codeList.TontineStatut;
import com.africa.dinthialma_backend.tontine.codeList.TontineType;
import com.africa.dinthialma_backend.tontine.codeList.UniteRythme;
import com.africa.dinthialma_backend.tontine.dto.ChangerOrdreBeneficiaireRequest;
import com.africa.dinthialma_backend.tontine.dto.CreateCommissionRequest;
import com.africa.dinthialma_backend.tontine.dto.CreateTontineRequest;
import com.africa.dinthialma_backend.tontine.dto.ModifierReglagesRequest;
import com.africa.dinthialma_backend.tontine.dto.RappelsEcheance;
import com.africa.dinthialma_backend.tontine.dto.TontineResponse;
import com.africa.dinthialma_backend.tontine.dto.UpdateTontineRequest;
import com.africa.dinthialma_backend.tontine.entity.CycleTontine;
import com.africa.dinthialma_backend.tontine.entity.Tontine;
import com.africa.dinthialma_backend.tontine.mapper.TontineMapper;
import com.africa.dinthialma_backend.tontine.repository.CycleTontineRepository;
import com.africa.dinthialma_backend.tontine.repository.TontineRepository;
import com.africa.dinthialma_backend.tontine.service.impl.TontineServiceImpl;
import com.africa.dinthialma_backend.tontine.service.interfaces.CommissionService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
@DisplayName("TontineServiceImpl")
class TontineServiceImplTest {

  @Mock private TontineRepository tontineRepository;
  @Spy private TontineMapper tontineMapper = Mappers.getMapper(TontineMapper.class);
  @Mock private CycleTontineRepository cycleRepository;
  @Mock private TontineMembreRepository membreRepository;
  @Mock private UserRepository userRepository;
  @Mock private UserRoleAssignmentRepository roleRepository;
  @Mock private KeycloakAuthService keycloakAuthService;
  @Mock private AuditService auditService;
  @Mock private NotificationService notificationService;
  @Mock private CommissionService commissionService;
  @Mock private FraisPaiementService fraisPaiementService;

  /** « Aujourd'hui » fixé au 01/12/2025 (B46) : les dates fixes des tests restent futures. */
  @Spy private Clock horloge = Clock.fixed(Instant.parse("2025-12-01T10:00:00Z"), ZoneOffset.UTC);

  @InjectMocks private TontineServiceImpl service;

  private User gestionnaire;
  private User etranger;
  private Tontine tontine;
  private final List<CycleTontine> cyclesCrees = new ArrayList<>();

  @BeforeEach
  void setUp() {
    gestionnaire = Fixtures.user("Gestionnaire");
    etranger = Fixtures.user("Étranger");
    tontine = Fixtures.tontine(gestionnaire);
    tontine.setStatut(TontineStatut.BROUILLON);
    lenient()
        .when(userRepository.findByKeycloakId(gestionnaire.getKeycloakId()))
        .thenReturn(Optional.of(gestionnaire));
    lenient()
        .when(userRepository.findByKeycloakId(etranger.getKeycloakId()))
        .thenReturn(Optional.of(etranger));
    lenient()
        .when(tontineRepository.findByIdAndDeletedAtIsNull(tontine.getId()))
        .thenReturn(Optional.of(tontine));
    lenient()
        .when(roleRepository.existsByUserIdAndRole(any(), eq(UserRole.SUPER_ADMIN)))
        .thenReturn(false);
    lenient()
        .when(tontineRepository.save(any()))
        .thenAnswer(
            i -> {
              Tontine t = i.getArgument(0);
              if (t.getId() == null) t.setId(UUID.randomUUID());
              return t;
            });
    lenient()
        .when(cycleRepository.save(any()))
        .thenAnswer(
            i -> {
              cyclesCrees.add(i.getArgument(0));
              return i.getArgument(0);
            });
  }

  private static CreateTontineRequest rotative() {
    CreateTontineRequest r = new CreateTontineRequest();
    r.setTontineType(TontineType.ROTATIVE);
    r.setNom("  Tontine du quartier ");
    r.setMontant(new BigDecimal("5000"));
    r.setFrequence("MENSUEL");
    r.setOrdreBeneficiaire("ROTATION");
    r.setModeCycle(ModeCycle.MANUEL);
    r.setDateDebut(LocalDate.of(2026, 1, 1));
    r.setNombreMembres(5);
    return r;
  }

  private static CreateTontineRequest requeteEvenementielle() {
    CreateTontineRequest r = rotative();
    r.setTontineType(TontineType.EVENEMENTIELLE);
    r.setNomEvenement("Tabaski 2026");
    r.setDateEcheance(LocalDate.of(2026, 3, 31));
    r.setNombreMembres(null);
    return r;
  }

  @Nested
  @DisplayName("création")
  class Creation {

    @Test
    @DisplayName(
        "ROTATIVE : BROUILLON, nom rogné, créateur promu ADMIN (Keycloak + base), relation GESTIONNAIRE")
    void rotativeCreee() throws Exception {
      when(roleRepository.existsByUserIdAndRole(gestionnaire.getId(), UserRole.ADMIN))
          .thenReturn(false);

      TontineResponse r = service.createTontine(gestionnaire.getKeycloakId(), rotative());

      assertThat(r.getNom()).isEqualTo("Tontine du quartier");
      assertThat(r.getStatut()).isEqualTo(TontineStatut.BROUILLON);
      assertThat(r.getMonRole()).isEqualTo(MonRoleTontine.GESTIONNAIRE);
      assertThat(r.getNombreMembresActuels()).isZero();
      verify(keycloakAuthService).assignRole(gestionnaire.getKeycloakId(), "DINTHIALMA_ADMIN");
      ArgumentCaptor<UserRoleAssignment> role = ArgumentCaptor.forClass(UserRoleAssignment.class);
      verify(roleRepository).save(role.capture());
      assertThat(role.getValue().getRole()).isEqualTo(UserRole.ADMIN);
      verify(auditService).logCreate(eq(gestionnaire), eq("tontines"), any());
    }

    @Test
    @DisplayName("type absent -> ROTATIVE ; ADMIN déjà présent : aucun rôle réattribué")
    void typeParDefaut() throws Exception {
      when(roleRepository.existsByUserIdAndRole(gestionnaire.getId(), UserRole.ADMIN))
          .thenReturn(true);
      CreateTontineRequest r = rotative();
      r.setTontineType(null);
      assertThat(service.createTontine(gestionnaire.getKeycloakId(), r).getTontineType())
          .isEqualTo(TontineType.ROTATIVE);
      verify(roleRepository, never()).save(any());
    }

    @Test
    @DisplayName("Keycloak indisponible : tontine créée, rôle ADMIN marqué non synchronisé")
    void roleNonSynchronise() throws Exception {
      when(roleRepository.existsByUserIdAndRole(gestionnaire.getId(), UserRole.ADMIN))
          .thenReturn(false);
      doThrow(new CustomException(HttpStatus.BAD_GATEWAY, "KO"))
          .when(keycloakAuthService)
          .assignRole(any(), any());
      service.createTontine(gestionnaire.getKeycloakId(), rotative());
      ArgumentCaptor<UserRoleAssignment> role = ArgumentCaptor.forClass(UserRoleAssignment.class);
      verify(roleRepository).save(role.capture());
      assertThat(role.getValue().isSyncedToKeycloak()).isFalse();
    }

    @Test
    @DisplayName(
        "EVENEMENTIELLE : champs rotatifs neutralisés, mode AUTOMATIQUE, montant libre -> minimum")
    void evenementielle() throws Exception {
      when(roleRepository.existsByUserIdAndRole(gestionnaire.getId(), UserRole.ADMIN))
          .thenReturn(true);
      CreateTontineRequest r = requeteEvenementielle();
      r.setMontantLibre(true);
      r.setMontant(null);
      r.setMontantMinimum(new BigDecimal("500"));

      TontineResponse t = service.createTontine(gestionnaire.getKeycloakId(), r);

      assertThat(t.getOrdreBeneficiaire()).isNull();
      assertThat(t.getModeCycle()).isEqualTo(ModeCycle.AUTOMATIQUE);
      assertThat(t.getMontant()).isEqualByComparingTo("500");
      assertThat(t.isMontantLibre()).isTrue();
      assertThat(t.getNomEvenement()).isEqualTo("Tabaski 2026");

      r.setMontantMinimum(null);
      assertThat(service.createTontine(gestionnaire.getKeycloakId(), r).getMontant())
          .isEqualByComparingTo("0");
    }

    @Test
    @DisplayName(
        "ordre des bénéficiaires : HYBRIDE accepté ; valeur inconnue -> 400 INVALID_PARAMETER")
    void ordreBeneficiaire() throws Exception {
      when(roleRepository.existsByUserIdAndRole(gestionnaire.getId(), UserRole.ADMIN))
          .thenReturn(true);
      CreateTontineRequest hybride = rotative();
      hybride.setOrdreBeneficiaire("HYBRIDE");
      assertThat(
              service.createTontine(gestionnaire.getKeycloakId(), hybride).getOrdreBeneficiaire())
          .isEqualTo("HYBRIDE");

      for (String inconnu : new String[] {"FIXE", "hybride", "AUTO"}) {
        CreateTontineRequest r = rotative();
        r.setOrdreBeneficiaire(inconnu);
        assertThatThrownBy(() -> service.createTontine(gestionnaire.getKeycloakId(), r))
            .isInstanceOfSatisfying(
                BadRequestException.class,
                e -> {
                  assertThat(e.getCode()).isEqualTo(ErrorCode.INVALID_PARAMETER);
                  assertThat(e.getMessage()).contains("HYBRIDE");
                });
      }

      UpdateTontineRequest maj = new UpdateTontineRequest();
      maj.setOrdreBeneficiaire("FIXE");
      assertThatThrownBy(
              () -> service.updateTontine(gestionnaire.getKeycloakId(), tontine.getId(), maj))
          .isInstanceOf(BadRequestException.class);
      maj.setOrdreBeneficiaire("HYBRIDE");
      assertThat(
              service
                  .updateTontine(gestionnaire.getKeycloakId(), tontine.getId(), maj)
                  .getOrdreBeneficiaire())
          .isEqualTo("HYBRIDE");
    }

    @Test
    @DisplayName("validations ROTATIVE : ordre, montant, nombre de membres (>= 2), mode de cycle")
    void validationsRotative() {
      List<Consumer<CreateTontineRequest>> defauts =
          List.of(
              r -> r.setOrdreBeneficiaire(" "),
              r -> r.setMontant(BigDecimal.ZERO),
              r -> r.setMontant(null),
              r -> r.setNombreMembres(1),
              r -> r.setNombreMembres(null),
              r -> r.setModeCycle(null));
      for (Consumer<CreateTontineRequest> defaut : defauts) {
        CreateTontineRequest r = rotative();
        defaut.accept(r);
        assertThatThrownBy(() -> service.createTontine(gestionnaire.getKeycloakId(), r))
            .isInstanceOf(BadRequestException.class);
      }
      verify(tontineRepository, never()).save(any());
    }

    @Test
    @DisplayName(
        "validations EVENEMENTIELLE : échéance obligatoire et postérieure, montant fixe obligatoire")
    void validationsEvenementielle() {
      List<Consumer<CreateTontineRequest>> defauts =
          List.of(
              r -> r.setDateEcheance(null),
              r -> r.setDateEcheance(r.getDateDebut()),
              r -> r.setMontant(null));
      for (Consumer<CreateTontineRequest> defaut : defauts) {
        CreateTontineRequest r = requeteEvenementielle();
        defaut.accept(r);
        assertThatThrownBy(() -> service.createTontine(gestionnaire.getKeycloakId(), r))
            .isInstanceOf(BadRequestException.class);
      }
    }

    @Test
    @DisplayName("rythme (B26) : intervalle, unité, jour, heure et rappels enregistrés")
    void rythme() throws Exception {
      CreateTontineRequest r = rotative();
      r.setFrequence(null);
      r.setRythmeIntervalle(1);
      r.setRythmeUnite("SEMAINE");
      r.setJourEcheance("dimanche");
      r.setHeureEcheance("20:00");
      r.setRappels(RappelsEcheance.builder().veille(false).heuresAvant(6).build());

      TontineResponse t = service.createTontine(gestionnaire.getKeycloakId(), r);

      assertThat(t.getFrequence()).isEqualTo("HEBDOMADAIRE");
      assertThat(t.getRythmeIntervalle()).isEqualTo(1);
      assertThat(t.getRythmeUnite()).isEqualTo(UniteRythme.SEMAINE);
      assertThat(t.getJourEcheance()).isEqualTo("DIMANCHE");
      assertThat(t.getHeureEcheance()).isEqualTo("20:00");
      assertThat(t.getRappels().getVeille()).isFalse();
      assertThat(t.getRappels().getHeuresAvant()).isEqualTo(6);

      r.setRythmeIntervalle(3);
      r.setRythmeUnite("JOUR");
      r.setJourEcheance(null);
      assertThat(service.createTontine(gestionnaire.getKeycloakId(), r).getFrequence())
          .isEqualTo("PERSONNALISEE");
    }

    @Test
    @DisplayName("fréquence seule : traduite, 23:59, rappels par défaut ; aucun rythme -> 400")
    void frequenceSeule() throws Exception {
      TontineResponse t = service.createTontine(gestionnaire.getKeycloakId(), rotative());
      assertThat(t.getRythmeUnite()).isEqualTo(UniteRythme.MOIS);
      assertThat(t.getRythmeIntervalle()).isEqualTo(1);
      assertThat(t.getJourEcheance()).isNull();
      assertThat(t.getHeureEcheance()).isEqualTo("23:59");
      assertThat(t.getRappels().getVeille()).isTrue();
      assertThat(t.getRappels().getHeuresAvant()).isEqualTo(3);

      CreateTontineRequest sansRythme = rotative();
      sansRythme.setFrequence(null);
      assertThatThrownBy(() -> service.createTontine(gestionnaire.getKeycloakId(), sansRythme))
          .isInstanceOfSatisfying(
              BadRequestException.class,
              e -> assertThat(e.getCode()).isEqualTo(ErrorCode.RYTHME_INVALIDE));
      verify(tontineRepository, times(1)).save(any());
    }

    @Test
    @DisplayName("B32 : cotisations par tour saisies ou déduites du jackpot visé ; déclenchement")
    void rythmeJackpot() throws Exception {
      CreateTontineRequest r = rotative();
      r.setCotisationsParTour(4);
      r.setDeclenchementJackpot(DeclenchementJackpot.TOUS_PAYES);
      TontineResponse t = service.createTontine(gestionnaire.getKeycloakId(), r);
      assertThat(t.getCotisationsParTour()).isEqualTo(4);
      assertThat(t.getDeclenchementJackpot()).isEqualTo(DeclenchementJackpot.TOUS_PAYES);

      // 5 000 F × 5 membres = 25 000 F par échéance → 100 000 F visés = 4
      CreateTontineRequest vise = rotative();
      vise.setJackpotVise(new BigDecimal("100000"));
      TontineResponse v = service.createTontine(gestionnaire.getKeycloakId(), vise);
      assertThat(v.getCotisationsParTour()).isEqualTo(4);
      assertThat(v.getDeclenchementJackpot()).isEqualTo(DeclenchementJackpot.FIN_DU_TOUR);

      // événementielle : 1 seulement, déclenchement forcé FIN_DU_TOUR
      CreateTontineRequest e = requeteEvenementielle();
      e.setDeclenchementJackpot(DeclenchementJackpot.TOUS_PAYES);
      assertThat(service.createTontine(gestionnaire.getKeycloakId(), e).getDeclenchementJackpot())
          .isEqualTo(DeclenchementJackpot.FIN_DU_TOUR);
      e.setCotisationsParTour(2);
      assertThatThrownBy(() -> service.createTontine(gestionnaire.getKeycloakId(), e))
          .isInstanceOfSatisfying(
              BadRequestException.class,
              x -> assertThat(x.getCode()).isEqualTo(ErrorCode.COTISATIONS_PAR_TOUR_INVALIDE));
    }

    @Test
    @DisplayName("commissions (B30) : vérifiées avant, enregistrées après la tontine")
    void commissionsALaCreation() throws Exception {
      when(roleRepository.existsByUserIdAndRole(gestionnaire.getId(), UserRole.ADMIN))
          .thenReturn(true);
      CreateTontineRequest r = rotative();
      CreateCommissionRequest commission = new CreateCommissionRequest();
      commission.setType(CommissionType.POURCENTAGE_JACKPOT);
      commission.setValeur(new BigDecimal("5"));
      r.setCommissions(List.of(commission));

      service.createTontine(gestionnaire.getKeycloakId(), r);

      InOrder ordre = inOrder(commissionService, tontineRepository);
      ordre.verify(commissionService).verifierCommissionsInitiales(r.getCommissions());
      ordre.verify(tontineRepository).save(any());
      ordre
          .verify(commissionService)
          .enregistrerCommissionsInitiales(eq(gestionnaire), any(), eq(r.getCommissions()));
    }

    @Test
    @DisplayName("commission refusée : aucune tontine enregistrée")
    void commissionRefusee() throws Exception {
      CreateTontineRequest r = rotative();
      r.setCommissions(List.of(new CreateCommissionRequest()));
      doThrow(new ConflictException("doublon", ErrorCode.COMMISSION_ALREADY_EXISTS))
          .when(commissionService)
          .verifierCommissionsInitiales(r.getCommissions());

      assertThatThrownBy(() -> service.createTontine(gestionnaire.getKeycloakId(), r))
          .isInstanceOf(ConflictException.class);
      verify(tontineRepository, never()).save(any());
      verify(commissionService, never()).enregistrerCommissionsInitiales(any(), any(), any());
    }
  }

  @Nested
  @DisplayName("lecture")
  class Lecture {

    @Test
    @DisplayName("détail : membre -> relation MEMBRE avec son identifiant ; tiers -> 403")
    void detail() throws Exception {
      User awa = Fixtures.user("Awa");
      TontineMembre m = Fixtures.membre(tontine, awa, 2);
      when(userRepository.findByKeycloakId(awa.getKeycloakId())).thenReturn(Optional.of(awa));
      when(membreRepository.existsByTontine_IdAndUser_IdAndDeletedAtIsNull(
              tontine.getId(), awa.getId()))
          .thenReturn(true);
      when(membreRepository.findByTontine_IdAndUser_IdAndDeletedAtIsNull(
              tontine.getId(), awa.getId()))
          .thenReturn(Optional.of(m));
      when(membreRepository.countByTontine_IdAndDeletedAtIsNull(tontine.getId())).thenReturn(4L);

      TontineResponse r = service.getTontine(awa.getKeycloakId(), tontine.getId());

      assertThat(r.getMonRole()).isEqualTo(MonRoleTontine.MEMBRE);
      assertThat(r.getMonMembreId()).isEqualTo(m.getId());
      assertThat(r.getMonStatutMembre()).isEqualTo(MembreStatut.ACTIF);
      assertThat(r.getNombreMembresActuels()).isEqualTo(4);

      assertThatThrownBy(() -> service.getTontine(etranger.getKeycloakId(), tontine.getId()))
          .isInstanceOf(ForbiddenException.class);
      UUID inconnue = UUID.randomUUID();
      when(tontineRepository.findByIdAndDeletedAtIsNull(inconnue)).thenReturn(Optional.empty());
      assertThatThrownBy(() -> service.getTontine(gestionnaire.getKeycloakId(), inconnue))
          .isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("SUPER_ADMIN : détail en LECTURE sans être membre")
    void superAdmin() throws Exception {
      when(roleRepository.existsByUserIdAndRole(etranger.getId(), UserRole.SUPER_ADMIN))
          .thenReturn(true);
      assertThat(service.getTontine(etranger.getKeycloakId(), tontine.getId()).getMonRole())
          .isEqualTo(MonRoleTontine.LECTURE);
    }

    @Test
    @DisplayName(
        "liste : relation de l'appelant calculée par tontine (GERE, COTISE, défaut, SUPER_ADMIN)")
    @SuppressWarnings("unchecked")
    void liste() throws Exception {
      User awa = Fixtures.user("Awa");
      Tontine cotisee = Fixtures.tontine(gestionnaire);
      TontineMembre m = Fixtures.membre(cotisee, awa, 1);
      Tontine geree = Fixtures.tontine(awa);
      PageRequest page = PageRequest.of(0, 20);
      when(userRepository.findByKeycloakId(awa.getKeycloakId())).thenReturn(Optional.of(awa));
      when(tontineRepository.findAll(any(Specification.class), eq(page)))
          .thenReturn(new PageImpl<>(List.of(cotisee, geree)));
      when(membreRepository.findByUser_IdAndTontine_IdInAndDeletedAtIsNull(
              eq(awa.getId()), anyList()))
          .thenReturn(List.of(m));

      for (RoleFiltreTontine role :
          new RoleFiltreTontine[] {null, RoleFiltreTontine.GERE, RoleFiltreTontine.COTISE}) {
        List<TontineResponse> r =
            service.listTontines(awa.getKeycloakId(), role, null, null, page).getContent();
        assertThat(r)
            .extracting(TontineResponse::getMonRole)
            .containsExactly(MonRoleTontine.MEMBRE, MonRoleTontine.GESTIONNAIRE);
        assertThat(r.get(0).getMonMembreId()).isEqualTo(m.getId());
      }

      when(roleRepository.existsByUserIdAndRole(etranger.getId(), UserRole.SUPER_ADMIN))
          .thenReturn(true);
      when(tontineRepository.findAll(any(Specification.class), eq(page)))
          .thenReturn(new PageImpl<>(List.of()));
      assertThat(
              service.listTontines(etranger.getKeycloakId(), null, TontineStatut.ACTIVE, "x", page))
          .isEmpty();
    }
  }

  @Nested
  @DisplayName("modification")
  class Modification {

    @Test
    @DisplayName("BROUILLON : chaque champ fourni est modifié et audité")
    void tousLesChamps() throws Exception {
      UpdateTontineRequest r = new UpdateTontineRequest();
      r.setNom(" Nouveau ");
      r.setDescription("Desc");
      r.setMontant(new BigDecimal("2000"));
      r.setFrequence("HEBDOMADAIRE");
      r.setOrdreBeneficiaire("ALEATOIRE");
      r.setDateDebut(LocalDate.of(2026, 2, 1));
      r.setNombreMembres(8);
      r.setNombreGagnants(2);

      TontineResponse t = service.updateTontine(gestionnaire.getKeycloakId(), tontine.getId(), r);

      assertThat(t.getNom()).isEqualTo("Nouveau");
      assertThat(t.getMontant()).isEqualByComparingTo("2000");
      assertThat(t.getNombreMembres()).isEqualTo(8);
      assertThat(t.getNombreGagnants()).isEqualTo(2);
      assertThat(t.getFrequence()).isEqualTo("HEBDOMADAIRE");
      verify(auditService)
          .log(gestionnaire, "tontines", tontine.getId(), "montant", "1000", "2000");
      verify(auditService, times(8))
          .log(eq(gestionnaire), eq("tontines"), eq(tontine.getId()), any(), any(), any());
    }

    @Test
    @DisplayName(
        "B41 : reprise d'un cahier -> le tour de reprise suit la nouvelle date de début ; date pas"
            + " postérieure au cahier refusée (REPRISE_DATE_INVALIDE)")
    void repriseSuitLaDateDeDebut() throws Exception {
      tontine.setDateDebutReelle(LocalDate.of(2026, 1, 10));
      CycleTontine tourZero = Fixtures.cycle(tontine, 0, CycleStatut.TERMINE);
      when(cycleRepository.findByTontine_IdAndNumeroCycleAndDeletedAtIsNull(tontine.getId(), 0))
          .thenReturn(Optional.of(tourZero));
      UpdateTontineRequest r = new UpdateTontineRequest();
      r.setDateDebut(LocalDate.of(2026, 2, 1));

      service.updateTontine(gestionnaire.getKeycloakId(), tontine.getId(), r);
      assertThat(tourZero.getDateFin()).isEqualTo(LocalDate.of(2026, 1, 31));

      UpdateTontineRequest avant = new UpdateTontineRequest();
      avant.setDateDebut(LocalDate.of(2026, 1, 10));
      assertThatThrownBy(
              () -> service.updateTontine(gestionnaire.getKeycloakId(), tontine.getId(), avant))
          .satisfies(
              e ->
                  assertThat(((CustomException) e).getCode())
                      .isEqualTo(ErrorCode.REPRISE_DATE_INVALIDE));
    }

    @Test
    @DisplayName(
        "champs EVENEMENTIELLE appliqués seulement à ce type ; échéance antérieure refusée")
    void champsEvenementiels() throws Exception {
      UpdateTontineRequest r = new UpdateTontineRequest();
      r.setDateEcheance(tontine.getDateDebut().plusMonths(2));
      r.setNomEvenement("Korité");
      r.setMontantMinimum(new BigDecimal("300"));
      r.setMontantLibre(true);

      service.updateTontine(gestionnaire.getKeycloakId(), tontine.getId(), r);
      assertThat(tontine.getNomEvenement()).isNull();

      tontine.setTontineType(TontineType.EVENEMENTIELLE);
      service.updateTontine(gestionnaire.getKeycloakId(), tontine.getId(), r);
      assertThat(tontine.getNomEvenement()).isEqualTo("Korité");
      assertThat(tontine.isMontantLibre()).isTrue();
      assertThat(tontine.getMontantMinimum()).isEqualByComparingTo("300");
      assertThat(tontine.getDateEcheance()).isEqualTo(tontine.getDateDebut().plusMonths(2));

      r.setDateEcheance(tontine.getDateDebut());
      assertThatThrownBy(
              () -> service.updateTontine(gestionnaire.getKeycloakId(), tontine.getId(), r))
          .isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName(
        "rythme (B26) en BROUILLON : audité en libellé ; rappels modifiés ; inchangé = rien")
    void rythme() throws Exception {
      UpdateTontineRequest r = new UpdateTontineRequest();
      r.setRythmeIntervalle(3);
      r.setRythmeUnite("JOUR");
      r.setHeureEcheance("18:00");
      r.setRappels(RappelsEcheance.builder().heuresAvant(0).build());

      TontineResponse t = service.updateTontine(gestionnaire.getKeycloakId(), tontine.getId(), r);

      assertThat(t.getFrequence()).isEqualTo("PERSONNALISEE");
      assertThat(t.getHeureEcheance()).isEqualTo("18:00");
      assertThat(tontine.getRappelHeuresAvant()).isZero();
      verify(auditService)
          .log(
              gestionnaire,
              "tontines",
              tontine.getId(),
              "rythme",
              "chaque mois, avant 23h59",
              "tous les 3 jours, avant 18h00");

      clearInvocations(auditService);
      service.updateTontine(
          gestionnaire.getKeycloakId(), tontine.getId(), new UpdateTontineRequest());
      verify(auditService, never()).log(any(), any(), any(), eq("rythme"), any(), any());
    }

    @Test
    @DisplayName("B32 en BROUILLON : jackpot visé recalculé, déclenchement audité ; sinon 400")
    void rythmeJackpot() throws Exception {
      tontine.setCotisationsParTour(1);
      tontine.setDeclenchementJackpot(DeclenchementJackpot.FIN_DU_TOUR);
      UpdateTontineRequest r = new UpdateTontineRequest();
      r.setMontant(new BigDecimal("2000"));
      r.setJackpotVise(new BigDecimal("30000")); // 2 000 F × 5 membres = 10 000 F → 3
      r.setDeclenchementJackpot(DeclenchementJackpot.TOUS_PAYES);

      TontineResponse t = service.updateTontine(gestionnaire.getKeycloakId(), tontine.getId(), r);

      assertThat(t.getCotisationsParTour()).isEqualTo(3);
      assertThat(t.getDeclenchementJackpot()).isEqualTo(DeclenchementJackpot.TOUS_PAYES);
      verify(auditService)
          .log(gestionnaire, "tontines", tontine.getId(), "cotisationsParTour", "1", "3");

      tontine.setStatut(TontineStatut.ACTIVE);
      for (Consumer<UpdateTontineRequest> champ :
          List.<Consumer<UpdateTontineRequest>>of(
              x -> x.setCotisationsParTour(2),
              x -> x.setJackpotVise(BigDecimal.TEN),
              x -> x.setDeclenchementJackpot(DeclenchementJackpot.FIN_DU_TOUR))) {
        UpdateTontineRequest x = new UpdateTontineRequest();
        champ.accept(x);
        assertThatThrownBy(
                () -> service.updateTontine(gestionnaire.getKeycloakId(), tontine.getId(), x))
            .isInstanceOfSatisfying(
                BadRequestException.class,
                e ->
                    assertThat(e.getCode())
                        .isEqualTo(ErrorCode.COTISATIONS_PAR_TOUR_NON_MODIFIABLE));
      }
    }

    @Test
    @DisplayName("hors BROUILLON : rythme -> RYTHME_NON_MODIFIABLE")
    void rythmeNonModifiable() {
      tontine.setStatut(TontineStatut.ACTIVE);
      for (Consumer<UpdateTontineRequest> champ :
          List.<Consumer<UpdateTontineRequest>>of(
              r -> r.setRythmeIntervalle(2),
              r -> r.setRythmeUnite("JOUR"),
              r -> r.setFrequence("HEBDOMADAIRE"))) {
        UpdateTontineRequest r = new UpdateTontineRequest();
        champ.accept(r);
        assertThatThrownBy(
                () -> service.updateTontine(gestionnaire.getKeycloakId(), tontine.getId(), r))
            .isInstanceOfSatisfying(
                BadRequestException.class,
                e -> assertThat(e.getCode()).isEqualTo(ErrorCode.RYTHME_NON_MODIFIABLE));
      }
    }

    @Test
    @DisplayName("hors BROUILLON -> 400 ; tiers -> 403")
    void refus() {
      assertThatThrownBy(
              () ->
                  service.updateTontine(
                      etranger.getKeycloakId(), tontine.getId(), new UpdateTontineRequest()))
          .isInstanceOf(ForbiddenException.class);
      tontine.setStatut(TontineStatut.ACTIVE);
      assertThatThrownBy(
              () ->
                  service.updateTontine(
                      gestionnaire.getKeycloakId(), tontine.getId(), new UpdateTontineRequest()))
          .isInstanceOf(BadRequestException.class);
    }
  }

  @Test
  @DisplayName("suppression : logique en BROUILLON ; refusée sinon")
  void suppression() throws Exception {
    service.deleteTontine(gestionnaire.getKeycloakId(), tontine.getId());
    assertThat(tontine.getDeletedAt()).isNotNull();
    verify(auditService).logDelete(gestionnaire, "tontines", tontine.getId());

    tontine.setStatut(TontineStatut.ACTIVE);
    assertThatThrownBy(() -> service.deleteTontine(gestionnaire.getKeycloakId(), tontine.getId()))
        .isInstanceOf(BadRequestException.class);
  }

  @Nested
  @DisplayName("activation et suspension")
  class Activation {

    @Test
    @DisplayName("ROTATIVE MANUEL : ACTIVE sans génération de cycles")
    void manuel() throws Exception {
      assertThat(service.activateTontine(gestionnaire.getKeycloakId(), tontine.getId()).getStatut())
          .isEqualTo(TontineStatut.ACTIVE);
      assertThat(cyclesCrees).isEmpty();
      verify(auditService)
          .log(gestionnaire, "tontines", tontine.getId(), "statut", "BROUILLON", "ACTIVE");
    }

    @Test
    @DisplayName(
        "ROTATIVE AUTOMATIQUE : 1 cycle par groupe de gagnants, premier EN_COURS, dates mensuelles")
    void automatique() throws Exception {
      tontine.setModeCycle(ModeCycle.AUTOMATIQUE);
      tontine.setNombreGagnants(2);
      tontine.setDateDebut(LocalDate.of(2026, 1, 1));
      List<TontineMembre> membres = new ArrayList<>();
      for (int i = 5; i >= 1; i--) membres.add(Fixtures.membre(tontine, Fixtures.user("M" + i), i));
      when(membreRepository.findByTontine_IdAndStatutAndDeletedAtIsNull(
              tontine.getId(), MembreStatut.ACTIF))
          .thenReturn(membres);

      service.activateTontine(gestionnaire.getKeycloakId(), tontine.getId());

      assertThat(cyclesCrees).hasSize(3);
      assertThat(cyclesCrees)
          .extracting(CycleTontine::getStatut)
          .containsExactly(CycleStatut.EN_COURS, CycleStatut.EN_ATTENTE, CycleStatut.EN_ATTENTE);
      assertThat(cyclesCrees.get(0).getDateFin()).isEqualTo(LocalDate.of(2026, 1, 31));
      assertThat(cyclesCrees.get(1).getDateDebut()).isEqualTo(LocalDate.of(2026, 2, 1));
      verify(membreRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("rythme avec jour d'échéance (B26) : chaque tour a son échéance à l'heure choisie")
    void rythmeAvecJour() throws Exception {
      tontine.setModeCycle(ModeCycle.AUTOMATIQUE);
      tontine.setDateDebut(LocalDate.of(2026, 11, 11)); // mercredi
      tontine.appliquerRythme(new Rythme(1, UniteRythme.SEMAINE, "DIMANCHE", LocalTime.of(20, 0)));
      when(membreRepository.findByTontine_IdAndStatutAndDeletedAtIsNull(
              tontine.getId(), MembreStatut.ACTIF))
          .thenReturn(
              List.of(
                  Fixtures.membre(tontine, Fixtures.user("A"), 1),
                  Fixtures.membre(tontine, Fixtures.user("B"), 2)));

      service.activateTontine(gestionnaire.getKeycloakId(), tontine.getId());

      assertThat(cyclesCrees).hasSize(2);
      assertThat(cyclesCrees.get(0).getEcheanceAt())
          .isEqualTo(LocalDate.of(2026, 11, 15).atTime(20, 0));
      assertThat(cyclesCrees.get(1).getDateDebut()).isEqualTo(LocalDate.of(2026, 11, 16));
      assertThat(cyclesCrees.get(1).getEcheanceAt())
          .isEqualTo(LocalDate.of(2026, 11, 22).atTime(20, 0));
      assertThat(cyclesCrees.get(1).getEcheances()).hasSize(1);
    }

    @Test
    @DisplayName("B32 : chaque semaine le dimanche, 4 par tour → tours de 4 échéances enchaînés")
    void quatreEcheancesParTour() throws Exception {
      tontine.setModeCycle(ModeCycle.AUTOMATIQUE);
      tontine.setDateDebut(LocalDate.of(2026, 11, 11)); // mercredi
      tontine.appliquerRythme(new Rythme(1, UniteRythme.SEMAINE, "DIMANCHE", LocalTime.of(20, 0)));
      tontine.setCotisationsParTour(4);
      when(membreRepository.findByTontine_IdAndStatutAndDeletedAtIsNull(
              tontine.getId(), MembreStatut.ACTIF))
          .thenReturn(
              List.of(
                  Fixtures.membre(tontine, Fixtures.user("A"), 1),
                  Fixtures.membre(tontine, Fixtures.user("B"), 2)));

      service.activateTontine(gestionnaire.getKeycloakId(), tontine.getId());

      assertThat(cyclesCrees).hasSize(2);
      assertThat(cyclesCrees.get(0).getEcheances()).hasSize(4);
      assertThat(cyclesCrees.get(0).getDateFin()).isEqualTo(LocalDate.of(2026, 12, 6));
      assertThat(cyclesCrees.get(1).getDateDebut()).isEqualTo(LocalDate.of(2026, 12, 7));
      assertThat(cyclesCrees.get(1).getEcheances().get(3).getEcheanceAt())
          .isEqualTo(LocalDate.of(2027, 1, 3).atTime(20, 0));
    }

    @Test
    @DisplayName("ordre ALEATOIRE : positions 1..n redistribuées et enregistrées")
    void aleatoire() throws Exception {
      tontine.setModeCycle(ModeCycle.AUTOMATIQUE);
      tontine.setOrdreBeneficiaire("ALEATOIRE");
      List<TontineMembre> membres =
          new ArrayList<>(
              List.of(
                  Fixtures.membre(tontine, Fixtures.user("A"), 7),
                  Fixtures.membre(tontine, Fixtures.user("B"), 9),
                  Fixtures.membre(tontine, Fixtures.user("C"), 8)));
      when(membreRepository.findByTontine_IdAndStatutAndDeletedAtIsNull(
              tontine.getId(), MembreStatut.ACTIF))
          .thenReturn(membres);

      service.activateTontine(gestionnaire.getKeycloakId(), tontine.getId());

      assertThat(membres)
          .extracting(TontineMembre::getOrdreJackpot)
          .containsExactlyInAnyOrder(1, 2, 3);
      verify(membreRepository).saveAll(any());
      assertThat(cyclesCrees).hasSize(3);
    }

    @Test
    @DisplayName("cycles déjà présents (réactivation) : aucune nouvelle génération")
    void reactivation() throws Exception {
      tontine.setModeCycle(ModeCycle.AUTOMATIQUE);
      tontine.setStatut(TontineStatut.SUSPENDUE);
      when(cycleRepository.existsByTontine_IdAndNumeroCycleGreaterThanAndDeletedAtIsNull(
              tontine.getId(), 0))
          .thenReturn(true);
      service.activateTontine(gestionnaire.getKeycloakId(), tontine.getId());
      assertThat(cyclesCrees).isEmpty();
    }

    @Test
    @DisplayName("EVENEMENTIELLE hebdomadaire : sous-cycles jusqu'à l'échéance, le dernier tronqué")
    void evenementielle() throws Exception {
      tontine.setTontineType(TontineType.EVENEMENTIELLE);
      tontine.setFrequence("HEBDOMADAIRE");
      tontine.setDateDebut(LocalDate.of(2026, 1, 1));
      tontine.setDateEcheance(LocalDate.of(2026, 1, 17));

      service.activateTontine(gestionnaire.getKeycloakId(), tontine.getId());

      assertThat(cyclesCrees).hasSize(3);
      assertThat(cyclesCrees.get(0).getDateFin()).isEqualTo(LocalDate.of(2026, 1, 7));
      assertThat(cyclesCrees.get(2).getDateDebut()).isEqualTo(LocalDate.of(2026, 1, 15));
      assertThat(cyclesCrees.get(2).getDateFin()).isEqualTo(LocalDate.of(2026, 1, 17));
      assertThat(cyclesCrees.get(0).getStatut()).isEqualTo(CycleStatut.EN_COURS);
    }

    @Test
    @DisplayName("durées des fréquences : journalière, bimensuelle, trimestrielle")
    void frequences() throws Exception {
      tontine.setTontineType(TontineType.EVENEMENTIELLE);
      tontine.setDateDebut(LocalDate.of(2026, 1, 1));

      tontine.setFrequence("journaliere");
      tontine.setDateEcheance(LocalDate.of(2026, 1, 3));
      service.activateTontine(gestionnaire.getKeycloakId(), tontine.getId());
      assertThat(cyclesCrees).hasSize(3);

      cyclesCrees.clear();
      tontine.setStatut(TontineStatut.BROUILLON);
      tontine.setFrequence("BIMENSUEL");
      tontine.setDateEcheance(LocalDate.of(2026, 1, 28));
      service.activateTontine(gestionnaire.getKeycloakId(), tontine.getId());
      assertThat(cyclesCrees)
          .extracting(CycleTontine::getDateFin)
          .containsExactly(LocalDate.of(2026, 1, 14), LocalDate.of(2026, 1, 28));

      cyclesCrees.clear();
      tontine.setStatut(TontineStatut.BROUILLON);
      tontine.setFrequence("TRIMESTRIEL");
      tontine.setDateEcheance(LocalDate.of(2026, 12, 31));
      service.activateTontine(gestionnaire.getKeycloakId(), tontine.getId());
      assertThat(cyclesCrees).hasSize(4);
      assertThat(cyclesCrees.get(0).getDateFin()).isEqualTo(LocalDate.of(2026, 3, 31));
    }

    @Test
    @DisplayName("activation d'une tontine ACTIVE ou TERMINEE refusée")
    void activationRefusee() {
      tontine.setStatut(TontineStatut.ACTIVE);
      assertThatThrownBy(
              () -> service.activateTontine(gestionnaire.getKeycloakId(), tontine.getId()))
          .isInstanceOf(BadRequestException.class);
      tontine.setStatut(TontineStatut.TERMINEE);
      assertThatThrownBy(
              () -> service.activateTontine(gestionnaire.getKeycloakId(), tontine.getId()))
          .isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName("suspension : ACTIVE -> SUSPENDUE, auditée ; refusée hors ACTIVE")
    void suspension() throws Exception {
      tontine.setStatut(TontineStatut.ACTIVE);
      assertThat(service.suspendTontine(gestionnaire.getKeycloakId(), tontine.getId()).getStatut())
          .isEqualTo(TontineStatut.SUSPENDUE);
      verify(auditService)
          .log(gestionnaire, "tontines", tontine.getId(), "statut", "ACTIVE", "SUSPENDUE");
      assertThatThrownBy(
              () -> service.suspendTontine(gestionnaire.getKeycloakId(), tontine.getId()))
          .isInstanceOf(BadRequestException.class);
    }
  }

  @Nested
  @DisplayName("changement d'ordre des bénéficiaires en cours de tontine")
  class ChangementOrdre {

    private ChangerOrdreBeneficiaireRequest vers(String ordre) {
      ChangerOrdreBeneficiaireRequest r = new ChangerOrdreBeneficiaireRequest();
      r.setOrdreBeneficiaire(ordre);
      return r;
    }

    private String kc() {
      return gestionnaire.getKeycloakId();
    }

    @Test
    @DisplayName("ACTIVE : ROTATION -> HYBRIDE appliqué, audité, chaque membre actif notifié")
    void active() throws Exception {
      tontine.setStatut(TontineStatut.ACTIVE);
      lenient()
          .when(
              membreRepository.findByTontine_IdAndStatutAndDeletedAtIsNull(
                  tontine.getId(), MembreStatut.ACTIF))
          .thenReturn(
              List.of(
                  Fixtures.membre(tontine, Fixtures.user("A"), 1),
                  Fixtures.membre(tontine, Fixtures.user("B"), 2)));

      TontineResponse r =
          service.changerOrdreBeneficiaire(kc(), tontine.getId(), vers(" HYBRIDE "));

      assertThat(r.getOrdreBeneficiaire()).isEqualTo("HYBRIDE");
      verify(auditService)
          .log(
              gestionnaire,
              "tontines",
              tontine.getId(),
              "ordreBeneficiaire",
              "ROTATION",
              "HYBRIDE");
      verify(notificationService, org.mockito.Mockito.times(2))
          .notify(
              any(),
              eq(NotificationType.ORDRE_BENEFICIAIRE_MODIFIE),
              any(),
              org.mockito.ArgumentMatchers.contains("à chaque tour"),
              eq(tontine.getId()));
    }

    @Test
    @DisplayName("libellés des notifications pour ROTATION, ALEATOIRE et MANUEL")
    void libelles() throws Exception {
      tontine.setStatut(TontineStatut.SUSPENDUE);
      tontine.setOrdreBeneficiaire("MANUEL");
      when(membreRepository.findByTontine_IdAndStatutAndDeletedAtIsNull(
              tontine.getId(), MembreStatut.ACTIF))
          .thenReturn(List.of(Fixtures.membre(tontine, Fixtures.user("A"), 1)));
      for (String[] cas :
          new String[][] {
            {"ROTATION", "ordre de passage"},
            {"ALEATOIRE", "tirage au sort"},
            {"MANUEL", "choix du gestionnaire"}
          }) {
        service.changerOrdreBeneficiaire(kc(), tontine.getId(), vers(cas[0]));
        verify(notificationService)
            .notify(
                any(),
                eq(NotificationType.ORDRE_BENEFICIAIRE_MODIFIE),
                any(),
                org.mockito.ArgumentMatchers.contains(cas[1]),
                any());
      }
    }

    @Test
    @DisplayName("même valeur : rien n'est modifié ni notifié")
    void inchange() throws Exception {
      tontine.setStatut(TontineStatut.ACTIVE);
      service.changerOrdreBeneficiaire(kc(), tontine.getId(), vers("ROTATION"));
      verify(tontineRepository, never()).save(any());
      verify(notificationService, never()).notify(any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("vers un ordre automatique : refusé tant qu'un tour attend ses gagnants")
    void designationEnAttente() throws Exception {
      tontine.setStatut(TontineStatut.ACTIVE);
      tontine.setOrdreBeneficiaire("HYBRIDE");
      when(cycleRepository.existsTermineSansGagnant(tontine.getId())).thenReturn(true);

      assertThatThrownBy(
              () -> service.changerOrdreBeneficiaire(kc(), tontine.getId(), vers("ALEATOIRE")))
          .isInstanceOfSatisfying(
              ConflictException.class,
              e -> assertThat(e.getCode()).isEqualTo(ErrorCode.DESIGNATION_EN_ATTENTE));

      // Vers MANUEL, le tour en attente reste désignable : accepté
      assertThat(
              service
                  .changerOrdreBeneficiaire(kc(), tontine.getId(), vers("MANUEL"))
                  .getOrdreBeneficiaire())
          .isEqualTo("MANUEL");
    }

    @Test
    @DisplayName("refus : événementielle, terminée, valeur inconnue, non gestionnaire")
    void refus() {
      tontine.setStatut(TontineStatut.TERMINEE);
      assertThatThrownBy(
              () -> service.changerOrdreBeneficiaire(kc(), tontine.getId(), vers("HYBRIDE")))
          .isInstanceOf(BadRequestException.class);

      tontine.setStatut(TontineStatut.ACTIVE);
      tontine.setTontineType(TontineType.EVENEMENTIELLE);
      assertThatThrownBy(
              () -> service.changerOrdreBeneficiaire(kc(), tontine.getId(), vers("HYBRIDE")))
          .isInstanceOf(BadRequestException.class)
          .hasMessageContaining("rotative");

      tontine.setTontineType(TontineType.ROTATIVE);
      assertThatThrownBy(
              () -> service.changerOrdreBeneficiaire(kc(), tontine.getId(), vers("FIXE")))
          .isInstanceOfSatisfying(
              BadRequestException.class,
              e -> assertThat(e.getCode()).isEqualTo(ErrorCode.INVALID_PARAMETER));

      assertThatThrownBy(
              () ->
                  service.changerOrdreBeneficiaire(
                      etranger.getKeycloakId(), tontine.getId(), vers("HYBRIDE")))
          .isInstanceOf(ForbiddenException.class);
    }
  }

  @Nested
  @DisplayName("option de remise par défaut (B33)")
  class ReglageModeRemise {

    private ModifierReglagesRequest vers(ModeRemise mode) {
      ModifierReglagesRequest r = new ModifierReglagesRequest();
      r.setModeRemise(mode);
      return r;
    }

    @Test
    @DisplayName("création : DISPONIBLE par défaut, ou l'option demandée ; CAISSE refusée")
    void creation() throws Exception {
      assertThat(service.createTontine(gestionnaire.getKeycloakId(), rotative()).getModeRemise())
          .isEqualTo(ModeRemise.DISPONIBLE);

      CreateTontineRequest attendre = rotative();
      attendre.setModeRemise(ModeRemise.ATTENDRE);
      assertThat(service.createTontine(gestionnaire.getKeycloakId(), attendre).getModeRemise())
          .isEqualTo(ModeRemise.ATTENDRE);

      CreateTontineRequest caisse = rotative();
      caisse.setModeRemise(ModeRemise.CAISSE);
      assertThatThrownBy(() -> service.createTontine(gestionnaire.getKeycloakId(), caisse))
          .satisfies(
              e ->
                  assertThat(((CustomException) e).getCode())
                      .isEqualTo(ErrorCode.MODE_REMISE_INDISPONIBLE));
    }

    @Test
    @DisplayName("en cours de tontine : modifiable, audité ; champ absent = inchangé")
    void enCours() throws Exception {
      tontine.setStatut(TontineStatut.ACTIVE);

      TontineResponse r =
          service.modifierReglages(
              gestionnaire.getKeycloakId(), tontine.getId(), vers(ModeRemise.AVANCE_COMMISSION));

      assertThat(r.getModeRemise()).isEqualTo(ModeRemise.AVANCE_COMMISSION);
      verify(auditService)
          .log(
              gestionnaire,
              "tontines",
              tontine.getId(),
              "modeRemise",
              "DISPONIBLE",
              "AVANCE_COMMISSION");

      assertThat(
              service
                  .modifierReglages(
                      gestionnaire.getKeycloakId(), tontine.getId(), new ModifierReglagesRequest())
                  .getModeRemise())
          .isEqualTo(ModeRemise.AVANCE_COMMISSION);
    }

    @Test
    @DisplayName("refus : CAISSE, tontine terminée ou événementielle")
    void refus() {
      tontine.setStatut(TontineStatut.ACTIVE);
      assertThatThrownBy(
              () ->
                  service.modifierReglages(
                      gestionnaire.getKeycloakId(), tontine.getId(), vers(ModeRemise.CAISSE)))
          .satisfies(
              e ->
                  assertThat(((CustomException) e).getCode())
                      .isEqualTo(ErrorCode.MODE_REMISE_INDISPONIBLE));

      tontine.setStatut(TontineStatut.TERMINEE);
      assertThatThrownBy(
              () ->
                  service.modifierReglages(
                      gestionnaire.getKeycloakId(), tontine.getId(), vers(ModeRemise.ATTENDRE)))
          .isInstanceOf(BadRequestException.class);

      tontine.setStatut(TontineStatut.ACTIVE);
      tontine.setTontineType(TontineType.EVENEMENTIELLE);
      assertThatThrownBy(
              () ->
                  service.modifierReglages(
                      gestionnaire.getKeycloakId(), tontine.getId(), vers(ModeRemise.ATTENDRE)))
          .isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName("modification en BROUILLON par PUT : option de remise prise en compte")
    void brouillon() throws Exception {
      tontine.setStatut(TontineStatut.BROUILLON);
      UpdateTontineRequest req = new UpdateTontineRequest();
      req.setModeRemise(ModeRemise.ATTENDRE);

      assertThat(
              service
                  .updateTontine(gestionnaire.getKeycloakId(), tontine.getId(), req)
                  .getModeRemise())
          .isEqualTo(ModeRemise.ATTENDRE);
    }
  }

  @Nested
  @DisplayName("ouverture des tours et remise automatique (B33, lot 3)")
  class ReglagesOuvertureEtRemise {

    @Test
    @DisplayName(
        "création : A_LA_DATE et remise manuelle par défaut ; choix respectés ; jamais de remise"
            + " automatique en événementielle")
    void creation() throws Exception {
      TontineResponse defaut = service.createTontine(gestionnaire.getKeycloakId(), rotative());
      assertThat(defaut.getOuvertureTours()).isEqualTo(OuvertureTours.A_LA_DATE);
      assertThat(defaut.isRemiseAutomatique()).isFalse();

      CreateTontineRequest choix = rotative();
      choix.setOuvertureTours(OuvertureTours.A_LA_REMISE);
      choix.setRemiseAutomatique(true);
      TontineResponse r = service.createTontine(gestionnaire.getKeycloakId(), choix);
      assertThat(r.getOuvertureTours()).isEqualTo(OuvertureTours.A_LA_REMISE);
      assertThat(r.isRemiseAutomatique()).isTrue();

      CreateTontineRequest evt = requeteEvenementielle();
      evt.setRemiseAutomatique(true);
      assertThat(service.createTontine(gestionnaire.getKeycloakId(), evt).isRemiseAutomatique())
          .isFalse();
    }

    @Test
    @DisplayName(
        "en cours : modifiables à tout moment et audités ; tontine antérieure lue A_LA_REMISE")
    void enCours() throws Exception {
      tontine.setStatut(TontineStatut.ACTIVE);
      assertThat(
              service
                  .modifierReglages(
                      gestionnaire.getKeycloakId(), tontine.getId(), new ModifierReglagesRequest())
                  .getOuvertureTours())
          .isEqualTo(OuvertureTours.A_LA_REMISE);

      ModifierReglagesRequest req = new ModifierReglagesRequest();
      req.setOuvertureTours(OuvertureTours.A_LA_DATE);
      req.setRemiseAutomatique(true);
      TontineResponse r =
          service.modifierReglages(gestionnaire.getKeycloakId(), tontine.getId(), req);

      assertThat(r.getOuvertureTours()).isEqualTo(OuvertureTours.A_LA_DATE);
      assertThat(r.isRemiseAutomatique()).isTrue();
      verify(auditService)
          .log(
              gestionnaire,
              "tontines",
              tontine.getId(),
              "ouvertureTours",
              "A_LA_REMISE",
              "A_LA_DATE");
      verify(auditService)
          .log(gestionnaire, "tontines", tontine.getId(), "remiseAutomatique", "false", "true");

      ModifierReglagesRequest retour = new ModifierReglagesRequest();
      retour.setRemiseAutomatique(false);
      assertThat(
              service
                  .modifierReglages(gestionnaire.getKeycloakId(), tontine.getId(), retour)
                  .isRemiseAutomatique())
          .isFalse();
    }

    @Test
    @DisplayName(
        "événementielle : ouverture modifiable, remise automatique refusée"
            + " (REMISE_AUTOMATIQUE_NON_DISPONIBLE)")
    void evenementielle() throws Exception {
      tontine.setStatut(TontineStatut.ACTIVE);
      tontine.setTontineType(TontineType.EVENEMENTIELLE);
      ModifierReglagesRequest ouverture = new ModifierReglagesRequest();
      ouverture.setOuvertureTours(OuvertureTours.A_LA_DATE);
      assertThat(
              service
                  .modifierReglages(gestionnaire.getKeycloakId(), tontine.getId(), ouverture)
                  .getOuvertureTours())
          .isEqualTo(OuvertureTours.A_LA_DATE);

      ModifierReglagesRequest remise = new ModifierReglagesRequest();
      remise.setRemiseAutomatique(true);
      assertThatThrownBy(
              () -> service.modifierReglages(gestionnaire.getKeycloakId(), tontine.getId(), remise))
          .satisfies(
              e ->
                  assertThat(((CustomException) e).getCode())
                      .isEqualTo(ErrorCode.REMISE_AUTOMATIQUE_NON_DISPONIBLE));
    }
  }

  @Nested
  @DisplayName("B57 lot 1 : moyens de paiement des cotisations")
  class MoyensDePaiement {

    @Test
    @DisplayName(
        "création : les trois moyens par défaut, numéros = téléphone du gestionnaire, montant à"
            + " envoyer par moyen ; montant libre : pas de montant à envoyer")
    void creationParDefaut() throws Exception {
      when(fraisPaiementService.montantsAEnvoyer(any(), any()))
          .thenReturn(
              Map.of(
                  MoyenPaiement.CASH, new BigDecimal("5000"),
                  MoyenPaiement.ORANGE_MONEY, new BigDecimal("5040")));

      TontineResponse t = service.createTontine(gestionnaire.getKeycloakId(), rotative());

      assertThat(t.getMoyensPaiement())
          .containsExactly(MoyenPaiement.CASH, MoyenPaiement.WAVE, MoyenPaiement.ORANGE_MONEY);
      assertThat(t.getNumeroWave()).isEqualTo(gestionnaire.getPhone());
      assertThat(t.getNumeroOrangeMoney()).isEqualTo(gestionnaire.getPhone());
      assertThat(t.getMoyensRemise())
          .containsExactly(MoyenPaiement.CASH, MoyenPaiement.WAVE, MoyenPaiement.ORANGE_MONEY);
      assertThat(t.getMontantAEnvoyer().get(MoyenPaiement.ORANGE_MONEY))
          .isEqualByComparingTo("5040");

      CreateTontineRequest libre = requeteEvenementielle();
      libre.setMontantLibre(true);
      libre.setMontant(null);
      assertThat(service.createTontine(gestionnaire.getKeycloakId(), libre).getMontantAEnvoyer())
          .isNull();
    }

    @Test
    @DisplayName(
        "création : moyens choisis (ordre normalisé, sans doublon), numéro normalisé ; liste vide"
            + " ou numéro invalide -> INVALID_PARAMETER")
    void creationChoisie() throws Exception {
      CreateTontineRequest r = rotative();
      r.setMoyensPaiement(List.of(MoyenPaiement.WAVE, MoyenPaiement.CASH, MoyenPaiement.WAVE));
      r.setNumeroWave(" +221 77 000 00 01 ");

      TontineResponse t = service.createTontine(gestionnaire.getKeycloakId(), r);

      assertThat(t.getMoyensPaiement()).containsExactly(MoyenPaiement.CASH, MoyenPaiement.WAVE);
      assertThat(t.getNumeroWave()).isEqualTo("221770000001");
      assertThat(t.getNumeroOrangeMoney()).isNull();

      CreateTontineRequest vide = rotative();
      vide.setMoyensPaiement(List.of());
      assertThatThrownBy(() -> service.createTontine(gestionnaire.getKeycloakId(), vide))
          .satisfies(
              e ->
                  assertThat(((CustomException) e).getCode())
                      .isEqualTo(ErrorCode.INVALID_PARAMETER));
      CreateTontineRequest mauvais = rotative();
      mauvais.setNumeroOrangeMoney("77-abc");
      assertThatThrownBy(() -> service.createTontine(gestionnaire.getKeycloakId(), mauvais))
          .satisfies(
              e ->
                  assertThat(((CustomException) e).getCode())
                      .isEqualTo(ErrorCode.INVALID_PARAMETER));
    }

    @Test
    @DisplayName("numéros de réception invisibles pour un non-membre")
    void numerosPrives() throws Exception {
      tontine.setStatut(TontineStatut.ACTIVE);
      User awa = Fixtures.user("Awa");
      when(userRepository.findByKeycloakId(awa.getKeycloakId())).thenReturn(Optional.of(awa));
      lenient()
          .when(roleRepository.existsByUserIdAndRole(awa.getId(), UserRole.SUPER_ADMIN))
          .thenReturn(true);

      TontineResponse vue = service.getTontine(awa.getKeycloakId(), tontine.getId());

      assertThat(vue.getMoyensPaiement()).isNotEmpty();
      assertThat(vue.getNumeroWave()).isNull();
      assertThat(service.getTontine(gestionnaire.getKeycloakId(), tontine.getId()).getNumeroWave())
          .isEqualTo(gestionnaire.getPhone());
    }

    @Test
    @DisplayName(
        "BROUILLON : moyens et numéros modifiables (PUT et réglages), audités, sans notification")
    void brouillon() throws Exception {
      UpdateTontineRequest put = new UpdateTontineRequest();
      put.setMoyensPaiement(List.of(MoyenPaiement.ORANGE_MONEY));
      put.setNumeroOrangeMoney("221770000002");

      TontineResponse t = service.updateTontine(gestionnaire.getKeycloakId(), tontine.getId(), put);

      assertThat(t.getMoyensPaiement()).containsExactly(MoyenPaiement.ORANGE_MONEY);
      assertThat(t.getNumeroOrangeMoney()).isEqualTo("221770000002");
      verify(auditService)
          .log(
              gestionnaire,
              "tontines",
              tontine.getId(),
              "moyensPaiement",
              "CASH,WAVE,ORANGE_MONEY",
              "ORANGE_MONEY");

      ModifierReglagesRequest reglages = new ModifierReglagesRequest();
      reglages.setMoyensPaiement(List.of(MoyenPaiement.CASH));
      reglages.setMoyensRemise(List.of(MoyenPaiement.WAVE, MoyenPaiement.CASH));
      reglages.setNumeroWave("221770000003");
      service.modifierReglages(gestionnaire.getKeycloakId(), tontine.getId(), reglages);
      assertThat(tontine.getMoyensPaiement()).containsExactly(MoyenPaiement.CASH);
      assertThat(tontine.getMoyensRemise()).containsExactly(MoyenPaiement.CASH, MoyenPaiement.WAVE);
      verify(auditService)
          .log(
              gestionnaire,
              "tontines",
              tontine.getId(),
              "moyensRemise",
              "CASH,WAVE,ORANGE_MONEY",
              "CASH,WAVE");
      verify(notificationService, never())
          .notify(any(), eq(NotificationType.NUMERO_PAIEMENT_MODIFIE), any(), any(), any());
    }

    @Test
    @DisplayName(
        "tontine active : moyens figés (MOYENS_NON_MODIFIABLES, même liste acceptée) ; nouveau"
            + " numéro -> membres actifs prévenus")
    void active() throws Exception {
      tontine.setStatut(TontineStatut.ACTIVE);
      tontine.setMoyensPaiement(List.of(MoyenPaiement.CASH, MoyenPaiement.WAVE));
      ModifierReglagesRequest remise = new ModifierReglagesRequest();
      remise.setMoyensRemise(List.of(MoyenPaiement.WAVE));
      assertThatThrownBy(
              () -> service.modifierReglages(gestionnaire.getKeycloakId(), tontine.getId(), remise))
          .satisfies(
              e ->
                  assertThat(((CustomException) e).getCode())
                      .isEqualTo(ErrorCode.MOYENS_NON_MODIFIABLES));
      ModifierReglagesRequest autres = new ModifierReglagesRequest();
      autres.setMoyensPaiement(List.of(MoyenPaiement.CASH));
      assertThatThrownBy(
              () -> service.modifierReglages(gestionnaire.getKeycloakId(), tontine.getId(), autres))
          .satisfies(
              e ->
                  assertThat(((CustomException) e).getCode())
                      .isEqualTo(ErrorCode.MOYENS_NON_MODIFIABLES));

      when(membreRepository.findByTontine_IdAndStatutAndDeletedAtIsNull(
              tontine.getId(), MembreStatut.ACTIF))
          .thenReturn(
              List.of(
                  Fixtures.membre(tontine, Fixtures.user("M1"), 1),
                  Fixtures.membre(tontine, Fixtures.user("M2"), 2)));
      ModifierReglagesRequest numero = new ModifierReglagesRequest();
      numero.setMoyensPaiement(List.of(MoyenPaiement.WAVE, MoyenPaiement.CASH));
      numero.setNumeroWave("221770000004");

      service.modifierReglages(gestionnaire.getKeycloakId(), tontine.getId(), numero);

      assertThat(tontine.getNumeroWave()).isEqualTo("221770000004");
      verify(notificationService, times(2))
          .notify(
              any(),
              eq(NotificationType.NUMERO_PAIEMENT_MODIFIE),
              anyString(),
              contains("Wave : 221770000004"),
              eq(tontine.getId()));

      // Même numéro : rien ne change, personne n'est prévenu à nouveau
      service.modifierReglages(gestionnaire.getKeycloakId(), tontine.getId(), numero);
      verify(notificationService, times(2))
          .notify(any(), eq(NotificationType.NUMERO_PAIEMENT_MODIFIE), any(), any(), any());
    }
  }

  @Nested
  @DisplayName("B46 : date de début passée")
  class DateDebutPassee {

    private static final LocalDate AUJOURDHUI = LocalDate.of(2025, 12, 1);

    private void refuse(org.assertj.core.api.ThrowableAssert.ThrowingCallable appel) {
      assertThatThrownBy(appel)
          .isInstanceOf(BadRequestException.class)
          .satisfies(
              e ->
                  assertThat(((CustomException) e).getCode())
                      .isEqualTo(ErrorCode.DATE_DEBUT_PASSEE));
    }

    @Test
    @DisplayName("création avec une date passée → DATE_DEBUT_PASSEE, rien d'enregistré")
    void creation() {
      CreateTontineRequest r = rotative();
      r.setDateDebut(AUJOURDHUI.minusDays(1));
      refuse(() -> service.createTontine(gestionnaire.getKeycloakId(), r));
      verify(tontineRepository, never()).save(any());
    }

    @Test
    @DisplayName("création aujourd'hui : acceptée")
    void creationAujourdhui() throws Exception {
      CreateTontineRequest r = rotative();
      r.setDateDebut(AUJOURDHUI);
      assertThat(service.createTontine(gestionnaire.getKeycloakId(), r).getDateDebut())
          .isEqualTo(AUJOURDHUI);
    }

    @Test
    @DisplayName("modification en BROUILLON vers une date passée → DATE_DEBUT_PASSEE")
    void modification() {
      UpdateTontineRequest maj = new UpdateTontineRequest();
      maj.setDateDebut(AUJOURDHUI.minusDays(20));
      refuse(() -> service.updateTontine(gestionnaire.getKeycloakId(), tontine.getId(), maj));
      assertThat(tontine.getDateDebut()).isEqualTo(LocalDate.now());
    }

    @Test
    @DisplayName("activation tardive (événementielle, date devenue passée) → refusée, aucun tour")
    void activationTardiveEvenementielle() {
      tontine.setTontineType(TontineType.EVENEMENTIELLE);
      tontine.setDateDebut(AUJOURDHUI.minusDays(2));
      tontine.setDateEcheance(AUJOURDHUI.plusDays(30));
      refuse(() -> service.activateTontine(gestionnaire.getKeycloakId(), tontine.getId()));
      assertThat(cyclesCrees).isEmpty();
      assertThat(tontine.getStatut()).isEqualTo(TontineStatut.BROUILLON);
    }

    @Test
    @DisplayName("activation tardive (rotative AUTOMATIQUE) → refusée")
    void activationTardiveAutomatique() {
      tontine.setModeCycle(ModeCycle.AUTOMATIQUE);
      tontine.setDateDebut(AUJOURDHUI.minusDays(1));
      refuse(() -> service.activateTontine(gestionnaire.getKeycloakId(), tontine.getId()));
      assertThat(cyclesCrees).isEmpty();
    }

    @Test
    @DisplayName("rotative MANUEL (aucun tour généré) ou réactivation : date passée sans effet")
    void sansGeneration() throws Exception {
      tontine.setDateDebut(AUJOURDHUI.minusDays(10));
      assertThat(service.activateTontine(gestionnaire.getKeycloakId(), tontine.getId()).getStatut())
          .isEqualTo(TontineStatut.ACTIVE);

      tontine.setModeCycle(ModeCycle.AUTOMATIQUE);
      tontine.setStatut(TontineStatut.SUSPENDUE);
      when(cycleRepository.existsByTontine_IdAndNumeroCycleGreaterThanAndDeletedAtIsNull(
              tontine.getId(), 0))
          .thenReturn(true);
      assertThat(service.activateTontine(gestionnaire.getKeycloakId(), tontine.getId()).getStatut())
          .isEqualTo(TontineStatut.ACTIVE);
    }
  }

  @Nested
  @DisplayName("B42 : règle de retrait anticipé")
  class RegleDeRetrait {

    private ModifierReglagesRequest regle(RegleRetrait regle) {
      ModifierReglagesRequest r = new ModifierReglagesRequest();
      r.setRegleRetrait(regle);
      return r;
    }

    @Test
    @DisplayName("création : LIBRE pour une événementielle, INTERDIT pour une rotative")
    void creation() throws Exception {
      assertThat(
              service
                  .createTontine(gestionnaire.getKeycloakId(), requeteEvenementielle())
                  .getRegleRetrait())
          .isEqualTo(RegleRetrait.LIBRE);
      assertThat(service.createTontine(gestionnaire.getKeycloakId(), rotative()).getRegleRetrait())
          .isEqualTo(RegleRetrait.INTERDIT);
    }

    @Test
    @DisplayName("B54 : règle choisie à la création (événementielle) ; ignorée en rotative")
    void choisieALaCreation() throws Exception {
      CreateTontineRequest evt = requeteEvenementielle();
      evt.setRegleRetrait(RegleRetrait.INTERDIT);
      assertThat(service.createTontine(gestionnaire.getKeycloakId(), evt).getRegleRetrait())
          .isEqualTo(RegleRetrait.INTERDIT);
      CreateTontineRequest rot = rotative();
      rot.setRegleRetrait(RegleRetrait.LIBRE);
      assertThat(service.createTontine(gestionnaire.getKeycloakId(), rot).getRegleRetrait())
          .isEqualTo(RegleRetrait.INTERDIT);
    }

    @Test
    @DisplayName(
        "B54 : modifiable et auditée en BROUILLON ; figée ensuite (REGLE_RETRAIT_NON_MODIFIABLE),"
            + " même valeur acceptée")
    void modification() throws Exception {
      tontine.setTontineType(TontineType.EVENEMENTIELLE);
      tontine.setStatut(TontineStatut.BROUILLON);
      tontine.setRegleRetrait(RegleRetrait.INTERDIT);

      TontineResponse r =
          service.modifierReglages(
              gestionnaire.getKeycloakId(), tontine.getId(), regle(RegleRetrait.LIBRE));

      assertThat(r.getRegleRetrait()).isEqualTo(RegleRetrait.LIBRE);
      verify(auditService)
          .log(gestionnaire, "tontines", tontine.getId(), "regleRetrait", "INTERDIT", "LIBRE");

      tontine.setStatut(TontineStatut.ACTIVE);
      assertThatThrownBy(
              () ->
                  service.modifierReglages(
                      gestionnaire.getKeycloakId(), tontine.getId(), regle(RegleRetrait.INTERDIT)))
          .satisfies(
              e ->
                  assertThat(((CustomException) e).getCode())
                      .isEqualTo(ErrorCode.REGLE_RETRAIT_NON_MODIFIABLE));
      assertThat(
              service
                  .modifierReglages(
                      gestionnaire.getKeycloakId(), tontine.getId(), regle(RegleRetrait.LIBRE))
                  .getRegleRetrait())
          .isEqualTo(RegleRetrait.LIBRE);
    }

    @Test
    @DisplayName(
        "rotative → RETRAIT_NON_DISPONIBLE ; option de remise sur une événementielle → 400")
    void refus() {
      tontine.setStatut(TontineStatut.ACTIVE);
      assertThatThrownBy(
              () ->
                  service.modifierReglages(
                      gestionnaire.getKeycloakId(), tontine.getId(), regle(RegleRetrait.LIBRE)))
          .satisfies(
              e ->
                  assertThat(((CustomException) e).getCode())
                      .isEqualTo(ErrorCode.RETRAIT_NON_DISPONIBLE));

      tontine.setTontineType(TontineType.EVENEMENTIELLE);
      ModifierReglagesRequest les2 = regle(RegleRetrait.LIBRE);
      les2.setModeRemise(ModeRemise.ATTENDRE);
      assertThatThrownBy(
              () -> service.modifierReglages(gestionnaire.getKeycloakId(), tontine.getId(), les2))
          .isInstanceOf(BadRequestException.class);
      assertThat(tontine.getRegleRetrait()).isNull();
    }
  }

  @Nested
  @DisplayName("visibilité de la caisse (B29)")
  class VisibiliteDeLaCaisse {

    private ModifierReglagesRequest visibilite(VisibiliteCaisse v) {
      ModifierReglagesRequest r = new ModifierReglagesRequest();
      r.setVisibiliteCaisse(v);
      return r;
    }

    @Test
    @DisplayName("création : MEMBRES par défaut, choix du gestionnaire respecté")
    void creation() throws Exception {
      assertThat(
              service.createTontine(gestionnaire.getKeycloakId(), rotative()).getVisibiliteCaisse())
          .isEqualTo(VisibiliteCaisse.MEMBRES);
      CreateTontineRequest reservee = rotative();
      reservee.setVisibiliteCaisse(VisibiliteCaisse.GESTIONNAIRE);
      assertThat(
              service.createTontine(gestionnaire.getKeycloakId(), reservee).getVisibiliteCaisse())
          .isEqualTo(VisibiliteCaisse.GESTIONNAIRE);
    }

    @Test
    @DisplayName("BROUILLON : libre dans les deux sens, auditée, personne n'est prévenu")
    void brouillon() throws Exception {
      tontine.setVisibiliteCaisse(VisibiliteCaisse.MEMBRES);
      service.modifierReglages(
          gestionnaire.getKeycloakId(), tontine.getId(), visibilite(VisibiliteCaisse.GESTIONNAIRE));
      assertThat(tontine.getVisibiliteCaisse()).isEqualTo(VisibiliteCaisse.GESTIONNAIRE);
      service.modifierReglages(
          gestionnaire.getKeycloakId(), tontine.getId(), visibilite(VisibiliteCaisse.MEMBRES));
      assertThat(tontine.getVisibiliteCaisse()).isEqualTo(VisibiliteCaisse.MEMBRES);
      verify(auditService)
          .log(
              gestionnaire,
              "tontines",
              tontine.getId(),
              "visibiliteCaisse",
              "MEMBRES",
              "GESTIONNAIRE");
      verify(notificationService, never())
          .notify(any(), eq(NotificationType.CAISSE_OUVERTE), any(), any(), any());
    }

    @Test
    @DisplayName(
        "en cours : GESTIONNAIRE → MEMBRES, membres prévenus (in-app), pas le gestionnaire ;"
            + " même valeur : rien")
    void ouverture() throws Exception {
      tontine.setStatut(TontineStatut.ACTIVE);
      tontine.setVisibiliteCaisse(null); // tontine antérieure : GESTIONNAIRE
      when(membreRepository.findByTontine_IdAndDeletedAtIsNullOrderByOrdreJackpotAscCreatedAtAsc(
              tontine.getId()))
          .thenReturn(
              List.of(
                  Fixtures.membre(tontine, Fixtures.user("M1"), 1),
                  Fixtures.membre(tontine, gestionnaire, 2),
                  Fixtures.membre(tontine, Fixtures.user("M3"), 3)));

      TontineResponse r =
          service.modifierReglages(
              gestionnaire.getKeycloakId(), tontine.getId(), visibilite(VisibiliteCaisse.MEMBRES));

      assertThat(r.getVisibiliteCaisse()).isEqualTo(VisibiliteCaisse.MEMBRES);
      verify(notificationService, times(2))
          .notify(
              any(),
              eq(NotificationType.CAISSE_OUVERTE),
              anyString(),
              anyString(),
              eq(tontine.getId()));
      verify(notificationService, never())
          .notify(
              eq(gestionnaire.getId()), eq(NotificationType.CAISSE_OUVERTE), any(), any(), any());
      verify(auditService)
          .log(
              gestionnaire,
              "tontines",
              tontine.getId(),
              "visibiliteCaisse",
              "GESTIONNAIRE",
              "MEMBRES");

      service.modifierReglages(
          gestionnaire.getKeycloakId(), tontine.getId(), visibilite(VisibiliteCaisse.MEMBRES));
      verify(notificationService, times(2))
          .notify(any(), eq(NotificationType.CAISSE_OUVERTE), any(), any(), any());
    }

    @Test
    @DisplayName("en cours : MEMBRES → GESTIONNAIRE refusé (VISIBILITE_CAISSE_NON_MODIFIABLE)")
    void fermetureRefusee() {
      tontine.setStatut(TontineStatut.SUSPENDUE);
      tontine.setVisibiliteCaisse(VisibiliteCaisse.MEMBRES);
      assertThatThrownBy(
              () ->
                  service.modifierReglages(
                      gestionnaire.getKeycloakId(),
                      tontine.getId(),
                      visibilite(VisibiliteCaisse.GESTIONNAIRE)))
          .isInstanceOf(BadRequestException.class)
          .satisfies(
              e ->
                  assertThat(((CustomException) e).getCode())
                      .isEqualTo(ErrorCode.VISIBILITE_CAISSE_NON_MODIFIABLE));
      assertThat(tontine.getVisibiliteCaisse()).isEqualTo(VisibiliteCaisse.MEMBRES);
    }

    @Test
    @DisplayName(
        "tontine terminée : la caisse s'ouvre encore ; les autres réglages restent refusés")
    void terminee() throws Exception {
      tontine.setStatut(TontineStatut.TERMINEE);
      tontine.setVisibiliteCaisse(VisibiliteCaisse.GESTIONNAIRE);

      service.modifierReglages(
          gestionnaire.getKeycloakId(), tontine.getId(), visibilite(VisibiliteCaisse.MEMBRES));
      assertThat(tontine.getVisibiliteCaisse()).isEqualTo(VisibiliteCaisse.MEMBRES);

      ModifierReglagesRequest autre = visibilite(null);
      autre.setOuvertureTours(OuvertureTours.A_LA_DATE);
      assertThatThrownBy(
              () -> service.modifierReglages(gestionnaire.getKeycloakId(), tontine.getId(), autre))
          .isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName("réglage autre que la visibilité : chaque champ compte")
    void autresReglages() {
      assertThat(visibilite(VisibiliteCaisse.MEMBRES).contientAutreQueVisibiliteCaisse()).isFalse();
      ModifierReglagesRequest r = new ModifierReglagesRequest();
      r.setModeRemise(ModeRemise.DISPONIBLE);
      assertThat(r.contientAutreQueVisibiliteCaisse()).isTrue();
      r = new ModifierReglagesRequest();
      r.setRegleRetrait(RegleRetrait.LIBRE);
      assertThat(r.contientAutreQueVisibiliteCaisse()).isTrue();
      r = new ModifierReglagesRequest();
      r.setRemiseAutomatique(true);
      assertThat(r.contientAutreQueVisibiliteCaisse()).isTrue();
      r = new ModifierReglagesRequest();
      r.setMoyensPaiement(List.of(MoyenPaiement.CASH));
      assertThat(r.contientAutreQueVisibiliteCaisse()).isTrue();
      r = new ModifierReglagesRequest();
      r.setMoyensRemise(List.of(MoyenPaiement.CASH));
      assertThat(r.contientAutreQueVisibiliteCaisse()).isTrue();
      r = new ModifierReglagesRequest();
      r.setNumeroWave("221770000001");
      assertThat(r.contientAutreQueVisibiliteCaisse()).isTrue();
      r = new ModifierReglagesRequest();
      r.setNumeroOrangeMoney("221770000002");
      assertThat(r.contientAutreQueVisibiliteCaisse()).isTrue();
    }
  }
}
