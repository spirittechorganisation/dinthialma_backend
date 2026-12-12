package com.africa.dinthialma_backend.paiement.codeList;

import io.swagger.v3.oas.annotations.media.Schema;

/** Opération d'un opérateur de mobile money soumise à des frais (B57). */
@Schema(description = "TRANSFERT = envoi d'argent ; RETRAIT = retrait en espèces")
public enum OperationFrais {
  TRANSFERT,
  RETRAIT
}
