package com.africa.dinthialma_backend.paiement.codeList;

import io.swagger.v3.oas.annotations.media.Schema;

/** Qui paie les frais d'une opération chez l'opérateur (B57). */
@Schema(
    description =
        "CELUI_QUI_ENVOIE (ex. transfert Wave), CELUI_QUI_RETIRE (ex. retrait Orange Money),"
            + " PERSONNE (opération gratuite)")
public enum PayeurFrais {
  CELUI_QUI_ENVOIE,
  CELUI_QUI_RETIRE,
  PERSONNE
}
