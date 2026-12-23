package com.africa.dinthialma_backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.africa.dinthialma_backend.auth.entity.User;
import com.africa.dinthialma_backend.caisse.codeList.ReferenceMouvement;
import com.africa.dinthialma_backend.caisse.codeList.SensMouvement;
import com.africa.dinthialma_backend.caisse.codeList.TypeMouvement;
import com.africa.dinthialma_backend.caisse.entity.MouvementCaisse;
import com.africa.dinthialma_backend.caisse.repository.MouvementCaisseRepository;
import com.africa.dinthialma_backend.caisse.service.impl.JournalCaisseImpl;
import com.africa.dinthialma_backend.contribution.codeList.CotisationStatut;
import com.africa.dinthialma_backend.contribution.entity.Cotisation;
import com.africa.dinthialma_backend.epargne.codeList.NatureRetrait;
import com.africa.dinthialma_backend.epargne.entity.RetraitEpargne;
import com.africa.dinthialma_backend.member.entity.TontineMembre;
import com.africa.dinthialma_backend.support.Fixtures;
import com.africa.dinthialma_backend.tontine.codeList.CycleStatut;
import com.africa.dinthialma_backend.tontine.entity.CycleGagnant;
import com.africa.dinthialma_backend.tontine.entity.CycleTontine;
import com.africa.dinthialma_backend.tontine.entity.DistributionEvenementielle;
import com.africa.dinthialma_backend.tontine.entity.Tontine;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Écriture des mouvements de la caisse commune (B29) : un test par type, inverses, écarts. */
@ExtendWith(MockitoExtension.class)
@DisplayName("JournalCaisseImpl : mouvements de la caisse commune")
class JournalCaisseImplTest {

  private static final LocalDateTime MAINTENANT = LocalDateTime.of(2026, 12, 23, 10, 0);

  @Mock private MouvementCaisseRepository repository;
  private JournalCaisseImpl journal;

  private final List<MouvementCaisse> ecrits = new ArrayList<>();
  private User gestionnaire;
  private Tontine tontine;
  private TontineMembre membre;
  private CycleTontine tour;

  @BeforeEach
  void preparer() {
    journal =
        new JournalCaisseImpl(
            repository, Clock.fixed(MAINTENANT.toInstant(ZoneOffset.UTC), ZoneOffset.UTC));
    lenient()
        .when(repository.save(any()))
        .thenAnswer(
            inv -> {
              MouvementCaisse m = inv.getArgument(0);
              m.setId(UUID.randomUUID());
              ecrits.add(m);
              return m;
            });
    gestionnaire = Fixtures.user("Awa");
    tontine = Fixtures.tontine(gestionnaire);
    membre = Fixtures.membre(tontine, Fixtures.user("Moussa"), 1);
    tour = Fixtures.cycle(tontine, 3, CycleStatut.EN_COURS);
  }

  private MouvementCaisse seul() {
    assertThat(ecrits).hasSize(1);
    return ecrits.get(0);
  }

  // ─── Cotisations ─────────────────────────────────────────────────────────

  @Test
  @DisplayName("cotisation validée : entrée COTISATION, montant, membre, date de validation")
  void cotisationValidee() {
    Cotisation c = Fixtures.cotisation(membre, tour, CotisationStatut.VALIDE);
    c.setDateValidation(LocalDateTime.of(2026, 12, 20, 9, 30));

    MouvementCaisse m = journal.cotisationValidee(c, gestionnaire);

    assertThat(m).isSameAs(seul());
    assertThat(m.getType()).isEqualTo(TypeMouvement.COTISATION);
    assertThat(m.getSens()).isEqualTo(SensMouvement.ENTREE);
    assertThat(m.getMontant()).isEqualByComparingTo("1000");
    assertThat(m.getDateMouvement()).isEqualTo(LocalDateTime.of(2026, 12, 20, 9, 30));
    assertThat(m.getMembre()).isSameAs(membre);
    assertThat(m.getTontine()).isSameAs(tontine);
    assertThat(m.getReferenceType()).isEqualTo(ReferenceMouvement.COTISATION);
    assertThat(m.getReferenceId()).isEqualTo(c.getId());
    assertThat(m.getCreePar()).isSameAs(gestionnaire);
    assertThat(m.getLibelle()).contains("tour 3");
    assertThat(m.isReconstitue()).isFalse();
    assertThat(m.getInverseDe()).isNull();
  }

