package com.africa.dinthialma_backend.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.africa.dinthialma_backend.common.util.Fuseau;
import com.africa.dinthialma_backend.notification.codeList.CategorieWhatsapp;
import com.africa.dinthialma_backend.notification.codeList.TypeMessage;
import com.africa.dinthialma_backend.notification.entity.SmsDiffere;
import com.africa.dinthialma_backend.notification.repository.SmsDiffereRepository;
import com.africa.dinthialma_backend.notification.service.AiguillageMessages;
import com.africa.dinthialma_backend.notification.service.MessagerieService;
import com.africa.dinthialma_backend.notification.service.QuotasSms;
import com.africa.dinthialma_backend.notification.service.RappelsEcheanceService;
import com.africa.dinthialma_backend.notification.service.SmsDifferesService;
import com.africa.dinthialma_backend.notification.service.WhatsappService;
import com.africa.dinthialma_backend.notification.service.interfaces.EnvoiMessageService;
import com.africa.dinthialma_backend.support.AbstractIntegrationTest;
import com.africa.dinthialma_backend.support.ApiClient;
import com.africa.dinthialma_backend.support.TestDataFactory;
import com.africa.dinthialma_backend.support.TestDataFactory.TontineEnCours;
import com.africa.dinthialma_backend.support.TestDataFactory.Utilisateur;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.EnumSet;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * B59, R5–R7 sur la vraie base : messages envoyés après le commit (rien pour une opération
 * annulée), journal des envois et sa console, purge, rappel WhatsApp en échec retenté 3 fois.
 */
@DisplayName("Envois WhatsApp / SMS : après commit, journal, essais (B59, R5–R7)")
class EnvoisMessagesIT extends AbstractIntegrationTest {

  @Autowired private WhatsappService whatsapp;
  @Autowired private AiguillageMessages aiguillage;
  @Autowired private MessagerieService messagerie;
  @Autowired private QuotasSms quotas;
  @Autowired private SmsDiffereRepository differes;
  @Autowired private SmsDifferesService fileDeNuit;
  @Autowired private RappelsEcheanceService rappels;
  @Autowired private EnvoiMessageService envois;
  @Autowired private PlatformTransactionManager transactionManager;
  @Autowired private JdbcTemplate jdbc;

