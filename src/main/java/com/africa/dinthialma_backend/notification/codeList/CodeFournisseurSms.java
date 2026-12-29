package com.africa.dinthialma_backend.notification.codeList;

/** Fournisseur SMS choisi par {@code sms.fournisseur} ({@code SMS_FOURNISSEUR}). */
public enum CodeFournisseurSms {
  /** API « SMS Senegal » d'Orange (developer.orange.com). */
  ORANGE,
  /** LAfricaMobile (LAMPUSH), conservé. */
  LAM,
  /** Rien ne part : le message est affiché dans les journaux (développement, tests). */
  SIMULE
}