  @Test
  @DisplayName("cotisation sans date de validation : datée de maintenant ; montant nul : rien")
  void cotisationSansDateEtMontantNul() {
    Cotisation c = Fixtures.cotisation(membre, tour, CotisationStatut.VALIDE);
    assertThat(journal.cotisationValidee(c, gestionnaire).getDateMouvement()).isEqualTo(MAINTENANT);

    Cotisation nulle = Fixtures.cotisation(membre, tour, CotisationStatut.VALIDE);
    nulle.setMontant(BigDecimal.ZERO);
    assertThat(journal.cotisationValidee(nulle, gestionnaire)).isNull();
    nulle.setMontant(null);
    assertThat(journal.cotisationValidee(nulle, gestionnaire)).isNull();
    assertThat(ecrits).hasSize(1);
  }

  private MouvementCaisse entreeExistante(Cotisation c, BigDecimal montant) {
    MouvementCaisse entree =
        MouvementCaisse.builder()
            .id(UUID.randomUUID())
            .tontine(tontine)
            .sens(SensMouvement.ENTREE)
            .type(TypeMouvement.COTISATION)
            .montant(montant)
            .referenceType(ReferenceMouvement.COTISATION)
            .referenceId(c.getId())
            .build();
    return entree;
  }

  @Test
  @DisplayName("montant corrigé : inverse de l'entrée en cours, puis nouvelle entrée")
  void cotisationCorrigee() {
    Cotisation c = Fixtures.cotisation(membre, tour, CotisationStatut.VALIDE);
    c.setMontant(new BigDecimal("1500"));
    MouvementCaisse ancienne = entreeExistante(c, new BigDecimal("1000"));
    MouvementCaisse dejaInversee = entreeExistante(c, new BigDecimal("800"));
    MouvementCaisse inverse =
        MouvementCaisse.builder()
            .id(UUID.randomUUID())
            .sens(SensMouvement.SORTIE)
            .inverseDe(dejaInversee.getId())
            .build();
    when(repository.findByReferenceTypeAndReferenceIdAndTypeOrderByCreatedAtDesc(
            ReferenceMouvement.COTISATION, c.getId(), TypeMouvement.COTISATION))
        .thenReturn(List.of(inverse, ancienne, dejaInversee));
    when(repository.existsByInverseDe(ancienne.getId())).thenReturn(false);

    journal.cotisationCorrigee(c, new BigDecimal("1000"), gestionnaire);

    assertThat(ecrits).hasSize(2);
    assertThat(ecrits.get(0).getSens()).isEqualTo(SensMouvement.SORTIE);
    assertThat(ecrits.get(0).getMontant()).isEqualByComparingTo("1000");
    assertThat(ecrits.get(0).getInverseDe()).isEqualTo(ancienne.getId());
    assertThat(ecrits.get(0).getLibelle()).contains("ancien : 1000 F");
    assertThat(ecrits.get(1).getSens()).isEqualTo(SensMouvement.ENTREE);
    assertThat(ecrits.get(1).getMontant()).isEqualByComparingTo("1500");
    assertThat(ecrits.get(1).getDateMouvement()).isEqualTo(MAINTENANT);
  }

  @Test
  @DisplayName("annulation : inverse de l'entrée en cours, une seule fois ; sans entrée : rien")
  void cotisationAnnulee() {
    Cotisation c = Fixtures.cotisation(membre, tour, CotisationStatut.VALIDE);
    MouvementCaisse entree = entreeExistante(c, new BigDecimal("1000"));
    when(repository.findByReferenceTypeAndReferenceIdAndTypeOrderByCreatedAtDesc(
            ReferenceMouvement.COTISATION, c.getId(), TypeMouvement.COTISATION))
        .thenReturn(List.of(entree));
    when(repository.existsByInverseDe(entree.getId())).thenReturn(false, true);

    journal.cotisationAnnulee(c, gestionnaire, " Erreur de saisie ");
    journal.cotisationAnnulee(c, gestionnaire, null);

    MouvementCaisse inverse = seul();
    assertThat(inverse.getSens()).isEqualTo(SensMouvement.SORTIE);
    assertThat(inverse.getInverseDe()).isEqualTo(entree.getId());
    assertThat(inverse.getLibelle()).startsWith("Cotisation annulée : Erreur de saisie");

    Cotisation jamaisEntree = Fixtures.cotisation(membre, null, CotisationStatut.VALIDE);
    journal.cotisationAnnulee(jamaisEntree, gestionnaire, "  ");
    assertThat(ecrits).hasSize(1);
  }

