package com.africa.dinthialma_backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.africa.dinthialma_backend.common.util.ClientsHttp;
import com.africa.dinthialma_backend.common.util.PhoneUtils;
import com.africa.dinthialma_backend.notification.codeList.CanalEnvoi;
import com.africa.dinthialma_backend.notification.codeList.CategorieWhatsapp;
import com.africa.dinthialma_backend.notification.codeList.StatutEnvoi;
import com.africa.dinthialma_backend.notification.codeList.TypeMessage;
import com.africa.dinthialma_backend.notification.service.SmsService;
import com.africa.dinthialma_backend.notification.service.WhatsappService;
import com.africa.dinthialma_backend.notification.service.interfaces.JournalEnvois;
import com.africa.dinthialma_backend.notification.service.interfaces.JournalEnvois.Trace;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * WhatsApp (open-wa) et SMS (LAfricaMobile) : contenu des messages et appel HTTP réel vers un faux
 * serveur local ; mode mock et panne réseau sans effet sur l'appelant.
 */
@DisplayName("Messagerie : WhatsappService et SmsService")
@ExtendWith(OutputCaptureExtension.class)
class MessagerieServicesTest {

  private HttpServer serveur;
  private final List<String> requetes = new ArrayList<>();
  private String base;

  @BeforeEach
  void demarrer() throws IOException {
    serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    serveur.createContext(
        "/",
        echange -> {
          String corps =
              new String(echange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
          requetes.add(
              echange.getRequestMethod()
                  + " "
                  + URLDecoder.decode(echange.getRequestURI().toString(), StandardCharsets.UTF_8)
                  + " "
                  + corps);
          echange.sendResponseHeaders(200, -1);
          echange.close();
        });
    serveur.start();
    base = "http://127.0.0.1:" + serveur.getAddress().getPort();
  }

  @AfterEach
  void arreter() {
    serveur.stop(0);
  }

  @Nested
  @DisplayName("WhatsappService")
  class Whatsapp {

    private WhatsappService whatsapp(boolean mock, String url) {
      WhatsappService s = new WhatsappService();
      ReflectionTestUtils.setField(s, "apiUrl", url);
      ReflectionTestUtils.setField(s, "mock", mock);
      ReflectionTestUtils.setField(s, "appUrl", "https://app.test");
      return s;
    }

    @Test
    @DisplayName("envoi : POST /message/sendText/<tel>@c.us avec le texte JSON")
    void envoi() {
      whatsapp(false, base).sendOtp("221770000001", "123456");
      assertThat(requetes)
          .singleElement()
          .satisfies(
              r -> {
                assertThat(r).startsWith("POST /message/sendText/221770000001@c.us ");
                assertThat(r).contains("\"text\"").contains("*123456*").contains("10 minutes");
              });
    }

    @Test
    @DisplayName("chaque modèle de message porte ses données et le lien de l'application")
    void modeles() {
      WhatsappService s = whatsapp(false, base);
      s.sendContributionReminder("1", "Tontine A", "1000 FCFA");
      s.sendTontineInvite("2", "Tontine B");
      s.sendJackpotNotification("3", "Tontine C", "5000 FCFA");
      s.sendEvenementielleRappelAttente("4", "Tontine D", "Tabaski", 12, "700 FCFA");
      s.sendEvenementielleRappelPeriode("5", "Tontine E", "Korité", 9, "2100 FCFA");
      s.sendDistributionFinale("6", "Tontine F", "9000", "10000");
      s.sendDistributionFinaleAdmin("7", "Tontine G", "50000", 5);
      s.sendJackpotManuelAdmin("8", "Awa Diop", 3, "Tontine H");

      assertThat(requetes).hasSize(8);
      assertThat(requetes.get(0)).contains("1000 FCFA", "Tontine A", "https://app.test");
      assertThat(requetes.get(1)).contains("Tontine B");
      assertThat(requetes.get(2)).contains("5000 FCFA");
      assertThat(requetes.get(3)).contains("Tabaski", "J-12", "700 FCFA");
      assertThat(requetes.get(4)).contains("Korité", "2100 FCFA");
      assertThat(requetes.get(5)).contains("9000", "10000");
      assertThat(requetes.get(6)).contains("50000", "5");
      assertThat(requetes.get(7)).contains("Awa Diop", "Tontine H");
    }

    @Test
    @DisplayName("message urgent : formulation selon J-1, J-3, J-7 ou autre")
    void urgent() {
      WhatsappService s = whatsapp(false, base);
      s.sendEvenementielleUrgent("1", "T", "Tabaski", 1, "0");
      s.sendEvenementielleUrgent("1", "T", "Tabaski", 3, "0");
      s.sendEvenementielleUrgent("1", "T", "Tabaski", 7, "0");
      s.sendEvenementielleUrgent("1", "T", "Tabaski", 30, "0");
      assertThat(requetes.get(0)).contains("c'est demain");
      assertThat(requetes.get(1)).contains("3 jours");
      assertThat(requetes.get(2)).contains("7 jours");
      assertThat(requetes.get(3)).contains("30 jours");
    }

    @Test
    @DisplayName(
        "familles limitées (OTP, INVITATION, JACKPOT) : rappels et suivi des cotisations ignorés")
    void famillesLimitees() {
      WhatsappService s = whatsapp(false, base);
      ReflectionTestUtils.setField(
          s,
          "categories",
          EnumSet.of(
              CategorieWhatsapp.OTP, CategorieWhatsapp.INVITATION, CategorieWhatsapp.JACKPOT));

      s.sendContributionReminder("1", "T", "1000 FCFA");
      s.sendEvenementielleRappelAttente("1", "T", "Tabaski", 12, "700 FCFA");
      s.sendEvenementielleRappelPeriode("1", "T", "Tabaski", 9, "2100 FCFA");
      s.sendEvenementielleUrgent("1", "T", "Tabaski", 7, "0");
      s.sendRappelEcheance("1", "Rappel");
      s.sendCotisation("1", "Cotisation soumise");
      assertThat(requetes).isEmpty();
      assertThat(s.estActive(CategorieWhatsapp.RAPPEL)).isFalse();
      assertThat(s.estActive(CategorieWhatsapp.COTISATION)).isFalse();

      s.sendOtp("2", "123456");
      s.sendTontineInvite("3", "Tontine B");
      s.sendJackpotNotification("4", "Tontine C", "5000 FCFA");
      s.sendDistributionFinale("5", "Tontine F", "9000", "10000");
      s.sendDistributionFinaleAdmin("6", "Tontine G", "50000", 5);
      s.sendJackpotManuelAdmin("7", "Awa Diop", 3, "Tontine H");
      assertThat(requetes).hasSize(6);
      assertThat(s.estActive(CategorieWhatsapp.OTP)).isTrue();
    }

    @Test
    @DisplayName("toutes les familles actives : rappel d'échéance et suivi de cotisation envoyés")
    void toutesFamilles() {
      WhatsappService s = whatsapp(false, base);
      s.sendRappelEcheance("1", "Rappel veille");
      s.sendCotisation("2", "Cotisation validée");
      assertThat(requetes).hasSize(2);
      assertThat(requetes.get(0)).contains("Rappel veille");
      assertThat(requetes.get(1)).contains("Cotisation validée");
    }

    private WhatsappService avecProfils(boolean reglage, String... profils) {
      WhatsappService s = whatsapp(false, base);
      ReflectionTestUtils.setField(s, "afficherOtp", reglage);
      MockEnvironment env = new MockEnvironment();
      env.setActiveProfiles(profils);
      ReflectionTestUtils.setField(s, "environnement", env);
      return s;
    }

    @Test
    @DisplayName(
        "ligne OTP de dev : profil local + réglage, numéro masqué (******01), code visible")
    void otpDansLesLogs(CapturedOutput sortie) {
      whatsapp(false, base).sendOtp("221770000001", "111111");
      assertThat(sortie.getAll()).doesNotContain("OTP [dev]");

      avecProfils(false, "local").sendOtp("221770000003", "333333");
      assertThat(sortie.getAll()).doesNotContain("OTP [dev]");

      avecProfils(true, "local").sendOtp("221770000002", "222222");
      assertThat(sortie.getAll())
          .contains("OTP [dev] ******02 : code 222222")
          .doesNotContain("221770000002");
      assertThat(requetes).hasSize(3);
    }

    @Test
    @DisplayName("ligne OTP jamais émise en production (profil docker), même réglage activé")
    void otpJamaisEnProduction(CapturedOutput sortie) {
      avecProfils(true, "docker").sendOtp("221770000004", "444444");
      avecProfils(true, "local", "docker").sendOtp("221770000005", "555555");
      avecProfils(true).sendOtp("221770000006", "666666");
      assertThat(sortie.getAll()).doesNotContain("OTP [dev]", "444444", "555555", "666666");
      assertThat(requetes).hasSize(3);
    }

    @Test
    @DisplayName("configuration de production : le réglage d'affichage des OTP n'y est pas activé")
    void configurationProduction() throws IOException {
      String docker =
          new String(
              new ClassPathResource("application-docker.yml").getInputStream().readAllBytes(),
              StandardCharsets.UTF_8);
      String commune =
          new String(
              new ClassPathResource("application.yml").getInputStream().readAllBytes(),
              StandardCharsets.UTF_8);
      assertThat(docker).doesNotContain("afficher-dans-logs");
      assertThat(commune).doesNotContain("afficher-dans-logs");
    }

    @Test
    @DisplayName("mode mock : aucun appel ; serveur injoignable : aucune exception")
    void mockEtPanne() {
      whatsapp(true, base).send("221770000001", "x");
      assertThat(requetes).isEmpty();
      assertThatCode(() -> whatsapp(false, "http://127.0.0.1:1").send("221770000001", "x"))
          .doesNotThrowAnyException();
    }
  }

  @Nested
  @DisplayName("SmsService")
  class Sms {

    private SmsService sms(boolean mock, String url) {
      SmsService s = new SmsService();
      ReflectionTestUtils.setField(s, "apiUrl", url);
      ReflectionTestUtils.setField(s, "accountId", "compte");
      ReflectionTestUtils.setField(s, "password", "secret");
      ReflectionTestUtils.setField(s, "sender", "DINTHIALMA");
      ReflectionTestUtils.setField(s, "mock", mock);
      return s;
    }

    @Test
    @DisplayName("envoi : GET /push/send avec compte, destinataire, émetteur et texte encodé")
    void envoi() {
      sms(false, base).sendOtp("221770000001", "654321");
      assertThat(requetes)
          .singleElement()
          .satisfies(
              r ->
                  assertThat(r)
                      .startsWith("GET /push/send?")
                      .contains(
                          "account_id=compte",
                          "to=221770000001",
                          "DINTHIALMA",
                          "Votre code Dinthialma : 654321"));
    }

    @Test
    @DisplayName("modèles : rappel, invitation, jackpot")
    void modeles() {
      SmsService s = sms(false, base);
      s.sendContributionReminder("1", "Tontine A", "1000 FCFA");
      s.sendTontineInvite("2", "Tontine B");
      s.sendJackpotNotification("3", "Tontine C", "5000 FCFA");
      assertThat(requetes).hasSize(3);
      assertThat(requetes.get(0)).contains("1000 FCFA", "Tontine A");
      assertThat(requetes.get(1)).contains("Tontine B");
      assertThat(requetes.get(2)).contains("5000 FCFA", "Tontine C");
    }

    @Test
    @DisplayName("mode mock : aucun appel ; serveur injoignable : aucune exception")
    void mockEtPanne() {
      sms(true, base).send("1", "x");
      assertThat(requetes).isEmpty();
      assertThatCode(() -> sms(false, "http://127.0.0.1:1").send("1", "x"))
          .doesNotThrowAnyException();
    }
  }

  @Nested
  @DisplayName("B59 : journaux sans OTP ni numéro (R1), délais d'expiration (R2)")
  class Fiabilite {

    private ListAppender<ILoggingEvent> journal(Class<?> service) {
      Logger logger = (Logger) LoggerFactory.getLogger(service);
      ListAppender<ILoggingEvent> appender = new ListAppender<>();
      appender.start();
      logger.addAppender(appender);
      return appender;
    }

    private static String texte(ListAppender<ILoggingEvent> journal) {
      return journal.list.stream()
          .map(ILoggingEvent::getFormattedMessage)
          .reduce("", (a, b) -> a + "\n" + b);
    }

    private WhatsappService whatsapp(String url) {
      WhatsappService s = new WhatsappService();
      ReflectionTestUtils.setField(s, "apiUrl", url);
      ReflectionTestUtils.setField(s, "mock", false);
      ReflectionTestUtils.setField(s, "appUrl", "https://app.test");
      return s;
    }

    private SmsService sms(String url) {
      SmsService s = new SmsService();
      ReflectionTestUtils.setField(s, "apiUrl", url);
      ReflectionTestUtils.setField(s, "accountId", "compte");
      ReflectionTestUtils.setField(s, "password", "secret-lam");
      ReflectionTestUtils.setField(s, "sender", "DINTHIALMA");
      ReflectionTestUtils.setField(s, "mock", false);
      return s;
    }

    @Test
    @DisplayName(
        "envoi réussi ou en échec : ni le code OTP, ni le numéro, ni le mot de passe du compte SMS"
            + " dans les journaux ; numéro masqué")
    void journauxSansSecret() {
      ListAppender<ILoggingEvent> wa = journal(WhatsappService.class);
      ListAppender<ILoggingEvent> sm = journal(SmsService.class);

      whatsapp(base).sendOtp("221770000001", "654321");
      whatsapp("http://127.0.0.1:1").sendOtp("221770000001", "654321");
      sms(base).sendOtp("221770000001", "654321");
      sms("http://127.0.0.1:1").sendOtp("221770000001", "654321");

      assertThat(requetes).hasSize(2);
      for (String t : List.of(texte(wa), texte(sm))) {
        assertThat(t)
            .contains("221*******01")
            .doesNotContain("654321")
            .doesNotContain("221770000001")
            .doesNotContain("secret-lam");
      }
    }

    @Test
    @DisplayName("fournisseur qui ne répond pas : l'envoi abandonne au délai, sans exception")
    void delaiExpire() {
      serveur.createContext(
          "/lent",
          echange -> {
            try {
              Thread.sleep(3000);
            } catch (InterruptedException e) {
              Thread.currentThread().interrupt();
            }
            echange.sendResponseHeaders(200, -1);
            echange.close();
          });
      WhatsappService s = whatsapp(base + "/lent");
      ReflectionTestUtils.setField(
          s, "restClient", ClientsHttp.avecDelais(Duration.ofSeconds(1), Duration.ofMillis(200)));

      long debut = System.nanoTime();
      assertThatCode(() -> s.send("221770000001", "x")).doesNotThrowAnyException();
      assertThat(Duration.ofNanos(System.nanoTime() - debut)).isLessThan(Duration.ofSeconds(2));
      assertThat(ClientsHttp.LECTURE).isEqualTo(Duration.ofSeconds(10));
      assertThat(ClientsHttp.avecDelais()).isNotNull();
    }

    @Test
    @DisplayName("masquage : 3 premiers et 2 derniers chiffres ; numéro court entièrement masqué")
    void masquage() {
      assertThat(PhoneUtils.masquer("+221770000101")).isEqualTo("221*******01");
      assertThat(PhoneUtils.masquer("123456")).isEqualTo("******");
      assertThat(PhoneUtils.masquer(null)).isNull();
    }
  }

  @Nested
  @DisplayName("B59 : envoi après commit (R5), journal de chaque essai (R6), rappel immédiat (R7)")
  class JournalEtCommit {

    private final List<Trace> traces = new ArrayList<>();

    private WhatsappService whatsapp(boolean mock, String url) {
      WhatsappService s = new WhatsappService();
      ReflectionTestUtils.setField(s, "apiUrl", url);
      ReflectionTestUtils.setField(s, "mock", mock);
      ReflectionTestUtils.setField(s, "appUrl", "https://app.test");
      ReflectionTestUtils.setField(s, "journalEnvois", (JournalEnvois) traces::add);
      return s;
    }

    private SmsService sms(boolean mock, String url) {
      SmsService s = new SmsService();
      ReflectionTestUtils.setField(s, "apiUrl", url);
      ReflectionTestUtils.setField(s, "accountId", "compte");
      ReflectionTestUtils.setField(s, "password", "secret");
      ReflectionTestUtils.setField(s, "sender", "DINTHIALMA");
      ReflectionTestUtils.setField(s, "mock", mock);
      ReflectionTestUtils.setField(s, "journalEnvois", (JournalEnvois) traces::add);
      return s;
    }

    @AfterEach
    void nettoyer() {
      if (TransactionSynchronizationManager.isSynchronizationActive()) {
        TransactionSynchronizationManager.clearSynchronization();
      }
      TransactionSynchronizationManager.setActualTransactionActive(false);
    }

    private void ouvrirTransaction() {
      TransactionSynchronizationManager.initSynchronization();
      TransactionSynchronizationManager.setActualTransactionActive(true);
    }

    private void fermerTransaction(int statut) {
      List<TransactionSynchronization> s = TransactionSynchronizationManager.getSynchronizations();
      TransactionSynchronizationManager.clearSynchronization();
      TransactionSynchronizationManager.setActualTransactionActive(false);
      s.forEach(x -> x.afterCompletion(statut));
    }

    @Test
    @DisplayName("WhatsApp : ENVOYE, ECHEC (type d'erreur), IGNORE (famille désactivée), SIMULE")
    void journalWhatsapp() {
      whatsapp(false, base).sendOtp("221770000001", "123456");
      whatsapp(false, "http://127.0.0.1:1").sendJackpotNotification("221770000001", "T", "5 F");
      WhatsappService limite = whatsapp(false, base);
      ReflectionTestUtils.setField(limite, "categories", EnumSet.of(CategorieWhatsapp.OTP));
      limite.sendCotisation("221770000001", "Cotisation validée");
      whatsapp(true, base).send("221770000001", "x");

      assertThat(traces)
          .extracting(Trace::statut)
          .containsExactly(
              StatutEnvoi.ENVOYE, StatutEnvoi.ECHEC, StatutEnvoi.IGNORE, StatutEnvoi.SIMULE);
      assertThat(traces).extracting(Trace::canal).containsOnly(CanalEnvoi.WHATSAPP);
      assertThat(traces)
          .extracting(Trace::type)
          .containsExactly(
              TypeMessage.OTP, TypeMessage.JACKPOT, TypeMessage.COTISATION, TypeMessage.LIBRE);
      assertThat(traces.get(0).famille()).isEqualTo(CategorieWhatsapp.OTP);
      assertThat(traces.get(0).erreur()).isNull();
      assertThat(traces.get(1).erreur()).isNotBlank().doesNotContain("221770000001");
      assertThat(traces.get(2).erreur()).isEqualTo("Famille désactivée");
      assertThat(traces.get(3).famille()).isNull();
      assertThat(requetes).hasSize(1);
    }

    @Test
    @DisplayName("chaque modèle WhatsApp porte son type dans le journal")
    void typesWhatsapp() {
      WhatsappService s = whatsapp(true, base);
      s.sendContributionReminder("1", "T", "1 F");
      s.sendTontineInvite("1", "T");
      s.sendEvenementielleRappelAttente("1", "T", "E", 3, "1 F");
      s.sendEvenementielleRappelPeriode("1", "T", "E", 3, "1 F");
      s.sendEvenementielleUrgent("1", "T", "E", 3, "1 F");
      s.sendDistributionFinale("1", "T", "1", "1");
      s.sendDistributionFinaleAdmin("1", "T", "1", 1);
      s.sendJackpotManuelAdmin("1", "A", 1, "T");
      s.sendRetraitRemis("1", "T", "1", "0");
      s.sendRetraitDemande("1", "A", "T", "1");
      s.sendRetraitAccepte("1", "T", "1");
      s.sendRetraitRefuse("1", "T", "1", "motif");
      s.sendSoldeDepart("1", "T", "1", "01/01/2026");

      assertThat(traces)
          .extracting(Trace::type)
          .containsExactly(
              TypeMessage.RAPPEL_COTISATION,
              TypeMessage.INVITATION_TONTINE,
              TypeMessage.RAPPEL_EVENEMENTIEL,
              TypeMessage.RAPPEL_EVENEMENTIEL,
              TypeMessage.RAPPEL_EVENEMENTIEL,
              TypeMessage.DISTRIBUTION_FINALE,
              TypeMessage.DISTRIBUTION_FINALE_ADMIN,
              TypeMessage.JACKPOT_MANUEL_ADMIN,
              TypeMessage.RETRAIT_REMIS,
              TypeMessage.RETRAIT_DEMANDE,
              TypeMessage.RETRAIT_ACCEPTE,
              TypeMessage.RETRAIT_REFUSE,
              TypeMessage.SOLDE_DEPART);
      assertThat(traces).extracting(Trace::statut).containsOnly(StatutEnvoi.SIMULE);
    }

    @Test
    @DisplayName("SMS : ENVOYE, ECHEC, SIMULE, avec la famille équivalente")
    void journalSms() {
      sms(false, base).sendOtp("221770000001", "654321");
      sms(false, "http://127.0.0.1:1").sendTontineInvite("221770000001", "T");
      SmsService mock = sms(true, base);
      mock.sendContributionReminder("1", "T", "1 F");
      mock.sendJackpotNotification("1", "T", "1 F");
      mock.send("1", "x");

      assertThat(traces).extracting(Trace::canal).containsOnly(CanalEnvoi.SMS);
      assertThat(traces)
          .extracting(Trace::statut)
          .containsExactly(
              StatutEnvoi.ENVOYE,
              StatutEnvoi.ECHEC,
              StatutEnvoi.SIMULE,
              StatutEnvoi.SIMULE,
              StatutEnvoi.SIMULE);
      assertThat(traces)
          .extracting(Trace::famille)
          .containsExactly(
              CategorieWhatsapp.OTP,
              CategorieWhatsapp.INVITATION,
              CategorieWhatsapp.RAPPEL,
              CategorieWhatsapp.JACKPOT,
              null);
      assertThat(traces.get(1).erreur()).isNotBlank().doesNotContain("secret");
    }

    @Test
    @DisplayName(
        "R5 : dans une transaction rien ne part avant le commit ; annulée : rien ne part, IGNORE")
    void apresCommit() {
      WhatsappService wa = whatsapp(false, base);
      SmsService sm = sms(false, base);

      ouvrirTransaction();
      wa.sendOtp("221770000001", "123456");
      sm.sendOtp("221770000001", "123456");
      assertThat(requetes).isEmpty();
      assertThat(traces).isEmpty();
      fermerTransaction(TransactionSynchronization.STATUS_COMMITTED);
      assertThat(requetes).hasSize(2);

      ouvrirTransaction();
      wa.sendTontineInvite("221770000001", "T");
      wa.send("221770000001", "x");
      sm.send("221770000001", "x");
      fermerTransaction(TransactionSynchronization.STATUS_ROLLED_BACK);
      assertThat(requetes).hasSize(2);
      assertThat(traces.subList(2, 5))
          .allSatisfy(
              t -> {
                assertThat(t.statut()).isEqualTo(StatutEnvoi.IGNORE);
                assertThat(t.erreur()).isEqualTo("Opération annulée avant le commit");
              });
    }

    @Test
    @DisplayName(
        "R7 : rappel d'échéance envoyé tout de suite, même en transaction ; issue renvoyée")
    void rappelImmediat() {
      ouvrirTransaction();
      assertThat(whatsapp(false, base).sendRappelEcheance("221770000001", "Rappel"))
          .isEqualTo(StatutEnvoi.ENVOYE);
      assertThat(requetes).hasSize(1);
      assertThat(whatsapp(false, "http://127.0.0.1:1").sendRappelEcheance("221770000001", "R"))
          .isEqualTo(StatutEnvoi.ECHEC);
      WhatsappService limite = whatsapp(false, base);
      ReflectionTestUtils.setField(limite, "categories", EnumSet.of(CategorieWhatsapp.OTP));
      assertThat(limite.sendRappelEcheance("221770000001", "R")).isEqualTo(StatutEnvoi.IGNORE);
      assertThat(traces).extracting(Trace::type).containsOnly(TypeMessage.RAPPEL_ECHEANCE);
    }
  }
}
