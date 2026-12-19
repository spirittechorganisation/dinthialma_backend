package com.africa.dinthialma_backend.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.africa.dinthialma_backend.support.AbstractIntegrationTest;
import com.africa.dinthialma_backend.support.ApiClient.Reponse;
import com.africa.dinthialma_backend.support.TestDataFactory;
import com.africa.dinthialma_backend.support.TestDataFactory.Utilisateur;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Reprise d'une épargne déjà commencée sur un cahier (B41, lot 1) : soldes de départ, tour de
 * reprise n° 0, gel, et prise en compte dans le solde et la distribution finale.
 */
@DisplayName("Reprise d'une tontine déjà commencée")
class RepriseIT extends AbstractIntegrationTest {

  private record Epargne(
      Utilisateur gestionnaire,
      Utilisateur awa,
      String tontineId,
      String awaId,
      String bintaId,
      Utilisateur binta) {

    String base() {
      return "/v1/tontines/" + tontineId;
    }
  }

  private Epargne epargne(String nom, boolean activer) {
    Utilisateur gestionnaire = donnees.inscrire("Gestionnaire");
    Utilisateur awa = donnees.inscrire("Awa");
    Utilisateur binta = donnees.inscrire("Binta");
    Map<String, Object> corps = new HashMap<>();
    corps.put("tontineType", "EVENEMENTIELLE");
    corps.put("frequence", "JOURNALIERE");
    corps.put("dateEcheance", LocalDate.now().plusDays(3).toString());
    String g = gestionnaire.jeton();
    String tontineId = donnees.creerTontine(g, nom, corps).path("id").asText();
    String awaId = donnees.ajouterMembre(g, tontineId, awa.phone()).path("id").asText();
    String bintaId = donnees.ajouterMembre(g, tontineId, binta.phone()).path("id").asText();
    if (activer) {
      donnees.activer(g, tontineId);
    }
    return new Epargne(gestionnaire, awa, tontineId, awaId, bintaId, binta);
  }

  private static Map<String, Object> reprise(LocalDate cahier, Object... membreMontant) {
    List<Map<String, Object>> soldes = new java.util.ArrayList<>();
    for (int i = 0; i < membreMontant.length; i += 2) {
      soldes.add(Map.of("membreId", membreMontant[i], "montant", membreMontant[i + 1]));
    }
    return Map.of("dateDebutReelle", cahier.toString(), "soldes", soldes);
  }

  private List<JsonNode> tours(Epargne e) {
    JsonNode page =
        api.get(e.base() + "/cycles?size=50&sort=numeroCycle,asc", e.gestionnaire().jeton())
            .data()
            .path("content");
    return StreamSupport.stream(page.spliterator(), false).toList();
  }

  private int solde(Epargne e, String membreId) {
    return api.get(e.base() + "/membres/" + membreId + "/solde", e.gestionnaire().jeton())
        .data()
        .path("solde")
        .asInt();
  }

  private boolean aRecu(Utilisateur u, String type) {
    JsonNode notifs = api.get("/v1/notifications?size=50", u.jeton()).data().path("content");
    return StreamSupport.stream(notifs.spliterator(), false)
        .anyMatch(n -> type.equals(n.path("type").asText()));
  }

