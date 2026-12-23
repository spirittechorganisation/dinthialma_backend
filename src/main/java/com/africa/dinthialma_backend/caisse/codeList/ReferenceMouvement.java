package com.africa.dinthialma_backend.caisse.codeList;

/** Objet à l'origine d'un mouvement de caisse ({@code reference_type}). */
public enum ReferenceMouvement {
  /** {@code cotisations.id} (COTISATION, SOLDE_DEPART). */
  COTISATION,
  /**
   * {@code cycles_tontine.id} (COMMISSION_GESTIONNAIRE, AVANCE_GESTIONNAIRE, REMBOURSEMENT_AVANCE).
   */
  CYCLE,
  /** {@code cycle_gagnants.id} (JACKPOT). */
  GAGNANT,
  /** {@code retraits_epargne.id} (RETRAIT). */
  RETRAIT,
  /** {@code distributions_evenementielles.id} (DISTRIBUTION). */
  DISTRIBUTION,
  /** Aucun objet : ajustement du super-admin. */
  AJUSTEMENT
}