  @Test
  @DisplayName("soldes de départ au gel : un SOLDE_DEPART par cotisation, daté du cahier")
  void soldesDepart() {
    tontine.setDateDebutReelle(LocalDate.of(2026, 1, 5));
    Cotisation importee = Fixtures.cotisation(membre, tour, CotisationStatut.VALIDE);
    importee.setDatePaiement(LocalDateTime.of(2026, 2, 1, 0, 0));
    Cotisation solde = Fixtures.cotisation(membre, tour, CotisationStatut.VALIDE);

    journal.soldesDepartFiges(tontine, List.of(importee, solde), gestionnaire);

    assertThat(ecrits).hasSize(2);
    assertThat(ecrits)
        .allSatisfy(
            m -> {
              assertThat(m.getType()).isEqualTo(TypeMouvement.SOLDE_DEPART);
              assertThat(m.getSens()).isEqualTo(SensMouvement.ENTREE);
              assertThat(m.getReferenceType()).isEqualTo(ReferenceMouvement.COTISATION);
            });
    assertThat(ecrits.get(0).getDateMouvement()).isEqualTo(LocalDateTime.of(2026, 2, 1, 0, 0));
    assertThat(ecrits.get(1).getDateMouvement()).isEqualTo(LocalDateTime.of(2026, 1, 5, 0, 0));

    tontine.setDateDebutReelle(null);
    journal.soldesDepartFiges(tontine, List.of(solde), gestionnaire);
    assertThat(ecrits.get(2).getDateMouvement()).isEqualTo(MAINTENANT);
  }

  // ─── Tours rotatifs ──────────────────────────────────────────────────────

  @Test
  @DisplayName("tour remis : avance du gestionnaire (entrée) et commission (sortie)")
  void tourRemis() {
    tour.setMontantAvance(new BigDecimal("2000"));
    tour.setMontantCommission(new BigDecimal("500"));

    journal.tourRemis(tour, gestionnaire);

    assertThat(ecrits).hasSize(2);
    assertThat(ecrits.get(0).getType()).isEqualTo(TypeMouvement.AVANCE_GESTIONNAIRE);
    assertThat(ecrits.get(0).getSens()).isEqualTo(SensMouvement.ENTREE);
    assertThat(ecrits.get(0).getMontant()).isEqualByComparingTo("2000");
    assertThat(ecrits.get(1).getType()).isEqualTo(TypeMouvement.COMMISSION_GESTIONNAIRE);
    assertThat(ecrits.get(1).getSens()).isEqualTo(SensMouvement.SORTIE);
    assertThat(ecrits.get(1).getReferenceType()).isEqualTo(ReferenceMouvement.CYCLE);
    assertThat(ecrits.get(1).getReferenceId()).isEqualTo(tour.getId());
    assertThat(ecrits.get(1).getMembre()).isNull();
  }

  @Test
  @DisplayName("tour remis sans avance ni commission : aucun mouvement")
  void tourRemisSansMontants() {
    journal.tourRemis(tour, gestionnaire);
    tour.setMontantAvance(BigDecimal.ZERO);
    tour.setMontantCommission(BigDecimal.ZERO);
    journal.tourRemis(tour, gestionnaire);
    assertThat(ecrits).isEmpty();
    verify(repository, never()).save(any());
  }

  @Test
  @DisplayName("jackpot : sortie brute vers le gagnant ; complément libellé à part")
  void jackpot() {
    CycleGagnant gagnant =
        CycleGagnant.builder().id(UUID.randomUUID()).cycle(tour).membre(membre).build();

    journal.jackpotRemis(gagnant, new BigDecimal("9000"), false, gestionnaire);
    journal.jackpotRemis(gagnant, new BigDecimal("1000"), true, null);

    assertThat(ecrits).hasSize(2);
    MouvementCaisse remise = ecrits.get(0);
    assertThat(remise.getType()).isEqualTo(TypeMouvement.JACKPOT);
    assertThat(remise.getSens()).isEqualTo(SensMouvement.SORTIE);
    assertThat(remise.getMontant()).isEqualByComparingTo("9000");
    assertThat(remise.getReferenceType()).isEqualTo(ReferenceMouvement.GAGNANT);
    assertThat(remise.getReferenceId()).isEqualTo(gagnant.getId());
    assertThat(remise.getLibelle()).startsWith("Jackpot remis");
    assertThat(ecrits.get(1).getLibelle()).startsWith("Complément de jackpot");
    assertThat(ecrits.get(1).getCreePar()).isNull();
  }

