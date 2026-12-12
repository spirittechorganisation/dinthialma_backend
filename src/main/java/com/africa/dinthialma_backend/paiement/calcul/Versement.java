package com.africa.dinthialma_backend.paiement.calcul;

import com.africa.dinthialma_backend.paiement.codeList.MoyenPaiement;
import java.math.BigDecimal;

/**
 * Somme versée à un membre (jackpot, retrait, répartition finale) et son libellé dans les
 * notifications (B57) : une seule règle pour tout argent remis.
 */
public final class Versement {

  private Versement() {}

  /** Somme versée = montant − frais (frais absents = 0, montant absent = 0). */
  public static BigDecimal verse(BigDecimal montant, BigDecimal frais) {
    BigDecimal brut = montant != null ? montant : BigDecimal.ZERO;
    return frais != null ? brut.subtract(frais) : brut;
  }

  /** « 49500 FCFA par Wave (500 F de frais) » ; sans moyen (remise antérieure) : montant seul. */
  public static String texte(BigDecimal verse, MoyenPaiement moyen, BigDecimal frais) {
    String texte = (verse != null ? verse : BigDecimal.ZERO).toPlainString() + " FCFA";
    if (moyen == null) {
      return texte;
    }
    texte += " " + libelle(moyen);
    if (frais != null && frais.signum() > 0) {
      texte += " (" + frais.toPlainString() + " F de frais)";
    }
    return texte;
  }

  /** « en espèces », « par Wave », « par Orange Money ». */
  public static String libelle(MoyenPaiement moyen) {
    return switch (moyen) {
      case CASH -> "en espèces";
      case WAVE -> "par Wave";
      case ORANGE_MONEY -> "par Orange Money";
    };
  }
}
