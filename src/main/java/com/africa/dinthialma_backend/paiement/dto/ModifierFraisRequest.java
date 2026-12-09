package com.africa.dinthialma_backend.paiement.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

@Schema(description = "Nouveaux frais d'un opérateur (SUPER_ADMIN, B57)")
@Getter
@Setter
public class ModifierFraisRequest {

  @Schema(description = "Taux en pourcentage, de 0 à 100", example = "0.80")
  @NotNull(message = "taux est obligatoire")
  @DecimalMin(value = "0", message = "Le taux ne peut pas être négatif")
  @DecimalMax(value = "100", message = "Le taux ne peut pas dépasser 100 %")
  private BigDecimal taux;

  @Schema(description = "Plafond des frais en FCFA ; absent = sans plafond", nullable = true)
  @PositiveOrZero(message = "Le plafond ne peut pas être négatif")
  private BigDecimal plafond;
}
