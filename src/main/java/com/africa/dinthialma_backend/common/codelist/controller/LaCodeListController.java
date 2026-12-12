package com.africa.dinthialma_backend.common.codelist.controller;

import com.africa.dinthialma_backend.common.codelist.dto.LaCodeListDto;
import com.africa.dinthialma_backend.common.codelist.service.interfaces.LaCodeListService;
import com.africa.dinthialma_backend.common.constants.Constants;
import com.africa.dinthialma_backend.common.constants.ResponseMessageConstants;
import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.common.response.CustomResponse;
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
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Contrôleur REST des référentiels de valeurs (code lists).
 *
 * <p><b>Endpoints publics</b> (aucun token requis) :
 *
 * <ul>
 *   <li>{@code GET /v1/code-list/type/{type}} – valeurs d'un type pour peupler les selects frontend
 * </ul>
 *
 * <p><b>Endpoints authentifiés</b> (tout utilisateur connecté) :
 *
 * <ul>
 *   <li>{@code GET /v1/code-list} – liste paginée de tous les code lists
 *   <li>{@code GET /v1/code-list/{id}} – détail d'un code list
 * </ul>
 *
 * <p><b>Endpoints admin</b> (rôle {@code ADMIN} ou {@code SUPER_ADMIN} requis) :
 *
 * <ul>
 *   <li>{@code GET /v1/code-list/admin/type/{type}} – accès aux types restreints
 *   <li>{@code POST /v1/code-list} – création
 *   <li>{@code PUT /v1/code-list/{id}} – mise à jour
 * </ul>
 */
@RestController
@RequestMapping("/v1/code-list")
@RequiredArgsConstructor
@Tag(name = "CodeList", description = "Référentiels de valeurs persistées (selects frontend)")
public class LaCodeListController {

  /** Types restreints non accessibles via l'endpoint public. */
  private final LaCodeListService codeListService;

  private final RequestHeaderParser requestHeaderParser;

  // ── Public ──────────────────────────────────────────────────────

