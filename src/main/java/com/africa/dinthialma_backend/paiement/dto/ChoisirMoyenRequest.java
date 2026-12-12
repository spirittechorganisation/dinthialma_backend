package com.africa.dinthialma_backend.paiement.dto;

import com.africa.dinthialma_backend.paiement.codeList.MoyenPaiement;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Schema(description = "Moyen de réception choisi (B57)")
@Getter
@Setter
public class ChoisirMoyenRequest {

  @Schema(description = "CASH, WAVE ou ORANGE_MONEY, parmi les moyens proposés", example = "WAVE")
  @NotNull(message = "moyen est obligatoire")
  private MoyenPaiement moyen;
}
