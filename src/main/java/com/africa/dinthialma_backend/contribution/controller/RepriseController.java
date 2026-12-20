package com.africa.dinthialma_backend.contribution.controller;

import com.africa.dinthialma_backend.common.constants.Constants;
import com.africa.dinthialma_backend.common.constants.ResponseMessageConstants;
import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.common.response.CustomResponse;
import com.africa.dinthialma_backend.common.util.RequestHeaderParser;
import com.africa.dinthialma_backend.contribution.dto.RepriseImportResponse;
import com.africa.dinthialma_backend.contribution.dto.RepriseRequest;
import com.africa.dinthialma_backend.contribution.dto.RepriseResponse;
import com.africa.dinthialma_backend.contribution.service.interfaces.RepriseService;
import io.swagger.v3.oas.annotations.Operation;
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
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Reprise d'une tontine déjà commencée sur un cahier (B41, lot 1 : soldes de départ). */
@RestController
@RequestMapping("/v1/tontines/{tontineId}/reprise")
@RequiredArgsConstructor
@Tag(
    name = "Reprise d'une tontine commencée",
    description =
        "Le gestionnaire reporte le solde de départ de chaque membre, recopié du cahier (B41)")
@SecurityRequirement(name = "bearerAuth")
public class RepriseController {

  private final RepriseService repriseService;
  private final RequestHeaderParser headerParser;