  /**
   * Retourne toutes les valeurs d'un type. Endpoint principal pour peupler les selects frontend.
   * Certains types internes sont restreints (utiliser {@code /admin/type/}).
   */
  @GetMapping("/type/{type}")
  @Operation(
      summary = "Valeurs d'un type de code list (public)",
      description =
          "🌐 **Public** — Retourne toutes les entrées d'un type donné. Aucun token requis.\n\n"
              + "---\n\n"
              + "### Référentiels disponibles\n\n"
              + "| Type | Valeurs | Usage |\n"
              + "|------|---------|-------|\n"
              + "| `FREQUENCE_TONTINE` | `JOURNALIERE` · `HEBDOMADAIRE` · `BIMENSUEL` · `MENSUEL`"
              + " · `TRIMESTRIEL` | Fréquence de cotisation lors de la création d'une tontine |\n"
              + "| `METHODE_PAIEMENT` | `WAVE` · `ORANGE_MONEY` · `FREE_MONEY` · `PI_SPI` · `CASH`"
              + " | Référentiel historique ; cotisations et remises : CASH, WAVE, ORANGE_MONEY"
              + " seulement (B57) |\n"
              + "| `STATUT_COTISATION` | `EN_ATTENTE` · `VALIDE` · `EN_RETARD`"
              + " | Cycle de vie d'une cotisation |\n"
              + "| `ORDRE_BENEFICIAIRE` | `ALEATOIRE` · `HYBRIDE` · `MANUEL` · `ROTATION`"
              + " | Règle de désignation du bénéficiaire du jackpot |\n\n"
              + "> ⚠️ **`ROLE_INTERNE`** est restreint — utiliser"
              + " `GET /v1/code-list/admin/type/ROLE_INTERNE`.",
      tags = {"CodeList"})
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Liste des entrées du type demandé",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = LaCodeListDto.class))),
    @ApiResponse(responseCode = "403", description = "Type restreint – utiliser /admin/type/"),
  })
  public ResponseEntity<CustomResponse> findAllByType(
      @Parameter(
              description =
                  "Type du référentiel (ex : FREQUENCE_TONTINE, METHODE_PAIEMENT,"
                      + " STATUT_COTISATION, ORDRE_BENEFICIAIRE)",
              example = "FREQUENCE_TONTINE")
          @PathVariable
          String type)
      throws CustomException {
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.CODELIST_GET_SUCCESS,
            codeListService.findPublicByType(type)));
  }

  /**
   * Retourne les valeurs d'un type – accès admin. Permet d'accéder aux types restreints non exposés
   * publiquement (ex : {@code ROLE_INTERNE}).
   */
  @GetMapping("/admin/type/{type}")
  @Operation(
      summary = "Valeurs d'un type (admin)",
      description =
          "🛡 **Rôle requis :** `ADMIN` ou `SUPER_ADMIN`.\n\n"
              + "Identique à l'endpoint public mais donne accès aux types restreints"
              + " (ex : `ROLE_INTERNE`).",
      tags = {"CodeList"},
      security = @SecurityRequirement(name = "bearerAuth"))
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Liste récupérée",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = LaCodeListDto.class))),
    @ApiResponse(responseCode = "401", description = "Token manquant ou invalide"),
    @ApiResponse(responseCode = "403", description = "Rôle insuffisant"),
  })
  public ResponseEntity<CustomResponse> findAllByTypeAdmin(
      @Parameter(
              description = "Type du référentiel (y compris types restreints)",
              example = "ROLE_INTERNE")
          @PathVariable
          String type,
      HttpServletRequest httpRequest)
      throws CustomException {
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.CODELIST_GET_SUCCESS,
            codeListService.findByTypeAdmin(
                requestHeaderParser.extractKeycloakId(httpRequest), type)));
  }

  // ── Authentifié ─────────────────────────────────────────────────

  @GetMapping
  @Operation(
      summary = "Liste paginée de tous les code lists",
      description =
          "🔒 Accessible à tout utilisateur authentifié.\n\n"
              + "Retourne l'ensemble des entrées de tous les référentiels."
              + " Supporte pagination et tri.\n\n"
              + "Pagination : `?page=0&size=25&sort=type,asc`",
      tags = {"CodeList"},
      security = @SecurityRequirement(name = "bearerAuth"))
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Page de code lists",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = LaCodeListDto.class))),
    @ApiResponse(responseCode = "401", description = "Token manquant ou invalide"),
  })
  public ResponseEntity<CustomResponse> findAll(
      @ParameterObject @PageableDefault(size = 25, sort = "type", direction = Sort.Direction.ASC)
          Pageable pageable) {
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.CODELIST_GET_SUCCESS,
            codeListService.findAll(pageable)));
  }

  @GetMapping("/{id}")
  @Operation(
      summary = "Détail d'un code list par id",
      tags = {"CodeList"},
      security = @SecurityRequirement(name = "bearerAuth"))
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Code list trouvé",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = LaCodeListDto.class))),
    @ApiResponse(responseCode = "401", description = "Token manquant ou invalide"),
    @ApiResponse(responseCode = "404", description = "Code list introuvable"),
  })
  public ResponseEntity<CustomResponse> findById(
      @Parameter(
              description = "UUID de l'entrée du code list",
              example = "550e8400-e29b-41d4-a716-446655440000")
          @PathVariable
          UUID id)
      throws CustomException {
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.CODELIST_GET_SUCCESS,
            codeListService.findById(id)));
  }

  // ── Admin ────────────────────────────────────────────────────────

  @PostMapping
  @Operation(
      summary = "Créer un code list (admin)",
      description =
          "🛡 **Rôle requis :** `ADMIN` ou `SUPER_ADMIN`.\n\n"
              + "Crée une nouvelle valeur de référentiel. Le couple type/value doit être unique.",
      tags = {"CodeList"},
      security = @SecurityRequirement(name = "bearerAuth"))
  @ApiResponses({
    @ApiResponse(
        responseCode = "201",
        description = "Code list créé",
        content =
            @Content(
                mediaType = MediaType.APPLICATION_JSON_VALUE,
                schema = @Schema(implementation = LaCodeListDto.class))),
    @ApiResponse(responseCode = "400", description = "Données invalides"),
    @ApiResponse(responseCode = "401", description = "Token manquant ou invalide"),
    @ApiResponse(responseCode = "403", description = "Rôle insuffisant"),
    @ApiResponse(responseCode = "409", description = "Ce couple type/value existe déjà"),
  })
  public ResponseEntity<CustomResponse> create(
      @RequestBody @Valid LaCodeListDto dto, HttpServletRequest httpRequest)
      throws CustomException {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(
            new CustomResponse(
                Constants.Message.SUCCESS_BODY,
                Constants.Status.CREATED,
                ResponseMessageConstants.CODELIST_POST_SUCCESS,
                codeListService.create(requestHeaderParser.extractKeycloakId(httpRequest), dto)));
  }

  @PutMapping("/{id}")
  @Operation(
      summary = "Modifier un code list (admin)",
      description =
          "🛡 **Rôle requis :** `ADMIN` ou `SUPER_ADMIN`.\n\n"
              + "Met à jour un code list existant. Le couple type/value doit rester unique.",
      tags = {"CodeList"},
      security = @SecurityRequirement(name = "bearerAuth"))
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Code list mis à jour"),
    @ApiResponse(responseCode = "400", description = "Données invalides"),
    @ApiResponse(responseCode = "401", description = "Token manquant ou invalide"),
    @ApiResponse(responseCode = "403", description = "Rôle insuffisant"),
    @ApiResponse(responseCode = "404", description = "Code list introuvable"),
    @ApiResponse(responseCode = "409", description = "Ce couple type/value existe déjà"),
  })
  public ResponseEntity<CustomResponse> update(
      @Parameter(
              description = "UUID de l'entrée à modifier",
              example = "550e8400-e29b-41d4-a716-446655440000")
          @PathVariable
          UUID id,
      @RequestBody @Valid LaCodeListDto dto,
      HttpServletRequest httpRequest)
      throws CustomException {
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.CODELIST_PUT_SUCCESS,
            codeListService.update(requestHeaderParser.extractKeycloakId(httpRequest), id, dto)));
  }

  @DeleteMapping("/{id}")
  @Operation(
      summary = "Supprimer une valeur de liste (SUPER_ADMIN)",
      description =
          "🛡 **Rôle requis :** `SUPER_ADMIN`.\n\n"
              + "Suppression logique : la valeur disparaît des listes, les données qui la"
              + " référencent restent intactes. Les valeurs système (`isSystemAssign=true`) sont"
              + " refusées (`CODE_LIST_SYSTEM_VALUE`). Recréer ensuite le même couple type/value"
              + " restaure la valeur.",
      tags = {"CodeList"},
      security = @SecurityRequirement(name = "bearerAuth"))
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Valeur supprimée"),
    @ApiResponse(responseCode = "400", description = "Valeur système non supprimable"),
    @ApiResponse(responseCode = "401", description = "Token manquant ou invalide"),
    @ApiResponse(responseCode = "403", description = "SUPER_ADMIN requis"),
    @ApiResponse(responseCode = "404", description = "Code list introuvable"),
  })
  public ResponseEntity<CustomResponse> delete(
      @Parameter(description = "UUID de l'entrée à supprimer") @PathVariable UUID id,
      HttpServletRequest httpRequest)
      throws CustomException {
    codeListService.delete(requestHeaderParser.extractKeycloakId(httpRequest), id);
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.CODELIST_DELETE_SUCCESS,
            null));
  }
}
