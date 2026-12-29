package com.africa.dinthialma_backend.notification.sms;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/**
 * Modèles des SMS : chacun commence par « Dinthialma : », ne cite jamais le fournisseur, tient en
 * un SMS ({@link #LONGUEUR_MAX} caractères de l'alphabet GSM-7, {@link Gsm7}) ; montants avec
 * séparateur de milliers et « F ». Un nom de tontine ou un motif trop long est tronqué (« ... »)
 * pour que le message ne déborde jamais.
 */
public final class TextesSms {

  /** Un SMS en GSM-7. */
  public static final int LONGUEUR_MAX = 160;

  public static final String PREFIXE = "Dinthialma : ";

  private static final String NOM = "{nom}";
  private static final String SUSPENSION = "...";

  /** Le nom de la tontine garde au moins ce nombre de caractères (motif tronqué d'abord). */
  private static final int NOM_MINIMUM = 30;

  private TextesSms() {}

  /** Code de vérification (inscription, mot de passe, PIN, changement de numéro). */
  public static String otp(String code) {
    return PREFIXE
        + "votre code est "
        + Gsm7.normaliser(code)
        + ". Valable 10 min. Ne le communiquez à personne.";
  }

  /** Gagnant d'un tour : jackpot remis par le gestionnaire. */
  public static String jackpotRemis(String nomTontine, String montant) {
    return avecNom(
        PREFIXE
            + "félicitations ! Le jackpot de la tontine "
            + NOM
            + " vous revient : "
            + francs(montant)
            + ". Votre gestionnaire vous le remet.",
        nomTontine);
  }

  /** Demande de retrait acceptée (B42 lot 2). */
  public static String retraitAccepte(String nomTontine, String montant) {
    return avecNom(
        PREFIXE
            + "votre demande de retrait de "
            + francs(montant)
            + " sur "
            + NOM
            + " est acceptée. Votre gestionnaire vous remettra l'argent.",
        nomTontine);
  }

  /** Demande de retrait refusée, avec le motif (tronqué s'il le faut). */
  public static String retraitRefuse(String nomTontine, String montant, String motif) {
    String debut =
        PREFIXE
            + "votre demande de retrait de "
            + francs(montant)
            + " sur "
            + NOM
            + " est refusée.";
    String motifNormalise = Gsm7.normaliser(motif);
    if (motifNormalise.isEmpty()) {
      return avecNom(debut, nomTontine);
    }
    String nom = tronquer(Gsm7.normaliser(nomTontine), NOM_MINIMUM);
    String sansMotif = debut.replace(NOM, nom) + " Motif : ";
    return sansMotif + tronquer(motifNormalise, LONGUEUR_MAX - sansMotif.length());
  }

  /** Rappel de la veille (B26) : échéance demain à {@code heure} (« 23h59 »). */
  public static String rappelVeille(String nomTontine, BigDecimal montant, String heure) {
    return avecNom(
        PREFIXE
            + cotisation(montant)
            + " pour "
            + NOM
            + " est attendue demain avant "
            + Gsm7.normaliser(heure)
            + ".",
        nomTontine);
  }

  /** Rappel N heures avant l'échéance (B26). */
  public static String rappelHeuresAvant(
      String nomTontine, BigDecimal montant, int heuresAvant, String heure) {
    String c = cotisation(montant);
    return avecNom(
        PREFIXE
            + "plus que "
            + heuresAvant
            + " h ! "
            + Character.toUpperCase(c.charAt(0))
            + c.substring(1)
            + " pour "
            + NOM
            + " est attendue avant "
            + Gsm7.normaliser(heure)
            + ".",
        nomTontine);
  }

  /** Retrait d'épargne remis (B42). */
  public static String retraitRemis(String nomTontine, String montant, String soldeRestant) {
    return avecNom(
        PREFIXE
            + "retrait de "
            + francs(montant)
            + " remis sur votre épargne "
            + NOM
            + ". Solde restant : "
            + francs(soldeRestant)
            + ".",
        nomTontine);
  }

  /** Part de la distribution finale d'une événementielle. */
  public static String distributionFinale(String nomTontine, String montantNet, String cotise) {
    return avecNom(
        PREFIXE
            + "la tontine "
            + NOM
            + " est terminée. Vous recevez "
            + francs(montantNet)
            + " (votre mise totale : "
            + francs(cotise)
            + ").",
        nomTontine);
  }

  /** Membre pré-inscrit ajouté à une tontine par son gestionnaire. */
  public static String invitation(String nomTontine, String urlApplication) {
    return avecNom(
        PREFIXE
            + "vous avez été ajouté(e) à la tontine "
            + NOM
            + ". Inscrivez-vous avec ce numéro sur "
            + Gsm7.normaliser(urlApplication)
            + " pour suivre vos cotisations.",
        nomTontine);
  }

  // ─── Utilitaires ─────────────────────────────────────────────────────────

  /** Montant en francs CFA entiers, « 1 250 000 F » (espace simple, alphabet GSM-7). */
  public static String francs(BigDecimal montant) {
    if (montant == null) {
      return "";
    }
    return String.format(
            Locale.FRANCE, "%,d F", montant.setScale(0, RoundingMode.HALF_UP).longValue())
        .replace('\u202f', ' ')
        .replace('\u00a0', ' ');
  }

  /**
   * Montant reçu en texte : nombre brut (« 4500 », « 4500.00 ») éventuellement suivi d'une unité («
   * 4500 FCFA ») ; un texte qui ne commence pas par un nombre est repris tel quel (normalisé).
   */
  public static String francs(String montant) {
    if (montant == null) {
      return "";
    }
    String nombre = montant.trim().split("\\s+", 2)[0];
    try {
      return francs(new BigDecimal(nombre));
    } catch (NumberFormatException e) {
      return Gsm7.normaliser(montant);
    }
  }

  private static String cotisation(BigDecimal montant) {
    return montant != null && montant.signum() > 0
        ? "votre cotisation de " + francs(montant)
        : "votre cotisation";
  }

  /** Place le nom (normalisé, tronqué) dans le modèle pour tenir en {@link #LONGUEUR_MAX}. */
  private static String avecNom(String modele, String nom) {
    int place = LONGUEUR_MAX - (modele.length() - NOM.length());
    return modele.replace(NOM, tronquer(Gsm7.normaliser(nom), place));
  }

  /** Texte ramené à {@code max} caractères, terminé par « ... » s'il est coupé. */
  static String tronquer(String texte, int max) {
    if (texte.length() <= max) {
      return texte;
    }
    if (max <= SUSPENSION.length()) {
      return texte.substring(0, Math.max(0, max));
    }
    return texte.substring(0, max - SUSPENSION.length()).trim() + SUSPENSION;
  }
}
