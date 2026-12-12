package com.africa.dinthialma_backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.africa.dinthialma_backend.auth.entity.User;
import com.africa.dinthialma_backend.auth.repository.UserRepository;
import com.africa.dinthialma_backend.common.exception.BadRequestException;
import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.common.exception.ErrorCode;
import com.africa.dinthialma_backend.common.exception.ForbiddenException;
import com.africa.dinthialma_backend.common.exception.NotFoundException;
import com.africa.dinthialma_backend.common.util.FichierExport;
import com.africa.dinthialma_backend.contribution.codeList.CotisationStatut;
import com.africa.dinthialma_backend.contribution.dto.CotisationResponse;
import com.africa.dinthialma_backend.contribution.dto.EtatTour;
import com.africa.dinthialma_backend.contribution.entity.Cotisation;
import com.africa.dinthialma_backend.contribution.mapper.CotisationMapper;
import com.africa.dinthialma_backend.contribution.repository.CotisationRepository;
import com.africa.dinthialma_backend.contribution.service.interfaces.CotisationService;
import com.africa.dinthialma_backend.contribution.service.interfaces.SuiviTourService;
import com.africa.dinthialma_backend.epargne.codeList.NatureRetrait;
import com.africa.dinthialma_backend.epargne.codeList.StatutRetrait;
import com.africa.dinthialma_backend.epargne.entity.RetraitEpargne;
import com.africa.dinthialma_backend.epargne.repository.RetraitEpargneRepository;
import com.africa.dinthialma_backend.jackpot.service.interfaces.PrioriteJackpotService;
import com.africa.dinthialma_backend.me.codeList.ModeActivite;
import com.africa.dinthialma_backend.me.codeList.StatutCotisationDue;
import com.africa.dinthialma_backend.me.codeList.TypeActivite;
import com.africa.dinthialma_backend.me.dto.ActiviteResponse;
import com.africa.dinthialma_backend.me.dto.MeSummaryResponse;
import com.africa.dinthialma_backend.me.dto.MesJackpotsResponse;
import com.africa.dinthialma_backend.me.dto.ValidationGroupeeRequest;
import com.africa.dinthialma_backend.me.dto.ValidationGroupeeResponse;
import com.africa.dinthialma_backend.me.mapper.ActiviteMapper;
import com.africa.dinthialma_backend.me.repository.ActiviteRepository;
import com.africa.dinthialma_backend.me.service.impl.MeServiceImpl;
import com.africa.dinthialma_backend.member.codeList.MembreStatut;
import com.africa.dinthialma_backend.member.entity.TontineMembre;
import com.africa.dinthialma_backend.member.repository.TontineMembreRepository;
import com.africa.dinthialma_backend.paiement.codeList.MoyenPaiement;
import com.africa.dinthialma_backend.paiement.service.interfaces.FraisPaiementService;
import com.africa.dinthialma_backend.support.Fixtures;
import com.africa.dinthialma_backend.tontine.codeList.CycleStatut;
import com.africa.dinthialma_backend.tontine.codeList.TontineStatut;
import com.africa.dinthialma_backend.tontine.codeList.TontineType;
import com.africa.dinthialma_backend.tontine.entity.CycleGagnant;
import com.africa.dinthialma_backend.tontine.entity.CycleTontine;
import com.africa.dinthialma_backend.tontine.entity.DistributionEvenementielle;
import com.africa.dinthialma_backend.tontine.entity.EcheanceCycle;
import com.africa.dinthialma_backend.tontine.entity.Tontine;
import com.africa.dinthialma_backend.tontine.repository.CycleGagnantRepository;
import com.africa.dinthialma_backend.tontine.repository.CycleTontineRepository;
import com.africa.dinthialma_backend.tontine.repository.DistributionEvenementielleRepository;
import com.africa.dinthialma_backend.tontine.repository.EcheanceCycleRepository;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
@DisplayName("MeServiceImpl")
class MeServiceImplTest {

  @Mock private UserRepository userRepository;
  @Spy private CotisationMapper cotisationMapper = Mappers.getMapper(CotisationMapper.class);
  @Spy private ActiviteMapper activiteMapper = Mappers.getMapper(ActiviteMapper.class);
  @Mock private CotisationRepository cotisationRepository;
  @Mock private TontineMembreRepository membreRepository;
  @Mock private CycleTontineRepository cycleRepository;
  @Mock private CycleGagnantRepository gagnantRepository;
  @Mock private CotisationService cotisationService;
  @Mock private ActiviteRepository activiteRepository;
  @Mock private DistributionEvenementielleRepository distributionRepository;
  @Mock private PrioriteJackpotService prioriteService;
  @Mock private SuiviTourService suiviTour;
  @Mock private EcheanceCycleRepository echeanceRepository;
  @Mock private RetraitEpargneRepository retraitRepository;
  @Mock private FraisPaiementService fraisPaiementService;
  @InjectMocks private MeServiceImpl service;

  private User moi;
  private User gestionnaire;
  private String kc;

  @BeforeEach
  void setUp() {
    moi = Fixtures.user("Awa");
    gestionnaire = Fixtures.user("Gestionnaire");
    kc = moi.getKeycloakId();
    lenient()
        .when(suiviTour.etat(any()))
        .thenReturn(new EtatTour(0, 1, null, false, null, null, 0, 0));
    lenient().when(userRepository.findByKeycloakId(kc)).thenReturn(Optional.of(moi));
  }

  private void mesAdhesions(TontineMembre... membres) {
    when(membreRepository
            .findByUser_IdAndDeletedAtIsNullAndTontine_DeletedAtIsNullOrderByCreatedAtDesc(
                moi.getId()))
        .thenReturn(List.of(membres));
  }

  @Nested
  @DisplayName("résumé « Je cotise »")
  class Resume {

    @Test
    @DisplayName("aucune adhésion : totaux à zéro, jackpots reçus repris")
    void vide() throws Exception {
      mesAdhesions();
      when(gagnantRepository.sumMontantRecuByUserId(moi.getId()))
          .thenReturn(new BigDecimal("5000"));

      MeSummaryResponse r = service.getSummary(kc);

      assertThat(r.getTontines()).isEmpty();
      assertThat(r.getTotalCotiseValide()).isEqualByComparingTo("0");
      assertThat(r.getTotalJackpotsRecus()).isEqualByComparingTo("5000");
      assertThat(r.getNombreCotisationsDues()).isZero();
    }

