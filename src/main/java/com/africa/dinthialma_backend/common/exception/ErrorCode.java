package com.africa.dinthialma_backend.common.exception;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.http.HttpStatusCode;

/**
 * Codes d'erreur stables exposés dans le champ {@code code} de {@code CustomResponse}.
 *
 * <p>Le front doit s'appuyer sur ce code, jamais sur le texte de {@code message} (qui peut être
 * reformulé). Toute erreur porte un code : un code métier précis quand il existe, sinon un code
 * générique déduit du statut HTTP ({@link #fromStatus(HttpStatusCode)}).
 *
 * <p>Règle d'évolution : on ajoute des valeurs, on ne renomme ni ne supprime jamais une valeur
 * existante.
 */
@Schema(description = "Code d'erreur stable (à utiliser côté front à la place du message)")
public enum ErrorCode {

  // ─── Génériques (déduits du statut HTTP) ────────────────────────────────
  BAD_REQUEST,
  /** Champs du corps de requête invalides (Bean Validation). */
  VALIDATION_ERROR,
  /** Paramètre de requête mal typé (enum inconnu, UUID invalide…). */
  INVALID_PARAMETER,
  /** Corps JSON illisible ou paramètre obligatoire manquant. */
  MALFORMED_REQUEST,
  UNAUTHORIZED,
  FORBIDDEN,
  NOT_FOUND,
  METHOD_NOT_ALLOWED,
  CONFLICT,
  TOO_MANY_REQUESTS,
  INTERNAL_ERROR,
  /** Service tiers indisponible (Keycloak…). */
  UPSTREAM_ERROR,

  // ─── Authentification / compte ──────────────────────────────────────────
  INVALID_CREDENTIALS,
  /** Compte créé par un gestionnaire, pas encore activé par inscription. */
  ACCOUNT_PRE_ENROLLED,
  ACCOUNT_DISABLED,
  /** Refresh token refusé : reconnexion complète requise. */
  SESSION_EXPIRED,
  PHONE_ALREADY_USED,
  EMAIL_ALREADY_USED,
  PHONE_UNCHANGED,
  /** Changement de mot de passe : l'ancien mot de passe saisi est incorrect. */
  CURRENT_PASSWORD_INVALID,
  /** Le nouveau mot de passe est identique à l'ancien. */
  PASSWORD_UNCHANGED,

  // ─── Code secret (PIN) ──────────────────────────────────────────────────
  PIN_INVALID,
  PIN_INVALID_FORMAT,
  PIN_TOO_SIMPLE,
  PIN_MISMATCH,
  PIN_NOT_CONFIGURED,
  PIN_EXPIRED,
  /** Verrouillé après trop d'échecs : {@code data.retryAfterSeconds} indique l'attente. */
  PIN_LOCKED,
  /** Aucune session active pour le PIN : connexion complète requise. */
  PIN_SESSION_EXPIRED,
  /**
   * PIN invalidé après 10 échecs cumulés (SE07) : connexion par mot de passe (ou réinitialisation
   * du PIN par OTP) obligatoire, puis nouveau PIN.
   */
  PIN_DISABLED,

  // ─── Codes SMS (OTP) ────────────────────────────────────────────────────
  OTP_INVALID,
  OTP_EXPIRED,
  /** Étape finale appelée sans OTP vérifié (ou déjà consommé) : refaire l'étape SMS. */
  OTP_NOT_VERIFIED,
  /**
   * Trop d'envois d'OTP pour ce numéro (SE07 : 3 par heure, tous motifs) ; {@code
   * data.retryAfterSeconds}.
   */
  OTP_RATE_LIMITED,
  /** Trop d'essais faux sur ce code (SE07 : 5) : il est invalidé, en demander un nouveau. */
  OTP_TOO_MANY_ATTEMPTS,

