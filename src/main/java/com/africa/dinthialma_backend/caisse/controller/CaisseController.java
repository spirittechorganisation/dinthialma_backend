package com.africa.dinthialma_backend.caisse.controller;

import com.africa.dinthialma_backend.caisse.codeList.TypeMouvement;
import com.africa.dinthialma_backend.caisse.dto.AjustementCaisseRequest;
import com.africa.dinthialma_backend.caisse.dto.CaisseResponse;
import com.africa.dinthialma_backend.caisse.dto.MouvementCaisseResponse;
import com.africa.dinthialma_backend.caisse.service.interfaces.CaisseService;
import com.africa.dinthialma_backend.common.constants.Constants;
import com.africa.dinthialma_backend.common.constants.ResponseMessageConstants;
import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.common.response.CustomResponse;
import com.africa.dinthialma_backend.common.util.CsvExport;
import com.africa.dinthialma_backend.common.util.RequestHeaderParser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Caisse commune d'une tontine : solde et mouvements (B29, lot 1). */
@RestController
@RequestMapping("/v1/tontines/{tontineId}/caisse")
@RequiredArgsConstructor
@Tag(
    name = "Caisse",
    description =
        "Caisse commune de la tontine : entrées (cotisations validées, soldes de départ, avances"
            + " du gestionnaire) et sorties (jackpots, commissions, retraits, distribution) (B29)")
@SecurityRequirement(name = "bearerAuth")
public class CaisseController {

  private static final String DROITS =
      "🔒 Gestionnaire de la tontine et SUPER_ADMIN toujours ; membres (ACTIF, SUSPENDU, SORTI)"
          + " si `visibiliteCaisse = MEMBRES`, sinon 403 `CAISSE_NON_VISIBLE`.";

  private final CaisseService caisseService;
  private final RequestHeaderParser headerParser;

  @GetMapping
  @Operation(
      summary = "Solde de la caisse commune",
      description =
          DROITS
              + " `repriseEnCours` : reprise d'un cahier (B41) pas encore figée, les soldes de"
              + " départ n'entrent dans la caisse qu'au gel.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        content = @Content(schema = @Schema(implementation = CaisseResponse.class))),
    @ApiResponse(responseCode = "403", description = "`CAISSE_NON_VISIBLE` ou pas membre"),
    @ApiResponse(responseCode = "404", description = "Tontine introuvable"),
  })
  public ResponseEntity<CustomResponse> lire(
      @PathVariable UUID tontineId, HttpServletRequest httpRequest) throws CustomException {
    CaisseResponse r = caisseService.lire(headerParser.extractKeycloakId(httpRequest), tontineId);
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.CAISSE_SUCCESS,
            r));
  }

  @GetMapping("/mouvements")
  @Operation(
      summary = "Mouvements de la caisse commune",
      description =
          DROITS
              + " Filtres : `type` (répétable), `du` / `au` inclus (date de l'opération). Tri par"
              + " défaut : plus récents d'abord. Une correction est un mouvement inverse"
              + " (`inverseDe`).")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Page de MouvementCaisseResponse"),
    @ApiResponse(responseCode = "400", description = "`INVALID_PARAMETER` (du > au)"),
    @ApiResponse(responseCode = "403", description = "`CAISSE_NON_VISIBLE` ou pas membre"),
  })
  public ResponseEntity<CustomResponse> mouvements(
      @PathVariable UUID tontineId,
      @Parameter(description = "Types de mouvement (répétable)") @RequestParam(required = false)
          List<TypeMouvement> type,
      @Parameter(description = "Depuis ce jour inclus (AAAA-MM-JJ)")
          @RequestParam(required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate du,
      @Parameter(description = "Jusqu'à ce jour inclus (AAAA-MM-JJ)")
          @RequestParam(required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate au,
      @PageableDefault(
              size = 20,
              sort = {"dateMouvement", "createdAt"},
              direction = Sort.Direction.DESC)
          Pageable pageable,
      HttpServletRequest httpRequest)
      throws CustomException {
    Page<MouvementCaisseResponse> page =
        caisseService.mouvements(
            headerParser.extractKeycloakId(httpRequest), tontineId, type, du, au, pageable);
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.CAISSE_MOUVEMENTS_SUCCESS,
            page));
  }

  @GetMapping("/mouvements/export")
  @Operation(
      summary = "Exporter les mouvements (CSV)",
      description =
          DROITS
              + " Mêmes filtres que la liste ; `;` + BOM UTF-8, 10 000 lignes au plus, plus"
              + " récents d'abord.")
  public ResponseEntity<byte[]> exporter(
      @PathVariable UUID tontineId,
      @RequestParam(required = false) List<TypeMouvement> type,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au,
      @Parameter(description = "Format d'export (csv)") @RequestParam(defaultValue = "csv")
          String format,
      HttpServletRequest httpRequest)
      throws CustomException {
    return CsvExport.reponse(
        caisseService.exporter(
            headerParser.extractKeycloakId(httpRequest), tontineId, type, du, au, format));
  }

  @PostMapping("/ajustements")
  @Operation(
      summary = "Ajuster la caisse (super-admin)",
      description =
          "🔒 SUPER_ADMIN seulement. Entrée ou sortie `AJUSTEMENT`, francs entiers, `motif`"
              + " obligatoire (repris dans le libellé), audité.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "201",
        content = @Content(schema = @Schema(implementation = MouvementCaisseResponse.class))),
    @ApiResponse(
        responseCode = "400",
        description = "`VALIDATION_ERROR` (motif, montant), `INVALID_PARAMETER` (centimes)"),
    @ApiResponse(responseCode = "403", description = "Pas super-admin"),
  })
  public ResponseEntity<CustomResponse> ajuster(
      @PathVariable UUID tontineId,
      @RequestBody @Valid AjustementCaisseRequest request,
      HttpServletRequest httpRequest)
      throws CustomException {
    MouvementCaisseResponse r =
        caisseService.ajuster(headerParser.extractKeycloakId(httpRequest), tontineId, request);
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(
            new CustomResponse(
                Constants.Message.SUCCESS_BODY,
                Constants.Status.CREATED,
                ResponseMessageConstants.CAISSE_AJUSTEMENT_CREATED,
                r));
  }
}