    @Test
    @DisplayName(
        "B58, moyens de paiement : moyens, numéros du gestionnaire et somme à envoyer ; absente"
            + " pour un montant libre")
    void moyensDePaiement() throws Exception {
      gestionnaire.setPhone("221770000099");
      Tontine fixe = Fixtures.tontine(gestionnaire);
      fixe.setMoyensPaiement(List.of(MoyenPaiement.CASH, MoyenPaiement.ORANGE_MONEY));
      fixe.setMoyensRemise(List.of(MoyenPaiement.WAVE));
      fixe.setNumeroOrangeMoney("221780000001");
      Tontine libre = Fixtures.tontine(gestionnaire);
      libre.setMontantLibre(true);
      mesAdhesions(Fixtures.membre(fixe, moi, 1), Fixtures.membre(libre, moi, 1));
      when(gagnantRepository.sumMontantRecuByUserId(moi.getId())).thenReturn(BigDecimal.ZERO);
      Map<MoyenPaiement, BigDecimal> aEnvoyer =
          Map.of(
              MoyenPaiement.CASH, new BigDecimal("1000"),
              MoyenPaiement.ORANGE_MONEY, new BigDecimal("1008"));
      when(fraisPaiementService.montantsAEnvoyer(
              fixe.getMontant(), List.of(MoyenPaiement.CASH, MoyenPaiement.ORANGE_MONEY)))
          .thenReturn(aEnvoyer);

      MeSummaryResponse r = service.getSummary(kc);

      MeSummaryResponse.TontineCotisant f = r.getTontines().get(0);
      assertThat(f.getMoyensPaiement())
          .containsExactly(MoyenPaiement.CASH, MoyenPaiement.ORANGE_MONEY);
      assertThat(f.getMoyensRemise()).containsExactly(MoyenPaiement.WAVE);
      assertThat(f.getNumeroWave()).isNull();
      assertThat(f.getNumeroOrangeMoney()).isEqualTo("221780000001");
      assertThat(f.getMontantAEnvoyer()).isEqualTo(aEnvoyer);
      MeSummaryResponse.TontineCotisant l = r.getTontines().get(1);
      assertThat(l.getMoyensPaiement()).containsExactly(MoyenPaiement.values());
      assertThat(l.getNumeroWave()).isEqualTo("221770000099");
      assertThat(l.getMontantAEnvoyer()).isNull();
    }

    @Test
    @DisplayName(
        "B33, échéances à régulariser : tours remis impayés depuis mon adhésion ; rien si je ne"
            + " suis plus ACTIF")
    void echeancesARegulariser() throws Exception {
      Tontine t = Fixtures.tontine(gestionnaire);
      Tontine autre = Fixtures.tontine(gestionnaire);
      TontineMembre actif = Fixtures.membre(t, moi, 1);
      actif.setDateAdhesion(LocalDate.now().minusDays(10));
      TontineMembre suspendu = Fixtures.membre(autre, moi, 1);
      suspendu.setStatut(MembreStatut.SUSPENDU);
      mesAdhesions(actif, suspendu);
      when(gagnantRepository.sumMontantRecuByUserId(moi.getId())).thenReturn(BigDecimal.ZERO);
      CycleTontine remis = Fixtures.cycle(t, 2, CycleStatut.TERMINE);
      EcheanceCycle avantAdhesion =
          EcheanceCycle.builder()
              .id(UUID.randomUUID())
              .cycle(remis)
              .numero(1)
              .dateDebut(LocalDate.now().minusDays(30))
              .echeanceAt(LocalDate.now().minusDays(20).atTime(23, 59))
              .build();
      EcheanceCycle due =
          EcheanceCycle.builder()
              .id(UUID.randomUUID())
              .cycle(remis)
              .numero(2)
              .dateDebut(LocalDate.now().minusDays(9))
              .echeanceAt(LocalDate.now().minusDays(3).atTime(23, 59))
              .build();
      when(echeanceRepository.findARegulariserByMembreIds(anyList()))
          .thenReturn(
              List.of(
                  new Object[] {avantAdhesion, remis, actif.getId()},
                  new Object[] {due, remis, actif.getId()},
                  new Object[] {due, remis, suspendu.getId()}));

      MeSummaryResponse r = service.getSummary(kc);

      assertThat(r.getTontines().get(0).getEcheancesARegulariser())
          .singleElement()
          .satisfies(
              e -> {
                assertThat(e.getCycleId()).isEqualTo(remis.getId());
                assertThat(e.getNumeroCycle()).isEqualTo(2);
                assertThat(e.getEcheanceId()).isEqualTo(due.getId());
                assertThat(e.getNumeroEcheance()).isEqualTo(2);
                assertThat(e.getMontant()).isEqualByComparingTo("1000");
              });
      assertThat(r.getTontines().get(1).getEcheancesARegulariser()).isEmpty();
    }

