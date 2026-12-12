package com.africa.dinthialma_backend.contribution.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Schema(
    description =
        "Corps de la requête d'enregistrement d'une cotisation par le membre."
            + " Une seule cotisation active par membre et par échéance du tour."
            + " La cotisation est créée en statut EN_ATTENTE – l'admin devra la valider.")
@Getter
@Setter
public class RecordCotisationRequest {

  @Schema(
      description = "UUID du cycle auquel appartient cette cotisation (cycles_tontine.id)",
      example = "550e8400-e29b-41d4-a716-446655440002")
  @NotNull
  private UUID cycleId;

  @Schema(
      description =
          "Échéance du tour payée (B32). Facultatif : par défaut l'échéance en cours (la dernière"
              + " ouverte). À renseigner pour régulariser une échéance passée ; une échéance pas"
              + " encore ouverte est refusée (ECHEANCE_NON_OUVERTE).",
      example = "550e8400-e29b-41d4-a716-446655440010",
      nullable = true)
  private UUID echeanceId;

  @Schema(
      description =
          "Montant cotisé en FCFA. Doit idéalement correspondre au montant configuré sur la"
              + " tontine.",
      example = "5000")
  @NotNull
  @Positive
  private BigDecimal montant;

  @Schema(
      description =
          "Moyen de paiement : CASH, WAVE ou ORANGE_MONEY, parmi les moyens acceptés par le"
              + " gestionnaire (`moyensPaiement` de la tontine), sinon 400 `METHODE_NON_ACCEPTEE`"
              + " avec `data.moyensAcceptes` (B57).",
      example = "WAVE")
  private String methodePaiement;

  @Schema(
      description =
          "Référence de transaction externe (ID Wave, Orange Money, etc.) permettant à l'admin de"
              + " vérifier le paiement",
      example = "WAVE-TXN-20240701-XYZ123")
  private String referenceTransaction;

  @Schema(description = "Note libre du membre", example = "Paiement pour juillet 2024")
  private String note;
}
