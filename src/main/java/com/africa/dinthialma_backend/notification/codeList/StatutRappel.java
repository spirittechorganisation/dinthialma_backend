package com.africa.dinthialma_backend.notification.codeList;

/** État d'un rappel réservé (B26 ; essais B59, R7). */
public enum StatutRappel {
  /** Réservé, envoi en cours. */
  EN_COURS,
  /** Parti (in-app : dès la réservation). */
  ENVOYE,
  /** Dernier essai WhatsApp en échec : retenté au passage suivant, 3 essais au plus. */
  ECHEC
}
