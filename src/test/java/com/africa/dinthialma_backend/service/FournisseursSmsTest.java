package com.africa.dinthialma_backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.africa.dinthialma_backend.common.util.ClientsHttp;
import com.africa.dinthialma_backend.config.GardeSmsProduction;
import com.africa.dinthialma_backend.notification.codeList.CodeFournisseurSms;
import com.africa.dinthialma_backend.notification.codeList.StatutEnvoi;
import com.africa.dinthialma_backend.notification.codeList.TypeMessage;
import com.africa.dinthialma_backend.notification.sms.ConfigurationSms;
import com.africa.dinthialma_backend.notification.sms.FournisseurSms;
import com.africa.dinthialma_backend.notification.sms.FournisseurSms.Message;
import com.africa.dinthialma_backend.notification.sms.FournisseurSms.Resultat;
import com.africa.dinthialma_backend.notification.sms.FournisseurSmsLam;
import com.africa.dinthialma_backend.notification.sms.FournisseurSmsOrange;
import com.africa.dinthialma_backend.notification.sms.FournisseurSmsOrange.Parametres;
import com.africa.dinthialma_backend.notification.sms.FournisseurSmsSimule;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Fournisseurs SMS contre un faux serveur HTTP local : Orange (jeton, envoi, erreurs),
 * LAfricaMobile (code historique), simulé. Aucun appel réel.
 */
@DisplayName("Fournisseurs SMS : Orange, LAfricaMobile, simulé")
class FournisseursSmsTest {

  private static final String TEL = "221700000001";
  private static final Message OTP =
      new Message(TypeMessage.OTP, TEL, "Dinthialma : votre code est 654321.");

  /** Une requête reçue par le faux serveur. */
  record Requete(String methode, String chemin, String autorisation, String corps) {}

  private HttpServer serveur;
  private String base;
  private final List<Requete> requetes = Collections.synchronizedList(new ArrayList<>());
  private final AtomicInteger jetonsDelivres = new AtomicInteger();

  /** Réponse de l'envoi : statut et corps (201 par défaut). */
  private final AtomicReference<Integer> statutEnvoi = new AtomicReference<>(201);

  private final AtomicReference<String> corpsEnvoi = new AtomicReference<>("{}");
  private final AtomicReference<Integer> statutJeton = new AtomicReference<>(200);
  private final AtomicReference<String> expiresIn = new AtomicReference<>("\"3600\"");
  private volatile long attenteEnvoiMs;
  private volatile long attenteJetonMs;

  @BeforeEach
  void demarrer() throws IOException {
    serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    serveur.setExecutor(Executors.newFixedThreadPool(8));
    serveur.createContext("/", this::repondre);
    serveur.start();
    base = "http://127.0.0.1:" + serveur.getAddress().getPort();
  }

  @AfterEach
  void arreter() {
    serveur.stop(0);
  }