    @Test
    @DisplayName(
        "par tontine : totaux, tours, tour en cours, cotisation due et gestionnaire ; agrégats globaux")
    void complet() throws Exception {
      Tontine aPayer = Fixtures.tontine(gestionnaire);
      Tontine payee = Fixtures.tontine(gestionnaire);
      Tontine refusee = Fixtures.tontine(gestionnaire);
      Tontine sansTour = Fixtures.tontine(gestionnaire);
      TontineMembre m1 = Fixtures.membre(aPayer, moi, 1);
      TontineMembre m2 = Fixtures.membre(payee, moi, 1);
      TontineMembre m3 = Fixtures.membre(refusee, moi, 1);
      TontineMembre m4 = Fixtures.membre(sansTour, moi, 1);
      mesAdhesions(m1, m2, m3, m4);
      CycleTontine c1 = Fixtures.cycle(aPayer, 2, CycleStatut.EN_COURS);
      CycleTontine c2 = Fixtures.cycle(payee, 1, CycleStatut.EN_COURS);
      CycleTontine c3 = Fixtures.cycle(refusee, 1, CycleStatut.EN_COURS);
      when(gagnantRepository.sumMontantRecuByUserId(moi.getId())).thenReturn(BigDecimal.ZERO);
      when(cotisationRepository.countAndSumByMembreAndStatut(anyList()))
          .thenReturn(
              List.of(
                  new Object[] {m1.getId(), CotisationStatut.VALIDE, 1L, new BigDecimal("1000")},
                  new Object[] {m2.getId(), CotisationStatut.VALIDE, 2L, new BigDecimal("2000")},
                  new Object[] {
                    m2.getId(), CotisationStatut.EN_ATTENTE, 1L, new BigDecimal("1000")
                  }));
      when(cycleRepository.countByTontineIds(anyList()))
          .thenReturn(List.<Object[]>of(new Object[] {aPayer.getId(), 5L}));
      when(gagnantRepository.sumAndCountByMembreIds(anyList()))
          .thenReturn(List.<Object[]>of(new Object[] {m2.getId(), new BigDecimal("9000"), 2L}));
      when(cycleRepository.findByTontine_IdInAndStatutAndDeletedAtIsNull(
              anyList(), eq(CycleStatut.EN_COURS)))
          .thenReturn(List.of(c1, c2, c3));
      when(suiviTour.toursPayes(anyList(), anyList())).thenReturn(Map.of(m1.getId(), 1L));
      when(suiviTour.etat(c1))
          .thenReturn(new EtatTour(10, 4, new BigDecimal("40000"), true, null, 2, 0, 0));
      Cotisation valide = Fixtures.cotisation(m2, c2, CotisationStatut.VALIDE);
      Cotisation refus = Fixtures.cotisation(m3, c3, CotisationStatut.REFUSE);
      refus.setMotifRefus("Montant erroné");
      when(cotisationRepository.findByCycle_IdInAndMembre_IdInAndDeletedAtIsNull(
              anyList(), anyList()))
          .thenReturn(List.of(valide, refus));

      MeSummaryResponse r = service.getSummary(kc);

      assertThat(r.getTotalCotiseValide()).isEqualByComparingTo("3000");
      assertThat(r.getTotalEnAttente()).isEqualByComparingTo("1000");
      assertThat(r.getNombreCotisationsDues()).isEqualTo(2);
      assertThat(r.getMontantDu()).isEqualByComparingTo("2000");

      MeSummaryResponse.TontineCotisant l1 = r.getTontines().get(0);
      assertThat(l1.getTotalJackpotsRecus()).isEqualByComparingTo("0");
      assertThat(l1.getNombreJackpotsRecus()).isZero();
      assertThat(r.getTontines().get(1).getTotalJackpotsRecus()).isEqualByComparingTo("9000");
      assertThat(r.getTontines().get(1).getNombreJackpotsRecus()).isEqualTo(2);
      assertThat(l1.getToursPayes()).isEqualTo(1);
      assertThat(l1.getToursTotal()).isEqualTo(5);
      assertThat(l1.getCycleEnCours().getNumeroCycle()).isEqualTo(2);
      assertThat(l1.getCycleEnCours().getNombreEcheances()).isEqualTo(4);
      assertThat(l1.getCycleEnCours().getMontantJackpotPrevu()).isEqualByComparingTo("40000");
      assertThat(l1.getCycleEnCours().isTousPayes()).isTrue();
      assertThat(r.getTontines().get(1).getToursPayes()).isZero();
      assertThat(l1.getCotisationDue().getStatut()).isEqualTo(StatutCotisationDue.A_PAYER);
      assertThat(l1.getCotisationDue().getMontant()).isEqualByComparingTo("1000");
      assertThat(l1.getGestionnaire().getId()).isEqualTo(gestionnaire.getId());

      assertThat(r.getTontines().get(1).getCotisationDue().getStatut())
          .isEqualTo(StatutCotisationDue.VALIDE);
      assertThat(r.getTontines().get(1).getCotisationDue().getCotisationId())
          .isEqualTo(valide.getId());
      MeSummaryResponse.CotisationDue dueRefusee = r.getTontines().get(2).getCotisationDue();
      assertThat(dueRefusee.getStatut()).isEqualTo(StatutCotisationDue.A_PAYER);
      assertThat(dueRefusee.getMotifDernierRefus()).isEqualTo("Montant erroné");
      assertThat(r.getTontines().get(3).getCycleEnCours()).isNull();
      assertThat(r.getTontines().get(3).getCotisationDue()).isNull();
      assertThat(r.getTontines().get(3).getToursTotal()).isZero();
    }

    @Test
    @DisplayName(
        "cotisation EN_ATTENTE -> due EN_ATTENTE ; membre suspendu ou tontine suspendue -> aucune due")
    void casParticuliers() throws Exception {
      Tontine t1 = Fixtures.tontine(gestionnaire);
      Tontine t2 = Fixtures.tontine(gestionnaire);
      t2.setStatut(TontineStatut.SUSPENDUE);
      Tontine t3 = Fixtures.tontine(gestionnaire);
      TontineMembre m1 = Fixtures.membre(t1, moi, 1);
      TontineMembre m2 = Fixtures.membre(t2, moi, 1);
      TontineMembre m3 = Fixtures.membre(t3, moi, 1);
      m3.setStatut(MembreStatut.SUSPENDU);
      mesAdhesions(m1, m2, m3);
      CycleTontine c1 = Fixtures.cycle(t1, 1, CycleStatut.EN_COURS);
      when(cycleRepository.findByTontine_IdInAndStatutAndDeletedAtIsNull(
              anyList(), eq(CycleStatut.EN_COURS)))
          .thenReturn(
              List.of(
                  c1,
                  Fixtures.cycle(t2, 1, CycleStatut.EN_COURS),
                  Fixtures.cycle(t3, 1, CycleStatut.EN_COURS)));
      when(cotisationRepository.findByCycle_IdInAndMembre_IdInAndDeletedAtIsNull(
              anyList(), anyList()))
          .thenReturn(List.of(Fixtures.cotisation(m1, c1, CotisationStatut.EN_ATTENTE)));

      MeSummaryResponse r = service.getSummary(kc);

      assertThat(r.getTontines().get(0).getCotisationDue().getStatut())
          .isEqualTo(StatutCotisationDue.EN_ATTENTE);
      assertThat(r.getTontines().get(1).getCotisationDue()).isNull();
      assertThat(r.getTontines().get(2).getCotisationDue()).isNull();
      assertThat(r.getNombreCotisationsDues()).isZero();
    }

    @Test
    @DisplayName(
        "B33 lot 3 : plusieurs tours ouverts -> le tour en cours est le plus récent, quel que"
            + " soit l'ordre de lecture")
    void plusieursToursOuverts() throws Exception {
      Tontine t = Fixtures.tontine(gestionnaire);
      mesAdhesions(Fixtures.membre(t, moi, 1));
      CycleTontine ancien = Fixtures.cycle(t, 1, CycleStatut.EN_COURS);
      CycleTontine recent = Fixtures.cycle(t, 2, CycleStatut.EN_COURS);
      CycleTontine autre = Fixtures.cycle(t, 1, CycleStatut.EN_COURS);
      when(cycleRepository.findByTontine_IdInAndStatutAndDeletedAtIsNull(
              anyList(), eq(CycleStatut.EN_COURS)))
          .thenReturn(List.of(ancien, recent, autre));

      MeSummaryResponse r = service.getSummary(kc);

      assertThat(r.getTontines().get(0).getCycleEnCours().getCycleId()).isEqualTo(recent.getId());
    }

