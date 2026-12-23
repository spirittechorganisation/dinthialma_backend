package com.africa.dinthialma_backend.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.africa.dinthialma_backend.support.AbstractIntegrationTest;
import com.africa.dinthialma_backend.support.ApiClient.Reponse;
import com.africa.dinthialma_backend.support.TestDataFactory;
import com.africa.dinthialma_backend.support.TestDataFactory.Utilisateur;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Caisse commune (B29, lot 1) : mouvements écrits par les opérations, solde égal aux calculs
 * existants, droits de lecture, concurrence et reconstitution de l'historique (V054).
 */
@DisplayName("Caisse commune (B29)")
class CaisseIT extends AbstractIntegrationTest {

  private static final String DEBUT_RECONSTITUTION = "-- >>> RECONSTITUTION B29";
  private static final String FIN_RECONSTITUTION = "-- <<< FIN RECONSTITUTION B29";

  @Autowired private JdbcTemplate jdbc;

  private static String base(String tontineId) {
    return "/v1/tontines/" + tontineId;
  }

  private JsonNode caisse(String jeton, String tontineId) {
    return TestDataFactory.attendre(api.get(base(tontineId) + "/caisse", jeton), 200).data();
  }

  private int solde(String jeton, String tontineId) {
    return caisse(jeton, tontineId).path("commune").path("solde").asInt();
  }

  private Reponse encaisser(
      String jeton, String tontineId, String cycleId, String membreId, int f) {
    return api.post(
        base(tontineId) + "/cotisations/admin",
        jeton,
        Map.of("membreId", membreId, "cycleId", cycleId, "montant", f, "methodePaiement", "CASH"));
  }

  private boolean aRecu(Utilisateur u, String type) {
    JsonNode notifs = api.get("/v1/notifications?size=50", u.jeton()).data().path("content");
    return StreamSupport.stream(notifs.spliterator(), false)
        .anyMatch(n -> type.equals(n.path("type").asText()));
  }

  private String cycle(String jeton, String tontineId, int numero) {
    JsonNode page = api.get(base(tontineId) + "/cycles?size=50", jeton).data();
    return StreamSupport.stream(page.path("content").spliterator(), false)
        .filter(c -> c.path("numeroCycle").asInt() == numero)
        .findFirst()
        .orElseThrow()
        .path("id")
        .asText();
  }

  /** Mouvements d'une tontine regroupés par « TYPE SENS » : nombre et total. */
  private Map<String, String> parType(String tontineId) {
    Map<String, String> r = new TreeMap<>();
    jdbc.query(
        "SELECT type, sens, COUNT(*) n, SUM(montant) s FROM dinthialma.mouvements_caisse"
            + " WHERE tontine_id = ?::uuid GROUP BY type, sens",
        rs -> {
          r.put(
              rs.getString("type") + " " + rs.getString("sens"),
              rs.getInt("n") + " × " + rs.getBigDecimal("s").stripTrailingZeros().toPlainString());
        },
        tontineId);
    return r;
  }

  private BigDecimal soldeEnBase(String tontineId) {
    return jdbc.queryForObject(
        "SELECT COALESCE(SUM(CASE WHEN sens = 'ENTREE' THEN montant ELSE -montant END), 0)"
            + " FROM dinthialma.mouvements_caisse WHERE tontine_id = ?::uuid",
        BigDecimal.class,
        tontineId);
  }

  private static List<Reponse> enMemeTemps(int n, Supplier<Reponse> appel) {
    ExecutorService fils = Executors.newFixedThreadPool(n);
    try {
      CountDownLatch depart = new CountDownLatch(1);
      List<CompletableFuture<Reponse>> envois =
          IntStream.range(0, n)
              .mapToObj(
                  i ->
                      CompletableFuture.supplyAsync(
                          () -> {
                            try {
                              depart.await();
                            } catch (InterruptedException e) {
                              Thread.currentThread().interrupt();
                              throw new IllegalStateException(e);
                            }
                            return appel.get();
                          },
                          fils))
              .toList();
      depart.countDown();
      return envois.stream().map(CompletableFuture::join).toList();
    } finally {
      fils.shutdown();
    }
  }

  private static String sectionReconstitution() throws IOException {
    try (InputStream in =
        new ClassPathResource("db/migration/V054__caisse_commune.sql").getInputStream()) {
      String sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
      return sql.substring(sql.indexOf(DEBUT_RECONSTITUTION), sql.indexOf(FIN_RECONSTITUTION));
    }
  }