  // ─── Membres ────────────────────────────────────────────────────────────
  MEMBER_ALREADY_IN_TONTINE,
  JACKPOT_POSITION_TAKEN,
  /** Numéro inconnu : prénom et nom obligatoires pour créer le compte pré-inscrit. */
  MEMBER_NAME_REQUIRED,
  /** Ajout de membre : fournir exactement un identifiant, {@code phone} ou {@code qrToken}. */
  MEMBER_IDENTIFIER_REQUIRED,
  /**
   * Tontine ROTATIVE ayant atteint son effectif (nombreMembres) : émis à la demande et à
   * l'acceptation d'une adhésion. L'ajout manuel par le gestionnaire n'est pas bloqué.
   */
  TONTINE_FULL,

  // ─── Invitations / demandes d'adhésion ──────────────────────────────────
  /** Tontine SUSPENDUE ou TERMINEE : invitations et demandes impossibles. */
  TONTINE_NOT_OPEN,
  /** Une demande EN_ATTENTE existe déjà pour cette personne et cette tontine. */
  DEMANDE_DEJA_EN_ATTENTE,
  /** Action réservée à une demande EN_ATTENTE. */
  DEMANDE_NOT_PENDING,

  // ─── Cotisations ────────────────────────────────────────────────────────
  /** Une cotisation existe déjà pour ce membre sur ce tour. */
  COTISATION_ALREADY_EXISTS,
  /** Le tour visé n'est pas EN_COURS. */
  NO_CYCLE_IN_PROGRESS,
  AMOUNT_BELOW_MINIMUM,
  /** Montant différent du montant fixe imposé. */
  AMOUNT_MISMATCH,
  /** Cotisation non modifiable (refusée, ou validée sur un tour clôturé). */
  COTISATION_NOT_EDITABLE,
  /** Action réservée à une cotisation EN_ATTENTE, ou EN_RETARD depuis B33 (validation, refus). */
  COTISATION_NOT_PENDING,

  // ─── Listes de valeurs ──────────────────────────────────────────────────
  /** Valeur système (seed) : non supprimable. */
  CODE_LIST_SYSTEM_VALUE,

  // ─── Cycles ─────────────────────────────────────────────────────────────
  CYCLE_ALREADY_IN_PROGRESS,
  // ─── Gagnants / priorités de jackpot ────────────────────────────────────
  /**
   * Passage vers un ordre automatique (ROTATION, ALEATOIRE) refusé : un tour clôturé attend encore
   * la désignation de ses gagnants.
   */
  DESIGNATION_EN_ATTENTE,
  /** Priorités de jackpot : tontine ROTATIVE ACTIVE ou SUSPENDUE uniquement. */
  PRIORITE_NON_DISPONIBLE,
  /** Membre non ACTIF ou ayant déjà reçu son jackpot : aucune priorité possible. */
  MEMBRE_NON_ELIGIBLE_JACKPOT,
  /** Une priorité EN_ATTENTE ou ACCEPTEE existe déjà pour ce membre. */
  PRIORITE_DEJA_ACTIVE,
  /** Action réservée à une priorité EN_ATTENTE (acceptation, refus). */
  PRIORITE_NOT_PENDING,

  // ─── Commissions ───────────────────────────────────────────────────────
  /** Une commission de ce type existe déjà (ou figure deux fois dans la requête). */
  COMMISSION_ALREADY_EXISTS,
  /** Commission POURCENTAGE_JACKPOT supérieure à 100 %. */
  COMMISSION_PERCENTAGE_TOO_HIGH,

  // ─── Rythme et échéance (B26) ──────────────────────────────────────────
  /**
   * Rythme absent, unité inconnue ou intervalle hors bornes (JOUR 1–90, SEMAINE 1–26, MOIS 1–12).
   */
  RYTHME_INVALIDE,
  /** Jour d'échéance incohérent avec l'unité du rythme. */
  JOUR_ECHEANCE_INVALIDE,
  /** Heure d'échéance hors format {@code HH:mm}. */
  HEURE_ECHEANCE_INVALIDE,
  /** Rythme (intervalle, unité) modifiable seulement en BROUILLON. */
  RYTHME_NON_MODIFIABLE,
  /** Échéance et rappels non modifiables : tontine TERMINEE. */
  ECHEANCE_NON_MODIFIABLE,

