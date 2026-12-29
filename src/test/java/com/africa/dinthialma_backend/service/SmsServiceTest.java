package com.africa.dinthialma_backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.africa.dinthialma_backend.common.util.Fuseau;
import com.africa.dinthialma_backend.notification.codeList.CanalEnvoi;
import com.africa.dinthialma_backend.notification.codeList.CategorieWhatsapp;
import com.africa.dinthialma_backend.notification.codeList.StatutEnvoi;
import com.africa.dinthialma_backend.notification.codeList.TypeMessage;
import com.africa.dinthialma_backend.notification.entity.SmsDiffere;
import com.africa.dinthialma_backend.notification.repository.QuotaSmsRepository;
import com.africa.dinthialma_backend.notification.repository.SmsDiffereRepository;
import com.africa.dinthialma_backend.notification.service.QuotasSms;
import com.africa.dinthialma_backend.notification.service.SmsDifferesService;
import com.africa.dinthialma_backend.notification.service.SmsService;
import com.africa.dinthialma_backend.notification.service.interfaces.JournalEnvois;
import com.africa.dinthialma_backend.notification.service.interfaces.JournalEnvois.Trace;
import com.africa.dinthialma_backend.notification.sms.FournisseurSms;
import com.africa.dinthialma_backend.notification.sms.FournisseurSms.Message;
import com.africa.dinthialma_backend.notification.sms.FournisseurSms.Resultat;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Pipeline SMS : numéro sénégalais, heures calmes 22 h – 6 h (OTP exceptés, autres SMS en file), 3
 * SMS par numéro et par jour (OTP prioritaire), plafond quotidien global, journal des envois, envoi
 * après commit, jamais d'exception.
 */
@DisplayName("SmsService – garde-fous et envoi")
class SmsServiceTest {

  private static final String TEL = "221700000001";
  private static final String AUTRE_TEL = "221700000002";

  /** Compteurs en mémoire, même règle que l'upsert SQL. */
  static class QuotasEnMemoire extends QuotasSms {
    final Map<String, Integer> compteurs = new HashMap<>();

    QuotasEnMemoire() {
      super(null);
    }

    @Override
    public boolean reserver(LocalDate jour, String cle, int limite) {
      int n = compteurs.getOrDefault(jour + cle, 0);
      if (n >= limite) {
        return false;
      }
      compteurs.put(jour + cle, n + 1);
      return true;
    }

    @Override
    public void liberer(LocalDate jour, String cle) {
      compteurs.computeIfPresent(jour + cle, (k, v) -> Math.max(0, v - 1));
    }
  }

  private final List<Trace> traces = new ArrayList<>();
  private final List<Message> envoyes = new ArrayList<>();
  private QuotasEnMemoire quotas;
  private SmsDiffereRepository differes;
  private FournisseurSms fournisseur;

  @BeforeEach
  void preparer() {
    quotas = new QuotasEnMemoire();
    differes = mock(SmsDiffereRepository.class);
    fournisseur =
        message -> {
          envoyes.add(message);
          return Resultat.envoye();
        };
  }

  @AfterEach
  void nettoyer() {
    if (TransactionSynchronizationManager.isSynchronizationActive()) {
      TransactionSynchronizationManager.clearSynchronization();
    }
    TransactionSynchronizationManager.setActualTransactionActive(false);
  }

  private static Clock a(int heure, int minute) {
    Instant instant =
        LocalDate.of(2026, 12, 29).atTime(heure, minute).atZone(Fuseau.DAKAR).toInstant();
    return Clock.fixed(instant, ZoneId.of("UTC"));
  }

  private SmsService service(Clock horloge, int plafond) {
    return new SmsService(
        fournisseur,
        quotas,
        differes,
        traces::add,
        horloge,
        new SmsService.Reglages(plafond, 3, 1, LocalTime.of(22, 0), LocalTime.of(6, 0)));
  }

  private SmsService service(Clock horloge) {
    return service(horloge, 200);
  }

  private List<StatutEnvoi> statuts() {
    return traces.stream().map(Trace::statut).toList();
  }

