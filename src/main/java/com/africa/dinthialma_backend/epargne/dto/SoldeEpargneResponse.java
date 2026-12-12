package com.africa.dinthialma_backend.epargne.dto;

import com.africa.dinthialma_backend.paiement.codeList.MoyenPaiement;
import com.africa.dinthialma_backend.paiement.dto.RemiseParMoyen;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.Builder;
import lombok.Getter;

@Schema(
    description =
        "Solde d'épargne d'un membre (B42) = cotisations VALIDÉES − retraits REMIS (montant +"
            + " frais)")
@Getter
@Builder
public class SoldeEpargneResponse {

  @Schema(description = "UUID du membership (tontine_membres.id)")
  private UUID membreId;

  @Schema(description = "Total de ses cotisations VALIDÉES (FCFA)", example = "46000")
  private BigDecimal totalCotiseValide;

  @Schema(description = "Total de ses retraits remis, frais compris (FCFA)", example = "10000")
  private BigDecimal totalRetire;

  @Schema(description = "Solde disponible (FCFA)", example = "36000")
  private BigDecimal solde;

  @Schema(
      description = "Date du retrait total : membre soldé (plus de cotisation) ; null sinon",
      nullable = true)
  private LocalDateTime soldeLe;

  @Schema(
      description =
          "Moyen de remise appliqué par défaut à un retrait (B57) : préféré du membre, sinon"
              + " espèces, sinon le premier proposé")
  private MoyenPaiement moyenRemise;

  @Schema(
      description =
          "Somme versée pour un retrait de tout le solde, par moyen proposé (brut, frais, versé,"
              + " retrait indicatif OM) ; vide si le solde est nul")
  private List<RemiseParMoyen> moyensRemise;
}
