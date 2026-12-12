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

/** Moyens de paiement des cotisations et référentiel des frais (B57, lot 1). */
@DisplayName("Moyens de paiement des cotisations (B57)")
class MoyensPaiementIT extends AbstractIntegrationTest {

  private static JsonNode ligne(JsonNode frais, String moyen, String operation) {
    return StreamSupport.stream(frais.spliterator(), false)
        .filter(
            f ->
                moyen.equals(f.path("moyen").asText())
                    && operation.equals(f.path("operation").asText()))
        .findFirst()
        .orElseThrow();
  }

  private JsonNode notification(Utilisateur u, String type) {
    JsonNode notifs = api.get("/v1/notifications?size=50", u.jeton()).data().path("content");
    return StreamSupport.stream(notifs.spliterator(), false)
        .filter(n -> type.equals(n.path("type").asText()))
        .findFirst()
        .orElseThrow();
  }

  @Test
  @DisplayName(
      "création : trois moyens par défaut, numéros réservés aux membres, montant à envoyer en"
          + " Orange Money ; aperçu d'invitation sans numéro ; moyen refusé ; moyens figés à"
          + " l'activation ; nouveau numéro notifié")
  void moyensDeCotisation() {
    Utilisateur g = donnees.inscrire("Gestionnaire");
    Utilisateur awa = donnees.inscrire("Awa");
    String tontineId = donnees.creerTontine(g.jeton(), "Moyens").path("id").asText();
    String base = "/v1/tontines/" + tontineId;

    JsonNode creee = api.get(base, g.jeton()).data();
    assertThat(creee.path("moyensPaiement").toString())
        .isEqualTo("[\"CASH\",\"WAVE\",\"ORANGE_MONEY\"]");
    assertThat(creee.path("numeroWave").asText()).isEqualTo(g.phoneNormalise());
    assertThat(creee.path("montantAEnvoyer").path("CASH").asInt()).isEqualTo(1000);
    assertThat(creee.path("montantAEnvoyer").path("ORANGE_MONEY").asInt()).isEqualTo(1008);

    String code =
        TestDataFactory.attendre(api.post(base + "/invitation", g.jeton(), null), 200)
            .data()
            .path("code")
            .asText();
    JsonNode apercu = api.get("/v1/public/invitations/" + code, null).data();
    assertThat(apercu.path("moyensPaiement")).hasSize(3);
    assertThat(apercu.has("numeroWave")).isFalse();

    String membreId = donnees.ajouterMembre(g.jeton(), tontineId, awa.phone()).path("id").asText();
    assertThat(api.get(base, awa.jeton()).data().path("numeroOrangeMoney").asText())
        .isEqualTo(g.phoneNormalise());
    // B58 : « Je cotise » porte les moyens, les numéros et la somme à envoyer
    JsonNode resume = api.get("/v1/me/summary", awa.jeton()).data().path("tontines").get(0);
    assertThat(resume.path("moyensPaiement")).hasSize(3);
    assertThat(resume.path("moyensRemise")).hasSize(3);
    assertThat(resume.path("numeroWave").asText()).isEqualTo(g.phoneNormalise());
    assertThat(resume.path("montantAEnvoyer").path("ORANGE_MONEY").asInt()).isEqualTo(1008);

    // Espèces seulement : un paiement Wave est refusé
    TestDataFactory.attendre(
        api.patch(base + "/reglages", g.jeton(), Map.of("moyensPaiement", List.of("CASH"))), 200);
    donnees.activer(g.jeton(), tontineId);
    String cycleId = donnees.ouvrirCycle(g.jeton(), tontineId).path("id").asText();
    Reponse wave =
        api.post(
            base + "/cotisations",
            awa.jeton(),
            Map.of("cycleId", cycleId, "montant", 1000, "methodePaiement", "WAVE"));
    assertThat(wave.statut()).isEqualTo(400);
    assertThat(wave.code()).isEqualTo("METHODE_NON_ACCEPTEE");
    TestDataFactory.attendre(
        api.post(
            base + "/cotisations/admin",
            g.jeton(),
            Map.of(
                "membreId",
                membreId,
                "cycleId",
                cycleId,
                "montant",
                1000,
                "methodePaiement",
                "CASH")),
        201);

    Reponse fige =
        api.patch(base + "/reglages", g.jeton(), Map.of("moyensPaiement", List.of("WAVE")));
    assertThat(fige.statut()).isEqualTo(400);
    assertThat(fige.code()).isEqualTo("MOYENS_NON_MODIFIABLES");

    TestDataFactory.attendre(
        api.patch(base + "/reglages", g.jeton(), Map.of("numeroWave", "221770000099")), 200);
    JsonNode numero = notification(awa, "NUMERO_PAIEMENT_MODIFIE");
    assertThat(numero.path("tontineId").asText()).isEqualTo(tontineId);
  }