  @Test
  @DisplayName(
      "envoi en journée : fournisseur appelé, ENVOYE journalisé (canal SMS, famille, type)")
  void envoi() {
    service(a(10, 0)).envoyer(TypeMessage.RETRAIT_ACCEPTE, "+" + TEL, "Dinthialma : ok");

    assertThat(envoyes)
        .singleElement()
        .isEqualTo(new Message(TypeMessage.RETRAIT_ACCEPTE, TEL, "Dinthialma : ok"));
    assertThat(traces)
        .singleElement()
        .satisfies(
            t -> {
              assertThat(t.canal()).isEqualTo(CanalEnvoi.SMS);
              assertThat(t.famille()).isEqualTo(CategorieWhatsapp.JACKPOT);
              assertThat(t.type()).isEqualTo(TypeMessage.RETRAIT_ACCEPTE);
              assertThat(t.statut()).isEqualTo(StatutEnvoi.ENVOYE);
              assertThat(t.erreur()).isNull();
            });
  }

  @Test
  @DisplayName("numéro non sénégalais (ou absent) : pas d'envoi, BLOQUE NUMERO_HORS_SENEGAL")
  void horsSenegal() {
    SmsService s = service(a(10, 0));
    s.envoyer(TypeMessage.OTP, "33612345678", "x");
    s.envoyer(TypeMessage.OTP, "22170000000", "x");
    s.envoyer(TypeMessage.OTP, null, "x");

    assertThat(envoyes).isEmpty();
    assertThat(statuts()).containsOnly(StatutEnvoi.BLOQUE);
    assertThat(traces).extracting(Trace::erreur).containsOnly("NUMERO_HORS_SENEGAL");
    assertThat(SmsService.senegalais("+221 700000001".replace(" ", ""))).isTrue();
  }

  @Nested
  @DisplayName("heures calmes 22 h – 6 h (heure de Dakar)")
  class HeuresCalmes {

    @Test
    @DisplayName("OTP à 23 h : envoyé (demandé par le destinataire)")
    void otpLaNuit() {
      service(a(23, 0)).envoyer(TypeMessage.OTP, TEL, "code");
      assertThat(envoyes).hasSize(1);
      assertThat(statuts()).containsExactly(StatutEnvoi.ENVOYE);
    }

    @Test
    @DisplayName(
        "jackpot à 23 h : mis en file pour 6 h le lendemain, DIFFERE ; à 2 h : 6 h le jour même")
    void differe() {
      service(a(23, 0)).envoyer(TypeMessage.JACKPOT, TEL, "jackpot");
      service(a(2, 0)).envoyer(TypeMessage.RETRAIT_REFUSE, TEL, "refus");

      ArgumentCaptor<SmsDiffere> file = ArgumentCaptor.forClass(SmsDiffere.class);
      verify(differes, org.mockito.Mockito.times(2)).save(file.capture());
      assertThat(file.getAllValues().get(0).getEnvoyerApres())
          .isEqualTo(LocalDateTime.of(2026, 12, 30, 6, 0));
      assertThat(file.getAllValues().get(0).getTexte()).isEqualTo("jackpot");
      assertThat(file.getAllValues().get(1).getEnvoyerApres())
          .isEqualTo(LocalDateTime.of(2026, 12, 29, 6, 0));
      assertThat(envoyes).isEmpty();
      assertThat(statuts()).containsOnly(StatutEnvoi.DIFFERE);
      assertThat(traces).extracting(Trace::erreur).containsOnly("HEURES_CALMES");
    }

    @Test
    @DisplayName("rappel envoyé tout de suite pendant les heures calmes : BLOQUE, pas de file")
    void rappelLaNuit() {
      assertThat(service(a(22, 0)).envoyerMaintenant(TypeMessage.RAPPEL_ECHEANCE, TEL, "r"))
          .isEqualTo(StatutEnvoi.BLOQUE);
      verify(differes, never()).save(any());
      assertThat(envoyes).isEmpty();
    }

    @Test
    @DisplayName("bornes : 5 h 59 calme, 6 h ouvert, 21 h 59 ouvert, 22 h calme")
    void bornes() {
      SmsService s = service(a(10, 0));
      LocalDate jour = LocalDate.of(2026, 12, 29);
      assertThat(s.horsHeuresCalmes(jour.atTime(5, 59))).isFalse();
      assertThat(s.horsHeuresCalmes(jour.atTime(6, 0))).isTrue();
      assertThat(s.horsHeuresCalmes(jour.atTime(21, 59))).isTrue();
      assertThat(s.horsHeuresCalmes(jour.atTime(22, 0))).isFalse();
    }
  }

