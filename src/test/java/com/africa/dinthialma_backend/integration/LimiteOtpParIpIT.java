package com.africa.dinthialma_backend.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.africa.dinthialma_backend.auth.service.impl.OtpGardeServiceImpl;
import com.africa.dinthialma_backend.auth.service.interfaces.OtpGardeService;
import com.africa.dinthialma_backend.support.AbstractIntegrationTest;
import com.africa.dinthialma_backend.support.ApiClient.Reponse;
import com.africa.dinthialma_backend.support.TestDataFactory;
import com.africa.dinthialma_backend.support.TestDataFactory.Utilisateur;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;
import java.util.function.Supplier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Limite des OTP par adresse IP sur la vraie base (V056) et derrière le ForwardedHeaderFilter : le
 * serveur de test reçoit les requêtes de 127.0.0.1, un « proxy de confiance ». La limite,
 * désactivée par défaut, est activée le temps de chaque test.
 */
@DisplayName("Limite des envois d'OTP par adresse IP (V056)")
class LimiteOtpParIpIT extends AbstractIntegrationTest {

  private static final String ENVOI = "/v1/auth/register/send-otp";

  @Autowired private OtpGardeService otpGarde;
  @Autowired private JdbcTemplate jdbc;

  /** Exécute {@code test} avec la limite active et 2 envois par heure. */
  private <T> T avecLimite(Supplier<T> test) {
    OtpGardeServiceImpl cible = AopTestUtils.getTargetObject(otpGarde);
    Object actif = ReflectionTestUtils.getField(cible, "limiteIpActive");
    Object parHeure = ReflectionTestUtils.getField(cible, "maxParIpHeure");
    try {
      ReflectionTestUtils.setField(cible, "limiteIpActive", true);
      ReflectionTestUtils.setField(cible, "maxParIpHeure", 2);
      return test.get();
    } finally {
      ReflectionTestUtils.setField(cible, "limiteIpActive", actif);
      ReflectionTestUtils.setField(cible, "maxParIpHeure", parHeure);
    }
  }

  private Reponse demander(String xForwardedFor) {
    Map<String, String> entetes =
        xForwardedFor == null ? Map.of() : Map.of("X-Forwarded-For", xForwardedFor);
    return api.postAvecEntetes(
        ENVOI, null, Map.of("phone", TestDataFactory.nouveauTelephone()), entetes);
  }

  @Test
  @DisplayName(
      "valeur forgée par le client à gauche, changée à chaque demande : la 3ᵉ est refusée"
          + " (429), l'adresse posée par le proxy (à droite) est comptée, en empreinte")
  void valeurForgeeIgnoree() {
    String client = "203.0.113." + (System.nanoTime() % 200 + 20);
    Reponse[] reponses =
        avecLimite(
            () ->
                new Reponse[] {
                  demander("198.51.100.1, " + client),
                  demander("198.51.100.2, " + client),
                  demander("198.51.100.3, " + client)
                });

    assertThat(reponses[0].statut()).isEqualTo(200);
    assertThat(reponses[1].statut()).isEqualTo(200);
    assertThat(reponses[2].statut()).isEqualTo(429);
    assertThat(reponses[2].code()).isEqualTo("OTP_RATE_LIMITED");
    JsonNode data = reponses[2].data();
    assertThat(data.path("retryAfterSeconds").asLong()).isPositive();
    Integer enClair =
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM dinthialma.envois_otp WHERE ip_empreinte LIKE ?",
            Integer.class,
            "%" + client + "%");
    assertThat(enClair).isZero();
  }

  @Test
  @DisplayName(
      "sans X-Forwarded-For (adresse du proxy seule) : aucune limite par IP, les utilisateurs ne"
          + " sont pas regroupés sous l'adresse du proxy")
  void sansEnteteNonRegroupe() {
    Reponse[] reponses =
        avecLimite(() -> new Reponse[] {demander(null), demander(null), demander(null)});

    assertThat(reponses).allSatisfy(r -> assertThat(r.statut()).isEqualTo(200));
  }

  @Test
  @DisplayName("désactivée (défaut) : la même adresse peut demander au-delà des seuils")
  void desactiveeParDefaut() {
    String client = "203.0.113." + (System.nanoTime() % 200 + 20);
    OtpGardeServiceImpl cible = AopTestUtils.getTargetObject(otpGarde);
    assertThat(ReflectionTestUtils.getField(cible, "limiteIpActive")).isEqualTo(false);

    for (int i = 0; i < 4; i++) {
      assertThat(demander(client).statut()).isEqualTo(200);
    }
  }

  @Test
  @DisplayName(
      "console : compteurs réservés au SUPER_ADMIN (403 sinon), solde INCONNU en mode simulé,"
          + " aucune donnée secrète")
  void statistiques() {
    Utilisateur membre = donnees.inscrire("Compteurs");
    Utilisateur admin = donnees.superAdmin();

    assertThat(api.get("/v1/admin/envois/statistiques", membre.jeton()).statut()).isEqualTo(403);
    Reponse reponse =
        TestDataFactory.attendre(api.get("/v1/admin/envois/statistiques", admin.jeton()), 200);
    JsonNode sms = reponse.data().path("sms");
    assertThat(sms.path("fournisseur").asText()).isEqualTo("SIMULE");
    assertThat(sms.path("soldeFournisseur").path("etat").asText()).isEqualTo("INCONNU");
    assertThat(sms.path("soldeFournisseur").path("erreur").asText()).isEqualTo("SOLDE_NON_FOURNI");
    assertThat(reponse.data().path("canaux")).hasSize(2);
    assertThat(reponse.texte().toLowerCase()).doesNotContain("secret").doesNotContain("token");
  }
}