  @Test
  @DisplayName(
      "rotative : cotisation déclarée puis validée, saisie, jackpot remis ; liste filtrée, export,"
          + " ajustement réservé au super-admin")
  void rotative() {
    Utilisateur g = donnees.inscrire("Gestionnaire");
    Utilisateur awa = donnees.inscrire("Awa");
    Utilisateur binta = donnees.inscrire("Binta");
    Utilisateur etranger = donnees.inscrire("Etranger");
    String tid = donnees.creerTontine(g.jeton(), "Caisse rotative").path("id").asText();
    assertThat(api.get(base(tid), g.jeton()).data().path("visibiliteCaisse").asText())
        .isEqualTo("MEMBRES");
    donnees.ajouterMembre(g.jeton(), tid, awa.phone());
    String bintaId = donnees.ajouterMembre(g.jeton(), tid, binta.phone()).path("id").asText();
    donnees.activer(g.jeton(), tid);
    String cid = donnees.ouvrirCycle(g.jeton(), tid).path("id").asText();

    String declaree = donnees.declarer(awa.jeton(), tid, cid, 1000).path("id").asText();
    assertThat(solde(g.jeton(), tid)).isZero(); // déclarée : rien n'entre
    TestDataFactory.attendre(
        api.put(base(tid) + "/cotisations/" + declaree + "/valider", g.jeton(), null), 200);
    TestDataFactory.attendre(encaisser(g.jeton(), tid, cid, bintaId, 1000), 201);
    JsonNode avant = caisse(awa.jeton(), tid).path("commune");
    assertThat(avant.path("solde").asInt()).isEqualTo(2000);
    assertThat(avant.path("totalEntrees").asInt()).isEqualTo(2000);

    TestDataFactory.attendre(
        api.put(base(tid) + "/cycles/" + cid + "/cloturer", g.jeton(), null), 200);
    JsonNode apres = caisse(g.jeton(), tid).path("commune");
    assertThat(apres.path("solde").asInt()).isZero();
    assertThat(apres.path("totalSorties").asInt()).isEqualTo(2000);
    assertThat(parType(tid))
        .containsExactlyInAnyOrderEntriesOf(
            Map.of("COTISATION ENTREE", "2 × 2000", "JACKPOT SORTIE", "1 × 2000"));

    JsonNode cotisations =
        api.get(base(tid) + "/caisse/mouvements?type=COTISATION", awa.jeton()).data();
    assertThat(cotisations.path("page").path("totalElements").asInt()).isEqualTo(2);
    Reponse export = api.get(base(tid) + "/caisse/mouvements/export?format=csv", g.jeton());
    assertThat(export.statut()).isEqualTo(200);
    assertThat(export.texte()).contains("JACKPOT").contains("COTISATION");

    assertThat(api.get(base(tid) + "/caisse", etranger.jeton()).statut()).isEqualTo(403);

    Map<String, Object> ajustement =
        Map.of("sens", "ENTREE", "montant", 500, "motif", "Billet retrouvé dans la caisse");
    assertThat(api.post(base(tid) + "/caisse/ajustements", g.jeton(), ajustement).statut())
        .isEqualTo(403);
    Utilisateur sa = donnees.superAdmin();
    assertThat(
            api.post(
                    base(tid) + "/caisse/ajustements",
                    sa.jeton(),
                    Map.of("sens", "ENTREE", "montant", 500, "motif", " "))
                .statut())
        .isEqualTo(400);
    TestDataFactory.attendre(
        api.post(base(tid) + "/caisse/ajustements", sa.jeton(), ajustement), 201);
    assertThat(solde(g.jeton(), tid)).isEqualTo(500);
  }