  @GetMapping
  @Operation(
      summary = "Consulter la reprise",
      description =
          "🔒 Rôles : créateur de la tontine, SUPER_ADMIN (tous les soldes) ; membre de la"
              + " tontine (son solde et le total). `statut` : AUCUNE, OUVERTE ou FIGEE.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Reprise",
        content = @Content(schema = @Schema(implementation = RepriseResponse.class))),
    @ApiResponse(responseCode = "403", description = "Ni gestionnaire ni membre"),
    @ApiResponse(responseCode = "404", description = "Tontine introuvable")
  })
  public ResponseEntity<CustomResponse> lire(
      @PathVariable UUID tontineId, HttpServletRequest httpRequest) throws CustomException {
    String keycloakId = headerParser.extractKeycloakId(httpRequest);
    RepriseResponse response = repriseService.lire(keycloakId, tontineId);
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.REPRISE_SUCCESS,
            response));
  }

  @PutMapping
  @Operation(
      summary = "Enregistrer les soldes de départ",
      description =
          "🔒 Rôles : créateur de la tontine, SUPER_ADMIN. Événementielle non terminée"
              + " (`REPRISE_NON_AUTORISEE` sinon), reprise pas encore figée (`REPRISE_FIGEE`).\n\n"
              + "`dateDebutReelle` : début du cahier, avant la date de début de la tontine, sans"
              + " limite (`REPRISE_DATE_INVALIDE`). `soldes` : un par membre, en francs entiers ;"
              + " **remplace l'ensemble** (un membre absent perd son solde de départ). Chaque"
              + " changement est audité ; aucune notification à la saisie.\n\n"
              + "Les soldes sont des cotisations VALIDE d'origine REPRISE sur le tour de reprise"
              + " (n° 0, TERMINE, sans échéance) : ils comptent dans le solde, les récapitulatifs"
              + " et la distribution finale, sans rappel, ponctualité (`REPRISE`) ni retard.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Soldes enregistrés",
        content = @Content(schema = @Schema(implementation = RepriseResponse.class))),
    @ApiResponse(
        responseCode = "400",
        description =
            "`REPRISE_NON_AUTORISEE`, `REPRISE_FIGEE`, `REPRISE_DATE_INVALIDE`, membre en double"
                + " ou montant non entier"),
    @ApiResponse(
        responseCode = "409",
        description = "`REPRISE_DEJA_SAISIE` : cahier importé ligne par ligne (B41 lot 3)"),
    @ApiResponse(responseCode = "403", description = "Pas le gestionnaire"),
    @ApiResponse(responseCode = "404", description = "Tontine ou membre introuvable")
  })
  public ResponseEntity<CustomResponse> enregistrer(
      @PathVariable UUID tontineId,
      @RequestBody @Valid RepriseRequest request,
      HttpServletRequest httpRequest)
      throws CustomException {
    String keycloakId = headerParser.extractKeycloakId(httpRequest);
    RepriseResponse response = repriseService.enregistrer(keycloakId, tontineId, request);
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.REPRISE_UPDATED,
            response));
  }

  @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @Operation(
      summary = "Importer le cahier détaillé (CSV)",
      description =
          "🔒 Rôles : créateur de la tontine, SUPER_ADMIN. B41 lot 3. Fichier CSV (champ"
              + " `fichier`, 1 Mo et 10 000 lignes au plus) : une ligne par versement, en-tête"
              + " `telephone;date;montant;note` (note facultative ; séparateur `;`, `,` ou"
              + " tabulation ; UTF-8 ou Windows-1252). Dates `JJ/MM/AAAA` ou `AAAA-MM-JJ`,"
              + " antérieures au début de la tontine et pas dans le futur ; montants en francs"
              + " entiers (`1 000` accepté) ; membre reconnu par son numéro (avec indicatif, ou 9"
              + " chiffres s'il n'y a pas d'ambiguïté) ; un versement par membre et par jour.\n\n"
              + "**Tout ou rien** : une seule ligne rejetée et rien n'est écrit (400"
              + " `REPRISE_IMPORT_REJETE`, rapport ligne par ligne dans `data`). `?simulation=true`"
              + " renvoie le rapport sans rien écrire.\n\n"
              + "Chaque versement devient une cotisation VALIDE d'origine REPRISE sur le tour de"
              + " reprise, datée de son jour ; le début du cahier devient le plus ancien"
              + " versement. Aucune notification (elles partent au gel, une par membre).\n\n"
              + "Refusé si des soldes de départ ou un import existent déjà (409"
              + " `REPRISE_DEJA_SAISIE`, `data.mode`), si la reprise est figée (`REPRISE_FIGEE`)"
              + " ou hors événementielle (`REPRISE_NON_AUTORISEE`). Fichier inexploitable : 400"
              + " `REPRISE_FICHIER_INVALIDE`.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Rapport (simulation, ou import fait)",
        content = @Content(schema = @Schema(implementation = RepriseImportResponse.class))),
    @ApiResponse(
        responseCode = "400",
        description =
            "`REPRISE_IMPORT_REJETE` (rapport dans `data`), `REPRISE_FICHIER_INVALIDE`,"
                + " `REPRISE_FIGEE`, `REPRISE_NON_AUTORISEE`"),
    @ApiResponse(responseCode = "403", description = "Pas le gestionnaire"),
    @ApiResponse(responseCode = "404", description = "Tontine introuvable"),
    @ApiResponse(responseCode = "409", description = "`REPRISE_DEJA_SAISIE`"),
    @ApiResponse(responseCode = "413", description = "`FICHIER_TROP_VOLUMINEUX`")
  })
  public ResponseEntity<CustomResponse> importer(
      @PathVariable UUID tontineId,
      @RequestPart("fichier") MultipartFile fichier,
      @RequestParam(defaultValue = "false") boolean simulation,
      HttpServletRequest httpRequest)
      throws CustomException {
    String keycloakId = headerParser.extractKeycloakId(httpRequest);
    RepriseImportResponse response =
        repriseService.importer(keycloakId, tontineId, fichier, simulation);
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.REPRISE_IMPORT,
            response));
  }

  @DeleteMapping("/import")
  @Operation(
      summary = "Annuler l'import du cahier",
      description =
          "🔒 Rôles : créateur de la tontine, SUPER_ADMIN. B41 lot 3. Retire tous les versements"
              + " importés (audité), tant que la reprise n'est pas figée (`REPRISE_FIGEE`) ; un"
              + " nouvel import devient possible. Sans effet sans import.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Import annulé",
        content = @Content(schema = @Schema(implementation = RepriseResponse.class))),
    @ApiResponse(responseCode = "400", description = "`REPRISE_FIGEE`, `REPRISE_NON_AUTORISEE`"),
    @ApiResponse(responseCode = "403", description = "Pas le gestionnaire"),
    @ApiResponse(responseCode = "404", description = "Tontine introuvable")
  })
  public ResponseEntity<CustomResponse> annulerImport(
      @PathVariable UUID tontineId, HttpServletRequest httpRequest) throws CustomException {
    String keycloakId = headerParser.extractKeycloakId(httpRequest);
    RepriseResponse response = repriseService.annulerImport(keycloakId, tontineId);
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.REPRISE_IMPORT_ANNULE,
            response));
  }

  @PostMapping("/figer")
  @Operation(
      summary = "Figer la reprise",
      description =
          "🔒 Rôles : créateur de la tontine, SUPER_ADMIN. Les soldes de départ ne sont plus"
              + " modifiables ; chaque membre est prévenu de son solde (`SOLDE_DEPART`, in-app +"
              + " WhatsApp) pour pouvoir le contester. Sans effet si déjà figée. La reprise est"
              + " aussi figée automatiquement au premier retrait et à la distribution finale.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Reprise figée",
        content = @Content(schema = @Schema(implementation = RepriseResponse.class))),
    @ApiResponse(responseCode = "400", description = "Aucune reprise (`REPRISE_NON_AUTORISEE`)"),
    @ApiResponse(responseCode = "403", description = "Pas le gestionnaire"),
    @ApiResponse(responseCode = "404", description = "Tontine introuvable")
  })
  public ResponseEntity<CustomResponse> figer(
      @PathVariable UUID tontineId, HttpServletRequest httpRequest) throws CustomException {
    String keycloakId = headerParser.extractKeycloakId(httpRequest);
    RepriseResponse response = repriseService.figer(keycloakId, tontineId);
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.REPRISE_FIGEE,
            response));
  }
}
