package com.africa.dinthialma_backend.notification.service;

import com.africa.dinthialma_backend.notification.codeList.CanalNotification;
import com.africa.dinthialma_backend.notification.codeList.StatutEnvoi;
import com.africa.dinthialma_backend.notification.codeList.TypeMessage;
import com.africa.dinthialma_backend.notification.sms.TextesSms;
import java.time.LocalDateTime;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Messages externes aux utilisateurs : point d'entrée unique du métier. Chaque type de message part
 * sur le canal que lui donne {@link AiguillageMessages} (SMS, WhatsApp ou aucun) ; la notification
 * dans l'application, créée par l'appelant, ne dépend pas de ce choix. Jamais d'exception vers le
 * métier ; SMS et WhatsApp partent après le commit (B59, R5).
 *
 * <p>Par défaut : OTP, jackpot remis, retrait accepté ou refusé et rappel d'échéance en SMS ; tout
 * le reste dans l'application seulement ; WhatsApp désactivé (numéro OpenWA banni).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MessagerieService {

  private final AiguillageMessages aiguillage;
  private final SmsService smsService;
  private final WhatsappService whatsappService;

  @Value("${dinthialma.app.url:https://www.dinthialma.com}")
  private String appUrl = "https://www.dinthialma.com";

  /** Canal externe du type de message. */
  public CanalNotification canal(TypeMessage type) {
    return aiguillage.canal(type);
  }

  /**
   * Vrai si un message de ce type peut partir maintenant sur son canal : SMS hors heures calmes (22
   * h – 6 h) ; WhatsApp de 8 h à 21 h si sa famille est active ; jamais sans canal externe.
   */
  public boolean plageOuverte(TypeMessage type, LocalDateTime maintenant) {
    return switch (aiguillage.canal(type)) {
      case SMS -> type == TypeMessage.OTP || smsService.horsHeuresCalmes(maintenant);
      case WHATSAPP ->
          whatsappService.estActive(type.famille())
              && RappelsEcheanceService.whatsappAutorise(maintenant);
      case AUCUN -> false;
    };
  }

  /** Code de vérification : inscription, mot de passe, PIN, changement de numéro. */
  public void sendOtp(String phone, String otp) {
    router(
        TypeMessage.OTP,
        phone,
        () -> TextesSms.otp(otp),
        () -> whatsappService.sendOtp(phone, otp));
  }

  /** Suivi d'une cotisation (déclaration, encaissement, validation, refus) : pas de modèle SMS. */
  public void sendCotisation(String phone, String message) {
    router(
        TypeMessage.COTISATION, phone, null, () -> whatsappService.sendCotisation(phone, message));
  }

  /** Rappel quotidien de 8h d'une cotisation en attente : pas de modèle SMS. */
  public void sendContributionReminder(String phone, String tontineName, String amount) {
    router(
        TypeMessage.RAPPEL_COTISATION,
        phone,
        null,
        () -> whatsappService.sendContributionReminder(phone, tontineName, amount));
  }

  /** Membre pré-inscrit ajouté à une tontine. */
  public void sendTontineInvite(String phone, String tontineName) {
    router(
        TypeMessage.INVITATION_TONTINE,
        phone,
        () -> TextesSms.invitation(tontineName, appUrl),
        () -> whatsappService.sendTontineInvite(phone, tontineName));
  }

  /** Gagnant d'un tour : jackpot remis ({@code amount} : « 4500 FCFA »). */
  public void sendJackpotNotification(String phone, String tontineName, String amount) {
    router(
        TypeMessage.JACKPOT,
        phone,
        () -> TextesSms.jackpotRemis(tontineName, amount),
        () -> whatsappService.sendJackpotNotification(phone, tontineName, amount));
  }

  public void sendEvenementielleRappelAttente(
      String phone, String tontineName, String nomEvenement, long joursRestants, String amount) {
    router(
        TypeMessage.RAPPEL_EVENEMENTIEL,
        phone,
        null,
        () ->
            whatsappService.sendEvenementielleRappelAttente(
                phone, tontineName, nomEvenement, joursRestants, amount));
  }

  public void sendEvenementielleRappelPeriode(
      String phone,
      String tontineName,
      String nomEvenement,
      long joursRestants,
      String montantTotal) {
    router(
        TypeMessage.RAPPEL_EVENEMENTIEL,
        phone,
        null,
        () ->
            whatsappService.sendEvenementielleRappelPeriode(
                phone, tontineName, nomEvenement, joursRestants, montantTotal));
  }

  public void sendEvenementielleUrgent(
      String phone,
      String tontineName,
      String nomEvenement,
      long joursRestants,
      String montantTotal) {
    router(
        TypeMessage.RAPPEL_EVENEMENTIEL,
        phone,
        null,
        () ->
            whatsappService.sendEvenementielleUrgent(
                phone, tontineName, nomEvenement, joursRestants, montantTotal));
  }

  /** Part de la distribution finale d'une événementielle. */
  public void sendDistributionFinale(
      String phone, String tontineName, String montantNet, String montantCotise) {
    router(
        TypeMessage.DISTRIBUTION_FINALE,
        phone,
        () -> TextesSms.distributionFinale(tontineName, montantNet, montantCotise),
        () ->
            whatsappService.sendDistributionFinale(phone, tontineName, montantNet, montantCotise));
  }

  public void sendDistributionFinaleAdmin(
      String phone, String tontineName, String cagnotteTotal, int nbMembres) {
    router(
        TypeMessage.DISTRIBUTION_FINALE_ADMIN,
        phone,
        null,
        () ->
            whatsappService.sendDistributionFinaleAdmin(
                phone, tontineName, cagnotteTotal, nbMembres));
  }

  public void sendJackpotManuelAdmin(
      String phone, String noms, int numeroCycle, String tontineName) {
    router(
        TypeMessage.JACKPOT_MANUEL_ADMIN,
        phone,
        null,
        () -> whatsappService.sendJackpotManuelAdmin(phone, noms, numeroCycle, tontineName));
  }

  /** Retrait d'épargne remis (B42). */
  public void sendRetraitRemis(
      String phone, String tontineName, String montant, String soldeRestant) {
    router(
        TypeMessage.RETRAIT_REMIS,
        phone,
        () -> TextesSms.retraitRemis(tontineName, montant, soldeRestant),
        () -> whatsappService.sendRetraitRemis(phone, tontineName, montant, soldeRestant));
  }

  public void sendRetraitDemande(
      String phone, String membreNom, String tontineName, String montant) {
    router(
        TypeMessage.RETRAIT_DEMANDE,
        phone,
        null,
        () -> whatsappService.sendRetraitDemande(phone, membreNom, tontineName, montant));
  }

  /** Demande de retrait acceptée (B42 lot 2). */
  public void sendRetraitAccepte(String phone, String tontineName, String montant) {
    router(
        TypeMessage.RETRAIT_ACCEPTE,
        phone,
        () -> TextesSms.retraitAccepte(tontineName, montant),
        () -> whatsappService.sendRetraitAccepte(phone, tontineName, montant));
  }

  /** Demande de retrait refusée, avec le motif (B42 lot 2). */
  public void sendRetraitRefuse(String phone, String tontineName, String montant, String motif) {
    router(
        TypeMessage.RETRAIT_REFUSE,
        phone,
        () -> TextesSms.retraitRefuse(tontineName, montant, motif),
        () -> whatsappService.sendRetraitRefuse(phone, tontineName, montant, motif));
  }

  public void sendSoldeDepart(
      String phone, String tontineName, String montant, String dateDebutReelle) {
    router(
        TypeMessage.SOLDE_DEPART,
        phone,
        null,
        () -> whatsappService.sendSoldeDepart(phone, tontineName, montant, dateDebutReelle));
  }

  /**
   * Rappel d'échéance (veille, N heures avant), envoyé tout de suite : l'appelant a déjà réservé
   * l'envoi et vérifié la plage horaire du canal ; l'issue sert à retenter un échec (B59, R7).
   *
   * @return issue de l'essai ; IGNORE sans canal externe
   */
  public StatutEnvoi sendRappelEcheance(String phone, String messageWhatsapp, String texteSms) {
    return switch (aiguillage.canal(TypeMessage.RAPPEL_ECHEANCE)) {
      case SMS -> smsService.envoyerMaintenant(TypeMessage.RAPPEL_ECHEANCE, phone, texteSms);
      case WHATSAPP -> whatsappService.sendRappelEcheance(phone, messageWhatsapp);
      case AUCUN -> StatutEnvoi.IGNORE;
    };
  }

  /**
   * Envoie sur le canal du type. {@code texteSms} est {@code null} pour un type sans modèle SMS
   * (l'aiguillage refuse alors ce type en SMS au démarrage).
   */
  private void router(
      TypeMessage type, String phone, Supplier<String> texteSms, Runnable whatsapp) {
    try {
      switch (aiguillage.canal(type)) {
        case SMS -> {
          if (texteSms != null) {
            smsService.envoyer(type, phone, texteSms.get());
          }
        }
        case WHATSAPP -> whatsapp.run();
        case AUCUN -> {
          // notification dans l'application seulement
        }
      }
    } catch (RuntimeException e) {
      log.error("Message {} non envoyé : {}", type, e.getClass().getSimpleName());
    }
  }
}
