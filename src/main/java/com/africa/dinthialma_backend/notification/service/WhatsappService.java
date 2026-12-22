package com.africa.dinthialma_backend.notification.service;

import com.africa.dinthialma_backend.common.util.ApresCommit;
import com.africa.dinthialma_backend.common.util.ClientsHttp;
import com.africa.dinthialma_backend.common.util.PhoneUtils;
import com.africa.dinthialma_backend.notification.codeList.CanalEnvoi;
import com.africa.dinthialma_backend.notification.codeList.CategorieWhatsapp;
import com.africa.dinthialma_backend.notification.codeList.StatutEnvoi;
import com.africa.dinthialma_backend.notification.codeList.TypeMessage;
import com.africa.dinthialma_backend.notification.service.interfaces.JournalEnvois;
import com.africa.dinthialma_backend.notification.service.interfaces.JournalEnvois.Trace;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * Service WhatsApp – OpenWA (wa-automate).
 *
 * <p>Canal principal de notifications : OTP, invitations tontine, rappels cotisation, jackpot. Mode
 * mock activé par défaut en développement via {@code openwa.mock=true}.
 */
@Slf4j
@Service
public class WhatsappService {

  @Value("${openwa.api-url}")
  private String apiUrl;

  @Value("${openwa.mock}")
  private boolean mock;

  @Value("${dinthialma.app.url:https://www.dinthialma.com}")
  private String appUrl;

  /**
   * Familles de messages réellement envoyées ({@code OPENWA_CATEGORIES}). Les autres sont ignorées
   * : utile pour rester sous les quotas d'un compte de test.
   */
  @Value("${openwa.categories:OTP,INVITATION,JACKPOT}")
  private Set<CategorieWhatsapp> categories = EnumSet.allOf(CategorieWhatsapp.class);

  /**
   * Affiche chaque code OTP dans les logs, quel que soit le mode d'envoi ({@code
   * dinthialma.otp.afficher-dans-logs}), numéro masqué (B59, décision du 2026-12-22). Sans effet
   * hors du profil {@code local} (développement), même si le réglage est activé : voir {@link
   * #afficherOtpDansLogs()}.
   */
  @Value("${dinthialma.otp.afficher-dans-logs:false}")
  private boolean afficherOtp;

  /** Profil de développement, le seul où la ligne OTP peut être émise. */
  static final String PROFIL_DEV = "local";

  /** Profil de production. */
  static final String PROFIL_PROD = "docker";

  /** Profils actifs ; aucun hors de Spring (ligne OTP jamais émise). */
  @Autowired(required = false)
  private Environment environnement;

  static final String FAMILLE_DESACTIVEE = "Famille désactivée";
  static final String OPERATION_ANNULEE = "Opération annulée avant le commit";

  /**
   * Journal des envois (B59, R6) ; aucun hors de Spring (service construit à la main dans les tests
   * unitaires).
   */
  @Autowired private JournalEnvois journalEnvois = JournalEnvois.AUCUN;

  /** Vrai si les messages de cette famille partent réellement. */
  public boolean estActive(CategorieWhatsapp categorie) {
    return categories.contains(categorie);
  }

  /**
   * Envoie le message après le commit de l'opération en cours (B59, R5), si sa famille est active ;
   * opération annulée : rien ne part (journalisé IGNORE).
   */
  private void send(CategorieWhatsapp categorie, TypeMessage type, String phone, String message) {
    ApresCommit.executer(
        () -> envoyer(categorie, type, phone, message),
        () -> tracer(categorie, type, phone, StatutEnvoi.IGNORE, OPERATION_ANNULEE, 0));
  }

  /** Message de suivi d'une cotisation (déclaration, encaissement, validation, refus). */
  public void sendCotisation(String phone, String message) {
    send(CategorieWhatsapp.COTISATION, TypeMessage.COTISATION, phone, message);
  }