  @Test
  @DisplayName(
      "visibilité GESTIONNAIRE : membre refusé, ouverture notifiée, retour refusé ; SORTI voit,"
          + " membre retiré ne voit plus")
  void visibilite() {
    Utilisateur g = donnees.inscrire("Gestionnaire");
    Utilisateur awa = donnees.inscrire("Awa");
    Utilisateur binta = donnees.inscrire("Binta");
    String tid =
        donnees
            .creerTontine(g.jeton(), "Caisse réservée", Map.of("visibiliteCaisse", "GESTIONNAIRE"))
            .path("id")
            .asText();
    String awaId = donnees.ajouterMembre(g.jeton(), tid, awa.phone()).path("id").asText();
    String bintaId = donnees.ajouterMembre(g.jeton(), tid, binta.phone()).path("id").asText();
    donnees.activer(g.jeton(), tid);

    Reponse refus = api.get(base(tid) + "/caisse", awa.jeton());
    assertThat(refus.statut()).isEqualTo(403);
    assertThat(refus.code()).isEqualTo("CAISSE_NON_VISIBLE");
    assertThat(api.get(base(tid) + "/caisse/mouvements", awa.jeton()).code())
        .isEqualTo("CAISSE_NON_VISIBLE");
    assertThat(caisse(g.jeton(), tid).path("visibilite").asText()).isEqualTo("GESTIONNAIRE");

    TestDataFactory.attendre(
        api.patch(base(tid) + "/reglages", g.jeton(), Map.of("visibiliteCaisse", "MEMBRES")), 200);
    assertThat(aRecu(awa, "CAISSE_OUVERTE")).isTrue();
    assertThat(aRecu(g, "CAISSE_OUVERTE")).isFalse();
    assertThat(api.get(base(tid) + "/caisse", awa.jeton()).statut()).isEqualTo(200);

    Reponse fermeture =
        api.patch(base(tid) + "/reglages", g.jeton(), Map.of("visibiliteCaisse", "GESTIONNAIRE"));
    assertThat(fermeture.statut()).isEqualTo(400);
    assertThat(fermeture.code()).isEqualTo("VISIBILITE_CAISSE_NON_MODIFIABLE");

    TestDataFactory.attendre(
        api.patch(
            base(tid) + "/membres/" + bintaId + "/statut", g.jeton(), Map.of("statut", "SORTI")),
        200);
    assertThat(api.get(base(tid) + "/caisse", binta.jeton()).statut()).isEqualTo(200);
    TestDataFactory.attendre(api.delete(base(tid) + "/membres/" + awaId, g.jeton()), 200);
    assertThat(api.get(base(tid) + "/caisse", awa.jeton()).statut()).isEqualTo(403);
  }

  @Test
  @DisplayName(
      "concurrence : la même cotisation validée deux fois en même temps -> un seul mouvement")
  void concurrence() {
    Utilisateur g = donnees.inscrire("Gestionnaire");
    Utilisateur awa = donnees.inscrire("Awa");
    Utilisateur binta = donnees.inscrire("Binta");
    String tid = donnees.creerTontine(g.jeton(), "Caisse concurrence").path("id").asText();
    donnees.ajouterMembre(g.jeton(), tid, awa.phone());
    donnees.ajouterMembre(g.jeton(), tid, binta.phone());
    donnees.activer(g.jeton(), tid);
    String cid = donnees.ouvrirCycle(g.jeton(), tid).path("id").asText();
    String a = donnees.declarer(awa.jeton(), tid, cid, 1000).path("id").asText();
    String b = donnees.declarer(binta.jeton(), tid, cid, 1000).path("id").asText();

    List<Reponse> reponses =
        enMemeTemps(
            2, () -> api.put(base(tid) + "/cotisations/" + a + "/valider", g.jeton(), null));
    assertThat(reponses.stream().filter(r -> r.statut() == 200).count()).isEqualTo(1);
    assertThat(parType(tid)).containsExactlyEntriesOf(Map.of("COTISATION ENTREE", "1 × 1000"));

    TestDataFactory.attendre(
        api.put(base(tid) + "/cotisations/" + b + "/valider", g.jeton(), null), 200);
    assertThat(parType(tid)).containsExactlyEntriesOf(Map.of("COTISATION ENTREE", "2 × 2000"));
  }