  // ─── Rythme du jackpot (B32) ───────────────────────────────────────────
  /** cotisationsParTour < 1, ou ≠ 1 sur une tontine EVENEMENTIELLE. */
  COTISATIONS_PAR_TOUR_INVALIDE,
  /** cotisationsParTour / declenchementJackpot modifiables seulement en BROUILLON. */
  COTISATIONS_PAR_TOUR_NON_MODIFIABLE,
  /** Échéance inconnue (ou d'un autre tour / d'une autre tontine). */
  ECHEANCE_INTROUVABLE,
  /**
   * Échéance pas encore ouverte : on ne paie pas d'avance. Aussi un sous-cycle événementiel dont le
   * premier jour n'est pas atteint (B47).
   */
  ECHEANCE_NON_OUVERTE,
  /**
   * Régularisation impossible (B33) : la distribution finale de la tontine événementielle est déjà
   * faite.
   */
  REGULARISATION_IMPOSSIBLE,
  /** Remise refusée en mode ATTENDRE : le jackpot prévu n'est pas réuni (B33). */
  REMISE_JACKPOT_INCOMPLETE,
  /** Option de remise inapplicable : CAISSE, ou avance que la commission ne couvre pas (B33). */
  MODE_REMISE_INDISPONIBLE,

  // ─── Clôture de la tontine (B33) ───────────────────────────────────────
  /**
   * Clôture à confirmer : il reste des tours non remis, des retards ou des compléments, listés dans
   * {@code data}. Renvoyer la demande avec {@code forcer: true}.
   */
  TONTINE_CLOTURE_A_CONFIRMER,
  /** Tontine en BROUILLON ou déjà TERMINEE : elle ne se clôture pas. */
  TONTINE_NON_CLOTURABLE,

  // ─── Correctifs B43 à B46 ──────────────────────────────────────────────
  /**
   * Membre SORTI ou SUSPENDU (B44) : aucune nouvelle cotisation, ni déclarée par lui ni saisie par
   * le gestionnaire. Le réactiver d'abord.
   */
  MEMBRE_INACTIF,
  /**
   * Tour dont la date de début n'est pas atteinte (B45, heure de Dakar) : il ne se clôture pas,
   * sauf en rotative quand tous les membres ont déjà payé.
   */
  TOUR_NON_COMMENCE,
  /**
   * Dernier sous-cycle d'une événementielle avant son dernier jour (B45) : la distribution finale
   * attend. Fin anticipée : PUT /v1/tontines/{id}/cloturer avec forcer.
   */
  CLOTURE_FINALE_PREMATUREE,
  /**
   * Date de début passée (B46) : à la création, à la modification, ou à l'activation qui génère les
   * tours. Choisir aujourd'hui ou une date future.
   */
  DATE_DEBUT_PASSEE,