  @Test
  @DisplayName(
      "B58, simulation publique des frais : sans jeton, trois moyens, Wave plafonné ; montant"
          + " invalide refusé")
  void simulationDesFrais() {
    JsonNode s = api.get("/v1/public/frais-paiement/simulation?montant=5000", null).data();
    assertThat(s.path("montant").asInt()).isEqualTo(5000);
    assertThat(s.path("montantAEnvoyer").path("ORANGE_MONEY").asInt()).isEqualTo(5040);
    assertThat(s.path("remise")).hasSize(3);
    JsonNode wave = s.path("remise").get(1);
    assertThat(wave.path("moyen").asText()).isEqualTo("WAVE");
    assertThat(wave.path("frais").asInt()).isEqualTo(50);
    assertThat(wave.path("montantVerse").asInt()).isEqualTo(4950);
    assertThat(s.path("remise").get(2).path("fraisRetraitMembre").asInt()).isEqualTo(40);

    JsonNode plafond =
        api.get("/v1/public/frais-paiement/simulation?montant=1000000&moyens=WAVE", null).data();
    assertThat(plafond.path("remise")).hasSize(1);
    assertThat(plafond.path("remise").get(0).path("frais").asInt()).isEqualTo(5000);

    for (String invalide : List.of("", "?montant=0", "?montant=12.5", "?montant=-3")) {
      Reponse r = api.get("/v1/public/frais-paiement/simulation" + invalide, null);
      assertThat(r.statut()).as(invalide).isEqualTo(400);
    }
  }

  @Test
  @DisplayName(
      "référentiel public des frais ; modification SUPER_ADMIN répercutée sur le montant à"
          + " envoyer ; refusée pour un gestionnaire")
  void referentielDesFrais() {
    JsonNode frais = api.get("/v1/public/frais-paiement", null).data();
    assertThat(frais).hasSize(3);
    assertThat(ligne(frais, "WAVE", "TRANSFERT").path("plafond").asInt()).isEqualTo(5000);
    JsonNode orangeRetrait = ligne(frais, "ORANGE_MONEY", "RETRAIT");
    assertThat(orangeRetrait.path("taux").decimalValue()).isEqualByComparingTo("0.80");
    String chemin = "/v1/admin/frais-paiement/" + orangeRetrait.path("id").asText();

    Utilisateur g = donnees.inscrire("Gestionnaire");
    assertThat(api.put(chemin, g.jeton(), Map.of("taux", 1)).statut()).isEqualTo(403);

    Utilisateur admin = donnees.superAdmin();
    try {
      TestDataFactory.attendre(api.put(chemin, admin.jeton(), Map.of("taux", 1)), 200);
      String tontineId = donnees.creerTontine(g.jeton(), "Taux modifié").path("id").asText();
      assertThat(
              api.get("/v1/tontines/" + tontineId, g.jeton())
                  .data()
                  .path("montantAEnvoyer")
                  .path("ORANGE_MONEY")
                  .asInt())
          .isEqualTo(1010);
    } finally {
      TestDataFactory.attendre(api.put(chemin, admin.jeton(), Map.of("taux", 0.80)), 200);
    }
  }