  private int compter(String userId, String type, String statut) {
    Integer n =
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM dinthialma.envois_messages"
                + " WHERE user_id = ? AND type = ? AND statut = ?",
            Integer.class,
            UUID.fromString(userId),
            type,
            statut);
    return n == null ? 0 : n;
  }

  @Test
  @DisplayName(
      "R5 : le message part après le commit (journal vide pendant la transaction) ; opération"
          + " annulée : rien ne part, essai journalisé IGNORE")
  void apresCommit() {
    Utilisateur u = donnees.inscrire("Commit");
    TransactionTemplate tx = new TransactionTemplate(transactionManager);
    int avant = compter(u.userId(), "OTP", "SIMULE");

    tx.executeWithoutResult(
        statut -> {
          whatsapp.sendOtp(u.phoneNormalise(), "123456");
          assertThat(compter(u.userId(), "OTP", "SIMULE")).isEqualTo(avant);
        });
    assertThat(compter(u.userId(), "OTP", "SIMULE")).isEqualTo(avant + 1);

    tx.executeWithoutResult(
        statut -> {
          whatsapp.sendOtp(u.phoneNormalise(), "654321");
          statut.setRollbackOnly();
        });
    assertThat(compter(u.userId(), "OTP", "SIMULE")).isEqualTo(avant + 1);
    assertThat(compter(u.userId(), "OTP", "IGNORE")).isEqualTo(1);
  }

  @Test
  @DisplayName(
      "R6 : console SUPER_ADMIN filtrée par numéro et statut, numéro masqué, jamais le texte ;"
          + " 403 pour un autre rôle")
  void console() {
    Utilisateur u = donnees.inscrire("Console");
    whatsapp.sendOtp(u.phoneNormalise(), "777777");
    Utilisateur admin = donnees.superAdmin();

    ApiClient.Reponse reponse =
        TestDataFactory.attendre(
            api.get(
                "/v1/admin/envois?statut=SIMULE&canal=WHATSAPP&famille=OTP&telephone=%2B"
                    + u.phoneNormalise()
                    + "&du="
                    + Fuseau.maintenant().toLocalDate(),
                admin.jeton()),
            200);
    JsonNode ligne = reponse.data().path("content").get(0);
    assertThat(ligne.path("type").asText()).isEqualTo("OTP");
    assertThat(ligne.path("userId").asText()).isEqualTo(u.userId());
    assertThat(ligne.path("telephone").asText()).contains("*");
    assertThat(reponse.texte()).doesNotContain(u.phoneNormalise()).doesNotContain("777777");

    // Numéro inconnu : liste vide
    assertThat(
            api.get("/v1/admin/envois?telephone=221700000000", admin.jeton())
                .data()
                .path("content"))
        .isEmpty();
    assertThat(api.get("/v1/admin/envois", u.jeton()).statut()).isEqualTo(403);
  }

  @Test
  @DisplayName("R6 : purge des lignes de plus de 90 jours, les récentes restent")
  void purge() {
    UUID ancienne = UUID.randomUUID();
    UUID recente = UUID.randomUUID();
    for (Map.Entry<UUID, Integer> e : Map.of(ancienne, 91, recente, 89).entrySet()) {
      LocalDateTime date = Fuseau.maintenant().minusDays(e.getValue());
      jdbc.update(
          "INSERT INTO dinthialma.envois_messages (id, canal, type, statut, duree_ms,"
              + " created_at, updated_at) VALUES (?, 'SMS', 'LIBRE', 'ENVOYE', 0, ?, ?)",
          e.getKey(),
          date,
          date);
    }

    assertThat(envois.purger()).isPositive();
    String existe = "SELECT COUNT(*) FROM dinthialma.envois_messages WHERE id = ?";
    assertThat(jdbc.queryForObject(existe, Integer.class, ancienne)).isZero();
    assertThat(jdbc.queryForObject(existe, Integer.class, recente)).isEqualTo(1);
  }

  @Test
  @DisplayName(
      "R7 : OpenWA injoignable, rappel de la veille retenté au passage suivant, 3 essais au plus ;"
          + " in-app une seule fois")
  void rappelRetente() {
    TontineEnCours t = donnees.tontineEnCours("Essais");
    LocalDateTime veille = echeance(t).toLocalDate().minusDays(1).atTime(18, 5);
    Object mock = ReflectionTestUtils.getField(whatsapp, "mock");
    Object categories = ReflectionTestUtils.getField(whatsapp, "categories");
    Object parSms = ReflectionTestUtils.getField(aiguillage, "sms");
    Object parWhatsapp = ReflectionTestUtils.getField(aiguillage, "whatsapp");
    try {
      rappelsParWhatsapp();
      ReflectionTestUtils.setField(whatsapp, "mock", false); // api-url des tests : port 1, fermé
      ReflectionTestUtils.setField(whatsapp, "categories", EnumSet.allOf(CategorieWhatsapp.class));

      for (int passage = 0; passage < 5; passage++) {
        rappels.traiter(veille.plusMinutes(5L * passage));
      }
    } finally {
      ReflectionTestUtils.setField(whatsapp, "mock", mock);
      ReflectionTestUtils.setField(whatsapp, "categories", categories);
      ReflectionTestUtils.setField(aiguillage, "sms", parSms);
      ReflectionTestUtils.setField(aiguillage, "whatsapp", parWhatsapp);
    }

    Map<String, Object> rappel =
        jdbc.queryForMap(
            "SELECT statut, tentatives FROM dinthialma.rappels_envoyes"
                + " WHERE user_id = ? AND nature = 'VEILLE' AND canal = 'WHATSAPP'",
            UUID.fromString(t.membre().userId()));
    assertThat(rappel).containsEntry("statut", "ECHEC").containsEntry("tentatives", 3);
    assertThat(compter(t.membre().userId(), "RAPPEL_ECHEANCE", "ECHEC")).isEqualTo(3);
    assertThat(
            api.get("/v1/notifications?size=100", t.membre().jeton())
                .data()
                .path("content")
                .findValuesAsText("type"))
        .filteredOn("RAPPEL_COTISATION"::equals)
        .hasSize(1);
  }

  @Test
  @DisplayName("R7 : un rappel en échec puis réussi n'est plus renvoyé")
  void rappelReussiApresEchec() {
    TontineEnCours t = donnees.tontineEnCours("Reprise d'envoi");
    LocalDateTime veille = echeance(t).toLocalDate().minusDays(1).atTime(18, 5);
    Object mock = ReflectionTestUtils.getField(whatsapp, "mock");
    Object categories = ReflectionTestUtils.getField(whatsapp, "categories");
    Object parSms = ReflectionTestUtils.getField(aiguillage, "sms");
    Object parWhatsapp = ReflectionTestUtils.getField(aiguillage, "whatsapp");
    try {
      rappelsParWhatsapp();
      ReflectionTestUtils.setField(whatsapp, "categories", EnumSet.allOf(CategorieWhatsapp.class));
      ReflectionTestUtils.setField(whatsapp, "mock", false);
      rappels.traiter(veille);
      ReflectionTestUtils.setField(whatsapp, "mock", true); // le fournisseur répond de nouveau
      rappels.traiter(veille.plusMinutes(5));
      rappels.traiter(veille.plusMinutes(10));
    } finally {
      ReflectionTestUtils.setField(whatsapp, "mock", mock);
      ReflectionTestUtils.setField(whatsapp, "categories", categories);
      ReflectionTestUtils.setField(aiguillage, "sms", parSms);
      ReflectionTestUtils.setField(aiguillage, "whatsapp", parWhatsapp);
    }

    Map<String, Object> rappel =
        jdbc.queryForMap(
            "SELECT statut, tentatives FROM dinthialma.rappels_envoyes"
                + " WHERE user_id = ? AND nature = 'VEILLE' AND canal = 'WHATSAPP'",
            UUID.fromString(t.membre().userId()));
    assertThat(rappel).containsEntry("statut", "ENVOYE").containsEntry("tentatives", 2);
    assertThat(compter(t.membre().userId(), "RAPPEL_ECHEANCE", "ECHEC")).isEqualTo(1);
    assertThat(compter(t.membre().userId(), "RAPPEL_ECHEANCE", "SIMULE")).isEqualTo(1);
  }

  @Test
  @DisplayName(
      "SMS : OTP aiguillé en SMS (fournisseur simulé), journalisé canal SMS ; jamais en WhatsApp")
  void otpEnSms() {
    Utilisateur u = donnees.inscrire("Sms");
    messagerie.sendOtp(u.phoneNormalise(), "123456");
    Integer sms =
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM dinthialma.envois_messages WHERE user_id = ? AND canal = 'SMS'"
                + " AND type = 'OTP' AND statut = 'SIMULE'",
            Integer.class,
            UUID.fromString(u.userId()));
    assertThat(sms).isEqualTo(1);
    Integer whatsappOtp =
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM dinthialma.envois_messages WHERE user_id = ?"
                + " AND canal = 'WHATSAPP'",
            Integer.class,
            UUID.fromString(u.userId()));
    assertThat(whatsappOtp).isZero();
  }

  @Test
  @DisplayName(
      "SMS : compteur quotidien atomique en base (V055), limite atteinte puis place rendue")
  void quotasEnBase() {
    LocalDate jour = Fuseau.maintenant().toLocalDate();
    String cle = "TEST:" + UUID.randomUUID();
    assertThat(quotas.reserver(jour, cle, 2)).isTrue();
    assertThat(quotas.reserver(jour, cle, 2)).isTrue();
    assertThat(quotas.reserver(jour, cle, 2)).isFalse();
    quotas.liberer(jour, cle);
    assertThat(quotas.reserver(jour, cle, 2)).isTrue();
    assertThat(
            jdbc.queryForObject(
                "SELECT nombre FROM dinthialma.sms_quotas WHERE jour = ? AND cle = ?",
                Integer.class,
                jour,
                cle))
        .isEqualTo(2);
  }

  @Test
  @DisplayName("SMS de nuit : sorti de la file à l'heure venue, envoyé une fois, ligne supprimée")
  void fileDeNuit() {
    Utilisateur u = donnees.inscrire("Nuit");
    SmsDiffere sms =
        differes.save(
            SmsDiffere.builder()
                .telephone(u.phoneNormalise())
                .type(TypeMessage.JACKPOT)
                .texte("Dinthialma : test")
                .envoyerApres(Fuseau.maintenant().minusMinutes(1))
                .build());

    fileDeNuit.envoyer(); // ou le passage planifié, s'il est tombé avant
    assertThat(differes.findById(sms.getId())).isEmpty();
    assertThat(compter(u.userId(), "JACKPOT", "SIMULE")).isEqualTo(1);
    fileDeNuit.envoyer();
    assertThat(compter(u.userId(), "JACKPOT", "SIMULE")).isEqualTo(1);
  }

  /** Rappels d'échéance aiguillés vers WhatsApp (par défaut : SMS), le temps du test. */
  private void rappelsParWhatsapp() {
    ReflectionTestUtils.setField(aiguillage, "sms", EnumSet.of(TypeMessage.OTP));
    ReflectionTestUtils.setField(aiguillage, "whatsapp", EnumSet.of(TypeMessage.RAPPEL_ECHEANCE));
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
}