  /**
   * Rappel d'échéance planifié (veille, N heures avant), envoyé tout de suite : sa réservation est
   * déjà validée dans sa propre transaction, et l'issue sert à retenter un échec au passage suivant
   * (B59, R7).
   *
   * @return issue de l'essai
   */
  public StatutEnvoi sendRappelEcheance(String phone, String message) {
    return envoyer(CategorieWhatsapp.RAPPEL, TypeMessage.RAPPEL_ECHEANCE, phone, message);
  }

  /** Délais d'expiration (B59, R2) : OpenWA lent ou bloqué ne retient plus l'appelant. */
  private RestClient restClient = ClientsHttp.avecDelais();

  /**
   * Envoie un message WhatsApp via l'API OpenWA, sans filtre de famille. En mode mock, affiche le
   * message dans les logs.
   *
   * @param phone numéro sans le «+» (ex : 221781234567)
   * @param message contenu du message (supporte le formatage WhatsApp : *gras*, _italique_)
   */
  public void send(String phone, String message) {
    ApresCommit.executer(
        () -> envoyer(null, TypeMessage.LIBRE, phone, message),
        () -> tracer(null, TypeMessage.LIBRE, phone, StatutEnvoi.IGNORE, OPERATION_ANNULEE, 0));
  }

  /**
   * Appel au fournisseur, sans attendre de commit : famille désactivée (IGNORE), mode mock
   * (SIMULE), puis OpenWA (ENVOYE ou ECHEC). Chaque essai est journalisé (B59, R6). Jamais
   * d'exception.
   *
   * @param categorie famille du message, {@code null} pour un message libre (jamais filtré)
   */
  private StatutEnvoi envoyer(
      CategorieWhatsapp categorie, TypeMessage type, String phone, String message) {
    if (categorie != null && !estActive(categorie)) {
      log.debug(
          "WhatsApp {} désactivé – message non envoyé à {}", categorie, PhoneUtils.masquer(phone));
      return tracer(categorie, type, phone, StatutEnvoi.IGNORE, FAMILLE_DESACTIVEE, 0);
    }
    if (mock) {
      log.info("╔══════════════════════════════════════════╗");
      log.info("║      WHATSAPP MOCK (non envoyé)          ║");
      log.info("║  À      : {}", phone);
      log.info("║  Message: {}", message);
      log.info("╚══════════════════════════════════════════╝");
      return tracer(categorie, type, phone, StatutEnvoi.SIMULE, null, 0);
    }

    long debut = System.nanoTime();
    try {
      String chatId = phone + "@c.us";
      restClient
          .post()
          .uri(apiUrl + "/message/sendText/" + chatId)
          .contentType(MediaType.APPLICATION_JSON)
          .body(Map.of("text", message))
          .retrieve()
          .toBodilessEntity();
      // B59, R1 : ni le texte (il peut contenir un code OTP) ni le numéro en clair
      log.info("WhatsApp envoyé à {} ({} caractères)", PhoneUtils.masquer(phone), message.length());
      return tracer(categorie, type, phone, StatutEnvoi.ENVOYE, null, millisDepuis(debut));
    } catch (Exception e) {
      // Pas e.getMessage() : il reprend l'URL, donc le numéro
      log.error(
          "Échec envoi WhatsApp à {} : {}",
          PhoneUtils.masquer(phone),
          e.getClass().getSimpleName());
      return tracer(
          categorie,
          type,
          phone,
          StatutEnvoi.ECHEC,
          e.getClass().getSimpleName(),
          millisDepuis(debut));
    }
  }

  private StatutEnvoi tracer(
      CategorieWhatsapp categorie,
      TypeMessage type,
      String phone,
      StatutEnvoi statut,
      String erreur,
      long dureeMs) {
    journalEnvois.enregistrer(
        new Trace(CanalEnvoi.WHATSAPP, categorie, type, phone, statut, erreur, dureeMs));
    return statut;
  }