    @Test
    @DisplayName("B32 : due sur l'échéance courante, échéances échues impayées comptées")
    void parEcheance() throws Exception {
      Tontine t = Fixtures.tontine(gestionnaire);
      TontineMembre m = Fixtures.membre(t, moi, 1);
      mesAdhesions(m);
      CycleTontine c = Fixtures.cycle(t, 1, CycleStatut.EN_COURS);
      LocalDate j = LocalDate.now();
      EcheanceCycle passee = echeance(c, 1, j.minusDays(14), j.minusDays(8));
      EcheanceCycle courante = echeance(c, 2, j.minusDays(7), j.plusDays(2));
      echeance(c, 3, j.plusDays(3), j.plusDays(9));
      when(cycleRepository.findByTontine_IdInAndStatutAndDeletedAtIsNull(
              anyList(), eq(CycleStatut.EN_COURS)))
          .thenReturn(List.of(c));
      Cotisation refuseeSurPassee = Fixtures.cotisation(m, c, CotisationStatut.REFUSE);
      refuseeSurPassee.setEcheance(passee);
      Cotisation declaree = Fixtures.cotisation(m, c, CotisationStatut.EN_ATTENTE);
      declaree.setEcheance(courante);
      when(cotisationRepository.findByCycle_IdInAndMembre_IdInAndDeletedAtIsNull(
              anyList(), anyList()))
          .thenReturn(List.of(refuseeSurPassee, declaree));

      MeSummaryResponse.CotisationDue due =
          service.getSummary(kc).getTontines().get(0).getCotisationDue();

      assertThat(due.getStatut()).isEqualTo(StatutCotisationDue.EN_ATTENTE);
      assertThat(due.getCotisationId()).isEqualTo(declaree.getId());
      assertThat(due.getEcheanceId()).isEqualTo(courante.getId());
      assertThat(due.getNumeroEcheance()).isEqualTo(2);
      assertThat(due.getNombreEcheances()).isEqualTo(3);
      assertThat(due.getDateLimite()).isEqualTo(j.plusDays(2));
      assertThat(due.getEcheanceAt()).isNotNull();
      // échéance 1 échue avec seulement un refus : à régulariser
      assertThat(due.getEcheancesEnRetard()).isEqualTo(1);
    }

    private EcheanceCycle echeance(CycleTontine c, int numero, LocalDate debut, LocalDate fin) {
      EcheanceCycle e =
          EcheanceCycle.builder()
              .id(UUID.randomUUID())
              .cycle(c)
              .numero(numero)
              .dateDebut(debut)
              .echeanceAt(fin.atTime(23, 59))
              .build();
      c.getEcheances().add(e);
      return e;
    }

    @Test
    @DisplayName("utilisateur inconnu -> 404")
    void inconnu() {
      when(userRepository.findByKeycloakId("x")).thenReturn(Optional.empty());
      assertThatThrownBy(() -> service.getSummary("x")).isInstanceOf(NotFoundException.class);
    }
  }

  @Nested
  @DisplayName("distribution finale événementielle (V034)")
  class DistributionFinale {

    @Test
    @DisplayName("résumé : distribution comptée comme reçu de la tontine et dans le total global")
    void resume() throws Exception {
      Tontine evt = Fixtures.tontine(gestionnaire);
      evt.setTontineType(TontineType.EVENEMENTIELLE);
      Tontine rotative = Fixtures.tontine(gestionnaire);
      TontineMembre mEvt = Fixtures.membre(evt, moi, 1);
      TontineMembre mRot = Fixtures.membre(rotative, moi, 1);
      mesAdhesions(mEvt, mRot);
      when(gagnantRepository.sumMontantRecuByUserId(moi.getId()))
          .thenReturn(new BigDecimal("4000"));
      when(distributionRepository.sumMontantNetByUserId(moi.getId()))
          .thenReturn(new BigDecimal("1725"));
      when(gagnantRepository.sumAndCountByMembreIds(anyList()))
          .thenReturn(List.<Object[]>of(new Object[] {mRot.getId(), new BigDecimal("4000"), 1L}));
      when(distributionRepository.sumAndCountByMembreIds(anyList()))
          .thenReturn(List.<Object[]>of(new Object[] {mEvt.getId(), new BigDecimal("1725"), 1L}));

      MeSummaryResponse r = service.getSummary(kc);

      assertThat(r.getTotalJackpotsRecus()).isEqualByComparingTo("5725");
      assertThat(r.getTontines().get(0).getTotalJackpotsRecus()).isEqualByComparingTo("1725");
      assertThat(r.getTontines().get(0).getNombreJackpotsRecus()).isEqualTo(1);
      assertThat(r.getTontines().get(1).getTotalJackpotsRecus()).isEqualByComparingTo("4000");
    }

    @Test
    @DisplayName(
        "résumé : jackpot et distribution sur la même adhésion additionnés ; sommes nulles -> 0")
    void fusionEtNuls() throws Exception {
      TontineMembre m = Fixtures.membre(Fixtures.tontine(gestionnaire), moi, 1);
      mesAdhesions(m);
      when(gagnantRepository.sumAndCountByMembreIds(anyList()))
          .thenReturn(List.<Object[]>of(new Object[] {m.getId(), new BigDecimal("100"), 1L}));
      when(distributionRepository.sumAndCountByMembreIds(anyList()))
          .thenReturn(List.<Object[]>of(new Object[] {m.getId(), new BigDecimal("50"), 1L}));

      MeSummaryResponse r = service.getSummary(kc);

      assertThat(r.getTotalJackpotsRecus()).isEqualByComparingTo("0");
      assertThat(r.getTontines().get(0).getTotalJackpotsRecus()).isEqualByComparingTo("150");
      assertThat(r.getTontines().get(0).getNombreJackpotsRecus()).isEqualTo(2);
    }