  @Test
  @DisplayName(
      "soldes de départ sur le tour n° 0, visibles du membre, comptés dans le solde ; gel,"
          + " message SOLDE_DEPART, puis distribution finale qui les inclut")
  void repriseJusquALaDistribution() {
    Epargne e = epargne("Epargne du cahier", true);
    String g = e.gestionnaire().jeton();
    LocalDate cahier = LocalDate.now().minusDays(21);

    JsonNode r =
        TestDataFactory.attendre(
                api.put(
                    e.base() + "/reprise",
                    g,
                    reprise(cahier, e.awaId(), 42000, e.bintaId(), 36000)),
                200)
            .data();
    assertThat(r.path("statut").asText()).isEqualTo("OUVERTE");
    assertThat(r.path("total").asInt()).isEqualTo(78000);
    assertThat(r.path("soldes")).hasSize(2);

    JsonNode tourZero = tours(e).get(0);
    assertThat(tourZero.path("numeroCycle").asInt()).isZero();
    assertThat(tourZero.path("statut").asText()).isEqualTo("TERMINE");
    assertThat(tourZero.path("dateDebut").asText()).isEqualTo(cahier.toString());
    assertThat(tours(e).get(1).path("statut").asText()).isEqualTo("EN_COURS");

    JsonNode vueMembre = api.get(e.base() + "/reprise", e.awa().jeton()).data();
    assertThat(vueMembre.path("soldes")).hasSize(1);
    assertThat(vueMembre.path("soldes").get(0).path("montant").asInt()).isEqualTo(42000);
    assertThat(api.get(e.base(), g).data().path("dateDebutReelle").asText())
        .isEqualTo(cahier.toString());

    // Le tour de reprise ne se paie pas ; la cotisation du jour s'ajoute au solde de départ
    Reponse surReprise =
        api.post(
            e.base() + "/cotisations",
            e.awa().jeton(),
            Map.of(
                "cycleId",
                tourZero.path("id").asText(),
                "montant",
                1000,
                "methodePaiement",
                "WAVE"));
    assertThat(surReprise.statut()).isEqualTo(400);
    assertThat(surReprise.code()).isEqualTo("TOUR_DE_REPRISE");
    TestDataFactory.attendre(
        api.post(
            e.base() + "/cotisations/admin",
            g,
            Map.of(
                "membreId",
                e.awaId(),
                "cycleId",
                tours(e).get(1).path("id").asText(),
                "montant",
                1000,
                "methodePaiement",
                "CASH")),
        201);
    assertThat(solde(e, e.awaId())).isEqualTo(43000);

    // Lot 2 : solde de départ dans le résumé du membre et dans son fil, daté du début du cahier
    JsonNode resume =
        StreamSupport.stream(
                api.get("/v1/me/summary", e.awa().jeton()).data().path("tontines").spliterator(),
                false)
            .filter(t -> e.tontineId().equals(t.path("tontineId").asText()))
            .findFirst()
            .orElseThrow();
    assertThat(resume.path("soldeReprise").asInt()).isEqualTo(42000);
    assertThat(resume.path("dateDebutReelle").asText()).isEqualTo(cahier.toString());
    assertThat(resume.path("totalCotiseValide").asInt()).isEqualTo(43000);
    JsonNode fil =
        api.get("/v1/me/activite?mode=COTISE&tontineId=" + e.tontineId(), e.awa().jeton())
            .data()
            .path("content");
    JsonNode ligneReprise =
        StreamSupport.stream(fil.spliterator(), false)
            .filter(l -> "REPRISE".equals(l.path("type").asText()))
            .findFirst()
            .orElseThrow();
    assertThat(ligneReprise.path("montant").asInt()).isEqualTo(42000);
    assertThat(ligneReprise.path("date").asText()).startsWith(cahier.toString());
    assertThat(ligneReprise.path("libelle").asText()).startsWith("Solde de départ (cahier)");
    assertThat(fil.get(fil.size() - 1).path("type").asText()).isEqualTo("REPRISE");

    JsonNode figee =
        TestDataFactory.attendre(api.post(e.base() + "/reprise/figer", g, null), 200).data();
    assertThat(figee.path("statut").asText()).isEqualTo("FIGEE");
    assertThat(aRecu(e.awa(), "SOLDE_DEPART")).isTrue();
    Reponse apresGel = api.put(e.base() + "/reprise", g, reprise(cahier, e.awaId(), 50000));
    assertThat(apresGel.statut()).isEqualTo(400);
    assertThat(apresGel.code()).isEqualTo("REPRISE_FIGEE");

    TestDataFactory.attendre(api.put(e.base() + "/cloturer", g, Map.of("forcer", true)), 200);
    JsonNode distribution = api.get(e.base() + "/distribution", g).data();
    assertThat(distribution.path("totalCotise").asInt()).isEqualTo(79000);
    JsonNode partAwa =
        StreamSupport.stream(distribution.path("lignes").spliterator(), false)
            .filter(l -> e.awaId().equals(l.path("membreId").asText()))
            .findFirst()
            .orElseThrow();
    assertThat(partAwa.path("montantNet").asInt()).isEqualTo(43000);
  }