  private static long millisDepuis(long debutNanos) {
    return (System.nanoTime() - debutNanos) / 1_000_000;
  }

  /**
   * Vrai seulement si le réglage est activé <b>et</b> que le profil de développement est actif sans
   * le profil de production : un réglage oublié en production n'affiche jamais de code.
   */
  boolean afficherOtpDansLogs() {
    return afficherOtp
        && environnement != null
        && environnement.acceptsProfiles(Profiles.of(PROFIL_DEV))
        && !environnement.acceptsProfiles(Profiles.of(PROFIL_PROD));
  }

  /** Numéro réduit à ses deux derniers chiffres ({@code ******01}), longueur non révélée. */
  static String masquerSaufDeuxDerniers(String phone) {
    if (phone == null || phone.length() < 2) return "******";
    return "******" + phone.substring(phone.length() - 2);
  }

  /** Envoie un OTP par WhatsApp. */
  public void sendOtp(String phone, String otp) {
    if (afficherOtpDansLogs()) {
      log.warn(">>> OTP [dev] {} : code {}", masquerSaufDeuxDerniers(phone), otp);
    }
    String message =
        "🔐 *Dinthialma* – Votre code de vérification : *"
            + otp
            + "*\nValable 10 minutes. Ne le partagez pas.";
    send(CategorieWhatsapp.OTP, TypeMessage.OTP, phone, message);
  }

  /** Envoie un rappel de cotisation par WhatsApp. */
  public void sendContributionReminder(String phone, String tontineName, String amount) {
    String message =
        "💰 *Dinthialma* – Rappel : votre cotisation de *"
            + amount
            + "* pour la tontine *"
            + tontineName
            + "* est en attente.\n👉 Connectez-vous pour régulariser : "
            + appUrl;
    send(CategorieWhatsapp.RAPPEL, TypeMessage.RAPPEL_COTISATION, phone, message);
  }

  /** Informe un nouveau membre pré-inscrit de son ajout à une tontine. */
  public void sendTontineInvite(String phone, String tontineName) {
    String message =
        "👋 Vous avez été ajouté(e) à la tontine *"
            + tontineName
            + "* sur *Dinthialma*.\nInscrivez-vous pour accéder à votre compte et suivre vos cotisations :\n👉 "
            + appUrl;
    send(CategorieWhatsapp.INVITATION, TypeMessage.INVITATION_TONTINE, phone, message);
  }

  /** Notifie le bénéficiaire du prochain jackpot. */
  public void sendJackpotNotification(String phone, String tontineName, String amount) {
    String message =
        "🎉 *Félicitations !* Vous êtes le(la) bénéficiaire du prochain jackpot de la tontine *"
            + tontineName
            + "*.\nMontant prévu : *"
            + amount
            + "*.\n👉 Consultez les détails sur : "
            + appUrl;
    send(CategorieWhatsapp.JACKPOT, TypeMessage.JACKPOT, phone, message);
  }

  /**
   * Rappel cotisation EN_ATTENTE pour une tontine EVENEMENTIELLE.
   *
   * <p>Envoyé quotidiennement aux membres dont la cotisation est en attente de validation par
   * l'admin.
   */
  public void sendEvenementielleRappelAttente(
      String phone, String tontineName, String nomEvenement, long joursRestants, String amount) {
    String message =
        "💰 *Dinthialma* – Rappel cotisation\n"
            + "Votre versement de *"
            + amount
            + "* pour la tontine *"
            + tontineName
            + "* est en attente de validation.\n"
            + "📅 *"
            + nomEvenement
            + "* dans *J-"
            + joursRestants
            + "*\nContactez votre gestionnaire si besoin.\n👉 "
            + appUrl;
    send(CategorieWhatsapp.RAPPEL, TypeMessage.RAPPEL_EVENEMENTIEL, phone, message);
  }

