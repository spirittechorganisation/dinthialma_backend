package com.africa.dinthialma_backend.paiement.dto;

import com.africa.dinthialma_backend.paiement.codeList.MoyenPaiement;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import lombok.Builder;
import lombok.Getter;

@Schema(description = "Somme versée à un membre selon le moyen de réception (B57)")
@Getter
@Builder
public class RemiseParMoyen {

  private MoyenPaiement moyen;

  @Schema(description = "Montant dû au membre avant frais", example = "50000")
  private BigDecimal montantBrut;

  @Schema(
      description = "Frais de l'opérateur retirés (Wave : 1 % plafonné ; espèces et OM : 0)",
      example = "500")
  private BigDecimal frais;

  @Schema(description = "Somme versée = montantBrut − frais", example = "49500")
  private BigDecimal montantVerse;

  @Schema(
      description =
          "Frais que paiera le membre s'il retire en espèces chez l'opérateur (information,"
              + " Orange Money 0,8 %) ; 0 sinon",
      example = "400")
  private BigDecimal fraisRetraitMembre;
}