  @Test
  @DisplayName(
      "lot 2 : le membre choisit Wave, l'aperçu donne les frais par moyen, la remise retire 1 %,"
          + " le gestionnaire passe ensuite en espèces ; moyen non proposé refusé")
  void moyensDeReception() {
    Utilisateur g = donnees.inscrire("Gestionnaire");
    Utilisateur awa = donnees.inscrire("Awa");
    Utilisateur binta = donnees.inscrire("Binta");
    String tontineId = donnees.creerTontine(g.jeton(), "Remise").path("id").asText();
    String base = "/v1/tontines/" + tontineId;
    String awaId = donnees.ajouterMembre(g.jeton(), tontineId, awa.phone()).path("id").asText();
    String bintaId = donnees.ajouterMembre(g.jeton(), tontineId, binta.phone()).path("id").asText();
    TestDataFactory.attendre(
        api.patch(base + "/reglages", g.jeton(), Map.of("moyensRemise", List.of("CASH", "WAVE"))),
        200);
    assertThat(api.get(base, g.jeton()).data().path("moyensRemise").toString())
        .isEqualTo("[\"CASH\",\"WAVE\"]");

    Reponse refuse =
        api.patch(
            base + "/membres/" + awaId + "/moyen-remise",
            awa.jeton(),
            Map.of("moyen", "ORANGE_MONEY"));
    assertThat(refuse.code()).isEqualTo("MOYEN_REMISE_NON_ACCEPTE");
    TestDataFactory.attendre(
        api.patch(
            base + "/membres/" + awaId + "/moyen-remise", awa.jeton(), Map.of("moyen", "WAVE")),
        200);
    JsonNode resume = api.get("/v1/me/summary", awa.jeton()).data().path("tontines").get(0);
    assertThat(resume.path("moyenRemisePrefere").asText()).isEqualTo("WAVE");

    donnees.activer(g.jeton(), tontineId);
    String cycleId = donnees.ouvrirCycle(g.jeton(), tontineId).path("id").asText();
    for (String membreId : List.of(awaId, bintaId)) {
      TestDataFactory.attendre(
          api.post(
              base + "/cotisations/admin",
              g.jeton(),
              Map.of(
                  "membreId",
                  membreId,
                  "cycleId",
                  cycleId,
                  "montant",
                  1000,
                  "methodePaiement",
                  "CASH")),
          201);
    }
    String cycle = base + "/cycles/" + cycleId;
    JsonNode apercu = api.get(cycle + "/remise/apercu", g.jeton()).data();
    JsonNode wave =
        StreamSupport.stream(apercu.path("moyensRemise").spliterator(), false)
            .filter(m -> "WAVE".equals(m.path("moyen").asText()))
            .findFirst()
            .orElseThrow();
    assertThat(wave.path("montantBrut").asInt()).isEqualTo(2000);
    assertThat(wave.path("frais").asInt()).isEqualTo(20);
    assertThat(wave.path("montantVerse").asInt()).isEqualTo(1980);

    JsonNode remis =
        TestDataFactory.attendre(api.put(cycle + "/cloturer", g.jeton(), null), 200).data();
    JsonNode gagnant = remis.path("gagnants").get(0);
    assertThat(gagnant.path("membreId").asText()).isEqualTo(awaId);
    assertThat(gagnant.path("moyenRemise").asText()).isEqualTo("WAVE");
    assertThat(gagnant.path("fraisRemise").asInt()).isEqualTo(20);
    assertThat(gagnant.path("montantVerse").asInt()).isEqualTo(1980);

    JsonNode change =
        TestDataFactory.attendre(
                api.patch(
                    cycle + "/gagnants/" + awaId + "/moyen-remise",
                    g.jeton(),
                    Map.of("moyen", "CASH")),
                200)
            .data();
    assertThat(change.path("gagnants").get(0).path("montantVerse").asInt()).isEqualTo(2000);

    // B58 : la notification mène au tour, « Mes jackpots » donne le moyen et la somme versée
    JsonNode notif = notification(awa, "JACKPOT_DISTRIBUE");
    assertThat(notif.path("tontineId").asText()).isEqualTo(tontineId);
    assertThat(notif.path("cycleId").asText()).isEqualTo(cycleId);
    JsonNode recu = api.get("/v1/me/jackpots", awa.jeton()).data().path("recus").get(0);
    assertThat(recu.path("moyenRemise").asText()).isEqualTo("CASH");
    assertThat(recu.path("fraisRemise").asInt()).isZero();
    assertThat(recu.path("montantVerse").asInt()).isEqualTo(2000);
  }

  /** Ligne de moyen dans une liste {@code moyensRemise}. */
  private static JsonNode moyen(JsonNode moyens, String moyen) {
    return StreamSupport.stream(moyens.spliterator(), false)
        .filter(m -> moyen.equals(m.path("moyen").asText()))
        .findFirst()
        .orElseThrow();
  }

