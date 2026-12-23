package com.africa.dinthialma_backend.caisse.codeList;

/** Sens d'un mouvement de caisse (B29). */
public enum SensMouvement {
  ENTREE,
  SORTIE;

  /** Sens d'un mouvement inverse (correction). */
  public SensMouvement inverse() {
    return this == ENTREE ? SORTIE : ENTREE;
  }
}