  private void repondre(HttpExchange echange) throws IOException {
    String corps = new String(echange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    String chemin = echange.getRequestURI().getRawPath();
    requetes.add(
        new Requete(
            echange.getRequestMethod(),
            echange.getRequestURI().getRawPath()
                + (echange.getRequestURI().getRawQuery() == null
                    ? ""
                    : "?" + echange.getRequestURI().getRawQuery()),
            echange.getRequestHeaders().getFirst("Authorization"),
            corps));
    int statut;
    String reponse;
    if (chemin.equals("/oauth/v3/token")) {
      dormir(attenteJetonMs);
      statut = statutJeton.get();
      int n = jetonsDelivres.incrementAndGet();
      reponse =
          statut == 200
              ? "{\"token_type\":\"Bearer\",\"access_token\":\"jeton-"
                  + n
                  + "\",\"expires_in\":"
                  + expiresIn.get()
                  + "}"
              : "{\"code\":41,\"message\":\"Invalid credentials\"}";
    } else {
      dormir(attenteEnvoiMs);
      statut = statutEnvoi.get();
      reponse = corpsEnvoi.get();
    }
    byte[] octets = reponse.getBytes(StandardCharsets.UTF_8);
    echange.getResponseHeaders().add("Content-Type", "application/json");
    echange.sendResponseHeaders(statut, octets.length);
    echange.getResponseBody().write(octets);
    echange.close();
  }

  private static void dormir(long ms) {
    if (ms <= 0) {
      return;
    }
    try {
      Thread.sleep(ms);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  /** Horloge réglable. */
  static class Horloge extends Clock {
    Instant instant = Instant.parse("2026-12-29T10:00:00Z");

    @Override
    public ZoneId getZone() {
      return ZoneId.of("UTC");
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return this;
    }

    @Override
    public Instant instant() {
      return instant;
    }
  }

  private final Horloge horloge = new Horloge();

  private FournisseurSmsOrange orange(String nomExpediteur) {
    return new FournisseurSmsOrange(
        new Parametres(base + "/", "mon-id", "mon-secret", null, null, nomExpediteur), horloge);
  }

  private List<Requete> envois() {
    return requetes.stream().filter(r -> r.chemin().startsWith("/smsmessaging")).toList();
  }

  private List<Requete> jetons() {
    return requetes.stream().filter(r -> r.chemin().equals("/oauth/v3/token")).toList();
  }

  @Nested
  @DisplayName("Orange – jeton OAuth2 « client credentials »")
  class Jeton {

    @Test
    @DisplayName(
        "obtention : POST /oauth/v3/token, Basic base64(id:secret), grant_type ; gardé pour les"
            + " envois suivants")
    void obtentionEtCache() {
      FournisseurSmsOrange o = orange(null);
      assertThat(o.envoyer(OTP).statut()).isEqualTo(StatutEnvoi.ENVOYE);
      assertThat(o.envoyer(OTP).statut()).isEqualTo(StatutEnvoi.ENVOYE);

      assertThat(jetons())
          .singleElement()
          .satisfies(
              r -> {
                assertThat(r.methode()).isEqualTo("POST");
                assertThat(r.autorisation())
                    .isEqualTo(
                        "Basic "
                            + Base64.getEncoder()
                                .encodeToString(
                                    "mon-id:mon-secret".getBytes(StandardCharsets.UTF_8)));
                assertThat(r.corps()).isEqualTo("grant_type=client_credentials");
              });
      assertThat(envois())
          .hasSize(2)
          .allSatisfy(r -> assertThat(r.autorisation()).isEqualTo("Bearer jeton-1"));
      assertThat(o.configure()).isTrue();
    }

    @Test
    @DisplayName("renouvelé une minute avant son expiration ; expires_in numérique ou absent")
    void renouvellement() {
      FournisseurSmsOrange o = orange(null);
      o.envoyer(OTP);
      horloge.instant = horloge.instant.plusSeconds(3600 - 61);
      o.envoyer(OTP);
      assertThat(jetonsDelivres).hasValue(1);
      horloge.instant = horloge.instant.plusSeconds(2);
      o.envoyer(OTP);
      assertThat(jetonsDelivres).hasValue(2);
      assertThat(envois().get(2).autorisation()).isEqualTo("Bearer jeton-2");

      expiresIn.set("120");
      horloge.instant = horloge.instant.plusSeconds(7200);
      o.envoyer(OTP);
      horloge.instant = horloge.instant.plusSeconds(61);
      o.envoyer(OTP);
      assertThat(jetonsDelivres).hasValue(4);

      expiresIn.set("\"bizarre\"");
      horloge.instant = horloge.instant.plusSeconds(7200);
      o.envoyer(OTP);
      horloge.instant = horloge.instant.plusSeconds(3000);
      o.envoyer(OTP);
      assertThat(jetonsDelivres).hasValue(5);
    }

    @Test
    @DisplayName("un seul renouvellement à la fois : 8 envois simultanés, 1 jeton demandé")
    void unSeulRenouvellement() throws Exception {
      attenteJetonMs = 300;
      FournisseurSmsOrange o = orange(null);
      ExecutorService fils = Executors.newFixedThreadPool(8);
      CountDownLatch depart = new CountDownLatch(1);
      List<Future<Resultat>> resultats = new ArrayList<>();
      for (int i = 0; i < 8; i++) {
        resultats.add(
            fils.submit(
                () -> {
                  depart.await();
                  return o.envoyer(OTP);
                }));
      }
      depart.countDown();
      for (Future<Resultat> r : resultats) {
        assertThat(r.get(10, TimeUnit.SECONDS).statut()).isEqualTo(StatutEnvoi.ENVOYE);
      }
      fils.shutdown();
      assertThat(jetonsDelivres).hasValue(1);
    }

    @Test
    @DisplayName(
        "jeton refusé (401) : ECHEC avec alerte JETON_ORANGE_REFUSE, aucun envoi ; 500 : échec simple")
    void jetonRefuse() {
      statutJeton.set(401);
      Resultat r = orange(null).envoyer(OTP);
      assertThat(r.statut()).isEqualTo(StatutEnvoi.ECHEC);
      assertThat(r.erreur()).isEqualTo("JETON_ORANGE_REFUSE");
      assertThat(r.alerte()).isTrue();
      assertThat(envois()).isEmpty();

      statutJeton.set(500);
      assertThat(orange(null).envoyer(OTP))
          .isEqualTo(new Resultat(StatutEnvoi.ECHEC, "JETON_ORANGE_500", false));
    }

    @Test
    @DisplayName(
        "en-tête d'autorisation fourni par Orange : prioritaire, « Basic » ajouté s'il manque ;"
            + " sans identifiants : alerte, aucun appel")
    void enTete() {
      new FournisseurSmsOrange(
              new Parametres(base, "id", "secret", "Basic QUJD", null, null), horloge)
          .envoyer(OTP);
      new FournisseurSmsOrange(new Parametres(base, null, null, "QUJD", null, null), horloge)
          .envoyer(OTP);
      assertThat(jetons()).extracting(Requete::autorisation).containsOnly("Basic QUJD");

      requetes.clear();
      FournisseurSmsOrange sans =
          new FournisseurSmsOrange(new Parametres(base, "id", " ", null, null, null), horloge);
      assertThat(sans.configure()).isFalse();
      assertThat(sans.envoyer(OTP))
          .isEqualTo(new Resultat(StatutEnvoi.ECHEC, "IDENTIFIANTS_ORANGE_ABSENTS", true));
      assertThat(requetes).isEmpty();
    }
  }

  @Nested
  @DisplayName("Orange – envoi")
  class Envoi {

    @Test
    @DisplayName(
        "POST /smsmessaging/v1/outbound/tel%3A%2B2210000/requests, destinataire tel:+221…,"
            + " texte ; senderName absent par défaut")
    void envoi() {
      assertThat(orange(null).envoyer(OTP)).isEqualTo(Resultat.envoye());
      assertThat(envois())
          .singleElement()
          .satisfies(
              r -> {
                assertThat(r.methode()).isEqualTo("POST");
                assertThat(r.chemin())
                    .isEqualTo("/smsmessaging/v1/outbound/tel%3A%2B2210000/requests");
                assertThat(r.corps())
                    .contains("\"outboundSMSMessageRequest\"")
                    .contains("\"address\":\"tel:+221700000001\"")
                    .contains("\"senderAddress\":\"tel:+2210000\"")
                    .contains(
                        "\"outboundSMSTextMessage\":{\"message\":\"Dinthialma : votre code est 654321.\"}")
                    .doesNotContain("senderName");
              });
    }

    @Test
    @DisplayName(
        "nom d'expéditeur configuré : senderName envoyé ; numéro d'expéditeur configurable")
    void nomExpediteur() {
      new FournisseurSmsOrange(
              new Parametres(base, "id", "s", null, "tel:+2219999", "DINTHIALMA"), horloge)
          .envoyer(OTP);
      assertThat(envois().get(0).chemin()).contains("tel%3A%2B2219999");
      assertThat(envois().get(0).corps())
          .contains("\"senderName\":\"DINTHIALMA\"")
          .contains("\"senderAddress\":\"tel:+2219999\"");
    }

    @Test
    @DisplayName("401 : ECHEC sans nouvel essai, jeton oublié (le suivant en redemande un)")
    void erreur401() {
      FournisseurSmsOrange o = orange(null);
      statutEnvoi.set(401);
      corpsEnvoi.set("{\"code\":42,\"message\":\"Expired credentials\"}");
      assertThat(o.envoyer(OTP)).isEqualTo(new Resultat(StatutEnvoi.ECHEC, "ORANGE_401", false));
      assertThat(envois()).hasSize(1);
      statutEnvoi.set(201);
      o.envoyer(OTP);
      assertThat(jetonsDelivres).hasValue(2);
    }

    @Test
    @DisplayName("403 accès refusé : alerte ORANGE_403_ACCES_REFUSE")
    void erreur403() {
      statutEnvoi.set(403);
      corpsEnvoi.set("{\"code\":50,\"message\":\"Access denied\"}");
      assertThat(orange(null).envoyer(OTP))
          .isEqualTo(new Resultat(StatutEnvoi.ECHEC, "ORANGE_403_ACCES_REFUSE", true));
    }

    @Test
    @DisplayName("solde épuisé : alerte SOLDE_EPUISE ; contrat expiré : alerte CONTRAT_EXPIRE")
    void soldeEtContrat() {
      statutEnvoi.set(403);
      corpsEnvoi.set("{\"requestError\":{\"policyException\":{\"text\":\"Not enough balance\"}}}");
      assertThat(orange(null).envoyer(OTP))
          .isEqualTo(new Resultat(StatutEnvoi.ECHEC, "SOLDE_EPUISE", true));
      corpsEnvoi.set("{\"requestError\":{\"policyException\":{\"text\":\"Expired contract\"}}}");
      assertThat(orange(null).envoyer(OTP))
          .isEqualTo(new Resultat(StatutEnvoi.ECHEC, "CONTRAT_EXPIRE", true));
    }

    @Test
    @DisplayName("trop de requêtes (429), nom d'expéditeur refusé (400), autre erreur")
    void autresErreurs() {
      statutEnvoi.set(429);
      corpsEnvoi.set("{\"code\":53,\"message\":\"Too many requests\"}");
      assertThat(orange(null).envoyer(OTP).erreur()).isEqualTo("ORANGE_TROP_DE_REQUETES");
      statutEnvoi.set(400);
      corpsEnvoi.set("{\"requestError\":{\"serviceException\":{\"text\":\"Invalid senderName\"}}}");
      assertThat(orange("INCONNU").envoyer(OTP))
          .isEqualTo(new Resultat(StatutEnvoi.ECHEC, "NOM_EXPEDITEUR_REFUSE", true));
      assertThat(orange(null).envoyer(OTP).erreur()).isEqualTo("ORANGE_400");
      statutEnvoi.set(503);
      corpsEnvoi.set("{}");
      assertThat(orange(null).envoyer(OTP))
          .isEqualTo(new Resultat(StatutEnvoi.ECHEC, "ORANGE_503", false));
    }

    @Test
    @DisplayName(
        "délai dépassé : ECHEC DELAI_DEPASSE sans attendre ; serveur fermé : ORANGE_INJOIGNABLE")
    void delaiEtPanne() {
      FournisseurSmsOrange o = orange(null);
      o.envoyer(OTP); // jeton obtenu
      attenteEnvoiMs = 3000;
      ReflectionTestUtils.setField(
          o, "restClient", ClientsHttp.avecDelais(Duration.ofSeconds(1), Duration.ofMillis(200)));
      long debut = System.nanoTime();
      assertThat(o.envoyer(OTP)).isEqualTo(new Resultat(StatutEnvoi.ECHEC, "DELAI_DEPASSE", false));
      assertThat(Duration.ofNanos(System.nanoTime() - debut)).isLessThan(Duration.ofSeconds(2));

      FournisseurSmsOrange ferme =
          new FournisseurSmsOrange(
              new Parametres("http://127.0.0.1:1", "id", "s", null, null, null), horloge);
      assertThat(ferme.envoyer(OTP).erreur()).isEqualTo("ORANGE_INJOIGNABLE");
      ReflectionTestUtils.setField(o, "restClient", null);
      ReflectionTestUtils.setField(o, "jeton", null);
      assertThat(o.envoyer(OTP).erreur()).isEqualTo("NullPointerException");
    }

    @Test
    @DisplayName("journaux : ni secret, ni jeton, ni numéro, ni texte")
    void journauxSansSecret() {
      Logger logger = (Logger) LoggerFactory.getLogger(FournisseurSmsOrange.class);
      ListAppender<ILoggingEvent> journal = new ListAppender<>();
      journal.start();
      logger.addAppender(journal);
      try {
        FournisseurSmsOrange o = orange(null);
        o.envoyer(OTP);
        statutEnvoi.set(403);
        o.envoyer(OTP);
        new FournisseurSmsOrange(new Parametres(base, null, null, null, null, null), horloge);
      } finally {
        logger.detachAppender(journal);
      }
      String texte =
          journal.list.stream().map(ILoggingEvent::getFormattedMessage).reduce("", String::concat);
      assertThat(texte)
          .doesNotContain("mon-secret")
          .doesNotContain("jeton-1")
          .doesNotContain(TEL)
          .doesNotContain("654321");
    }
  }

  @Nested
  @DisplayName("Solde (contrats du Sénégal)")
  class SoldeOrange {

    private static final String CONTRATS =
        "[{\"id\":\"c1\",\"country\":\"SEN\",\"offerName\":\"SMS_OCB\","
            + "\"availableUnits\":120,\"status\":\"ACTIVE\","
            + "\"expirationDate\":\"2027-03-01T10:00:00.000Z\"},"
            + "{\"id\":\"c2\",\"country\":\"SEN\",\"availableUnits\":\"30\","
            + "\"status\":\"EXPIRED\",\"expirationDate\":\"2027-01-15T00:00:00Z\"},"
            + "\"pas un objet\"]";

    @Test
    @DisplayName("contrats additionnés, statut ACTIVE retenu, expiration la plus proche")
    void lu() {
      statutEnvoi.set(200);
      corpsEnvoi.set(CONTRATS);

      FournisseurSms.Solde solde = orange(null).solde().orElseThrow();

      assertThat(solde.unitesRestantes()).isEqualTo(150);
      assertThat(solde.statut()).isEqualTo("ACTIVE");
      assertThat(solde.expiration()).isEqualTo(Instant.parse("2027-01-15T00:00:00Z"));
      assertThat(solde.offre()).isEqualTo("SMS_OCB");
      assertThat(solde.erreur()).isNull();
      Requete contrats =
          requetes.stream().filter(r -> r.chemin().startsWith("/sms/admin")).findFirst().get();
      assertThat(contrats.methode()).isEqualTo("GET");
      assertThat(contrats.chemin()).isEqualTo("/sms/admin/v1/contracts?country=SEN");
      assertThat(contrats.autorisation()).isEqualTo("Bearer jeton-1");
    }

    @Test
    @DisplayName("gardé 5 minutes, relu ensuite ; le jeton sert aux deux")
    void cache() {
      statutEnvoi.set(200);
      corpsEnvoi.set(CONTRATS);
      FournisseurSmsOrange orange = orange(null);

      orange.solde();
      horloge.instant = horloge.instant.plusSeconds(299);
      orange.solde();
      long lectures = requetes.stream().filter(r -> r.chemin().startsWith("/sms/admin")).count();
      horloge.instant = horloge.instant.plusSeconds(2);
      orange.solde();

      assertThat(lectures).isEqualTo(1);
      assertThat(requetes.stream().filter(r -> r.chemin().startsWith("/sms/admin")).count())
          .isEqualTo(2);
      assertThat(jetons()).hasSize(1);
    }

    @Test
    @DisplayName("aucun contrat : 0 SMS, sans statut ni expiration")
    void aucunContrat() {
      statutEnvoi.set(200);
      corpsEnvoi.set("[]");

      FournisseurSms.Solde solde = orange(null).solde().orElseThrow();

      assertThat(solde.unitesRestantes()).isZero();
      assertThat(solde.statut()).isNull();
      assertThat(solde.expiration()).isNull();
    }

    @Test
    @DisplayName("valeurs illisibles ignorées")
    void valeursIllisibles() {
      statutEnvoi.set(200);
      corpsEnvoi.set(
          "[{\"availableUnits\":\"beaucoup\",\"status\":\" \",\"expirationDate\":\"demain\"}]");

      FournisseurSms.Solde solde = orange(null).solde().orElseThrow();

      assertThat(solde.unitesRestantes()).isZero();
      assertThat(solde.statut()).isNull();
      assertThat(solde.expiration()).isNull();
    }

    @Test
    @DisplayName("401 : motif rendu, jeton oublié, échec non gardé")
    void refuse() {
      statutEnvoi.set(401);
      corpsEnvoi.set("{\"code\":42,\"message\":\"Expired credentials\"}");
      FournisseurSmsOrange orange = orange(null);

      assertThat(orange.solde().orElseThrow().erreur()).isEqualTo("ORANGE_401");
      statutEnvoi.set(200);
      corpsEnvoi.set(CONTRATS);
      assertThat(orange.solde().orElseThrow().unitesRestantes()).isEqualTo(150);
      assertThat(jetons()).hasSize(2);
    }

    @Test
    @DisplayName("500, serveur injoignable, sans identifiants : motif rendu, jamais d'exception")
    void autresErreurs() {
      statutEnvoi.set(500);
      assertThat(orange(null).solde().orElseThrow().erreur()).isEqualTo("ORANGE_500");
      assertThat(
              new FournisseurSmsOrange(
                      new Parametres("http://127.0.0.1:1", "id", "s", null, null, null), horloge)
                  .solde()
                  .orElseThrow()
                  .erreur())
          .isEqualTo("ORANGE_INJOIGNABLE");
      assertThat(
              new FournisseurSmsOrange(new Parametres(base, null, null, null, null, null), horloge)
                  .solde()
                  .orElseThrow()
                  .erreur())
          .isEqualTo("IDENTIFIANTS_ORANGE_ABSENTS");
    }

    @Test
    @DisplayName("LAfricaMobile et simulé : pas de solde")
    void autresFournisseurs() {
      assertThat(new FournisseurSmsSimule(false).solde()).isEmpty();
    }
  }

  @Nested
  @DisplayName("LAfricaMobile et simulé")
  class AutresFournisseurs {

    @Test
    @DisplayName(
        "LAM : GET /push/send (compte, destinataire, émetteur, texte encodé) ; panne : ECHEC sans secret")
    void lam() {
      Logger logger = (Logger) LoggerFactory.getLogger(FournisseurSmsLam.class);
      ListAppender<ILoggingEvent> journal = new ListAppender<>();
      journal.start();
      logger.addAppender(journal);
      try {
        assertThat(new FournisseurSmsLam(base, "compte", "secret-lam", "DINTHIALMA").envoyer(OTP))
            .isEqualTo(Resultat.envoye());
        Resultat panne =
            new FournisseurSmsLam("http://127.0.0.1:1", "compte", "secret-lam", "DINTHIALMA")
                .envoyer(OTP);
        assertThat(panne.statut()).isEqualTo(StatutEnvoi.ECHEC);
        assertThat(panne.erreur()).doesNotContain("secret");
      } finally {
        logger.detachAppender(journal);
      }
      assertThat(URLDecoder.decode(requetes.get(0).chemin(), StandardCharsets.UTF_8))
          .startsWith("/push/send?")
          .contains("account_id=compte", "to=221700000001", "DINTHIALMA", "votre code est 654321");
      String texte =
          journal.list.stream().map(ILoggingEvent::getFormattedMessage).reduce("", String::concat);
      assertThat(texte).contains("221*******01").doesNotContain("secret-lam").doesNotContain(TEL);
    }

    @Test
    @DisplayName(
        "simulé : rien ne part, SIMULE ; code OTP masqué sauf option de développement ; numéro"
            + " masqué")
    void simule() {
      Logger logger = (Logger) LoggerFactory.getLogger(FournisseurSmsSimule.class);
      ListAppender<ILoggingEvent> journal = new ListAppender<>();
      journal.start();
      logger.addAppender(journal);
      try {
        assertThat(new FournisseurSmsSimule(false).envoyer(OTP)).isEqualTo(Resultat.simule());
        String masque =
            journal.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .reduce("", String::concat);
        assertThat(masque).contains("******").doesNotContain("654321").doesNotContain(TEL);

        journal.list.clear();
        new FournisseurSmsSimule(true).envoyer(OTP);
        new FournisseurSmsSimule(false)
            .envoyer(new Message(TypeMessage.JACKPOT, TEL, "Dinthialma : 45 000 F"));
        String visible =
            journal.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .reduce("", String::concat);
        assertThat(visible).contains("654321", "45 000 F", "221*******01");
      } finally {
        logger.detachAppender(journal);
      }
      assertThat(requetes).isEmpty();
    }

    @Test
    @DisplayName("configuration : ORANGE, LAM ou SIMULE selon sms.fournisseur")
    void configuration() {
      ConfigurationSms config = new ConfigurationSms();
      assertThat(fabriquer(config, CodeFournisseurSms.ORANGE))
          .isInstanceOf(FournisseurSmsOrange.class);
      assertThat(fabriquer(config, CodeFournisseurSms.LAM)).isInstanceOf(FournisseurSmsLam.class);
      assertThat(fabriquer(config, CodeFournisseurSms.SIMULE))
          .isInstanceOf(FournisseurSmsSimule.class);
    }

    private FournisseurSms fabriquer(ConfigurationSms config, CodeFournisseurSms code) {
      return config.fournisseurSms(
          code, base, "id", "s", "", "2210000", "", base, "c", "p", "D", false, horloge);
    }

    @Test
    @DisplayName("production : démarrage refusé si les OTP s'affichent dans les journaux")
    void gardeProduction() {
      assertThat(GardeSmsProduction.problemes(false)).isEmpty();
      assertThat(GardeSmsProduction.problemes(true)).hasSize(1);
      assertThatThrownBy(() -> new GardeSmsProduction(true, CodeFournisseurSms.ORANGE))
          .isInstanceOf(IllegalStateException.class);
      new GardeSmsProduction(false, CodeFournisseurSms.SIMULE);
      new GardeSmsProduction(false, CodeFournisseurSms.ORANGE);
    }
  }
}
