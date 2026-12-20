package com.africa.dinthialma_backend.contribution.dto;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Schema(
    description =
        "Saisie groupée des encaissements (B49) : une ligne par membre, un seul envoi. Le lot donne"
            + " le tour, l'échéance, le moyen et la date de paiement ; chaque ligne donne le membre"
            + " et peut surcharger montant, moyen, référence et note.")
@Getter
@Setter
public class SaisieGroupeeRequest {

  /** Taille maximale d'un lot, comme la validation groupée. */
  public static final int MAX_LIGNES = 100;

  @Schema(description = "UUID du tour (cycles_tontine.id)")
  @NotNull
  private UUID cycleId;

  @Schema(
      description =
          "Échéance payée, commune au lot (B32). Facultatif : par défaut l'échéance en cours ;"
              + " à renseigner pour régulariser une échéance passée.",
      nullable = true)
  private UUID echeanceId;

  @Schema(
      description =
          "Moyen de paiement par défaut du lot : CASH, WAVE ou ORANGE_MONEY, parmi les moyens"
              + " acceptés (sinon la ligne échoue en `METHODE_NON_ACCEPTEE`).",
      example = "CASH",
      nullable = true)
  private String methodePaiement;

  @Schema(
      description =
          "Date réelle du paiement, commune au lot (ponctualité) ; défaut : maintenant ;"
              + " ≤ maintenant et ≥ début du tour.",
      example = "2026-12-19T18:30:00",
      nullable = true)
  @PastOrPresent(message = "datePaiement ne peut pas être dans le futur")
  private LocalDateTime datePaiement;

  @ArraySchema(
      arraySchema = @Schema(description = "Encaissements, un par membre (1 à 100)"),
      schema = @Schema(implementation = Ligne.class))
  @NotEmpty(message = "Au moins une ligne à enregistrer")
  @Size(max = MAX_LIGNES, message = "Au plus 100 lignes par saisie groupée")
  private List<@NotNull @Valid Ligne> lignes;

  @Schema(name = "SaisieGroupeeLigne", description = "Encaissement d'un membre")
  @Getter
  @Setter
  public static class Ligne {

    @Schema(description = "UUID du membre (tontine_membres.id)")
    @NotNull
    private UUID membreId;

    @Schema(
        description =
            "Montant en FCFA ; défaut : le montant de la tontine (obligatoire si montant libre)",
        example = "1000",
        nullable = true)
    @Positive
    private BigDecimal montant;

    @Schema(
        description = "Moyen de paiement de cette ligne (défaut : celui du lot)",
        nullable = true)
    private String methodePaiement;

    @Schema(description = "Référence de transaction (Wave, Orange Money…)", nullable = true)
    private String referenceTransaction;

    @Schema(description = "Note libre", nullable = true)
    private String note;
  }
}
