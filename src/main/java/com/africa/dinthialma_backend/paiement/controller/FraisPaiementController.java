package com.africa.dinthialma_backend.paiement.controller;

import com.africa.dinthialma_backend.common.constants.Constants;
import com.africa.dinthialma_backend.common.constants.ResponseMessageConstants;
import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.common.response.CustomResponse;
import com.africa.dinthialma_backend.common.util.RequestHeaderParser;
import com.africa.dinthialma_backend.paiement.dto.FraisMoyenPaiementResponse;
import com.africa.dinthialma_backend.paiement.dto.ModifierFraisRequest;
import com.africa.dinthialma_backend.paiement.dto.SimulationFraisRequest;
import com.africa.dinthialma_backend.paiement.dto.SimulationFraisResponse;
import com.africa.dinthialma_backend.paiement.service.interfaces.FraisPaiementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Référentiel des frais des opérateurs de mobile money (B57). */
@RestController
@RequiredArgsConstructor
@Tag(
    name = "Frais des moyens de paiement",
    description =
        "Frais Wave et Orange Money utilisés pour les montants à envoyer et à verser (B57)")
public class FraisPaiementController {

  private final FraisPaiementService fraisService;
  private final RequestHeaderParser headerParser;

  @GetMapping("/v1/public/frais-paiement")
  @Operation(
      summary = "Frais des opérateurs",
      description =
          "🌐 Public. Taux (en %), plafond et payeur par moyen et opération : Wave transfert 1 %"
              + " plafonné (payé par celui qui envoie), Orange Money transfert gratuit et retrait"
              + " 0,8 % (payé par celui qui retire). Le front n'a aucun taux en dur.\n\n"
              + "`data` : liste de `FraisMoyenPaiementResponse` ; `operation` : TRANSFERT |"
              + " RETRAIT ; `payePar` : CELUI_QUI_ENVOIE | CELUI_QUI_RETIRE | PERSONNE.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Frais en vigueur (`data`)",
        content =
            @Content(
                array =
                    @ArraySchema(
                        schema = @Schema(implementation = FraisMoyenPaiementResponse.class)))),
  })
  public ResponseEntity<CustomResponse> lister() {
    List<FraisMoyenPaiementResponse> frais = fraisService.lister();
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.FRAIS_PAIEMENT_SUCCESS,
            frais));
  }

  @GetMapping("/v1/public/frais-paiement/simulation")
  @Operation(
      summary = "Simuler les frais pour un montant",
      description =
          "🌐 Public, sans effet en base (B58). Pour un montant quelconque (montant libre, retrait"
              + " partiel, exemples avant la création d'une tontine) : `montantAEnvoyer` par moyen"
              + " (cotisation + retrait Orange Money 0,8 %, arrondi au franc supérieur) et `remise`"
              + " (brut, frais Wave 1 % plafonné, versé, retrait indicatif du membre). Même calcul"
              + " que `TontineResponse.montantAEnvoyer` et les aperçus de remise.\n\n"
              + "Erreurs : 400 `VALIDATION_ERROR` (montant absent, nul, négatif ou avec"
              + " décimales).")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Frais simulés (`data`)",
        content = @Content(schema = @Schema(implementation = SimulationFraisResponse.class))),
    @ApiResponse(responseCode = "400", description = "Montant invalide"),
  })
  public ResponseEntity<CustomResponse> simuler(
      @ParameterObject @Valid SimulationFraisRequest request) {
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.FRAIS_PAIEMENT_SUCCESS,
            fraisService.simuler(request)));
  }

  @PutMapping("/v1/admin/frais-paiement/{fraisId}")
  @SecurityRequirement(name = "bearerAuth")
  @Operation(
      summary = "Modifier des frais d'opérateur",
      description =
          "🔒 Rôle : SUPER_ADMIN. Nouveau taux (0 à 100 %) et plafond (absent = sans plafond),"
              + " audités ; effet immédiat sur les montants calculés.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Ligne modifiée (`data`)",
        content = @Content(schema = @Schema(implementation = FraisMoyenPaiementResponse.class))),
  })
  public ResponseEntity<CustomResponse> modifier(
      @PathVariable UUID fraisId,
      @RequestBody @Valid ModifierFraisRequest request,
      HttpServletRequest httpRequest)
      throws CustomException {
    FraisMoyenPaiementResponse frais =
        fraisService.modifier(headerParser.extractKeycloakId(httpRequest), fraisId, request);
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.FRAIS_PAIEMENT_UPDATED,
            frais));
  }
}
