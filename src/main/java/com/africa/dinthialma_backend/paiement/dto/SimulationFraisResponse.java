package com.africa.dinthialma_backend.paiement.dto;

import com.africa.dinthialma_backend.paiement.codeList.MoyenPaiement;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Getter;

@Schema(
    description =
        "Frais des opérateurs pour un montant (B58) : même calcul que les tontines, le front n'en"
            + " fait aucun")
@Getter
@Builder
public class SimulationFraisResponse {

  @Schema(description = "Montant simulé en FCFA", example = "5000")
  private BigDecimal montant;

  @Schema(
      description =
          "Somme à envoyer au gestionnaire pour cotiser ce montant, par moyen : le montant, plus"
              + " les frais de retrait Orange Money (0,8 %, arrondi au franc supérieur)",
      example = "{\"CASH\": 5000, \"WAVE\": 5000, \"ORANGE_MONEY\": 5040}")
  private Map<MoyenPaiement, BigDecimal> montantAEnvoyer;

  @Schema(
      description =
          "Somme versée à un membre à qui l'on remet ce montant, par moyen (jackpot, retrait,"
              + " répartition finale)")
  private List<RemiseParMoyen> remise;
}
