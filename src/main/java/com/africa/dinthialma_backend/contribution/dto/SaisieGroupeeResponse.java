package com.africa.dinthialma_backend.contribution.dto;

import com.africa.dinthialma_backend.common.exception.ErrorCode;
import com.africa.dinthialma_backend.contribution.codeList.CotisationStatut;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import lombok.Builder;
import lombok.Getter;

@Schema(
    description =
        "Résultat d'une saisie groupée (B49). Chaque ligne est enregistrée indépendamment : un"
            + " échec n'annule pas les autres.")
@Getter
@Builder
public class SaisieGroupeeResponse {

  @Schema(description = "Nombre de lignes reçues", example = "20")
  private int total;

  @Schema(description = "Nombre de cotisations enregistrées (VALIDE)", example = "19")
  private int enregistrees;

  @Schema(description = "Nombre de lignes en échec", example = "1")
  private int echecs;

  @Schema(description = "Somme des montants enregistrés (FCFA)", example = "19000")
  private BigDecimal montantTotal;

  @Schema(description = "Résultat par ligne, dans l'ordre de la requête")
  private List<Resultat> resultats;

  @Schema(name = "SaisieGroupeeResultat", description = "Résultat d'une ligne")
  @Getter
  @Builder
  public static class Resultat {

    @Schema(description = "Rang de la ligne dans la requête (à partir de 1)", example = "1")
    private int ligne;

    @Schema(description = "UUID du membre")
    private UUID membreId;

    @Schema(description = "true si la cotisation a été enregistrée")
    private boolean succes;

    @Schema(description = "Cotisation créée (si succès)", nullable = true)
    private UUID cotisationId;

    @Schema(description = "Statut de la cotisation créée (VALIDE)", nullable = true)
    private CotisationStatut statut;

    @Schema(description = "Montant enregistré (si succès)", nullable = true)
    private BigDecimal montant;

    @Schema(
        description =
            "Code d'erreur stable en cas d'échec (ex : COTISATION_ALREADY_EXISTS, MEMBRE_INACTIF,"
                + " METHODE_NON_ACCEPTEE, NOT_FOUND)",
        nullable = true)
    private ErrorCode code;

    @Schema(description = "Message lisible en cas d'échec", nullable = true)
    private String message;
  }
}