    @Test
    @DisplayName(
        "mes jackpots : distribution listée (nature DISTRIBUTION_FINALE), total et tri par date")
    void mesJackpots() throws Exception {
      Tontine rotative = Fixtures.tontine(gestionnaire);
      CycleTontine tour = Fixtures.cycle(rotative, 1, CycleStatut.TERMINE);
      tour.setDateRemise(LocalDate.of(2026, 1, 15));
      Tontine evt = Fixtures.tontine(gestionnaire);
      evt.setTontineType(TontineType.EVENEMENTIELLE);
      CycleTontine dernier = Fixtures.cycle(evt, 4, CycleStatut.TERMINE);
      dernier.setDateRemise(LocalDate.of(2026, 6, 30));
      when(gagnantRepository.findRecusByUserId(moi.getId()))
          .thenReturn(
              List.of(
                  CycleGagnant.builder()
                      .cycle(tour)
                      .membre(Fixtures.membre(rotative, moi, 1))
                      .montantRecu(new BigDecimal("4000"))
                      .moyenRemise(MoyenPaiement.WAVE)
                      .fraisRemise(new BigDecimal("40"))
                      .montantVerse(new BigDecimal("3960"))
                      .build()));
      when(distributionRepository.findRecuesByUserId(moi.getId()))
          .thenReturn(
              List.of(
                  DistributionEvenementielle.builder()
                      .tontine(evt)
                      .cycle(dernier)
                      .membre(Fixtures.membre(evt, moi, 1))
                      .montantCotise(new BigDecimal("2000"))
                      .montantCommission(new BigDecimal("275"))
                      .montantNet(new BigDecimal("1725"))
                      .moyenRemise(MoyenPaiement.CASH)
                      .fraisRemise(BigDecimal.ZERO)
                      .montantVerse(new BigDecimal("1725"))
                      .build()));
      mesAdhesions();

      MesJackpotsResponse r = service.getJackpots(kc);

      assertThat(r.getTotalRecu()).isEqualByComparingTo("5725");
      assertThat(r.getRecus())
          .extracting(MesJackpotsResponse.JackpotRecu::getNature)
          .containsExactly("DISTRIBUTION_FINALE", "JACKPOT");
      assertThat(r.getRecus().get(0).getMontantRecu()).isEqualByComparingTo("1725");
      assertThat(r.getRecus().get(0).getNumeroCycle()).isEqualTo(4);
      // B58 : moyen, frais et somme versée
      assertThat(r.getRecus().get(0).getMoyenRemise()).isEqualTo(MoyenPaiement.CASH);
      assertThat(r.getRecus().get(0).getMontantVerse()).isEqualByComparingTo("1725");
      assertThat(r.getRecus().get(1).getMoyenRemise()).isEqualTo(MoyenPaiement.WAVE);
      assertThat(r.getRecus().get(1).getFraisRemise()).isEqualByComparingTo("40");
      assertThat(r.getRecus().get(1).getMontantVerse()).isEqualByComparingTo("3960");
    }
  }

  @Test
  @DisplayName("file « À valider » : page des cotisations des tontines que je gère")
  @SuppressWarnings("unchecked")
  void cotisationsGerees() throws Exception {
    Tontine t = Fixtures.tontine(moi);
    TontineMembre m = Fixtures.membre(t, Fixtures.user("Fatou"), 1);
    Pageable page = PageRequest.of(0, 20);
    when(cotisationRepository.findAll(any(Specification.class), eq(page)))
        .thenReturn(
            new PageImpl<>(
                List.of(
                    Fixtures.cotisation(
                        m,
                        Fixtures.cycle(t, 1, CycleStatut.EN_COURS),
                        CotisationStatut.EN_ATTENTE))));

    List<CotisationResponse> r =
        service
            .listCotisationsGerees(kc, List.of(CotisationStatut.EN_ATTENTE), null, "fatou", page)
            .getContent();

    assertThat(r)
        .singleElement()
        .satisfies(c -> assertThat(c.getMembre().getFirstName()).isEqualTo("Fatou"));
  }

  @Nested
  @DisplayName("mes jackpots")
  class Jackpots {

    @Test
    @DisplayName("reçus : total et date de remise (repli sur la fin du tour)")
    void recus() throws Exception {
      Tontine t = Fixtures.tontine(gestionnaire);
      CycleTontine c1 = Fixtures.cycle(t, 1, CycleStatut.TERMINE);
      c1.setDateRemise(LocalDate.of(2026, 2, 1));
      CycleTontine c2 = Fixtures.cycle(t, 2, CycleStatut.TERMINE);
      TontineMembre m = Fixtures.membre(t, moi, 1);
      when(gagnantRepository.findRecusByUserId(moi.getId()))
          .thenReturn(
              List.of(
                  CycleGagnant.builder()
                      .cycle(c1)
                      .membre(m)
                      .montantRecu(new BigDecimal("4000"))
                      .build(),
                  CycleGagnant.builder().cycle(c2).membre(m).montantRecu(null).build()));
      mesAdhesions();

      MesJackpotsResponse r = service.getJackpots(kc);

      assertThat(r.getTotalRecu()).isEqualByComparingTo("4000");
      assertThat(r.getRecus())
          .extracting(MesJackpotsResponse.JackpotRecu::getDateRemise)
          .containsExactly(c2.getDateFin(), LocalDate.of(2026, 2, 1)); // plus récent d'abord
      assertThat(r.getAVenir()).isEmpty();
    }

    @Test
    @DisplayName(
        "à venir ROTATION : rang parmi les éligibles, tour et date estimés, montant estimé")
    void rotation() throws Exception {
      Tontine t = Fixtures.tontine(gestionnaire);
      t.setNombreGagnants(1);
      t.setCotisationsParTour(3);
      List<TontineMembre> actifs = new ArrayList<>();
      TontineMembre servi = Fixtures.membre(t, Fixtures.user("Servi"), 1);
      servi.setARecuJackpot(true);
      actifs.add(servi);
      actifs.add(Fixtures.membre(t, Fixtures.user("B"), 2));
      TontineMembre mien = Fixtures.membre(t, moi, 4);
      actifs.add(mien);
      actifs.add(Fixtures.membre(t, Fixtures.user("C"), 3));
      mesAdhesions(mien);
      when(gagnantRepository.findRecusByUserId(moi.getId())).thenReturn(List.of());
      when(membreRepository.findByTontine_IdAndStatutAndDeletedAtIsNull(
              t.getId(), MembreStatut.ACTIF))
          .thenReturn(actifs);
      List<CycleTontine> cycles =
          List.of(
              Fixtures.cycle(t, 1, CycleStatut.TERMINE),
              Fixtures.cycle(t, 2, CycleStatut.EN_COURS),
              Fixtures.cycle(t, 3, CycleStatut.EN_ATTENTE),
              Fixtures.cycle(t, 4, CycleStatut.EN_ATTENTE));
      when(cycleRepository.findByTontine_IdAndDeletedAtIsNullOrderByNumeroCycleAsc(t.getId()))
          .thenReturn(cycles);

      MesJackpotsResponse.JackpotAVenir a = service.getJackpots(kc).getAVenir().get(0);

      assertThat(a.getModeAttribution()).isEqualTo("ORDRE");
      assertThat(a.getPosition()).isEqualTo(3);
      assertThat(a.getNumeroCycleEstime()).isEqualTo(4);
      assertThat(a.getDateEstimee()).isEqualTo(cycles.get(3).getDateFin());
      // Tour complet (B32) : 1 000 F × 4 membres actifs × 3 cotisations par tour
      assertThat(a.getMontantEstime()).isEqualByComparingTo("12000");
    }

