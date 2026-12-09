package com.africa.dinthialma_backend.paiement.codeList;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Moyen de paiement d'une cotisation ou de remise d'argent à un membre (B57), sous-ensemble de la
 * liste METHODE_PAIEMENT. Dinthialma ne fait pas transiter l'argent : le membre envoie directement
 * au gestionnaire, le gestionnaire directement au membre.
 */
@Schema(description = "CASH = espèces ; WAVE ; ORANGE_MONEY")
public enum MoyenPaiement {
  CASH,
  WAVE,
  ORANGE_MONEY;

  /** Moyen correspondant à un code METHODE_PAIEMENT ; null s'il n'en est pas un (FREE_MONEY…). */
  public static MoyenPaiement deCode(String code) {
    for (MoyenPaiement m : values()) {
      if (m.name().equals(code)) {
        return m;
      }
    }
    return null;
  }
}
