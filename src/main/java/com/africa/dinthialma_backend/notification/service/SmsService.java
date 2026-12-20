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
import java.net.URI;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Service SMS – LAfricaMobile (LAMPUSH).
 *
 * <p>Utilisé pour l'envoi des OTP d'inscription, reset mot de passe et notifications tontine.
 */
@Slf4j
@Service
public class SmsService {

  @Value("${lam.sms.api-url}")
  private String apiUrl;

  @Value("${lam.sms.account-id}")
  private String accountId;

  @Value("${lam.sms.password}")
  private String password;

  @Value("${lam.sms.sender}")
  private String sender;

  /**
   * Mode mock – si {@code true}, le SMS n'est pas envoyé : le contenu est simplement affiché dans
   * les logs (niveau INFO). À activer en développement via {@code lam.sms.mock=true}.
   */
  @Value("${lam.sms.mock:false}")
  private boolean mock;

  /** Journal des envois (B59, R6) ; aucun hors de Spring (tests unitaires). */
  @Autowired private JournalEnvois journalEnvois = JournalEnvois.AUCUN;

  /** Délais d'expiration (B59, R2). */
  private RestClient restClient = ClientsHttp.avecDelais();

  /**
   * Envoie un SMS via LAfricaMobile après le commit de l'opération en cours (B59, R5) ; opération
   * annulée : rien ne part. En mode mock ({@code lam.sms.mock=true}), affiche le message dans les
   * logs.
   *
   * @param to numéro de téléphone destinataire (format international, ex: +221700000000)
   * @param message contenu du SMS (max 160 caractères pour 1 SMS)
   */
  public void send(String to, String message) {
    send(null, TypeMessage.LIBRE, to, message);
  }

  private void send(CategorieWhatsapp famille, TypeMessage type, String to, String message) {
    ApresCommit.executer(
        () -> envoyer(famille, type, to, message),
        () -> tracer(famille, type, to, StatutEnvoi.IGNORE, WhatsappService.OPERATION_ANNULEE, 0));
  }

  /** Appel au fournisseur, journalisé (B59, R6). Jamais d'exception. */
  private void envoyer(CategorieWhatsapp famille, TypeMessage type, String to, String message) {
    if (mock) {
      log.info("╔══════════════════════════════════════════╗");
      log.info("║            SMS MOCK (non envoyé)         ║");
      log.info("║  À      : {}", to);
      log.info("║  Message: {}", message);
      log.info("╚══════════════════════════════════════════╝");
      tracer(famille, type, to, StatutEnvoi.SIMULE, null, 0);
      return;
    }

    long debut = System.nanoTime();
    try {
      // Encodage strict et unique des paramètres (le message contient « : », « + », accents…)
      URI uri =
          UriComponentsBuilder.fromUriString(apiUrl + "/push/send")
              .queryParam("account_id", "{accountId}")
              .queryParam("password", "{password}")
              .queryParam("to", "{to}")
              .queryParam("from", "{from}")
              .queryParam("msg", "{msg}")
              .encode()
              .buildAndExpand(
                  Map.of(
                      "accountId", accountId,
                      "password", password,
                      "to", to,
                      "from", sender,
                      "msg", message))
              .toUri();

      restClient.get().uri(uri).retrieve().toBodilessEntity();
      // B59, R1 : ni le texte (code OTP) ni le numéro en clair
      log.info("SMS envoyé à {} ({} caractères)", PhoneUtils.masquer(to), message.length());
      tracer(famille, type, to, StatutEnvoi.ENVOYE, null, millisDepuis(debut));

    } catch (Exception e) {
      // SMS non bloquant – on log l'erreur sans la propager
      // Pas e.getMessage() : il reprend l'URL, donc le mot de passe du compte et le numéro
      log.error("Échec envoi SMS à {} : {}", PhoneUtils.masquer(to), e.getClass().getSimpleName());
      tracer(
          famille, type, to, StatutEnvoi.ECHEC, e.getClass().getSimpleName(), millisDepuis(debut));
    }
  }

  private void tracer(
      CategorieWhatsapp famille,
      TypeMessage type,
      String to,
      StatutEnvoi statut,
      String erreur,
      long dureeMs) {
    journalEnvois.enregistrer(
        new Trace(CanalEnvoi.SMS, famille, type, to, statut, erreur, dureeMs));
  }

  private static long millisDepuis(long debutNanos) {
    return (System.nanoTime() - debutNanos) / 1_000_000;
  }

  /** Envoie un OTP par SMS. */
  public void sendOtp(String phone, String otp) {
    String message = "Votre code Dinthialma : " + otp + ". Valable 10 minutes.";
    send(CategorieWhatsapp.OTP, TypeMessage.OTP, phone, message);
  }

  /** Envoie un rappel de cotisation. */
  public void sendContributionReminder(String phone, String tontineName, String amount) {
    String message =
        "Rappel Dinthialma : votre cotisation de "
            + amount
            + " pour la tontine "
            + tontineName
            + " est due. Merci de régler rapidement.";
    send(CategorieWhatsapp.RAPPEL, TypeMessage.RAPPEL_COTISATION, phone, message);
  }

  /** Informe un nouveau membre pré-inscrit qu'il a été ajouté à une tontine. */
  public void sendTontineInvite(String phone, String tontineName) {
    String message =
        "Vous avez été ajouté à la tontine \""
            + tontineName
            + "\" sur Dinthialma. Inscrivez-vous sur l'application pour suivre vos cotisations.";
    send(CategorieWhatsapp.INVITATION, TypeMessage.INVITATION_TONTINE, phone, message);
  }

  /** Notifie le bénéficiaire du prochain jackpot. */
  public void sendJackpotNotification(String phone, String tontineName, String amount) {
    String message =
        "Félicitations ! Vous êtes le prochain bénéficiaire de la tontine "
            + tontineName
            + ". Montant prévu : "
            + amount
            + ".";
    send(CategorieWhatsapp.JACKPOT, TypeMessage.JACKPOT, phone, message);
  }
}
