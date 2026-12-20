package com.africa.dinthialma_backend.notification.codeList;

/** Issue d'un essai d'envoi WhatsApp ou SMS (B59, R6). */
public enum StatutEnvoi {
  /** Accepté par le fournisseur (OpenWA, LAfricaMobile). */
  ENVOYE,
  /** Erreur du fournisseur ou réseau (délai dépassé, refus, serveur injoignable). */
  ECHEC,
  /**
   * Non tenté : famille désactivée ({@code OPENWA_CATEGORIES}) ou opération annulée avant le commit
   * (R5).
   */
  IGNORE,
  /** Mode mock (développement, tests) : affiché dans les journaux, rien n'est parti. */
  SIMULE
}