  @Test
  @DisplayName(
      "reprise saisie en BROUILLON : l'activation génère quand même les tours ; premier retrait"
          + " = gel automatique ; rotative refusée")
  void brouillonPuisRetrait() {
    Epargne e = epargne("Epargne en brouillon", false);
    String g = e.gestionnaire().jeton();
    TestDataFactory.attendre(
        api.put(
            e.base() + "/reprise",
            g,
            reprise(LocalDate.now().minusDays(5), e.awaId(), 5000, e.bintaId(), 4000)),
        200);

    donnees.activer(g, e.tontineId());
    List<JsonNode> tours = tours(e);
    assertThat(tours).hasSize(5);
    assertThat(tours.get(0).path("numeroCycle").asInt()).isZero();
    assertThat(tours.get(1).path("statut").asText()).isEqualTo("EN_COURS");

    TestDataFactory.attendre(
        api.post(
            e.base() + "/retraits/admin",
            g,
            Map.of(
                "membreId",
                e.awaId(),
                "nature",
                "PARTIEL",
                "montant",
                2000,
                "methodePaiement",
                "CASH")),
        201);
    assertThat(api.get(e.base() + "/reprise", g).data().path("statut").asText()).isEqualTo("FIGEE");
    assertThat(solde(e, e.awaId())).isEqualTo(3000);

    String rotative = donnees.creerTontine(g, "Rotative").path("id").asText();
    Reponse refus =
        api.put("/v1/tontines/" + rotative + "/reprise", g, reprise(LocalDate.now().minusDays(5)));
    assertThat(refus.statut()).isEqualTo(400);
    assertThat(refus.code()).isEqualTo("REPRISE_NON_AUTORISEE");
  }