    @Test
    @DisplayName("ROTATION avec priorité accordée : le prioritaire passe devant, mon rang recule")
    void rotationAvecPriorite() throws Exception {
      Tontine t = Fixtures.tontine(gestionnaire);
      TontineMembre mien = Fixtures.membre(t, moi, 1);
      TontineMembre prioritaire = Fixtures.membre(t, Fixtures.user("Besoin"), 3);
      mesAdhesions(mien);
      when(gagnantRepository.findRecusByUserId(moi.getId())).thenReturn(List.of());
      when(membreRepository.findByTontine_IdAndStatutAndDeletedAtIsNull(
              t.getId(), MembreStatut.ACTIF))
          .thenReturn(List.of(mien, prioritaire));
      when(prioriteService.prioritairesEligibles(t.getId())).thenReturn(List.of(prioritaire));
      when(cycleRepository.findByTontine_IdAndDeletedAtIsNullOrderByNumeroCycleAsc(t.getId()))
          .thenReturn(
              List.of(
                  Fixtures.cycle(t, 1, CycleStatut.EN_COURS),
                  Fixtures.cycle(t, 2, CycleStatut.EN_ATTENTE)));

      MesJackpotsResponse.JackpotAVenir a = service.getJackpots(kc).getAVenir().get(0);

      assertThat(a.getPosition()).isEqualTo(2);
      assertThat(a.getNumeroCycleEstime()).isEqualTo(2);
    }

    @Test
    @DisplayName("aucun tour en cours : référence = dernier tour + 1, date inconnue")
    void sansTourEnCours() throws Exception {
      Tontine t = Fixtures.tontine(gestionnaire);
      TontineMembre mien = Fixtures.membre(t, moi, 1);
      mesAdhesions(mien);
      when(gagnantRepository.findRecusByUserId(moi.getId())).thenReturn(List.of());
      when(membreRepository.findByTontine_IdAndStatutAndDeletedAtIsNull(
              t.getId(), MembreStatut.ACTIF))
          .thenReturn(List.of(mien));
      when(cycleRepository.findByTontine_IdAndDeletedAtIsNullOrderByNumeroCycleAsc(t.getId()))
          .thenReturn(List.of(Fixtures.cycle(t, 1, CycleStatut.TERMINE)));

      MesJackpotsResponse.JackpotAVenir a = service.getJackpots(kc).getAVenir().get(0);

      assertThat(a.getNumeroCycleEstime()).isEqualTo(2);
      assertThat(a.getDateEstimee()).isNull();
    }

    @Test
    @DisplayName(
        "ALEATOIRE -> TIRAGE, MANUEL -> CHOIX ; exclus : événementielle, inactive, suspendu, déjà servi")
    void modesEtExclusions() throws Exception {
      Tontine tirage = Fixtures.tontine(gestionnaire);
      tirage.setOrdreBeneficiaire("ALEATOIRE");
      tirage.setMontant(null);
      Tontine choix = Fixtures.tontine(gestionnaire);
      choix.setOrdreBeneficiaire("MANUEL");
      Tontine hybride = Fixtures.tontine(gestionnaire);
      hybride.setOrdreBeneficiaire("HYBRIDE");
      Tontine evt = Fixtures.tontine(gestionnaire);
      evt.setTontineType(TontineType.EVENEMENTIELLE);
      Tontine suspendue = Fixtures.tontine(gestionnaire);
      suspendue.setStatut(TontineStatut.SUSPENDUE);
      TontineMembre suspendu = Fixtures.membre(Fixtures.tontine(gestionnaire), moi, 1);
      suspendu.setStatut(MembreStatut.SUSPENDU);
      TontineMembre servi = Fixtures.membre(Fixtures.tontine(gestionnaire), moi, 1);
      servi.setARecuJackpot(true);
      mesAdhesions(
          Fixtures.membre(tirage, moi, 1),
          Fixtures.membre(choix, moi, 1),
          Fixtures.membre(hybride, moi, 1),
          Fixtures.membre(evt, moi, 1),
          Fixtures.membre(suspendue, moi, 1),
          suspendu,
          servi);
      when(gagnantRepository.findRecusByUserId(moi.getId())).thenReturn(List.of());

      List<MesJackpotsResponse.JackpotAVenir> r = service.getJackpots(kc).getAVenir();

      assertThat(r)
          .extracting(MesJackpotsResponse.JackpotAVenir::getModeAttribution)
          .containsExactly("TIRAGE", "CHOIX", "HYBRIDE");
      assertThat(r.get(0).getMontantEstime()).isNull();
      assertThat(r.get(0).getPosition()).isNull();
    }
  }

  @Nested
  @DisplayName("fil d'activité")
  class Activite {

    private ActiviteRepository.ActiviteRow ligne(String type, String prenom, String nom) {
      ActiviteRepository.ActiviteRow row = mock(ActiviteRepository.ActiviteRow.class);
      lenient().when(row.getId()).thenReturn(UUID.randomUUID());
      lenient().when(row.getType()).thenReturn(type);
      lenient().when(row.getDateEvenement()).thenReturn(LocalDateTime.of(2026, 3, 1, 10, 0));
      lenient().when(row.getMontant()).thenReturn(new BigDecimal("1000"));
      lenient().when(row.getSens()).thenReturn("SORTANT");
      lenient().when(row.getStatut()).thenReturn("VALIDE");
      lenient().when(row.getTontineNom()).thenReturn("Tontine test");
      lenient().when(row.getNumeroCycle()).thenReturn(2);
      lenient().when(row.getMembrePrenom()).thenReturn(prenom);
      lenient().when(row.getMembreNom()).thenReturn(nom);
      return row;
    }

