package com.africa.dinthialma_backend.notification.codeList;

/** Issue d'un essai d'envoi WhatsApp ou SMS (B59, R6). */
public enum StatutEnvoi {
  /** Accepté par le fournisseur (OpenWA, Orange, LAfricaMobile). */
  ENVOYE,
  /** Erreur du fournisseur ou réseau (délai dépassé, refus, serveur injoignable). */
  ECHEC,
  /**
   * Non tenté : famille désactivée ({@code OPENWA_CATEGORIES}) ou opération annulée avant le commit
   * (R5).
   */
  IGNORE,
  /** Mode mock (développement, tests) : affiché dans les journaux, rien n'est parti. */
  SIMULE,
  /**
   * SMS mis en attente pendant les heures calmes (22 h – 6 h, heure de Dakar) : il part à 6 h (une
   * nouvelle ligne ENVOYE, ECHEC ou BLOQUE suivra).
   */
  DIFFERE,
  /**
   * SMS non tenté par un garde-fou : numéro hors Sénégal, 3 SMS par numéro et par jour, plafond
   * quotidien global (motif dans {@code erreur}).
   */
  BLOQUE
}