  /**
   * Rappel de période non cotisée pour une tontine EVENEMENTIELLE.
   *
   * <p>Envoyé quotidiennement (hors jours clés) aux membres qui n'ont pas encore cotisé sur le
   * sous-cycle courant.
   */
  public void sendEvenementielleRappelPeriode(
      String phone,
      String tontineName,
      String nomEvenement,
      long joursRestants,
      String montantTotal) {
    String message =
        "⏰ *Dinthialma* – La tontine *"
            + tontineName
            + "* vous attend !\n"
            + "Vous n'avez pas encore cotisé pour cette période.\n"
            + "📅 *"
            + nomEvenement
            + "* dans *J-"
            + joursRestants
            + "*\n"
            + "💵 Votre épargne totale à ce jour : *"
            + montantTotal
            + "*\n👉 Enregistrez votre cotisation : "
            + appUrl;
    send(CategorieWhatsapp.RAPPEL, TypeMessage.RAPPEL_EVENEMENTIEL, phone, message);
  }

  /**
   * Rappel urgent J-30 / J-7 / J-3 / J-1 pour une tontine EVENEMENTIELLE.
   *
   * <p>Envoyé à tous les membres actifs aux jalons clés avant la date de l'événement.
   */
  public void sendEvenementielleUrgent(
      String phone,
      String tontineName,
      String nomEvenement,
      long joursRestants,
      String montantTotal) {
    String emoji;
    String intro;
    String suffix;
    if (joursRestants == 1) {
      emoji = "🔔";
      intro = "*" + nomEvenement + "* c'est demain !";
      suffix = "La clôture et la distribution ont lieu demain. Bonne célébration ! 🎉";
    } else if (joursRestants == 3) {
      emoji = "🚨";
      intro = "*" + nomEvenement + "* dans *3 jours* !";
      suffix = "Dernière chance de cotiser avant la clôture et la distribution. Bon courage ! 💪";
    } else if (joursRestants == 7) {
      emoji = "⚠️";
      intro = "Plus que *7 jours* avant *" + nomEvenement + "* !";
      suffix = "Pensez à enregistrer votre cotisation si ce n'est pas encore fait 🙏";
    } else {
      emoji = "📢";
      intro = "Dans *" + joursRestants + " jours* : *" + nomEvenement + "* !";
      suffix = "Continuez à cotiser régulièrement pour atteindre votre objectif 💪";
    }
    String message =
        emoji
            + " *Dinthialma* – "
            + intro
            + "\nTontine : *"
            + tontineName
            + "*\n"
            + "💵 Votre épargne à ce jour : *"
            + montantTotal
            + "*\n"
            + suffix
            + "\n👉 "
            + appUrl;
    send(CategorieWhatsapp.RAPPEL, TypeMessage.RAPPEL_EVENEMENTIEL, phone, message);
  }

  /** Notifie chaque membre de la distribution finale d'une tontine événementielle. */
  public void sendDistributionFinale(
      String phone, String tontineName, String montantNet, String montantCotise) {
    String message =
        "🎉 *Dinthialma* – La tontine événementielle *"
            + tontineName
            + "* est clôturée !\n"
            + "Vous recevez *"
            + montantNet
            + " FCFA* (votre mise totale : "
            + montantCotise
            + " FCFA).\n👉 Consultez les détails sur : "
            + appUrl;
    send(CategorieWhatsapp.JACKPOT, TypeMessage.DISTRIBUTION_FINALE, phone, message);
  }

  /** Notifie l'admin créateur du résumé de clôture d'une tontine événementielle. */
  public void sendDistributionFinaleAdmin(
      String phone, String tontineName, String cagnotteTotal, int nbMembres) {
    String message =
        "✅ *Dinthialma* – Tontine *"
            + tontineName
            + "* clôturée avec succès.\n"
            + "Cagnotte totale : *"
            + cagnotteTotal
            + " FCFA* distribuée entre "
            + nbMembres
            + " membre(s).\n👉 Voir le rapport : "
            + appUrl;
    send(CategorieWhatsapp.JACKPOT, TypeMessage.DISTRIBUTION_FINALE_ADMIN, phone, message);
  }