  @Test
  @DisplayName("deux validations différentes en même temps : deux entrées, solde exact")
  void validationsSimultanees() {
    Utilisateur g = donnees.inscrire("Gestionnaire");
    Utilisateur awa = donnees.inscrire("Awa");
    Utilisateur binta = donnees.inscrire("Binta");
    String tid = donnees.creerTontine(g.jeton(), "Caisse simultanée").path("id").asText();
    donnees.ajouterMembre(g.jeton(), tid, awa.phone());
    donnees.ajouterMembre(g.jeton(), tid, binta.phone());
    donnees.activer(g.jeton(), tid);
    String cid = donnees.ouvrirCycle(g.jeton(), tid).path("id").asText();
    List<String> ids =
        List.of(
            donnees.declarer(awa.jeton(), tid, cid, 1000).path("id").asText(),
            donnees.declarer(binta.jeton(), tid, cid, 1000).path("id").asText());
    java.util.concurrent.atomic.AtomicInteger suivant =
        new java.util.concurrent.atomic.AtomicInteger();

    List<Reponse> reponses =
        enMemeTemps(
            2,
            () ->
                api.put(
                    base(tid) + "/cotisations/" + ids.get(suivant.getAndIncrement()) + "/valider",
                    g.jeton(),
                    null));

    assertThat(reponses).allMatch(r -> r.statut() == 200);
    assertThat(parType(tid)).containsExactlyEntriesOf(Map.of("COTISATION ENTREE", "2 × 2000"));
    assertThat(solde(g.jeton(), tid)).isEqualTo(2000);
  }

