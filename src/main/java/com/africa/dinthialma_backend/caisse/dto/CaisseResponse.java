package com.africa.dinthialma_backend.caisse.dto;

import com.africa.dinthialma_backend.caisse.codeList.VisibiliteCaisse;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import lombok.Builder;
import lombok.Getter;

@Schema(description = "Caisse de la tontine (B29, lot 1 : caisse commune seulement)")
@Getter
@Builder
public class CaisseResponse {

  @Schema(description = "Caisse commune")
  private SoldeCaisse commune;

  @Schema(
      description =
          "Reprise d'un cahier (B41) encore ouverte : les soldes de départ n'entrent dans la caisse"
              + " qu'au gel (« Soldes de départ pas encore figés »)",
      example = "false")
  private boolean repriseEnCours;

  @Schema(description = "Qui voit la caisse : MEMBRES ou GESTIONNAIRE", example = "MEMBRES")
  private VisibiliteCaisse visibilite;

  @Schema(description = "Solde et totaux d'une caisse (francs entiers)")
  @Getter
  @Builder
  public static class SoldeCaisse {

    @Schema(description = "totalEntrees − totalSorties", example = "45000")
    private BigDecimal solde;

    @Schema(example = "120000")
    private BigDecimal totalEntrees;

    @Schema(example = "75000")
    private BigDecimal totalSorties;
  }
}