    @Test
    @DisplayName("mode GERE et filtres transmis, tri imposé ignoré, lignes converties")
    void filtres() throws Exception {
      ActiviteRepository.ActiviteRow row = ligne("COTISATION", "Fatou", "Sow");
      when(activiteRepository.findActivite(
              eq(moi.getId()), eq(true), any(), eq(true), any(), eq("VALIDE"), any()))
          .thenReturn(new PageImpl<>(List.of(row)));

      List<ActiviteResponse> r =
          service
              .getActivite(
                  kc,
                  ModeActivite.GERE,
                  null,
                  List.of(TypeActivite.COTISATION_VALIDEE),
                  CotisationStatut.VALIDE,
                  PageRequest.of(1, 10, Sort.by("montant")))
              .getContent();

      assertThat(r)
          .singleElement()
          .satisfies(
              a -> {
                assertThat(a.getMembreNom()).isEqualTo("Fatou Sow");
                assertThat(a.getDate()).isEqualTo(LocalDateTime.of(2026, 3, 1, 10, 0));
              });
      ArgumentCaptor<Pageable> page = ArgumentCaptor.forClass(Pageable.class);
      verify(activiteRepository)
          .findActivite(any(), eq(true), any(), eq(true), any(), any(), page.capture());
      assertThat(page.getValue().getPageNumber()).isEqualTo(1);
      assertThat(page.getValue().getSort().isUnsorted()).isTrue();
    }

    @Test
    @DisplayName(
        "type répétable : plusieurs types dédoublonnés transmis ; aucun type -> filtre désactivé")
    @SuppressWarnings("unchecked")
    void plusieursTypes() throws Exception {
      when(activiteRepository.findActivite(
              any(), eq(false), any(), any(Boolean.class), any(), any(), any()))
          .thenReturn(new PageImpl<>(List.of()));

      service.getActivite(
          kc,
          ModeActivite.COTISE,
          null,
          List.of(
              TypeActivite.COTISATION_VALIDEE,
              TypeActivite.COTISATION_ENCAISSEE,
              TypeActivite.COTISATION_VALIDEE),
          null,
          PageRequest.of(0, 20));
      service.getActivite(kc, ModeActivite.COTISE, null, List.of(), null, PageRequest.of(0, 20));
      service.getActivite(kc, ModeActivite.COTISE, null, null, null, PageRequest.of(0, 20));

      ArgumentCaptor<Boolean> filtrer = ArgumentCaptor.forClass(Boolean.class);
      ArgumentCaptor<java.util.Collection<String>> types =
          ArgumentCaptor.forClass(java.util.Collection.class);
      verify(activiteRepository, times(3))
          .findActivite(any(), eq(false), any(), filtrer.capture(), types.capture(), any(), any());
      assertThat(filtrer.getAllValues()).containsExactly(true, false, false);
      assertThat(types.getAllValues().get(0))
          .containsExactly("COTISATION_VALIDEE", "COTISATION_ENCAISSEE");
      // liste jamais vide (IN () invalide en SQL), filtre désactivé par le drapeau
      assertThat(types.getAllValues().get(1)).isNotEmpty();
    }

    @Test
    @DisplayName("export CSV : en-tête, lignes, nom selon le mode ; format autre que csv -> 400")
    void export() throws Exception {
      ActiviteRepository.ActiviteRow jackpot = ligne("JACKPOT", null, null);
      when(activiteRepository.findActivite(
              eq(moi.getId()), eq(false), any(), any(Boolean.class), any(), any(), any()))
          .thenReturn(new PageImpl<>(List.of(jackpot)));

      FichierExport f = service.exportActivite(kc, "csv", ModeActivite.COTISE, null, null, null);

      assertThat(f.nomFichier()).isEqualTo("activite-cotise.csv");
      String contenu = new String(f.contenu(), StandardCharsets.UTF_8);
      assertThat(contenu).contains("Date", "Montant (FCFA)", "JACKPOT", "Tontine test");
      assertThatThrownBy(
              () -> service.exportActivite(kc, "pdf", ModeActivite.COTISE, null, null, null))
          .isInstanceOfSatisfying(
              BadRequestException.class,
              e -> assertThat(e.getCode()).isEqualTo(ErrorCode.INVALID_PARAMETER));
    }
  }

  @Nested
  @DisplayName("validation groupée")
  class ValidationGroupee {

    private ValidationGroupeeRequest req(UUID... ids) {
      ValidationGroupeeRequest r = new ValidationGroupeeRequest();
      r.setCotisationIds(List.of(ids));
      return r;
    }

    @Test
    @DisplayName(
        "résultat par id (dédoublonné) : succès, code métier, code déduit du statut, erreur interne")
    void resultats() throws Exception {
      Tontine t = Fixtures.tontine(moi);
      TontineMembre m = Fixtures.membre(t, Fixtures.user("Fatou"), 1);
      CycleTontine c = Fixtures.cycle(t, 1, CycleStatut.EN_COURS);
      Cotisation ok = Fixtures.cotisation(m, c, CotisationStatut.EN_ATTENTE);
      Cotisation dejaValidee = Fixtures.cotisation(m, c, CotisationStatut.VALIDE);
      Cotisation interdite = Fixtures.cotisation(m, c, CotisationStatut.EN_ATTENTE);
      Cotisation plantage = Fixtures.cotisation(m, c, CotisationStatut.EN_ATTENTE);
      UUID inconnue = UUID.randomUUID();
      for (Cotisation co : List.of(ok, dejaValidee, interdite, plantage)) {
        when(cotisationRepository.findByIdAndDeletedAtIsNull(co.getId()))
            .thenReturn(Optional.of(co));
      }
      when(cotisationRepository.findByIdAndDeletedAtIsNull(inconnue)).thenReturn(Optional.empty());
      when(cotisationService.validateCotisation(kc, t.getId(), ok.getId()))
          .thenReturn(
              CotisationResponse.builder().id(ok.getId()).statut(CotisationStatut.VALIDE).build());
      when(cotisationService.validateCotisation(kc, t.getId(), dejaValidee.getId()))
          .thenThrow(new BadRequestException("déjà", ErrorCode.COTISATION_NOT_PENDING));
      when(cotisationService.validateCotisation(kc, t.getId(), interdite.getId()))
          .thenThrow(new ForbiddenException("pas à vous"));
      when(cotisationService.validateCotisation(kc, t.getId(), plantage.getId()))
          .thenThrow(new IllegalStateException("boum"));

      ValidationGroupeeResponse r =
          service.validerCotisations(
              kc,
              req(
                  ok.getId(),
                  ok.getId(),
                  dejaValidee.getId(),
                  interdite.getId(),
                  plantage.getId(),
                  inconnue));

      assertThat(r.getTotal()).isEqualTo(5);
      assertThat(r.getValidees()).isEqualTo(1);
      assertThat(r.getEchecs()).isEqualTo(4);
      assertThat(r.getResultats())
          .extracting(ValidationGroupeeResponse.Resultat::getCode)
          .containsExactly(
              null,
              ErrorCode.COTISATION_NOT_PENDING,
              ErrorCode.fromStatus(HttpStatus.FORBIDDEN),
              ErrorCode.INTERNAL_ERROR,
              ErrorCode.fromStatus(HttpStatus.NOT_FOUND));
      assertThat(r.getResultats().get(0).getStatut()).isEqualTo(CotisationStatut.VALIDE);
      verify(cotisationService, times(1)).validateCotisation(kc, t.getId(), ok.getId());
    }

