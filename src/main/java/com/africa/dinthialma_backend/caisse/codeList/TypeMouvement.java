package com.africa.dinthialma_backend.caisse.codeList;

/**
 * Nature d'un mouvement de la caisse commune (B29, lot 1). Le sens habituel est indiqué ; une
 * correction s'écrit avec le même type dans le sens inverse.
 */
public enum TypeMouvement {
  /** Entrée : cotisation devenue VALIDE (pas à la déclaration). */
  COTISATION,
  /** Entrée : solde de départ repris du cahier (B41), écrit au gel de la reprise. */
  SOLDE_DEPART,
  /** Entrée : argent avancé par le gestionnaire pour compléter un jackpot (B33). */
  AVANCE_GESTIONNAIRE,
  /**
   * Sortie : jackpot remis à un gagnant, montant brut (les frais de l'opérateur n'y entrent pas).
   */
  JACKPOT,
  /** Sortie : commission du gestionnaire (remise d'un tour ou distribution finale). */
  COMMISSION_GESTIONNAIRE,
  /** Sortie : avance du gestionnaire remboursée par une régularisation (B33). */
  REMBOURSEMENT_AVANCE,
  /** Sortie : retrait anticipé d'épargne remis (B42). */
  RETRAIT,
  /** Sortie : part d'un membre à la répartition finale d'une épargne événementielle. */
  DISTRIBUTION,
  /** Entrée ou sortie : correction du super-admin, motif obligatoire. */
  AJUSTEMENT
}
