package com.africa.dinthialma_backend.caisse.dto;

import com.africa.dinthialma_backend.caisse.codeList.SensMouvement;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Schema(description = "Ajustement de la caisse commune par le super-admin (B29)")
@Getter
@Setter
@NoArgsConstructor
public class AjustementCaisseRequest {

  @Schema(description = "ENTREE ou SORTIE", example = "ENTREE")
  @NotNull(message = "Le sens est obligatoire")
  private SensMouvement sens;

  @Schema(description = "Montant en francs entiers, > 0", example = "1000")
  @NotNull(message = "Le montant est obligatoire")
  @Positive(message = "Le montant doit être positif")
  private BigDecimal montant;

  @Schema(description = "Motif, obligatoire (visible dans le libellé)", example = "Écart de caisse")
  @NotBlank(message = "Le motif est obligatoire")
  @Size(max = 250, message = "Motif trop long (250 caractères au plus)")
  private String motif;
}