  @Test
  @DisplayName("régularisation : avance remboursée (sortie) et commission en hausse (sortie)")
  void regularisationRemboursement() {
    journal.tourRegularise(tour, new BigDecimal("300"), new BigDecimal("-1500"));

    assertThat(ecrits).hasSize(2);
    assertThat(ecrits.get(0).getType()).isEqualTo(TypeMouvement.REMBOURSEMENT_AVANCE);
    assertThat(ecrits.get(0).getSens()).isEqualTo(SensMouvement.SORTIE);
    assertThat(ecrits.get(0).getMontant()).isEqualByComparingTo("1500");
    assertThat(ecrits.get(1).getType()).isEqualTo(TypeMouvement.COMMISSION_GESTIONNAIRE);
    assertThat(ecrits.get(1).getSens()).isEqualTo(SensMouvement.SORTIE);
    assertThat(ecrits.get(1).getMontant()).isEqualByComparingTo("300");
  }

  @Test
  @DisplayName("régularisation : avance en hausse (entrée), commission en baisse (entrée)")
  void regularisationHausseAvance() {
    journal.tourRegularise(tour, new BigDecimal("-200"), new BigDecimal("700"));

    assertThat(ecrits).hasSize(2);
    assertThat(ecrits.get(0).getType()).isEqualTo(TypeMouvement.AVANCE_GESTIONNAIRE);
    assertThat(ecrits.get(0).getSens()).isEqualTo(SensMouvement.ENTREE);
    assertThat(ecrits.get(1).getType()).isEqualTo(TypeMouvement.COMMISSION_GESTIONNAIRE);
    assertThat(ecrits.get(1).getSens()).isEqualTo(SensMouvement.ENTREE);
    assertThat(ecrits.get(1).getMontant()).isEqualByComparingTo("200");
  }

  @Test
  @DisplayName("régularisation sans écart : aucun mouvement")
  void regularisationSansEcart() {
    journal.tourRegularise(tour, BigDecimal.ZERO, BigDecimal.ZERO);
    journal.tourRegularise(tour, null, null);
    assertThat(ecrits).isEmpty();
  }

  // ─── Épargne événementielle ──────────────────────────────────────────────

  @Test
  @DisplayName("distribution finale : une sortie par part non nulle, puis la commission totale")
  void distribution() {
    TontineMembre autre = Fixtures.membre(tontine, Fixtures.user("Fatou"), 2);
    TontineMembre solde = Fixtures.membre(tontine, Fixtures.user("Ibou"), 3);
    List<DistributionEvenementielle> parts =
        List.of(part(membre, "9500", "500"), part(autre, "4750", "250"), part(solde, "0", "0"));

    journal.distributionFinale(tour, parts, gestionnaire);

    assertThat(ecrits).hasSize(3);
    assertThat(ecrits.subList(0, 2))
        .allSatisfy(
            m -> {
              assertThat(m.getType()).isEqualTo(TypeMouvement.DISTRIBUTION);
              assertThat(m.getSens()).isEqualTo(SensMouvement.SORTIE);
              assertThat(m.getReferenceType()).isEqualTo(ReferenceMouvement.DISTRIBUTION);
            });
    assertThat(ecrits.get(0).getMembre()).isSameAs(membre);
    assertThat(ecrits.get(1).getMontant()).isEqualByComparingTo("4750");
    assertThat(ecrits.get(2).getType()).isEqualTo(TypeMouvement.COMMISSION_GESTIONNAIRE);
    assertThat(ecrits.get(2).getMontant()).isEqualByComparingTo("750");
  }

  private DistributionEvenementielle part(TontineMembre m, String net, String commission) {
    return DistributionEvenementielle.builder()
        .id(UUID.randomUUID())
        .tontine(tontine)
        .cycle(tour)
        .membre(m)
        .montantNet(new BigDecimal(net))
        .montantCommission(new BigDecimal(commission))
        .build();
  }