  // ─── Distribution finale et retraits (B51, B42) ───────────────────────
  /** Distribution finale pas encore faite (B51) : rien à relire. */
  DISTRIBUTION_NON_FAITE,
  /** Retraits non autorisés par la règle de la tontine ({@code regleRetrait = INTERDIT}, B42). */
  RETRAIT_INTERDIT,
  /** Montant demandé supérieur au solde du membre (B42) ; {@code data.solde}. */
  RETRAIT_SOLDE_INSUFFISANT,
  /**
   * Membre soldé (retrait total, B42) : plus de cotisation ni de nouveau retrait. Annuler le
   * retrait total pour revenir en arrière.
   */
  MEMBRE_SOLDE,
  /**
   * Retrait non annulable (B42) : déjà annulé, distribution finale faite, ou retrait partiel
   * antérieur à un retrait total encore actif.
   */
  RETRAIT_NON_ANNULABLE,
  /**
   * Retraits indisponibles sur cette tontine (B42) : rotative, pas encore active, terminée ou déjà
   * distribuée.
   */
  RETRAIT_NON_DISPONIBLE,
  /**
   * Retrait total refusé tant que le membre a des cotisations EN_ATTENTE ou EN_RETARD (B42) : les
   * valider ou les refuser d'abord ; {@code data.cotisationsEnAttente}.
   */
  RETRAIT_COTISATIONS_EN_ATTENTE,
  /** Remise automatique à l'échéance demandée sur une tontine événementielle (B33, lot 3). */
  REMISE_AUTOMATIQUE_NON_DISPONIBLE,
  /** Reprise réservée aux tontines événementielles non terminées (B41, lot 1). */
  REPRISE_NON_AUTORISEE,
  /** Reprise figée : soldes de départ plus modifiables (B41). */
  REPRISE_FIGEE,
  /** Date de début du cahier pas antérieure à la date de début de la tontine (B41). */
  REPRISE_DATE_INVALIDE,
  /** Paiement sur le tour de reprise (n° 0) : il ne reçoit que les soldes de départ (B41). */
  TOUR_DE_REPRISE,
  /** Le membre a déjà une demande de retrait en cours (DEMANDE ou ACCEPTE, B42 lot 2). */
  RETRAIT_DEJA_EN_COURS,
  /** Le retrait n'est plus une demande en cours : déjà remis, refusé ou annulé (B42 lot 2). */
  RETRAIT_NOT_PENDING,
  /**
   * Règle de retrait modifiée hors BROUILLON (B54) : convenue avec les participants avant le
   * démarrage, elle est figée à l'activation.
   */
  REGLE_RETRAIT_NON_MODIFIABLE,
  /**
   * Moyen de paiement non accepté par le gestionnaire pour cette tontine (B57) ;
   * data.moyensAcceptes (liste de codes, ex. ["CASH","WAVE"]).
   */
  METHODE_NON_ACCEPTEE,
  /** Moyens de cotisation modifiés hors BROUILLON (B57) : convenus avant le démarrage. */
  MOYENS_NON_MODIFIABLES,
  /**
   * Moyen de réception non proposé par le gestionnaire pour cette tontine (B57, lot 2) ;
   * data.moyensAcceptes (liste de codes, ex. ["CASH","WAVE"]).
   */
  MOYEN_REMISE_NON_ACCEPTE,
  /**
   * Fichier du cahier inexploitable (B41, lot 3) : vide, plus de 1 Mo ou de 10 000 lignes, en-tête
   * sans les colonnes telephone, date et montant.
   */
  REPRISE_FICHIER_INVALIDE,
  /**
   * Import du cahier refusé : au moins une ligne rejetée, rien n'est écrit (tout ou rien) ; data =
   * rapport ligne par ligne (B41, lot 3).
   */
  REPRISE_IMPORT_REJETE,
  /**
   * Reprise déjà saisie autrement (B41, lot 3) : import refusé quand des soldes de départ (ou un
   * import) existent, soldes refusés après un import ; data.mode = SOLDES | IMPORT. Évite le double
   * comptage.
   */
  REPRISE_DEJA_SAISIE,
  /** Fichier envoyé plus gros que la limite du serveur. */
  FICHIER_TROP_VOLUMINEUX,
  /**
   * Caisse de la tontine réservée au gestionnaire (B29) : le membre n'a pas le droit de la voir
   * ({@code visibiliteCaisse = GESTIONNAIRE}).
   */
  CAISSE_NON_VISIBLE,
  /**
   * Visibilité de la caisse non modifiable (B29) : hors BROUILLON, seul le passage GESTIONNAIRE →
   * MEMBRES est permis.
   */
  VISIBILITE_CAISSE_NON_MODIFIABLE;

  /** Code générique correspondant à un statut HTTP (repli quand aucun code métier n'est fourni). */
  public static ErrorCode fromStatus(HttpStatusCode status) {
    return switch (status.value()) {
      case 400 -> BAD_REQUEST;
      case 401 -> UNAUTHORIZED;
      case 403 -> FORBIDDEN;
      case 404 -> NOT_FOUND;
      case 405 -> METHOD_NOT_ALLOWED;
      case 409 -> CONFLICT;
      case 429 -> TOO_MANY_REQUESTS;
      case 502, 503, 504 -> UPSTREAM_ERROR;
      default -> status.is4xxClientError() ? BAD_REQUEST : INTERNAL_ERROR;
    };
  }
}
