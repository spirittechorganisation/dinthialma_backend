package com.africa.dinthialma_backend.paiement.dto;

import com.africa.dinthialma_backend.paiement.codeList.MoyenPaiement;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/**
 * Paramètres (query string) de la simulation des frais (B58) : un montant quelconque (montant
 * libre, retrait partiel, exemples de l'assistant de création).
 */
@Schema(description = "Simulation des frais des opérateurs pour un montant, sans effet en base")
@Getter
@Setter
public class SimulationFraisRequest {

  @Schema(description = "Montant en FCFA (francs entiers)", example = "5000")
  @NotNull(message = "montant est obligatoire")
  @Positive(message = "Le montant doit être positif")
  @Digits(integer = 12, fraction = 0, message = "Le montant doit être en francs entiers")
  private BigDecimal montant;

  @Schema(
      description =
          "Moyens à simuler (répétable : `?moyens=CASH&moyens=WAVE`) ; absent = les trois, dans"
              + " l'ordre CASH, WAVE, ORANGE_MONEY")
  private List<MoyenPaiement> moyens;
}