  @Nested
  @DisplayName("3 SMS par numéro et par jour, OTP prioritaire")
  class ParNumero {

    @Test
    @DisplayName("3 OTP passent, le 4e est refusé (BLOQUE QUOTA_PAR_NUMERO)")
    void quatriemeRefuse() {
      SmsService s = service(a(10, 0));
      for (int i = 0; i < 4; i++) {
        s.envoyer(TypeMessage.OTP, TEL, "code " + i);
      }
      assertThat(envoyes).hasSize(3);
      assertThat(statuts())
          .containsExactly(
              StatutEnvoi.ENVOYE, StatutEnvoi.ENVOYE, StatutEnvoi.ENVOYE, StatutEnvoi.BLOQUE);
      assertThat(traces.get(3).erreur()).isEqualTo("QUOTA_PAR_NUMERO");
    }

    @Test
    @DisplayName(
        "OTP prioritaire : 2 SMS non urgents passent, le 3e est refusé, un OTP passe encore ;"
            + " un autre numéro n'est pas touché ; nouveau jour : compteur à zéro")
    void otpPrioritaire() {
      SmsService s = service(a(10, 0));
      s.envoyer(TypeMessage.JACKPOT, TEL, "1");
      s.envoyer(TypeMessage.RETRAIT_ACCEPTE, TEL, "2");
      s.envoyer(TypeMessage.RAPPEL_ECHEANCE, TEL, "3");
      s.envoyer(TypeMessage.OTP, TEL, "4");
      s.envoyer(TypeMessage.OTP, TEL, "5");
      s.envoyer(TypeMessage.JACKPOT, AUTRE_TEL, "6");

      assertThat(envoyes).extracting(Message::texte).containsExactly("1", "2", "4", "6");
      assertThat(statuts())
          .containsExactly(
              StatutEnvoi.ENVOYE,
              StatutEnvoi.ENVOYE,
              StatutEnvoi.BLOQUE,
              StatutEnvoi.ENVOYE,
              StatutEnvoi.BLOQUE,
              StatutEnvoi.ENVOYE);

      service(Clock.offset(a(10, 0), java.time.Duration.ofDays(1)))
          .envoyer(TypeMessage.JACKPOT, TEL, "7");
      assertThat(envoyes).hasSize(5);
    }
  }

  @Nested
  @DisplayName("plafond quotidien global")
  class Plafond {

    private ListAppender<ILoggingEvent> journal;

    @BeforeEach
    void ecouter() {
      journal = new ListAppender<>();
      journal.start();
      ((Logger) LoggerFactory.getLogger(SmsService.class)).addAppender(journal);
    }

    @AfterEach
    void arreter() {
      ((Logger) LoggerFactory.getLogger(SmsService.class)).detachAppender(journal);
    }

    @Test
    @DisplayName(
        "au-delà du plafond : rien ne part, BLOQUE PLAFOND_QUOTIDIEN, une alerte ERROR par jour ;"
            + " la place du numéro est rendue")
    void plafond() {
      SmsService s = service(a(10, 0), 2);
      s.envoyer(TypeMessage.OTP, TEL, "1");
      s.envoyer(TypeMessage.OTP, AUTRE_TEL, "2");
      s.envoyer(TypeMessage.OTP, "221700000003", "3");
      s.envoyer(TypeMessage.OTP, "221700000004", "4");

      assertThat(envoyes).hasSize(2);
      assertThat(traces.subList(2, 4))
          .allSatisfy(
              t -> {
                assertThat(t.statut()).isEqualTo(StatutEnvoi.BLOQUE);
                assertThat(t.erreur()).isEqualTo("PLAFOND_QUOTIDIEN");
              });
      assertThat(journal.list)
          .filteredOn(e -> e.getLevel() == Level.ERROR)
          .singleElement()
          .satisfies(e -> assertThat(e.getFormattedMessage()).contains("ALERTE SMS", "plafond"));
      assertThat(
              quotas.compteurs.get(
                  LocalDate.of(2026, 12, 29) + QuotasSms.cleNumero("221700000003")))
          .isZero();
    }

