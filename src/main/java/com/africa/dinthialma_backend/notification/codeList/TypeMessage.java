package com.africa.dinthialma_backend.notification.codeList;

/** Nature d'un message WhatsApp ou SMS, pour le journal des envois (B59, R6). */
public enum TypeMessage {
  OTP,
  INVITATION_TONTINE,
  COTISATION,
  RAPPEL_COTISATION,
  RAPPEL_ECHEANCE,
  RAPPEL_EVENEMENTIEL,
  JACKPOT,
  JACKPOT_MANUEL_ADMIN,
  DISTRIBUTION_FINALE,
  DISTRIBUTION_FINALE_ADMIN,
  RETRAIT_REMIS,
  RETRAIT_DEMANDE,
  RETRAIT_ACCEPTE,
  RETRAIT_REFUSE,
  SOLDE_DEPART,
  /** Message libre ({@code send(phone, message)}), sans modèle. */
  LIBRE;

  /** Famille du message pour le journal des envois ({@code null} pour un message libre). */
  public CategorieWhatsapp famille() {
    return switch (this) {
      case OTP -> CategorieWhatsapp.OTP;
      case INVITATION_TONTINE -> CategorieWhatsapp.INVITATION;
      case COTISATION -> CategorieWhatsapp.COTISATION;
      case RAPPEL_COTISATION, RAPPEL_ECHEANCE, RAPPEL_EVENEMENTIEL -> CategorieWhatsapp.RAPPEL;
      case LIBRE -> null;
      default -> CategorieWhatsapp.JACKPOT;
    };
  }
}
