package com.africa.dinthialma_backend.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.africa.dinthialma_backend.config.BootstrapProperties;
import com.africa.dinthialma_backend.config.GardeSecretsProduction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.ConfigurationPropertiesAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

@DisplayName("GardeSecretsProduction – secrets par défaut refusés en production (B59, R12)")
class GardeSecretsProductionTest {

  private static final String CLE_SURE = "une-cle-de-test-longue-de-plus-de-32-caracteres";

  private final ApplicationContextRunner contexte =
      new ApplicationContextRunner()
          .withConfiguration(AutoConfigurations.of(ConfigurationPropertiesAutoConfiguration.class))
          .withUserConfiguration(BootstrapProperties.class, GardeSecretsProduction.class);

  private ApplicationContextRunner production() {
    return contexte.withInitializer(c -> c.getEnvironment().setActiveProfiles("docker"));
  }

  @Test
  @DisplayName("clé absente, vide, de développement ou trop courte : refusée")
  void cle() {
    assertThat(GardeSecretsProduction.problemes(null, false, null))
        .containsExactly("TOKEN_ENCRYPTION_KEY absente ou vide");
    assertThat(GardeSecretsProduction.problemes("  ", false, null)).hasSize(1);
    assertThat(
            GardeSecretsProduction.problemes("dinthialma-default-key-change-in-prod!", false, null))
        .containsExactly("TOKEN_ENCRYPTION_KEY égale à la clé de développement");
    assertThat(GardeSecretsProduction.problemes("courte", false, null))
        .singleElement()
        .asString()
        .contains("trop courte");
    assertThat(GardeSecretsProduction.problemes(CLE_SURE, false, null)).isEmpty();
  }

  @Test
  @DisplayName("bootstrap actif avec mot de passe vide ou par défaut : refusé ; désactivé : ignoré")
  void bootstrap() {
    assertThat(GardeSecretsProduction.problemes(CLE_SURE, true, "password123")).hasSize(1);
    assertThat(GardeSecretsProduction.problemes(CLE_SURE, true, null)).hasSize(1);
    assertThat(GardeSecretsProduction.problemes(CLE_SURE, true, " ")).hasSize(1);
    assertThat(GardeSecretsProduction.problemes(CLE_SURE, true, "Un-Mot-De-Passe-Fort-1"))
        .isEmpty();
    assertThat(GardeSecretsProduction.problemes(CLE_SURE, false, "password123")).isEmpty();
  }

  @Test
  @DisplayName(
      "profil docker : démarrage refusé avec la clé de développement, sans afficher la clé")
  void demarrageRefuse() {
    production()
        .withPropertyValues(
            "app.security.token-encryption-key=dinthialma-default-key-change-in-prod!",
            "dinthialma.bootstrap.enabled=true",
            "dinthialma.bootstrap.password=password123")
        .run(
            c -> {
              assertThat(c).hasFailed();
              assertThat(c.getStartupFailure())
                  .rootCause()
                  .hasMessageContaining("clé de développement")
                  .hasMessageContaining("BOOTSTRAP_ENABLED")
                  .hasMessageNotContaining("dinthialma-default-key")
                  .hasMessageNotContaining("password123");
            });
  }

  @Test
  @DisplayName("profil docker avec des secrets sûrs : démarre ; hors docker : garde inactive")
  void demarrageAccepte() {
    production()
        .withPropertyValues(
            "app.security.token-encryption-key=" + CLE_SURE, "dinthialma.bootstrap.enabled=false")
        .run(c -> assertThat(c).hasNotFailed().hasSingleBean(GardeSecretsProduction.class));
    contexte
        .withPropertyValues("app.security.token-encryption-key=")
        .run(c -> assertThat(c).hasNotFailed().doesNotHaveBean(GardeSecretsProduction.class));
  }
}
