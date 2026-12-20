package com.africa.dinthialma_backend.contribution.codeList;

import io.swagger.v3.oas.annotations.media.Schema;

/** Motif de rejet d'une ligne du cahier importé (B41, lot 3). */
@Schema(
    description =
        "CHAMP_MANQUANT = téléphone, date ou montant vide ; TELEPHONE_INVALIDE = pas un numéro ;"
            + " MEMBRE_INCONNU = aucun membre de la tontine avec ce numéro ; MEMBRE_AMBIGU = numéro"
            + " local partagé par plusieurs membres (écrire l'indicatif) ; DATE_INVALIDE = date"
            + " illisible ; DATE_NON_ANTERIEURE = pas avant le début de la tontine dans"
            + " l'application ; DATE_FUTURE = après aujourd'hui ; MONTANT_INVALIDE = pas un"
            + " montant en francs entiers positif ; NOTE_TROP_LONGUE = plus de 500 caractères ;"
            + " DOUBLON = même membre et même jour qu'une ligne précédente")
public enum MotifRejetCahier {
  CHAMP_MANQUANT,
  TELEPHONE_INVALIDE,
  MEMBRE_INCONNU,
  MEMBRE_AMBIGU,
  DATE_INVALIDE,
  DATE_NON_ANTERIEURE,
  DATE_FUTURE,
  MONTANT_INVALIDE,
  NOTE_TROP_LONGUE,
  DOUBLON
}
