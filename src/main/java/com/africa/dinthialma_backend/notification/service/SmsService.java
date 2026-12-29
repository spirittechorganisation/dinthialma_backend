package com.africa.dinthialma_backend.notification.service;

import com.africa.dinthialma_backend.common.util.ApresCommit;
import com.africa.dinthialma_backend.common.util.Fuseau;
import com.africa.dinthialma_backend.common.util.PhoneUtils;
import com.africa.dinthialma_backend.notification.codeList.CanalEnvoi;
import com.africa.dinthialma_backend.notification.codeList.StatutEnvoi;
import com.africa.dinthialma_backend.notification.codeList.TypeMessage;
import com.africa.dinthialma_backend.notification.entity.SmsDiffere;
import com.africa.dinthialma_backend.notification.repository.SmsDiffereRepository;
import com.africa.dinthialma_backend.notification.service.interfaces.JournalEnvois;
import com.africa.dinthialma_backend.notification.service.interfaces.JournalEnvois.Trace;
import com.africa.dinthialma_backend.notification.sms.FournisseurSms;
import com.africa.dinthialma_backend.notification.sms.FournisseurSms.Message;
import com.africa.dinthialma_backend.notification.sms.FournisseurSms.Resultat;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Envoi d'un SMS par le fournisseur configuré ({@link FournisseurSms} : Orange, LAfricaMobile ou
 * simulé), après les garde-fous, dans cet ordre :
 *
 * <ol>
 *   <li>numéro sénégalais (+221 et 9 chiffres) seulement ;
 *   <li>heures calmes (22 h – 6 h, heure de Dakar, conditions d'Orange) : un OTP part toujours
 *       (demandé par le destinataire) ; les autres sont mis en file ({@code sms_differes}) et
 *       partent à 6 h ;
 *   <li>3 SMS par numéro et par jour, dont 1 gardé pour un OTP ({@code sms.reserve-otp}) ;
 *   <li>plafond quotidien global ({@code sms.plafond-quotidien}), puis alerte.
 * </ol>
 *
 * <p>Chaque issue est écrite au journal des envois (B59, R6) ; un SMS bloqué ne crée qu'une ligne
 * BLOQUE (la notification dans l'application est créée par l'appelant). Jamais d'exception vers le
 * métier ; ni le texte ni le numéro en clair dans les journaux (B59, R1).
 */
@Slf4j
@Service
public class SmsService {

  /** Numéro sénégalais normalisé : indicatif 221 puis 9 chiffres. */
  private static final Pattern SENEGAL = Pattern.compile("^221\\d{9}$");

  static final String NUMERO_HORS_SENEGAL = "NUMERO_HORS_SENEGAL";
  static final String HEURES_CALMES = "HEURES_CALMES";
  static final String QUOTA_PAR_NUMERO = "QUOTA_PAR_NUMERO";
  static final String PLAFOND_QUOTIDIEN = "PLAFOND_QUOTIDIEN";

  private final FournisseurSms fournisseur;
  private final QuotasSms quotas;
  private final SmsDiffereRepository differes;
  private final JournalEnvois journal;
  private final Clock horloge;
  private final Reglages reglages;

  /** Jour de la dernière alerte « plafond global atteint » : une seule par jour. */
  private final AtomicReference<LocalDate> alertePlafond = new AtomicReference<>();

  /**
   * Garde-fous configurables.
   *
   * @param plafondQuotidien SMS par jour, tous destinataires ({@code SMS_PLAFOND_QUOTIDIEN})
   * @param parNumero SMS par numéro et par jour, OTP compris (Orange : 3)
   * @param reserveOtp places gardées pour un OTP : un autre SMS ne part que sous {@code parNumero -
   *     reserveOtp}
   * @param debutCalme début des heures calmes (22:00)
   * @param finCalme fin des heures calmes (06:00)
   */
  public record Reglages(
      int plafondQuotidien,
      int parNumero,
      int reserveOtp,
      LocalTime debutCalme,
      LocalTime finCalme) {}

  @Autowired
  public SmsService(
      FournisseurSms fournisseur,
      QuotasSms quotas,
      SmsDiffereRepository differes,
      JournalEnvois journal,
      Clock horloge,
      @Value("${sms.plafond-quotidien:200}") int plafondQuotidien,
      @Value("${sms.par-numero-par-jour:3}") int parNumero,
      @Value("${sms.reserve-otp:1}") int reserveOtp,
      @Value("${sms.heures-calmes.debut:22:00}") String debutCalme,
      @Value("${sms.heures-calmes.fin:06:00}") String finCalme) {
    this(
        fournisseur,
        quotas,
        differes,
        journal,
        horloge,
        new Reglages(
            plafondQuotidien,
            parNumero,
            reserveOtp,
            LocalTime.parse(debutCalme),
            LocalTime.parse(finCalme)));
  }

  public SmsService(
      FournisseurSms fournisseur,
      QuotasSms quotas,
      SmsDiffereRepository differes,
      JournalEnvois journal,
      Clock horloge,
      Reglages reglages) {
    this.fournisseur = fournisseur;
    this.quotas = quotas;
    this.differes = differes;
    this.journal = journal;
    this.horloge = horloge;
    this.reglages = reglages;
  }

  /**
   * Envoie le SMS après le commit de l'opération en cours (B59, R5) ; opération annulée : rien ne
   * part (IGNORE). Pendant les heures calmes, un SMS autre qu'un OTP est mis en file pour 6 h.
   */
  public void envoyer(TypeMessage type, String telephone, String texte) {
    ApresCommit.executer(
        () -> traiter(type, telephone, texte, true),
        () -> tracer(type, telephone, StatutEnvoi.IGNORE, WhatsappService.OPERATION_ANNULEE, 0));
  }

  /**
   * Envoie tout de suite, sans file de nuit (rappels d'échéance : l'appelant vérifie lui-même la
   * plage horaire et retente au passage suivant), et renvoie l'issue.
   */
  public StatutEnvoi envoyerMaintenant(TypeMessage type, String telephone, String texte) {
    return traiter(type, telephone, texte, false);
  }

  /** Envoi d'un SMS sorti de la file de nuit (garde-fous du jour appliqués). */
  StatutEnvoi envoyerDiffere(SmsDiffere sms) {
    return traiter(sms.getType(), sms.getTelephone(), sms.getTexte(), false);
  }

  /** Vrai hors des heures calmes : de 6 h (inclus) à 22 h (exclu), heure de Dakar. */
  public boolean horsHeuresCalmes(LocalDateTime maintenant) {
    LocalTime heure = maintenant.toLocalTime();
    return !heure.isBefore(reglages.finCalme()) && heure.isBefore(reglages.debutCalme());
  }

  /** Vrai pour un numéro sénégalais (+221 et 9 chiffres). */
  public static boolean senegalais(String telephone) {
    return telephone != null && SENEGAL.matcher(PhoneUtils.normalize(telephone)).matches();
  }

  // ─── Garde-fous et envoi ─────────────────────────────────────────────────

  private StatutEnvoi traiter(
      TypeMessage type, String telephone, String texte, boolean differerLaNuit) {
    try {
      return garderPuisEnvoyer(type, PhoneUtils.normalize(telephone), texte, differerLaNuit);
    } catch (RuntimeException e) {
      log.error("SMS {} non traité : {}", type, e.getClass().getSimpleName());
      return tracer(type, telephone, StatutEnvoi.ECHEC, e.getClass().getSimpleName(), 0);
    }
  }

  private StatutEnvoi garderPuisEnvoyer(
      TypeMessage type, String telephone, String texte, boolean differerLaNuit) {
    if (!senegalais(telephone)) {
      log.warn("SMS {} non envoyé à {} : numéro hors Sénégal", type, PhoneUtils.masquer(telephone));
      return tracer(type, telephone, StatutEnvoi.BLOQUE, NUMERO_HORS_SENEGAL, 0);
    }
    LocalDateTime maintenant = LocalDateTime.now(horloge.withZone(Fuseau.DAKAR));
    if (type != TypeMessage.OTP && !horsHeuresCalmes(maintenant)) {
      if (!differerLaNuit) {
        return tracer(type, telephone, StatutEnvoi.BLOQUE, HEURES_CALMES, 0);
      }
      differes.save(
          SmsDiffere.builder()
              .telephone(telephone)
              .type(type)
              .texte(texte)
              .envoyerApres(prochaineOuverture(maintenant))
              .build());
      return tracer(type, telephone, StatutEnvoi.DIFFERE, HEURES_CALMES, 0);
    }

    LocalDate jour = maintenant.toLocalDate();
    String cleNumero = QuotasSms.cleNumero(telephone);
    int limiteNumero =
        type == TypeMessage.OTP
            ? reglages.parNumero()
            : reglages.parNumero() - reglages.reserveOtp();
    if (!quotas.reserver(jour, cleNumero, limiteNumero)) {
      log.warn(
          "SMS {} non envoyé à {} : limite quotidienne par numéro atteinte",
          type,
          PhoneUtils.masquer(telephone));
      return tracer(type, telephone, StatutEnvoi.BLOQUE, QUOTA_PAR_NUMERO, 0);
    }
    if (!quotas.reserver(jour, QuotasSms.GLOBAL, reglages.plafondQuotidien())) {
      quotas.liberer(jour, cleNumero);
      if (!jour.equals(alertePlafond.getAndSet(jour))) {
        log.error(
            "ALERTE SMS : plafond quotidien de {} SMS atteint, plus aucun SMS aujourd'hui",
            reglages.plafondQuotidien());
      }
      return tracer(type, telephone, StatutEnvoi.BLOQUE, PLAFOND_QUOTIDIEN, 0);
    }

    long debut = System.nanoTime();
    Resultat resultat = appeler(new Message(type, telephone, texte));
    long duree = millisDepuis(debut);
    if (resultat.statut() == StatutEnvoi.ECHEC) {
      quotas.liberer(jour, cleNumero);
      quotas.liberer(jour, QuotasSms.GLOBAL);
    }
    journaliser(type, telephone, texte, resultat);
    return tracer(type, telephone, resultat.statut(), resultat.erreur(), duree);
  }

  private Resultat appeler(Message message) {
    try {
      return fournisseur.envoyer(message);
    } catch (RuntimeException e) {
      return Resultat.echec(e.getClass().getSimpleName());
    }
  }

  /** B59, R1 : ni le texte (code OTP) ni le numéro en clair. */
  private static void journaliser(
      TypeMessage type, String telephone, String texte, Resultat resultat) {
    String numero = PhoneUtils.masquer(telephone);
    if (resultat.alerte()) {
      log.error(
          "ALERTE SMS : {} – SMS {} non envoyé à {} ; vérifier le compte du fournisseur",
          resultat.erreur(),
          type,
          numero);
    } else if (resultat.statut() == StatutEnvoi.ECHEC) {
      log.warn("Échec envoi SMS {} à {} : {}", type, numero, resultat.erreur());
    } else if (resultat.statut() == StatutEnvoi.ENVOYE) {
      log.info("SMS {} envoyé à {} ({} caractères)", type, numero, texte.length());
    }
  }

  /** Prochaine fin des heures calmes : 6 h aujourd'hui si avant 6 h, sinon demain. */
  private LocalDateTime prochaineOuverture(LocalDateTime maintenant) {
    LocalDateTime aujourdhui = maintenant.toLocalDate().atTime(reglages.finCalme());
    return maintenant.isBefore(aujourdhui) ? aujourdhui : aujourdhui.plusDays(1);
  }

  private StatutEnvoi tracer(
      TypeMessage type, String telephone, StatutEnvoi statut, String erreur, long dureeMs) {
    journal.enregistrer(
        new Trace(CanalEnvoi.SMS, type.famille(), type, telephone, statut, erreur, dureeMs));
    return statut;
  }

  private static long millisDepuis(long debutNanos) {
    return (System.nanoTime() - debutNanos) / 1_000_000;
  }
}