  @Test
  @DisplayName(
      "épargne avec reprise et retraits, rotative avec avance remboursée : solde égal aux calculs"
          + " existants ; reconstitution idempotente, même solde, mêmes mouvements")
  void epargneEtReconstitution() throws IOException {
    // ── Épargne : reprise ouverte, cotisations, retraits, distribution ──
    Utilisateur g = donnees.inscrire("Gestionnaire");
    Utilisateur awa = donnees.inscrire("Awa");
    Utilisateur binta = donnees.inscrire("Binta");
    Map<String, Object> corps = new HashMap<>();
    corps.put("tontineType", "EVENEMENTIELLE");
    corps.put("rythmeIntervalle", 1);
    corps.put("rythmeUnite", "JOUR");
    corps.put("montantLibre", true);
    corps.put("regleRetrait", "LIBRE");
    corps.put("dateEcheance", LocalDate.now().plusDays(1).toString());
    String ep = donnees.creerTontine(g.jeton(), "Caisse épargne", corps).path("id").asText();
    String awaId = donnees.ajouterMembre(g.jeton(), ep, awa.phone()).path("id").asText();
    String bintaId = donnees.ajouterMembre(g.jeton(), ep, binta.phone()).path("id").asText();
    TestDataFactory.attendre(
        api.put(
            base(ep) + "/reprise",
            g.jeton(),
            Map.of(
                "dateDebutReelle",
                LocalDate.now().minusDays(10).toString(),
                "soldes",
                List.of(
                    Map.of("membreId", awaId, "montant", 5000),
                    Map.of("membreId", bintaId, "montant", 3000)))),
        200);
    donnees.activer(g.jeton(), ep);
    String jour1 = cycle(g.jeton(), ep, 1);
    TestDataFactory.attendre(encaisser(g.jeton(), ep, jour1, awaId, 2000), 201);
    TestDataFactory.attendre(encaisser(g.jeton(), ep, jour1, bintaId, 2000), 201);
    JsonNode ouverte = caisse(g.jeton(), ep);
    assertThat(ouverte.path("repriseEnCours").asBoolean()).isTrue();
    assertThat(ouverte.path("commune").path("solde").asInt()).isEqualTo(4000);

    // Premier retrait : la reprise se fige, les soldes de départ entrent
    String retraitAwa =
        TestDataFactory.attendre(
                api.post(
                    base(ep) + "/retraits/admin",
                    g.jeton(),
                    Map.of(
                        "membreId",
                        awaId,
                        "nature",
                        "PARTIEL",
                        "montant",
                        1000,
                        "methodePaiement",
                        "CASH")),
                201)
            .data()
            .path("id")
            .asText();
    JsonNode figee = caisse(g.jeton(), ep);
    assertThat(figee.path("repriseEnCours").asBoolean()).isFalse();
    assertThat(figee.path("commune").path("solde").asInt()).isEqualTo(11000);
    TestDataFactory.attendre(
        api.delete(base(ep) + "/retraits/" + retraitAwa, g.jeton(), Map.of("motif", "Doublon")),
        200);
    TestDataFactory.attendre(
        api.post(
            base(ep) + "/retraits/admin",
            g.jeton(),
            Map.of(
                "membreId",
                bintaId,
                "nature",
                "PARTIEL",
                "montant",
                500,
                "methodePaiement",
                "CASH")),
        201);
    int soldeAwa =
        api.get(base(ep) + "/membres/" + awaId + "/solde", g.jeton()).data().path("solde").asInt();
    int soldeBinta =
        api.get(base(ep) + "/membres/" + bintaId + "/solde", g.jeton())
            .data()
            .path("solde")
            .asInt();
    assertThat(solde(g.jeton(), ep)).isEqualTo(11500).isEqualTo(soldeAwa + soldeBinta);

    TestDataFactory.attendre(
        api.put(base(ep) + "/cloturer", g.jeton(), Map.of("forcer", true)), 200);
    JsonNode distribution = api.get(base(ep) + "/distribution", g.jeton()).data();
    assertThat(distribution.path("totalNet").asInt()).isEqualTo(11500);
    assertThat(solde(g.jeton(), ep)).isZero();

    // ── Rotative : remise avec avance du gestionnaire, puis régularisation ──
    String rot =
        donnees
            .creerTontine(
                g.jeton(),
                "Caisse avance",
                Map.of("commissions", List.of(Map.of("type", "POURCENTAGE_JACKPOT", "valeur", 10))))
            .path("id")
            .asText();
    String m1 = donnees.ajouterMembre(g.jeton(), rot, awa.phone()).path("id").asText();
    String m2 = donnees.ajouterMembre(g.jeton(), rot, binta.phone()).path("id").asText();
    donnees.activer(g.jeton(), rot);
    String tour = donnees.ouvrirCycle(g.jeton(), rot).path("id").asText();
    TestDataFactory.attendre(encaisser(g.jeton(), rot, tour, m1, 1000), 201);
    TestDataFactory.attendre(
        api.put(
            base(rot) + "/cycles/" + tour + "/cloturer",
            g.jeton(),
            Map.of("modeRemise", "AVANCE_GESTIONNAIRE")),
        200);
    assertThat(parType(rot))
        .containsEntry("AVANCE_GESTIONNAIRE ENTREE", "1 × 800")
        .containsEntry("JACKPOT SORTIE", "1 × 1800");
    assertThat(solde(g.jeton(), rot)).isZero();
    TestDataFactory.attendre(encaisser(g.jeton(), rot, tour, m2, 1000), 201);
    assertThat(parType(rot))
        .containsEntry("REMBOURSEMENT_AVANCE SORTIE", "1 × 800")
        .containsEntry("COMMISSION_GESTIONNAIRE SORTIE", "1 × 200");
    assertThat(solde(g.jeton(), rot)).isZero();

    // ── Reconstitution : effacer, rejouer deux fois la section de V054, comparer ──
    Map<String, String> epargneDirect = parType(ep);
    Map<String, String> rotativeDirect = parType(rot);
    List<String> tontines = List.of(ep, rot);
    for (String t : tontines) {
      jdbc.update(
          "UPDATE dinthialma.retraits_epargne SET mouvement_id = NULL WHERE tontine_id = ?::uuid",
          t);
      jdbc.update("DELETE FROM dinthialma.mouvements_caisse WHERE tontine_id = ?::uuid", t);
    }
    String section = sectionReconstitution();
    jdbc.execute(section);
    Integer apresPremiere =
        jdbc.queryForObject("SELECT COUNT(*) FROM dinthialma.mouvements_caisse", Integer.class);
    jdbc.execute(section);
    assertThat(
            jdbc.queryForObject("SELECT COUNT(*) FROM dinthialma.mouvements_caisse", Integer.class))
        .isEqualTo(apresPremiere);

    assertThat(parType(ep)).isEqualTo(epargneDirect);
    assertThat(soldeEnBase(ep)).isEqualByComparingTo("0");
    // Rotative : seule l'avance restante est connue (0 ici) ; le reste est identique
    Map<String, String> rotativeAttendue = new TreeMap<>(rotativeDirect);
    rotativeAttendue.remove("AVANCE_GESTIONNAIRE ENTREE");
    rotativeAttendue.remove("REMBOURSEMENT_AVANCE SORTIE");
    assertThat(parType(rot)).isEqualTo(rotativeAttendue);
    assertThat(soldeEnBase(rot)).isEqualByComparingTo("0");
    assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM dinthialma.mouvements_caisse WHERE tontine_id IN"
                    + " (?::uuid, ?::uuid) AND reconstitue = FALSE",
                Integer.class,
                ep,
                rot))
        .isZero();
    assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM dinthialma.retraits_epargne WHERE tontine_id = ?::uuid"
                    + " AND mouvement_id IS NULL",
                Integer.class,
                ep))
        .isZero();
  }
}
