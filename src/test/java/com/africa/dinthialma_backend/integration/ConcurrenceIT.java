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
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Requêtes simultanées sur une même tontine (B59, R3 et R4) : le verrou de la tontine fait passer
 * les opérations une à une, donc un double clic ou deux gestionnaires ne créent pas d'état
 * incohérent.
 */
@DisplayName("Concurrence : désignation des gagnants et retraits (B59)")
class ConcurrenceIT extends AbstractIntegrationTest {

  /** Lance {@code n} fois l'appel en même temps (départ commun) et rend les réponses. */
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

  private static long statut(List<Reponse> reponses, int statut) {
    return reponses.stream().filter(r -> r.statut() == statut).count();
  }

  @Test
  @DisplayName(
      "R3 : quatre tirages simultanés sur un tour sans gagnant → un seul passe, un seul gagnant")
  void tiragesSimultanes() {
    Utilisateur g = donnees.inscrire("Gestionnaire");
    String tid =
        donnees
            .creerTontine(g.jeton(), "Tirage simultané", Map.of("ordreBeneficiaire", "MANUEL"))
            .path("id")
            .asText();
    Utilisateur premier = donnees.inscrire("Awa");
    donnees.ajouterMembre(g.jeton(), tid, premier.phone());
    for (String prenom : List.of("Binta", "Coumba", "Dior")) {
      donnees.ajouterMembre(g.jeton(), tid, donnees.inscrire(prenom).phone());
    }
    donnees.activer(g.jeton(), tid);
    String cycleId = donnees.ouvrirCycle(g.jeton(), tid).path("id").asText();
    String cotisationId = donnees.declarer(premier.jeton(), tid, cycleId, 1000).path("id").asText();
    String base = "/v1/tontines/" + tid;
    TestDataFactory.attendre(
        api.put(base + "/cotisations/" + cotisationId + "/valider", g.jeton(), null), 200);
    TestDataFactory.attendre(
        api.put(base + "/cycles/" + cycleId + "/cloturer", g.jeton(), null), 200);

    List<Reponse> tirages =
        enMemeTemps(
            4,
            () ->
                api.patch(
                    base + "/cycles/" + cycleId + "/beneficiaire",
                    g.jeton(),
                    Map.of("membreIds", List.of())));

    assertThat(statut(tirages, 200)).isEqualTo(1);
    assertThat(statut(tirages, 400)).isEqualTo(3);
    JsonNode cycle = api.get(base + "/cycles/" + cycleId, g.jeton()).data();
    assertThat(cycle.path("gagnants")).hasSize(1);
  }

  @Test
  @DisplayName(
      "R4 : cinq retraits partiels simultanés de 3 000 F sur un solde de 10 000 F → trois passent,"
          + " deux sont refusés (solde insuffisant), solde final 1 000 F")
  void retraitsSimultanes() {
    Utilisateur g = donnees.inscrire("Gestionnaire");
    Map<String, Object> corps = new HashMap<>();
    corps.put("tontineType", "EVENEMENTIELLE");
    corps.put("rythmeIntervalle", 1);
    corps.put("rythmeUnite", "JOUR");
    corps.put("montantLibre", true);
    corps.put("dateDebut", LocalDate.now().toString());
    corps.put("dateEcheance", LocalDate.now().plusDays(3).toString());
    String tid = donnees.creerTontine(g.jeton(), "Retraits simultanés", corps).path("id").asText();
    String base = "/v1/tontines/" + tid;
    String membreId =
        donnees.ajouterMembre(g.jeton(), tid, donnees.inscrire("Awa").phone()).path("id").asText();
    donnees.activer(g.jeton(), tid);
    String jour1 =
        api.get(base + "/cycles?size=50&sort=numeroCycle,asc", g.jeton())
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
                membreId,
                "cycleId",
                jour1,
                "montant",
                10000,
                "methodePaiement",
                "CASH")),
        201);

    List<Reponse> retraits =
        enMemeTemps(
            5,
            () ->
                api.post(
                    base + "/retraits/admin",
                    g.jeton(),
                    Map.of(
                        "membreId",
                        membreId,
                        "nature",
                        "PARTIEL",
                        "montant",
                        3000,
                        "methodePaiement",
                        "CASH")));

    assertThat(statut(retraits, 201)).isEqualTo(3);
    assertThat(retraits.stream().filter(r -> r.statut() != 201).map(Reponse::code))
        .hasSize(2)
        .allMatch("RETRAIT_SOLDE_INSUFFISANT"::equals);
    assertThat(
            api.get(base + "/membres/" + membreId + "/solde", g.jeton())
                .data()
                .path("solde")
                .asInt())
        .isEqualTo(1000);
  }
}