    @Test
    @DisplayName("utilisateur inconnu -> 404 avant tout traitement")
    void inconnu() {
      when(userRepository.findByKeycloakId("x")).thenReturn(Optional.empty());
      assertThatThrownBy(() -> service.validerCotisations("x", req(UUID.randomUUID())))
          .isInstanceOf(CustomException.class);
    }
  }

  @Nested
  @DisplayName("B42 : épargne avec retraits dans le résumé")
  class ResumeAvecRetraits {

    @Test
    @DisplayName(
        "événementielle : totalRetire et solde ; membre soldé : soldeLe, aucune cotisation due ;"
            + " rotative : pas de solde")
    void soldeEtMembreSolde() throws Exception {
      Tontine epargne = Fixtures.tontine(gestionnaire);
      epargne.setTontineType(TontineType.EVENEMENTIELLE);
      Tontine rotative = Fixtures.tontine(gestionnaire);
      TontineMembre soldee = Fixtures.membre(epargne, moi, 1);
      soldee.setSoldeLe(LocalDateTime.of(2026, 11, 28, 18, 0));
      TontineMembre cotisant = Fixtures.membre(rotative, moi, 1);
      mesAdhesions(soldee, cotisant);
      when(gagnantRepository.sumMontantRecuByUserId(moi.getId())).thenReturn(BigDecimal.ZERO);
      when(cotisationRepository.countAndSumByMembreAndStatut(anyList()))
          .thenReturn(
              List.<Object[]>of(
                  new Object[] {
                    soldee.getId(), CotisationStatut.VALIDE, 3L, new BigDecimal("46000")
                  }));
      when(retraitRepository.sumRemisGroupByMembreIn(anyList()))
          .thenReturn(List.<Object[]>of(new Object[] {soldee.getId(), new BigDecimal("46000")}));
      CycleTontine enCours = Fixtures.cycle(epargne, 4, CycleStatut.EN_COURS);
      when(cycleRepository.findByTontine_IdInAndStatutAndDeletedAtIsNull(
              anyList(), eq(CycleStatut.EN_COURS)))
          .thenReturn(List.of(enCours));

      List<MeSummaryResponse.TontineCotisant> lignes = service.getSummary(kc).getTontines();

      MeSummaryResponse.TontineCotisant ligneEpargne = lignes.get(0);
      assertThat(ligneEpargne.getTotalCotiseValide()).isEqualByComparingTo("46000");
      assertThat(ligneEpargne.getTotalRetire()).isEqualByComparingTo("46000");
      assertThat(ligneEpargne.getSolde()).isEqualByComparingTo("0");
      assertThat(ligneEpargne.getSoldeLe()).isEqualTo(LocalDateTime.of(2026, 11, 28, 18, 0));
      assertThat(ligneEpargne.getCotisationDue()).isNull();
      MeSummaryResponse.TontineCotisant ligneRotative = lignes.get(1);
      assertThat(ligneRotative.getTotalRetire()).isNull();
      assertThat(ligneRotative.getSolde()).isNull();
      assertThat(ligneRotative.getSoldeReprise()).isNull();
    }

    @Test
    @DisplayName("B41 : solde de départ repris du cahier et date du cahier dans le résumé")
    void soldeReprise() throws Exception {
      Tontine epargne = Fixtures.tontine(gestionnaire);
      epargne.setTontineType(TontineType.EVENEMENTIELLE);
      epargne.setDateDebutReelle(LocalDate.of(2026, 11, 1));
      TontineMembre membre = Fixtures.membre(epargne, moi, 1);
      mesAdhesions(membre);
      when(cotisationRepository.sumRepriseByMembreIds(anyList()))
          .thenReturn(List.<Object[]>of(new Object[] {membre.getId(), new BigDecimal("42000")}));

      MeSummaryResponse.TontineCotisant ligne = service.getSummary(kc).getTontines().get(0);

      assertThat(ligne.getSoldeReprise()).isEqualByComparingTo("42000");
      assertThat(ligne.getDateDebutReelle()).isEqualTo(LocalDate.of(2026, 11, 1));
      assertThat(ligne.getRetraitEnCours()).isNull();
    }

    @Test
    @DisplayName("B42 lot 2 : ma demande de retrait en cours dans le résumé")
    void retraitEnCours() throws Exception {
      Tontine epargne = Fixtures.tontine(gestionnaire);
      epargne.setTontineType(TontineType.EVENEMENTIELLE);
      TontineMembre membre = Fixtures.membre(epargne, moi, 1);
      mesAdhesions(membre);
      RetraitEpargne demande =
          RetraitEpargne.builder()
              .id(UUID.randomUUID())
              .tontine(epargne)
              .membre(membre)
              .nature(NatureRetrait.PARTIEL)
              .montant(new BigDecimal("10000"))
              .statut(StatutRetrait.DEMANDE)
              .createdAt(LocalDateTime.of(2026, 11, 28, 9, 0))
              .build();
      when(retraitRepository.findByMembre_IdInAndStatutInAndDeletedAtIsNull(anyList(), anyList()))
          .thenReturn(List.of(demande));

      MeSummaryResponse.RetraitEnCours enCours =
          service.getSummary(kc).getTontines().get(0).getRetraitEnCours();

      assertThat(enCours.getRetraitId()).isEqualTo(demande.getId());
      assertThat(enCours.getStatut()).isEqualTo(StatutRetrait.DEMANDE);
      assertThat(enCours.getNature()).isEqualTo(NatureRetrait.PARTIEL);
      assertThat(enCours.getMontant()).isEqualByComparingTo("10000");
      assertThat(enCours.getDemandeLe()).isEqualTo(LocalDateTime.of(2026, 11, 28, 9, 0));
    }
  }
}