    @Test
    @DisplayName(
        "solde épuisé : alerte ERROR sans numéro en clair ni texte, ECHEC journalisé, quotas"
            + " rendus ; échec simple : WARN")
    void alerteFournisseur() {
      fournisseur = m -> Resultat.alerte("SOLDE_EPUISE");
      SmsService s = service(a(10, 0));
      s.envoyer(TypeMessage.OTP, TEL, "Dinthialma : votre code est 654321.");
      fournisseur = m -> Resultat.echec("ORANGE_500");
      service(a(10, 0)).envoyer(TypeMessage.OTP, TEL, "x");

      assertThat(traces)
          .extracting(Trace::statut, Trace::erreur)
          .containsExactly(
              org.assertj.core.groups.Tuple.tuple(StatutEnvoi.ECHEC, "SOLDE_EPUISE"),
              org.assertj.core.groups.Tuple.tuple(StatutEnvoi.ECHEC, "ORANGE_500"));
      String texte =
          journal.list.stream().map(ILoggingEvent::getFormattedMessage).reduce("", String::concat);
      assertThat(texte).contains("ALERTE SMS : SOLDE_EPUISE", "221*******01");
      assertThat(texte).doesNotContain(TEL).doesNotContain("654321");
      assertThat(quotas.compteurs.values()).containsOnly(0);
    }
  }

  @Test
  @DisplayName("fournisseur qui lève une exception, journal en panne : jamais d'exception")
  void robustesse() {
    fournisseur =
        m -> {
          throw new IllegalStateException("boum");
        };
    service(a(10, 0)).envoyer(TypeMessage.OTP, TEL, "x");
    assertThat(traces)
        .singleElement()
        .satisfies(t -> assertThat(t.erreur()).isEqualTo("IllegalStateException"));

    JournalEnvois enPanne =
        t -> {
          throw new IllegalStateException("journal");
        };
    SmsService s =
        new SmsService(
            fournisseur,
            quotas,
            differes,
            enPanne,
            a(10, 0),
            new SmsService.Reglages(200, 3, 1, LocalTime.of(22, 0), LocalTime.of(6, 0)));
    org.assertj.core.api.Assertions.assertThatCode(() -> s.envoyer(TypeMessage.OTP, TEL, "x"))
        .doesNotThrowAnyException();
  }

  @Test
  @DisplayName(
      "après commit (R5) : rien avant le commit ; opération annulée : IGNORE, rien ne part")
  void apresCommit() {
    SmsService s = service(a(10, 0));
    TransactionSynchronizationManager.initSynchronization();
    TransactionSynchronizationManager.setActualTransactionActive(true);
    s.envoyer(TypeMessage.OTP, TEL, "a");
    s.envoyer(TypeMessage.OTP, TEL, "b");
    assertThat(envoyes).isEmpty();
    List<TransactionSynchronization> sync = TransactionSynchronizationManager.getSynchronizations();
    TransactionSynchronizationManager.clearSynchronization();
    TransactionSynchronizationManager.setActualTransactionActive(false);
    sync.get(0).afterCompletion(TransactionSynchronization.STATUS_COMMITTED);
    sync.get(1).afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);

