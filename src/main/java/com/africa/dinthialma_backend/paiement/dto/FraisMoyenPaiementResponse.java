package com.africa.dinthialma_backend.paiement.dto;

import com.africa.dinthialma_backend.paiement.codeList.MoyenPaiement;
import com.africa.dinthialma_backend.paiement.codeList.OperationFrais;
import com.africa.dinthialma_backend.paiement.codeList.PayeurFrais;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.Builder;
import lombok.Getter;

@Schema(description = "Frais d'un opérateur pour une opération (B57)")
@Getter
@Builder
public class FraisMoyenPaiementResponse {

  private UUID id;

  private MoyenPaiement moyen;

  private OperationFrais operation;

  @Schema(description = "Taux en pourcentage", example = "0.80")
  private BigDecimal taux;

  @Schema(description = "Plafond des frais en FCFA ; absent = sans plafond", example = "5000")
  private BigDecimal plafond;

  private PayeurFrais payePar;
}