  @Test
  @DisplayName(
      "lot 3 : retrait et répartition finale d'une épargne partent par le moyen préféré, frais"
          + " Wave retirés ; moyen non proposé refusé ; moyen changé après la distribution")
  void moyensSurEpargne() {
    Utilisateur g = donnees.inscrire("Gestionnaire");
    Utilisateur awa = donnees.inscrire("Awa");
    Map<String, Object> corps = new HashMap<>();
    corps.put("tontineType", "EVENEMENTIELLE");
    corps.put("rythmeIntervalle", 1);
    corps.put("rythmeUnite", "JOUR");
    corps.put("montantLibre", true);
    corps.put("dateDebut", LocalDate.now().toString());
    corps.put("dateEcheance", LocalDate.now().plusDays(1).toString());
    corps.put("regleRetrait", "LIBRE");
    corps.put("moyensRemise", List.of("CASH", "WAVE"));
    String tontineId = donnees.creerTontine(g.jeton(), "Épargne Wave", corps).path("id").asText();
    String base = "/v1/tontines/" + tontineId;
    String awaId = donnees.ajouterMembre(g.jeton(), tontineId, awa.phone()).path("id").asText();
    TestDataFactory.attendre(
        api.patch(
            base + "/membres/" + awaId + "/moyen-remise", awa.jeton(), Map.of("moyen", "WAVE")),
        200);
    donnees.activer(g.jeton(), tontineId);
    String cycleId =
        api.get(base + "/cycles?size=10", g.jeton())
            .data()
            .path("content")
            .get(0)
            .path("id")
            .asText();
    TestDataFactory.attendre(
        api.post(
            base + "/cotisations/admin",
            g.jeton(),
            Map.of(
                "membreId",
                awaId,
                "cycleId",
                cycleId,
                "montant",
                10000,
                "methodePaiement",
                "CASH")),
        201);

    Reponse refuse =
        api.post(
            base + "/retraits/admin",
            g.jeton(),
            Map.of(
                "membreId",
                awaId,
                "nature",
                "PARTIEL",
                "montant",
                2000,
                "methodePaiement",
                "ORANGE_MONEY"));
    assertThat(refuse.code()).isEqualTo("MOYEN_REMISE_NON_ACCEPTE");
    JsonNode retrait =
        TestDataFactory.attendre(
                api.post(
                    base + "/retraits/admin",
                    g.jeton(),
                    Map.of("membreId", awaId, "nature", "PARTIEL", "montant", 2000)),
                201)
            .data();
    assertThat(retrait.path("methodePaiement").asText()).isEqualTo("WAVE");
    assertThat(retrait.path("fraisRemise").asInt()).isEqualTo(20);
    assertThat(retrait.path("montantVerse").asInt()).isEqualTo(1980);
    assertThat(retrait.path("soldeRestant").asInt()).isEqualTo(8000);

    JsonNode solde = api.get(base + "/membres/" + awaId + "/solde", awa.jeton()).data();
    assertThat(solde.path("moyenRemise").asText()).isEqualTo("WAVE");
    assertThat(moyen(solde.path("moyensRemise"), "WAVE").path("montantVerse").asInt())
        .isEqualTo(7920);

    TestDataFactory.attendre(api.put(base + "/cloturer", g.jeton(), Map.of("forcer", true)), 200);
    JsonNode ligne = api.get(base + "/distribution", awa.jeton()).data().path("lignes").get(0);
    assertThat(ligne.path("montantNet").asInt()).isEqualTo(8000);
    assertThat(ligne.path("moyenRemise").asText()).isEqualTo("WAVE");
    assertThat(ligne.path("fraisRemise").asInt()).isEqualTo(80);
    assertThat(ligne.path("montantVerse").asInt()).isEqualTo(7920);

    JsonNode change =
        TestDataFactory.attendre(
                api.patch(
                    base + "/distribution/" + awaId + "/moyen-remise",
                    g.jeton(),
                    Map.of("moyen", "CASH")),
                200)
            .data();
    assertThat(change.path("totalFraisRemise").asInt()).isZero();
    assertThat(change.path("lignes").get(0).path("montantVerse").asInt()).isEqualTo(8000);
  }
}
