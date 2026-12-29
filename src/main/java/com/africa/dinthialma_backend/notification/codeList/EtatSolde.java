package com.africa.dinthialma_backend.notification.codeList;

/** Solde SMS chez le fournisseur, tel qu'affiché dans la console. */
public enum EtatSolde {
  /** Lu chez le fournisseur (moins de 5 minutes). */
  CONNU,
  /** Illisible (erreur, délai, identifiants) ou non fourni (LAfricaMobile, simulé). */
  INCONNU
}
