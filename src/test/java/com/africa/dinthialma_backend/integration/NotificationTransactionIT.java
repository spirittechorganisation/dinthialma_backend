package com.africa.dinthialma_backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.africa.dinthialma_backend.notification.codeList.NotificationType;
import com.africa.dinthialma_backend.notification.service.interfaces.NotificationService;
import com.africa.dinthialma_backend.support.AbstractIntegrationTest;
import com.africa.dinthialma_backend.support.TestDataFactory.Utilisateur;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * B59, R11 sur la vraie base : une notification impossible n'annule jamais l'opération métier qui
 * l'envoie (même transaction).
 */
@DisplayName("Notifications dans la transaction de l'appelant (B59, R11)")
class NotificationTransactionIT extends AbstractIntegrationTest {

  @Autowired private NotificationService notifications;
  @Autowired private PlatformTransactionManager transactionManager;
  @Autowired private JdbcTemplate jdbc;

  @Test
  @DisplayName(
      "destinataire absent ou inconnu, texte trop long : l'écriture métier est validée, la"
          + " notification longue est enregistrée tronquée")
  void notificationImpossibleSansEffet() {
    Utilisateur u = donnees.inscrire("Notifie");
    UUID userId = UUID.fromString(u.userId());
    String prenom = "Prénom-" + UUID.randomUUID().toString().substring(0, 8);

    assertThatCode(
            () ->
                new TransactionTemplate(transactionManager)
                    .executeWithoutResult(
                        statut -> {
                          // écriture métier de la même transaction
                          jdbc.update(
                              "UPDATE dinthialma.users SET first_name = ? WHERE id = ?",
                              prenom,
                              userId);
                          notifications.notify(
                              null, NotificationType.COTISATION_VALIDEE, "T", "C", null);
                          notifications.notify(
                              UUID.randomUUID(),
                              NotificationType.COTISATION_VALIDEE,
                              "T",
                              "C",
                              null);
                          notifications.notify(
                              userId,
                              NotificationType.COTISATIONS_MANQUANTES,
                              "Titre",
                              "x".repeat(800),
                              null);
                        }))
        .doesNotThrowAnyException();

    assertThat(
            jdbc.queryForObject(
                "SELECT first_name FROM dinthialma.users WHERE id = ?", String.class, userId))
        .isEqualTo(prenom);
    JsonNode notification =
        api.get("/v1/notifications?size=50", u.jeton()).data().path("content").get(0);
    assertThat(notification.path("type").asText()).isEqualTo("COTISATIONS_MANQUANTES");
    assertThat(notification.path("body").asText()).hasSize(500).endsWith("…");
  }
}