  @Test
  @DisplayName(
      "B41 lot 3 : import du cahier détaillé — simulation, tout ou rien, import, double comptage"
          + " refusé, activité datée, annulation puis réimport, gel avec un message par membre")
  void importDuCahier() {
    Epargne e = epargne("Cahier importé", true);
    String g = e.gestionnaire().jeton();
    LocalDate j10 = LocalDate.now().minusDays(10);
    LocalDate j9 = LocalDate.now().minusDays(9);
    java.time.format.DateTimeFormatter fr =
        java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");
    String valide =
        "telephone;date;montant;note\n"
            + e.awa().phone()
            + ";"
            + fr.format(j10)
            + ";1000;page 1\n"
            + e.awa().phone()
            + ";"
            + fr.format(j9)
            + ";1 000;\n"
            + e.binta().phone()
            + ";"
            + j9
            + ";2500;page 2\n";
    String avecRejet = valide + "+221 70 000 00 00;" + fr.format(j9) + ";500;\n";

    // Simulation : rapport, rien d'écrit
    JsonNode simulation =
        TestDataFactory.attendre(
                api.postFichier(
                    e.base() + "/reprise/import?simulation=true",
                    g,
                    "fichier",
                    "cahier.csv",
                    avecRejet.getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                200)
            .data();
    assertThat(simulation.path("simulation").asBoolean()).isTrue();
    assertThat(simulation.path("lignesRejetees").asInt()).isEqualTo(1);
    assertThat(simulation.path("lignes").get(3).path("motif").asText()).isEqualTo("MEMBRE_INCONNU");
    assertThat(api.get(e.base() + "/reprise", g).data().path("nombreLignes").asInt()).isZero();

    // Tout ou rien : 400 avec le rapport, rien d'écrit
    Reponse rejet =
        api.postFichier(
            e.base() + "/reprise/import",
            g,
            "fichier",
            "cahier.csv",
            avecRejet.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    assertThat(rejet.statut()).isEqualTo(400);
    assertThat(rejet.code()).isEqualTo("REPRISE_IMPORT_REJETE");
    assertThat(rejet.data().path("lignes").get(3).path("numero").asInt()).isEqualTo(5);
    assertThat(api.get(e.base() + "/reprise", g).data().path("nombreLignes").asInt()).isZero();

    // Import réel
    JsonNode rapport =
        TestDataFactory.attendre(
                api.postFichier(
                    e.base() + "/reprise/import",
                    g,
                    "fichier",
                    "cahier.csv",
                    valide.getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                200)
            .data();
    assertThat(rapport.path("importe").asBoolean()).isTrue();
    assertThat(rapport.path("total").asInt()).isEqualTo(4500);
    JsonNode reprise = api.get(e.base() + "/reprise", g).data();
    assertThat(reprise.path("mode").asText()).isEqualTo("IMPORT");
    assertThat(reprise.path("nombreLignes").asInt()).isEqualTo(3);
    assertThat(reprise.path("nombreMembres").asInt()).isEqualTo(2);
    assertThat(reprise.path("dateDebutReelle").asText()).isEqualTo(j10.toString());
    assertThat(solde(e, e.awaId())).isEqualTo(2000);
    assertThat(solde(e, e.bintaId())).isEqualTo(2500);

    // Double comptage refusé dans les deux sens
    Reponse soldes = api.put(e.base() + "/reprise", g, reprise(j10, e.awaId(), 5000));
    assertThat(soldes.statut()).isEqualTo(409);
    assertThat(soldes.code()).isEqualTo("REPRISE_DEJA_SAISIE");
    Reponse encore =
        api.postFichier(
            e.base() + "/reprise/import",
            g,
            "fichier",
            "cahier.csv",
            valide.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    assertThat(encore.statut()).isEqualTo(409);
    assertThat(encore.data().path("mode").asText()).isEqualTo("IMPORT");

    // Activité de la membre : chaque versement à sa date
    List<String> dates =
        StreamSupport.stream(
                api.get("/v1/me/activite?type=REPRISE", e.awa().jeton())
                    .data()
                    .path("content")
                    .spliterator(),
                false)
            .map(a -> a.path("date").asText().substring(0, 10))
            .toList();
    assertThat(dates).containsExactly(j9.toString(), j10.toString());

    // Annulation puis réimport
    JsonNode annule =
        TestDataFactory.attendre(api.delete(e.base() + "/reprise/import", g), 200).data();
    assertThat(annule.path("nombreLignes").asInt()).isZero();
    assertThat(solde(e, e.awaId())).isZero();
    TestDataFactory.attendre(
        api.postFichier(
            e.base() + "/reprise/import",
            g,
            "fichier",
            "cahier.csv",
            valide.getBytes(java.nio.charset.StandardCharsets.UTF_8)),
        200);

    // Gel : un seul message par membre, avec son total
    TestDataFactory.attendre(api.post(e.base() + "/reprise/figer", g, null), 200);
    long messagesAwa =
        StreamSupport.stream(
                api.get("/v1/notifications?size=50", e.awa().jeton())
                    .data()
                    .path("content")
                    .spliterator(),
                false)
            .filter(n -> "SOLDE_DEPART".equals(n.path("type").asText()))
            .peek(n -> assertThat(n.path("body").asText()).contains("2000 FCFA"))
            .count();
    assertThat(messagesAwa).isEqualTo(1);
    assertThat(
            api.postFichier(
                    e.base() + "/reprise/import",
                    g,
                    "fichier",
                    "cahier.csv",
                    valide.getBytes(java.nio.charset.StandardCharsets.UTF_8))
                .code())
        .isEqualTo("REPRISE_FIGEE");
  }
}
