package com.africa.dinthialma_backend.integration;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.africa.dinthialma_backend.notification.service.SmsService;
import com.africa.dinthialma_backend.notification.service.WhatsappService;
import com.africa.dinthialma_backend.support.AbstractIntegrationTest;
import com.africa.dinthialma_backend.support.ApiClient.Reponse;
import com.africa.dinthialma_backend.support.TestDataFactory.TontineEnCours;
import com.africa.dinthialma_backend.support.TestDataFactory.Utilisateur;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

/**
 * Fiabilité des cotisations et des journaux (B59) : requête rejouée → 409 et non 500 (R8),
 * validations simultanées d'une même cotisation (R9), aucun numéro en clair dans les journaux
 * (R10).
 */
@DisplayName("Fiabilité : cotisations simultanées et journaux (B59, R8–R10)")
class FiabiliteCotisationIT extends AbstractIntegrationTest {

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
      "R8 : déclaration rejouée cinq fois en même temps → une seule créée, les autres 409"
          + " COTISATION_ALREADY_EXISTS, jamais 500")
  void declarationRejouee() {
    TontineEnCours t = donnees.tontineEnCours("Déclaration rejouée");
    String chemin = "/v1/tontines/" + t.tontineId() + "/cotisations";
    Map<String, Object> corps =
        Map.of("cycleId", t.cycleId(), "montant", 1000, "methodePaiement", "WAVE");

    List<Reponse> envois = enMemeTemps(5, () -> api.post(chemin, t.membre().jeton(), corps));

    assertThat(statut(envois, 201)).isEqualTo(1);
    assertThat(envois.stream().filter(r -> r.statut() != 201))
        .hasSize(4)
        .allSatisfy(
            r -> {
              assertThat(r.statut()).isEqualTo(409);
              assertThat(r.code()).isEqualTo("COTISATION_ALREADY_EXISTS");
            });
  }

  @Test
  @DisplayName(
      "R9 : quatre validations simultanées d'une même cotisation → une seule passe, les autres"
          + " COTISATION_NOT_PENDING ; le membre n'est notifié qu'une fois")
  void validationsSimultanees() {
    TontineEnCours t = donnees.tontineEnCours("Validations simultanées");
    String id =
        donnees.declarer(t.membre().jeton(), t.tontineId(), t.cycleId(), 1000).path("id").asText();
    String valider = "/v1/tontines/" + t.tontineId() + "/cotisations/" + id + "/valider";

    List<Reponse> validations =
        enMemeTemps(4, () -> api.put(valider, t.gestionnaire().jeton(), null));

    assertThat(statut(validations, 200)).isEqualTo(1);
    assertThat(validations.stream().filter(r -> r.statut() != 200).map(Reponse::code))
        .hasSize(3)
        .allMatch("COTISATION_NOT_PENDING"::equals);
    JsonNode notifs =
        api.get("/v1/notifications?size=50", t.membre().jeton()).data().path("content");
    assertThat(
            StreamSupport.stream(notifs.spliterator(), false)
                .filter(n -> "COTISATION_VALIDEE".equals(n.path("type").asText()))
                .count())
        .isEqualTo(1);
  }

  @Test
  @DisplayName(
      "R10 : inscription, OTP et ajout à une tontine : aucun numéro en clair dans les journaux de"
          + " l'application (hors simulation WhatsApp / SMS des tests)")
  void journauxSansNumero() {
    Logger racine = (Logger) LoggerFactory.getLogger("com.africa.dinthialma_backend");
    ListAppender<ILoggingEvent> journal = new ListAppender<>();
    journal.start();
    racine.addAppender(journal);
    try {
      Utilisateur g = donnees.inscrire("Gestionnaire");
      Utilisateur awa = donnees.inscrire("Awa");
      String tid = donnees.creerTontine(g.jeton(), "Journaux").path("id").asText();
      donnees.ajouterMembre(g.jeton(), tid, awa.phone());

      List<String> lignes =
          journal.list.stream()
              .filter(e -> !e.getLoggerName().equals(WhatsappService.class.getName()))
              .filter(e -> !e.getLoggerName().equals(SmsService.class.getName()))
              .map(ILoggingEvent::getFormattedMessage)
              .toList();
      assertThat(lignes).isNotEmpty();
      for (String numero : List.of(g.phoneNormalise(), awa.phoneNormalise())) {
        assertThat(lignes).noneMatch(l -> l.contains(numero));
      }
    } finally {
      racine.detachAppender(journal);
    }
  }
}
