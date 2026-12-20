package com.africa.dinthialma_backend.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.africa.dinthialma_backend.common.util.Fuseau;
import com.africa.dinthialma_backend.notification.codeList.CanalRappel;
import com.africa.dinthialma_backend.notification.codeList.NatureRappel;
import com.africa.dinthialma_backend.notification.service.JournalRappels;
import com.africa.dinthialma_backend.notification.service.RappelsEcheanceService;
import com.africa.dinthialma_backend.notification.service.SchedulerService;
import com.africa.dinthialma_backend.support.AbstractIntegrationTest;
import com.africa.dinthialma_backend.support.TestDataFactory.TontineEnCours;
import com.africa.dinthialma_backend.support.TestDataFactory.Utilisateur;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Rappels d'échéance et cotisations manquantes (B26, lot 3) sur la vraie base. */
@DisplayName("Rappels d'échéance")
class RappelsEcheanceIT extends AbstractIntegrationTest {

  @Autowired private RappelsEcheanceService rappels;
  @Autowired private SchedulerService planificateur;
  @Autowired private JournalRappels journal;

  private List<String> types(Utilisateur u) {
    return api.get("/v1/notifications?size=100", u.jeton())
        .data()
        .path("content")
        .findValuesAsText("type");
  }

  private LocalDateTime echeance(TontineEnCours t) {
    JsonNode cycle =
        api.get(
                "/v1/tontines/" + t.tontineId() + "/cycles/" + t.cycleId(),
                t.gestionnaire().jeton())
            .data();
    return OffsetDateTime.parse(cycle.path("echeanceAt").asText())
        .atZoneSameInstant(Fuseau.DAKAR)
        .toLocalDateTime();
  }

  @Test
  @DisplayName("rappel envoyé une seule fois, puis cotisations manquantes au gestionnaire")
  void rappelUniqueEtManquantes() {
    TontineEnCours t = donnees.tontineEnCours("Rappels");
    LocalDateTime limite = echeance(t);

    rappels.traiter(limite.minusHours(1));
    rappels.traiter(limite.minusMinutes(30)); // second passage : l'index unique bloque le doublon
    assertThat(types(t.membre())).filteredOn("RAPPEL_COTISATION"::equals).hasSize(1);

    rappels.traiter(limite.plusMinutes(10));
    rappels.traiter(limite.plusHours(2));
    assertThat(types(t.gestionnaire())).filteredOn("COTISATIONS_MANQUANTES"::equals).hasSize(1);
  }

  @Test
  @DisplayName(
      "réservation en double : renvoie false sans exception (avant le correctif : la transaction"
          + " était annulée et tout le passage de l'échéance échouait)")
  void reservationEnDouble() {
    TontineEnCours t = donnees.tontineEnCours("Doublon");
    UUID echeanceId =
        UUID.fromString(
            api.get(
                    "/v1/tontines/" + t.tontineId() + "/cycles/" + t.cycleId(),
                    t.gestionnaire().jeton())
                .data()
                .path("echeances")
                .get(0)
                .path("id")
                .asText());
    UUID userId = UUID.fromString(t.membre().userId());

    assertThat(journal.reserver(echeanceId, userId, NatureRappel.VEILLE, CanalRappel.IN_APP))
        .isTrue();
    assertThat(journal.reserver(echeanceId, userId, NatureRappel.VEILLE, CanalRappel.IN_APP))
        .isFalse();
    // Autre canal, autre nature : réservations distinctes
    assertThat(journal.reserver(echeanceId, userId, NatureRappel.VEILLE, CanalRappel.WHATSAPP))
        .isTrue();
    assertThat(journal.reserver(echeanceId, userId, NatureRappel.HEURES_AVANT, CanalRappel.IN_APP))
        .isTrue();
  }

  @Test
  @DisplayName(
      "passage suivant : un membre déjà rappelé n'empêche pas de rappeler celui dont le paiement"
          + " vient d'être refusé")
  void passageSuivantApresRefus() {
    TontineEnCours t = donnees.tontineEnCours("Refusé ensuite");
    Utilisateur second = donnees.inscrire("Second");
    donnees.ajouterMembre(t.gestionnaire().jeton(), t.tontineId(), second.phone());
    String cotisationId =
        donnees.declarer(second.jeton(), t.tontineId(), t.cycleId(), 1000).path("id").asText();
    LocalDateTime limite = echeance(t);

    // 1er passage : seul le premier membre (sans déclaration) est rappelé
    rappels.traiter(limite.minusHours(1));
    assertThat(types(t.membre())).filteredOn("RAPPEL_COTISATION"::equals).hasSize(1);
    assertThat(types(second)).doesNotContain("RAPPEL_COTISATION");

    // Le paiement du second est refusé : il redevient « sans déclaration »
    api.put(
        "/v1/tontines/" + t.tontineId() + "/cotisations/" + cotisationId + "/refuser",
        t.gestionnaire().jeton(),
        Map.of("motif", "Transfert non reçu"));

    // 2e passage : le premier n'est pas rappelé deux fois, le second l'est
    rappels.traiter(limite.minusMinutes(30));
    assertThat(types(t.membre())).filteredOn("RAPPEL_COTISATION"::equals).hasSize(1);
    assertThat(types(second)).filteredOn("RAPPEL_COTISATION"::equals).hasSize(1);
  }

  @Test
  @DisplayName("membre ayant déclaré : aucun rappel ni signalement")
  void declarantEpargne() {
    TontineEnCours t = donnees.tontineEnCours("Déclarée");
    donnees.declarer(t.membre().jeton(), t.tontineId(), t.cycleId(), 1000);
    LocalDateTime limite = echeance(t);

    rappels.traiter(limite.minusHours(1));
    rappels.traiter(limite.plusHours(1));
    assertThat(types(t.membre())).doesNotContain("RAPPEL_COTISATION");
    assertThat(types(t.gestionnaire())).doesNotContain("COTISATIONS_MANQUANTES");
  }

  @Test
  @DisplayName("rappel quotidien de 8h (planificateur existant) : notification in-app enregistrée")
  void rappelQuotidienEnregistre() {
    TontineEnCours t = donnees.tontineEnCours("Quotidien");
    donnees.declarer(t.membre().jeton(), t.tontineId(), t.cycleId(), 1000);

    planificateur.rappelCotisationsEnAttente();

    assertThat(types(t.membre())).contains("RAPPEL_COTISATION");
  }
}