  @Test
  @DisplayName("distribution sans commission renseignée : parts seulement")
  void distributionSansCommission() {
    DistributionEvenementielle p = part(membre, "1000", "0");
    p.setMontantCommission(null);
    journal.distributionFinale(tour, List.of(p), gestionnaire);
    assertThat(seul().getType()).isEqualTo(TypeMouvement.DISTRIBUTION);
  }

  @Test
  @DisplayName("retrait remis : sortie RETRAIT au montant brut, datée de la remise")
  void retraitRemis() {
    RetraitEpargne r = retrait(NatureRetrait.PARTIEL);
    r.setDateRemise(LocalDateTime.of(2026, 12, 1, 12, 0));

    MouvementCaisse m = journal.retraitRemis(r, gestionnaire);

    assertThat(m.getType()).isEqualTo(TypeMouvement.RETRAIT);
    assertThat(m.getSens()).isEqualTo(SensMouvement.SORTIE);
    assertThat(m.getMontant()).isEqualByComparingTo("3000");
    assertThat(m.getDateMouvement()).isEqualTo(LocalDateTime.of(2026, 12, 1, 12, 0));
    assertThat(m.getReferenceType()).isEqualTo(ReferenceMouvement.RETRAIT);
    assertThat(m.getLibelle()).isEqualTo("Retrait d'épargne (partiel)");
    assertThat(journal.retraitRemis(retrait(NatureRetrait.TOTAL), gestionnaire).getLibelle())
        .isEqualTo("Retrait d'épargne (total)");
  }

  private RetraitEpargne retrait(NatureRetrait nature) {
    return RetraitEpargne.builder()
        .id(UUID.randomUUID())
        .tontine(tontine)
        .membre(membre)
        .nature(nature)
        .montant(new BigDecimal("3000"))
        .build();
  }

  @Test
  @DisplayName("retrait annulé après remise : entrée inverse ; déjà inversé ou jamais sorti : rien")
  void retraitAnnule() {
    RetraitEpargne r = retrait(NatureRetrait.PARTIEL);
    r.setDateAnnulation(LocalDateTime.of(2026, 12, 2, 8, 0));
    MouvementCaisse sortie =
        MouvementCaisse.builder()
            .id(UUID.randomUUID())
            .sens(SensMouvement.SORTIE)
            .type(TypeMouvement.RETRAIT)
            .montant(new BigDecimal("3000"))
            .build();
    when(repository.findByReferenceTypeAndReferenceIdAndTypeOrderByCreatedAtDesc(
            ReferenceMouvement.RETRAIT, r.getId(), TypeMouvement.RETRAIT))
        .thenReturn(List.of(sortie));
    when(repository.existsByInverseDe(sortie.getId())).thenReturn(false, true);

    journal.retraitAnnule(r, gestionnaire, "Saisie en double");
    journal.retraitAnnule(r, gestionnaire, null);

    MouvementCaisse inverse = seul();
    assertThat(inverse.getSens()).isEqualTo(SensMouvement.ENTREE);
    assertThat(inverse.getType()).isEqualTo(TypeMouvement.RETRAIT);
    assertThat(inverse.getInverseDe()).isEqualTo(sortie.getId());
    assertThat(inverse.getDateMouvement()).isEqualTo(LocalDateTime.of(2026, 12, 2, 8, 0));
    assertThat(inverse.getLibelle()).isEqualTo("Retrait annulé : Saisie en double");
  }

  @Test
  @DisplayName("ajustement : sens choisi, libellé avec le motif (ramené à 300 caractères)")
  void ajustement() {
    MouvementCaisse m =
        journal.ajustement(
            tontine, SensMouvement.SORTIE, new BigDecimal("250"), "Écart", gestionnaire);
    assertThat(m.getType()).isEqualTo(TypeMouvement.AJUSTEMENT);
    assertThat(m.getSens()).isEqualTo(SensMouvement.SORTIE);
    assertThat(m.getReferenceType()).isEqualTo(ReferenceMouvement.AJUSTEMENT);
    assertThat(m.getReferenceId()).isNull();
    assertThat(m.getLibelle()).isEqualTo("Ajustement : Écart");

    MouvementCaisse long_ =
        journal.ajustement(
            tontine, SensMouvement.ENTREE, BigDecimal.ONE, "x".repeat(400), gestionnaire);
    assertThat(long_.getLibelle()).hasSize(300).endsWith("…");
  }
}