    assertThat(envoyes).extracting(Message::texte).containsExactly("a");
    assertThat(statuts()).containsExactly(StatutEnvoi.ENVOYE, StatutEnvoi.IGNORE);
  }

  @Test
  @DisplayName("constructeur Spring : heures calmes lues en texte (« 22:00 », « 06:00 »)")
  void constructeurSpring() {
    SmsService s =
        new SmsService(
            fournisseur, quotas, differes, traces::add, a(10, 0), 200, 3, 1, "22:00", "06:00");
    assertThat(s.horsHeuresCalmes(LocalDate.of(2026, 12, 29).atTime(22, 0))).isFalse();
    assertThat(s.horsHeuresCalmes(LocalDate.of(2026, 12, 29).atTime(12, 0))).isTrue();
  }

  @Nested
  @DisplayName("SmsDifferesService – file de nuit envoyée à partir de 6 h")
  class FileDeNuit {

    private SmsDiffere differe(String texte) {
      SmsDiffere d =
          SmsDiffere.builder()
              .telephone(TEL)
              .type(TypeMessage.JACKPOT)
              .texte(texte)
              .envoyerApres(LocalDateTime.of(2026, 12, 29, 6, 0))
              .build();
      d.setId(UUID.randomUUID());
      return d;
    }

    @Test
    @DisplayName("à 6 h 05 : SMS retirés de la file puis envoyés (garde-fous du jour appliqués)")
    void envoi() {
      when(differes.aEnvoyer(any(), anyInt())).thenReturn(List.of(differe("a"), differe("b")));
      SmsDifferesService file = new SmsDifferesService(differes, service(a(6, 5)), a(6, 5));

      assertThat(file.envoyer()).isEqualTo(2);
      verify(differes).deleteAll(any());
      verify(differes).aEnvoyer(eq(LocalDateTime.of(2026, 12, 29, 6, 5)), eq(100));
      assertThat(envoyes).extracting(Message::texte).containsExactly("a", "b");
      assertThat(statuts()).containsOnly(StatutEnvoi.ENVOYE);
    }

    @Test
    @DisplayName("pendant les heures calmes ou file vide : rien")
    void rien() {
      assertThat(new SmsDifferesService(differes, service(a(5, 55)), a(5, 55)).envoyer()).isZero();
      verify(differes, never()).aEnvoyer(any(), anyInt());
      when(differes.aEnvoyer(any(), anyInt())).thenReturn(List.of());
      assertThat(new SmsDifferesService(differes, service(a(7, 0)), a(7, 0)).envoyer()).isZero();
      verify(differes, never()).deleteAll(any());
    }

    @Test
    @DisplayName("passage annulé : rien ne part (repris au passage suivant)")
    void annule() {
      when(differes.aEnvoyer(any(), anyInt())).thenReturn(List.of(differe("a")));
      SmsDifferesService file = new SmsDifferesService(differes, service(a(7, 0)), a(7, 0));
      TransactionSynchronizationManager.initSynchronization();
      TransactionSynchronizationManager.setActualTransactionActive(true);
      file.envoyer();
      List<TransactionSynchronization> sync =
          TransactionSynchronizationManager.getSynchronizations();
      TransactionSynchronizationManager.clearSynchronization();
      TransactionSynchronizationManager.setActualTransactionActive(false);
      sync.forEach(x -> x.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
      assertThat(envoyes).isEmpty();
    }
  }

  @Nested
  @DisplayName("QuotasSms – compteurs en base")
  class Compteurs {

    private final QuotaSmsRepository repository = mock(QuotaSmsRepository.class);
    private final QuotasSms reels = new QuotasSms(repository);

    @Test
    @DisplayName(
        "réservation atomique : 1 ligne = réservé, 0 = limite atteinte ; limite ≤ 0 : refusé")
    void reserver() {
      LocalDate jour = LocalDate.of(2026, 12, 29);
      when(repository.reserver(any(), eq(jour), eq("GLOBAL"), eq(5), any())).thenReturn(1, 0);
      assertThat(reels.reserver(jour, "GLOBAL", 5)).isTrue();
      assertThat(reels.reserver(jour, "GLOBAL", 5)).isFalse();
      assertThat(reels.reserver(jour, "GLOBAL", 0)).isFalse();

      reels.liberer(jour, "GLOBAL");
      verify(repository).liberer(jour, "GLOBAL");
    }

    @Test
    @DisplayName(
        "clé d'un numéro : empreinte SHA-256 stable, jamais le numéro ; purge de la veille")
    void cleEtPurge() {
      assertThat(QuotasSms.cleNumero(TEL))
          .startsWith("N:")
          .hasSize(66)
          .doesNotContain(TEL)
          .isEqualTo(QuotasSms.cleNumero(TEL))
          .isNotEqualTo(QuotasSms.cleNumero(AUTRE_TEL));
      when(repository.purgerAvant(any())).thenReturn(4);
      assertThat(reels.purger()).isEqualTo(4);
      verify(repository).purgerAvant(Fuseau.maintenant().toLocalDate().minusDays(1));
    }
  }
}
