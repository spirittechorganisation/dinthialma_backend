package com.africa.dinthialma_backend.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.africa.dinthialma_backend.support.AbstractIntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Documentation OpenAPI publiée : aucun schéma masqué par un nom en double (B58). */
@DisplayName("Documentation OpenAPI")
class OpenApiIT extends AbstractIntegrationTest {

  @Test
  @DisplayName(
      "B58 : schémas homonymes séparés (gagnants, demandes, refus) ; réponses typées documentées")
  void schemasDistincts() {
    JsonNode schemas = api.get("/api-docs", null).json().path("components").path("schemas");

    assertThat(schemas.path("GagnantCycleInfo").path("properties").has("montantVerse")).isTrue();
    assertThat(schemas.path("GagnantInfo").path("properties").has("montantRecu")).isTrue();
    assertThat(schemas.has("DemandeRetraitRequest")).isTrue();
    assertThat(schemas.has("DemandePrioriteRequest")).isTrue();
    assertThat(schemas.has("RefusRetraitRequest")).isTrue();
    assertThat(schemas.has("RefusPrioriteRequest")).isTrue();
    assertThat(schemas.has("RefusDemandeAdhesionRequest")).isTrue();
    assertThat(schemas.has("SimulationFraisResponse")).isTrue();
    assertThat(schemas.has("FraisMoyenPaiementResponse")).isTrue();
    assertThat(schemas.path("JackpotRecu").path("properties").has("montantVerse")).isTrue();
    assertThat(schemas.path("TontineCotisant").path("properties").has("montantAEnvoyer")).isTrue();
  }

  @Test
  @DisplayName("Lignes de l'import du cahier et de la distribution finale : deux schémas distincts")
  void lignesDistinctes() {
    JsonNode schemas = api.get("/api-docs", null).json().path("components").path("schemas");

    assertThat(schemas.has("Ligne")).isFalse();
    assertThat(schemas.path("LigneImportCahier").path("properties").has("motif")).isTrue();
    assertThat(schemas.path("LigneDistributionFinale").path("properties").has("montantVerse"))
        .isTrue();
    assertThat(
            schemas
                .path("RepriseImportResponse")
                .path("properties")
                .path("lignes")
                .path("items")
                .path("$ref")
                .asText())
        .endsWith("/LigneImportCahier");
    assertThat(
            schemas
                .path("DistributionFinaleResponse")
                .path("properties")
                .path("lignes")
                .path("items")
                .path("$ref")
                .asText())
        .endsWith("/LigneDistributionFinale");
  }
}
