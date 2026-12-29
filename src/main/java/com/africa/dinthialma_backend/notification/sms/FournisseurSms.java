package com.africa.dinthialma_backend.notification.sms;

import com.africa.dinthialma_backend.notification.codeList.StatutEnvoi;
import com.africa.dinthialma_backend.notification.codeList.TypeMessage;
import java.time.Instant;
import java.util.Optional;

/**
 * Fournisseur SMS interchangeable ({@code sms.fournisseur} : ORANGE, LAM ou SIMULE). Appelé par
 * {@link com.africa.dinthialma_backend.notification.service.SmsService} une fois les garde-fous
 * passés ; il ne lève jamais d'exception et ne journalise ni le texte ni le numéro en clair.
 */
public interface FournisseurSms {

  /** Envoie un SMS ; l'issue est renvoyée, jamais levée. */
  Resultat envoyer(Message message);

  /**
   * SMS restants chez le fournisseur ; vide si le fournisseur ne le donne pas (LAM, simulé). Ne
   * lève jamais d'exception : une lecture impossible est rendue avec son motif.
   */
  default Optional<Solde> solde() {
    return Optional.empty();
  }

  /**
   * Solde du fournisseur.
   *
   * @param unitesRestantes SMS restants (contrats du pays additionnés), {@code null} si inconnu
   * @param statut statut du contrat (Orange : ACTIVE ou EXPIRED)
   * @param expiration expiration la plus proche des contrats
   * @param offre nom de l'offre
   * @param erreur motif court si la lecture a échoué, {@code null} sinon
   * @param luLe moment de la lecture (gardée quelques minutes)
   */
  record Solde(
      Long unitesRestantes,
      String statut,
      Instant expiration,
      String offre,
      String erreur,
      Instant luLe) {}

  /**
   * Un SMS à envoyer.
   *
   * @param telephone numéro international sans « + » (ex. 221700000000)
   */
  record Message(TypeMessage type, String telephone, String texte) {}

  /**
   * Issue d'un envoi.
   *
   * @param erreur motif court sans donnée personnelle ni secret, {@code null} si envoyé
   * @param alerte vrai si l'exploitant doit agir (solde épuisé, contrat expiré, identifiants
   *     refusés)
   */
  record Resultat(StatutEnvoi statut, String erreur, boolean alerte) {

    public static Resultat envoye() {
      return new Resultat(StatutEnvoi.ENVOYE, null, false);
    }

    public static Resultat simule() {
      return new Resultat(StatutEnvoi.SIMULE, null, false);
    }

    public static Resultat echec(String erreur) {
      return new Resultat(StatutEnvoi.ECHEC, erreur, false);
    }

    public static Resultat alerte(String erreur) {
      return new Resultat(StatutEnvoi.ECHEC, erreur, true);
    }
  }
}