  /** Notifie l'admin de la désignation manuelle d'un bénéficiaire de jackpot. */
  public void sendJackpotManuelAdmin(
      String phone, String noms, int numeroCycle, String tontineName) {
    String message =
        "✅ *Dinthialma* – Vous avez désigné *"
            + noms
            + "* comme gagnant(s) du jackpot (cycle "
            + numeroCycle
            + ", tontine *"
            + tontineName
            + "*).\n👉 Suivre la tontine : "
            + appUrl;
    send(CategorieWhatsapp.JACKPOT, TypeMessage.JACKPOT_MANUEL_ADMIN, phone, message);
  }

  /**
   * Retrait anticipé d'épargne remis au membre (B42) : famille {@code JACKPOT} (argent remis, déjà
   * active par défaut).
   */
  public void sendRetraitRemis(
      String phone, String tontineName, String montant, String soldeRestant) {
    String message =
        "💵 *Dinthialma* – Retrait de *"
            + montant
            + " FCFA* remis sur votre épargne *"
            + tontineName
            + "*.\nSolde restant : "
            + soldeRestant
            + " FCFA.\n👉 Détails : "
            + appUrl;
    send(CategorieWhatsapp.JACKPOT, TypeMessage.RETRAIT_REMIS, phone, message);
  }

  /** Demande de retrait d'un membre, au gestionnaire (B42, lot 2). */
  public void sendRetraitDemande(
      String phone, String membreNom, String tontineName, String montant) {
    String message =
        "💵 *Dinthialma* – "
            + membreNom
            + " demande un retrait de *"
            + montant
            + " FCFA* sur l'épargne *"
            + tontineName
            + "*.\n👉 Accepter, remettre ou refuser : "
            + appUrl;
    send(CategorieWhatsapp.JACKPOT, TypeMessage.RETRAIT_DEMANDE, phone, message);
  }

  /** Demande de retrait acceptée, remise à venir (B42, lot 2). */
  public void sendRetraitAccepte(String phone, String tontineName, String montant) {
    String message =
        "💵 *Dinthialma* – Votre demande de retrait de *"
            + montant
            + " FCFA* sur *"
            + tontineName
            + "* est acceptée : votre gestionnaire vous remettra l'argent.\n👉 Détails : "
            + appUrl;
    send(CategorieWhatsapp.JACKPOT, TypeMessage.RETRAIT_ACCEPTE, phone, message);
  }

  /** Demande de retrait refusée, avec le motif (B42, lot 2). */
  public void sendRetraitRefuse(String phone, String tontineName, String montant, String motif) {
    String message =
        "💵 *Dinthialma* – Votre demande de retrait de *"
            + montant
            + " FCFA* sur *"
            + tontineName
            + "* est refusée.\nMotif : "
            + motif
            + "\n👉 Détails : "
            + appUrl;
    send(CategorieWhatsapp.JACKPOT, TypeMessage.RETRAIT_REFUSE, phone, message);
  }

  /** Solde de départ repris du cahier, à la reprise figée (B41) : le membre peut le contester. */
  public void sendSoldeDepart(
      String phone, String tontineName, String montant, String dateDebutReelle) {
    String message =
        "📒 *Dinthialma* – Votre épargne *"
            + tontineName
            + "* est maintenant suivie dans l'application.\nSolde de départ repris du cahier"
            + " (depuis le "
            + dateDebutReelle
            + ") : *"
            + montant
            + " FCFA*.\nUne erreur ? Signalez-la à votre gestionnaire.\n👉 Détails : "
            + appUrl;
    send(CategorieWhatsapp.JACKPOT, TypeMessage.SOLDE_DEPART, phone, message);
  }
}
