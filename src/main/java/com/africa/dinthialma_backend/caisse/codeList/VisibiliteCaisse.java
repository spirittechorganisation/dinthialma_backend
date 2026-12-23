package com.africa.dinthialma_backend.caisse.codeList;

/**
 * Qui voit la caisse de la tontine (B29) : choisi par le gestionnaire. Le gestionnaire et le
 * super-admin la voient toujours.
 */
public enum VisibiliteCaisse {
  /** Tous les membres de la tontine (ACTIF, SUSPENDU, SORTI) ; défaut d'une nouvelle tontine. */
  MEMBRES,
  /** Le gestionnaire seulement ; tontines antérieures à V054. */
  GESTIONNAIRE
}
