package com.africa.dinthialma_backend.tontine.controller;

import com.africa.dinthialma_backend.common.constants.Constants;
import com.africa.dinthialma_backend.common.constants.ResponseMessageConstants;
import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.common.response.CustomResponse;
import com.africa.dinthialma_backend.common.util.RequestHeaderParser;
import com.africa.dinthialma_backend.paiement.dto.ChoisirMoyenRequest;
import com.africa.dinthialma_backend.tontine.dto.BeneficiaireHistoriqueResponse;
import com.africa.dinthialma_backend.tontine.dto.CloturerCycleRequest;
import com.africa.dinthialma_backend.tontine.dto.CycleResponse;
import com.africa.dinthialma_backend.tontine.dto.OpenCycleRequest;
import com.africa.dinthialma_backend.tontine.dto.RemiseApercuResponse;
import com.africa.dinthialma_backend.tontine.dto.SelectionnerBeneficiaireRequest;
import com.africa.dinthialma_backend.tontine.service.interfaces.CycleService;
import com.africa.dinthialma_backend.tontine.service.interfaces.RemiseService;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints de gestion des cycles d'une tontine.
 *
 * <p>Base path : {@code /v1/tontines/{tontineId}/cycles}
 *
 * <p>Accès :
 *
 * <ul>
 *   <li>Lecture → membres, créateur, SUPER_ADMIN
 *   <li>Ouverture / clôture → créateur, SUPER_ADMIN
 * </ul>
 */
@RestController
@RequestMapping("/v1/tontines/{tontineId}/cycles")
@RequiredArgsConstructor
@Tag(name = "Cycles", description = "Gestion des cycles de cotisation d'une tontine")
@SecurityRequirement(name = "bearerAuth")
public class CycleController {

  private final CycleService cycleService;
  private final RemiseService remiseService;
  private final RequestHeaderParser headerParser;

  // ─── Historique bénéficiaires ────────────────────────────────────────────

  @GetMapping("/beneficiaires")
  @Operation(
      summary = "Historique des bénéficiaires de jackpot",
      description =
          "🔒 Rôles : membres de la tontine, créateur, SUPER_ADMIN.\n\n"
              + "Retourne la liste des cycles **TERMINÉ** ayant un bénéficiaire désigné, triés par"
              + " numéro de cycle croissant. Chaque entrée contient le bénéficiaire et les montants"
              + " (jackpot brut, commissions, net).\n\n"
              + "Pagination : `?page=0&size=20&sort=numeroCycle,asc`")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Historique des bénéficiaires",
        content =
            @Content(schema = @Schema(implementation = BeneficiaireHistoriqueResponse.class))),
    @ApiResponse(responseCode = "401", description = "JWT manquant ou expiré"),
    @ApiResponse(responseCode = "403", description = "Accès interdit"),
    @ApiResponse(responseCode = "404", description = "Tontine introuvable"),
  })
  public ResponseEntity<CustomResponse> listBeneficiaires(
      @Parameter(description = "UUID de la tontine") @PathVariable UUID tontineId,
      @PageableDefault(size = 20, sort = "numeroCycle", direction = Sort.Direction.ASC)
          Pageable pageable,
      HttpServletRequest httpRequest)
      throws CustomException {

    String keycloakId = headerParser.extractKeycloakId(httpRequest);
    Page<BeneficiaireHistoriqueResponse> page =
        cycleService.listBeneficiaires(keycloakId, tontineId, pageable);

    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.BENEFICIAIRE_LIST_SUCCESS,
            page));
  }

  // ─── Liste ───────────────────────────────────────────────────────────────

  @GetMapping
  @Operation(
      summary = "Lister les cycles d'une tontine",
      description =
          "🔒 Rôles : membres de la tontine, créateur, SUPER_ADMIN.\n\n"
              + "Retourne tous les cycles triés par numéro croissant (1, 2, 3, ...).\n\n"
              + "Statuts possibles : EN_ATTENTE (généré mais pas encore démarré),"
              + " EN_COURS (actif), TERMINE (clôturé).\n\n"
              + "Pagination : `?page=0&size=20&sort=numeroCycle,asc`")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Page de cycles",
        content = @Content(schema = @Schema(implementation = CycleResponse.class))),
    @ApiResponse(responseCode = "401", description = "JWT manquant ou expiré"),
    @ApiResponse(responseCode = "403", description = "Accès interdit"),
    @ApiResponse(responseCode = "404", description = "Tontine introuvable"),
  })
  public ResponseEntity<CustomResponse> listCycles(
      @Parameter(
              description = "UUID de la tontine",
              example = "550e8400-e29b-41d4-a716-446655440000")
          @PathVariable
          UUID tontineId,
      @PageableDefault(size = 20, sort = "numeroCycle", direction = Sort.Direction.ASC)
          Pageable pageable,
      HttpServletRequest httpRequest)
      throws CustomException {

    String keycloakId = headerParser.extractKeycloakId(httpRequest);
    Page<CycleResponse> cycles = cycleService.listCycles(keycloakId, tontineId, pageable);

    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.CYCLE_LIST_SUCCESS,
            cycles));
  }

  // ─── Récupération ────────────────────────────────────────────────────────

  @GetMapping("/{cycleId}")
  @Operation(
      summary = "Récupérer un cycle",
      description =
          "🔒 Rôles : membres de la tontine, créateur, SUPER_ADMIN.\n\n"
              + "Retourne le détail complet d'un cycle : dates, statut, bénéficiaire,"
              + " montant jackpot brut, commissions et montant net (renseignés à la clôture).")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Détail du cycle",
        content = @Content(schema = @Schema(implementation = CycleResponse.class))),
    @ApiResponse(responseCode = "401", description = "JWT manquant ou expiré"),
    @ApiResponse(responseCode = "403", description = "Accès interdit"),
    @ApiResponse(responseCode = "404", description = "Tontine ou cycle introuvable"),
  })
  public ResponseEntity<CustomResponse> getCycle(
      @Parameter(
              description = "UUID de la tontine",
              example = "550e8400-e29b-41d4-a716-446655440000")
          @PathVariable
          UUID tontineId,
      @Parameter(description = "UUID du cycle", example = "660e8400-e29b-41d4-a716-446655440000")
          @PathVariable
          UUID cycleId,
      HttpServletRequest httpRequest)
      throws CustomException {

    String keycloakId = headerParser.extractKeycloakId(httpRequest);
    CycleResponse response = cycleService.getCycle(keycloakId, tontineId, cycleId);

    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.CYCLE_GET_SUCCESS,
            response));
  }

  // ─── Ouverture manuelle ──────────────────────────────────────────────────

  @GetMapping("/proposition")
  @Operation(
      summary = "Proposer le prochain tour (mode MANUEL)",
      description =
          "🔒 Rôles : créateur de la tontine, SUPER_ADMIN. Aucun effet en base.\n\n"
              + "Date de fin et échéances du tour calculées selon le rythme et le nombre de"
              + " cotisations par tour (B26/B32), à partir de `dateDebut` (défaut : aujourd'hui)."
              + " Le gestionnaire garde cette date ou en choisit une autre à l'ouverture.")
  public ResponseEntity<CustomResponse> proposerTour(
      @PathVariable UUID tontineId,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate dateDebut,
      HttpServletRequest httpRequest)
      throws CustomException {
    String keycloakId = headerParser.extractKeycloakId(httpRequest);
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.CYCLE_PROPOSITION_SUCCESS,
            cycleService.proposerTour(keycloakId, tontineId, dateDebut)));
  }

  @PostMapping
  @Operation(
      summary = "Ouvrir un cycle manuellement",
      description =
          "🔒 Rôles : créateur de la tontine, SUPER_ADMIN.\n\n"
              + "**Mode MANUEL uniquement.** Crée et ouvre un nouveau cycle avec les dates"
              + " spécifiées (`dateDebut`, `dateFin`).\n\n"
              + "Conditions : tontine ACTIVE, dateDebut ≤ dateFin ; ouverture `A_LA_REMISE` :"
              + " aucun autre cycle EN_COURS ; `A_LA_DATE` (B33) : les tours précédents peuvent"
              + " rester ouverts, mais `dateDebut` doit suivre la fin du dernier tour EN_COURS"
              + " (sinon `CYCLE_ALREADY_IN_PROGRESS`).\n\n"
              + "Les membres ACTIFS reçoivent une notification `CYCLE_OUVERT`. Les gagnants ne"
              + " sont pas choisis ici : ils sont désignés après la clôture via"
              + " `PATCH /{cycleId}/beneficiaire` (ordre MANUEL).")
  @ApiResponses({
    @ApiResponse(
        responseCode = "201",
        description = "Cycle ouvert",
        content = @Content(schema = @Schema(implementation = CycleResponse.class))),
    @ApiResponse(
        responseCode = "400",
        description =
            "Mode pas MANUEL, tontine pas ACTIVE, ou `CYCLE_ALREADY_IN_PROGRESS` (cycle déjà"
                + " EN_COURS en A_LA_REMISE, période chevauchante en A_LA_DATE)"),
    @ApiResponse(responseCode = "401", description = "JWT manquant ou expiré"),
    @ApiResponse(responseCode = "403", description = "Accès interdit"),
    @ApiResponse(responseCode = "404", description = "Tontine ou bénéficiaire introuvable"),
  })
  public ResponseEntity<CustomResponse> openCycle(
      @Parameter(
              description = "UUID de la tontine",
              example = "550e8400-e29b-41d4-a716-446655440000")
          @PathVariable
          UUID tontineId,
      @RequestBody @Valid OpenCycleRequest request,
      HttpServletRequest httpRequest)
      throws CustomException {

    String keycloakId = headerParser.extractKeycloakId(httpRequest);
    CycleResponse response = cycleService.openCycle(keycloakId, tontineId, request);

    return ResponseEntity.status(HttpStatus.CREATED)
        .body(
            new CustomResponse(
                Constants.Message.SUCCESS_BODY,
                Constants.Status.CREATED,
                ResponseMessageConstants.CYCLE_OPENED,
                response));
  }

  // ─── Aperçu de la remise ─────────────────────────────────────────────────

  @GetMapping("/{cycleId}/remise/apercu")
  @Operation(
      summary = "Aperçu avant la remise du jackpot (B33)",
      description =
          "🔒 Rôles : créateur de la tontine, SUPER_ADMIN. Tour EN_COURS d'une tontine rotative."
              + " Aucun effet en base.\n\n"
              + "Renvoie le jackpot prévu, le collecté, le manquant, les retardataires et, pour"
              + " chaque option de remise (`ATTENDRE`, `DISPONIBLE`, `AVANCE_COMMISSION`,"
              + " `AVANCE_GESTIONNAIRE`, `CAISSE`), si elle est possible et ce qu'elle donne :"
              + " montant remis, commission perçue, avance du gestionnaire, reste à recevoir."
              + " L'option choisie se passe ensuite à `PUT /{cycleId}/cloturer`.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Aperçu calculé",
        content = @Content(schema = @Schema(implementation = RemiseApercuResponse.class))),
    @ApiResponse(responseCode = "400", description = "Tour pas EN_COURS ou tontine non rotative"),
    @ApiResponse(responseCode = "403", description = "Accès interdit"),
    @ApiResponse(responseCode = "404", description = "Tontine ou cycle introuvable"),
  })
  public ResponseEntity<CustomResponse> apercuRemise(
      @PathVariable UUID tontineId, @PathVariable UUID cycleId, HttpServletRequest httpRequest)
      throws CustomException {
    String keycloakId = headerParser.extractKeycloakId(httpRequest);
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.REMISE_APERCU_SUCCESS,
            remiseService.apercu(keycloakId, tontineId, cycleId)));
  }

  // ─── Clôture ─────────────────────────────────────────────────────────────

  @PutMapping("/{cycleId}/cloturer")
  @Operation(
      summary = "Clôturer un cycle",
      description =
          "🔒 Rôles : créateur de la tontine, SUPER_ADMIN.\n\n"
              + "Passe le cycle **EN_COURS → TERMINÉ** avec le traitement automatique suivant :\n\n"
              + "1. Calcul du jackpot brut = somme des cotisations **VALIDÉES** du cycle\n"
              + "2. Calcul des commissions actives (POURCENTAGE_JACKPOT, FRAIS_FIXES_PAR_CYCLE)\n"
              + "3. Stockage de montantJackpot, montantCommission, montantNet\n"
              + "4. Cotisations **EN_ATTENTE** restantes → marquées **EN_RETARD**\n"
              + "5. En mode AUTOMATIQUE : le cycle suivant (EN_ATTENTE) passe **EN_COURS** et un"
              + " SMS est envoyé au bénéficiaire suivant\n\n"
              + "**Option de remise (B33)** : corps facultatif `modeRemise`, sinon le réglage de"
              + " la tontine. `ATTENDRE` avec un jackpot incomplet → 409"
              + " `REMISE_JACKPOT_INCOMPLETE` ; `CAISSE`, ou `AVANCE_COMMISSION` quand la"
              + " commission ne couvre pas le manque → 400 `MODE_REMISE_INDISPONIBLE`.\n\n"
              + "**Garde-fou de date (B45, heure de Dakar)** : tour dont la `dateDebut` n'est pas"
              + " atteinte → 400 `TOUR_NON_COMMENCE`, sauf en rotative quand tous les membres"
              + " actifs ont déjà payé toutes les échéances du tour (remise anticipée). Une"
              + " rotative commencée se clôture toujours avant son échéance. Événementielle : le"
              + " dernier sous-cycle (distribution finale, irréversible) ne se clôture pas avant"
              + " sa `dateFin` → 400 `CLOTURE_FINALE_PREMATUREE` ; fin anticipée par"
              + " `PUT /v1/tontines/{id}/cloturer` avec `forcer`.\n\n"
              + "**Distribution finale (B43)** : chaque membre ayant des cotisations VALIDÉES"
              + " reçoit sa part, quel que soit son statut (SORTI, SUSPENDU, retiré).")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Cycle clôturé avec jackpot calculé",
        content = @Content(schema = @Schema(implementation = CycleResponse.class))),
    @ApiResponse(
        responseCode = "400",
        description =
            "Cycle pas EN_COURS, `TOUR_NON_COMMENCE`, `CLOTURE_FINALE_PREMATUREE`,"
                + " `MODE_REMISE_INDISPONIBLE`"),
    @ApiResponse(responseCode = "401", description = "JWT manquant ou expiré"),
    @ApiResponse(responseCode = "403", description = "Accès interdit"),
    @ApiResponse(responseCode = "404", description = "Tontine ou cycle introuvable"),
  })
  public ResponseEntity<CustomResponse> closeCycle(
      @Parameter(
              description = "UUID de la tontine",
              example = "550e8400-e29b-41d4-a716-446655440000")
          @PathVariable
          UUID tontineId,
      @Parameter(
              description = "UUID du cycle à clôturer",
              example = "660e8400-e29b-41d4-a716-446655440000")
          @PathVariable
          UUID cycleId,
      @RequestBody(required = false) @Valid CloturerCycleRequest request,
      HttpServletRequest httpRequest)
      throws CustomException {

    String keycloakId = headerParser.extractKeycloakId(httpRequest);
    CycleResponse response = cycleService.closeCycle(keycloakId, tontineId, cycleId, request);

    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.CYCLE_CLOSED,
            response));
  }

  @PatchMapping("/{cycleId}/gagnants/{membreId}/moyen-remise")
  @Operation(
      summary = "Changer le moyen de réception d'un gagnant",
      description =
          "🔒 Rôles : créateur de la tontine, SUPER_ADMIN. Après la remise, à la demande du"
              + " membre : frais recalculés sur le montant reçu (compléments compris) et somme"
              + " versée mise à jour (B57). Moyen non proposé → 400 `MOYEN_REMISE_NON_ACCEPTE` ;"
              + " membre qui n'est pas gagnant du tour → 404. Réponse : le tour relu, gagnants"
              + " compris (`moyenRemise`, `fraisRemise`, `montantVerse`).")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Tour relu (`data`)",
        content = @Content(schema = @Schema(implementation = CycleResponse.class))),
    @ApiResponse(
        responseCode = "400",
        description = "MOYEN_REMISE_NON_ACCEPTE (data.moyensAcceptes)"),
  })
  public ResponseEntity<CustomResponse> changerMoyenRemise(
      @PathVariable UUID tontineId,
      @PathVariable UUID cycleId,
      @PathVariable UUID membreId,
      @RequestBody @Valid ChoisirMoyenRequest request,
      HttpServletRequest httpRequest)
      throws CustomException {
    CycleResponse response =
        cycleService.changerMoyenRemise(
            headerParser.extractKeycloakId(httpRequest),
            tontineId,
            cycleId,
            membreId,
            request.getMoyen());
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.MOYEN_REMISE_UPDATED,
            response));
  }

  // ─── Sélection bénéficiaire jackpot ──────────────────────────────────────

  @PatchMapping("/{cycleId}/beneficiaire")
  @Operation(
      summary = "Désigner les gagnants du jackpot (mode MANUEL)",
      description =
          "🔒 Rôles : créateur de la tontine, SUPER_ADMIN.\n\n"
              + "Disponible uniquement sur une tontine avec **ordreBeneficiaire = MANUEL**"
              + " et un cycle **TERMINÉ** sans gagnants.\n\n"
              + "- `membreIds` fourni → désignation manuelle (liste de 1 à N membres)\n"
              + "- `membreIds` absent ou vide → sélection **aléatoire** du bon nombre de membres\n\n"
              + "N = `nombreGagnants` de la tontine. Le jackpot est divisé équitablement."
              + " Chaque gagnant est marqué `aRecuJackpot=true` et reçoit une notification WhatsApp.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Bénéficiaire désigné, cycle mis à jour",
        content = @Content(schema = @Schema(implementation = CycleResponse.class))),
    @ApiResponse(
        responseCode = "400",
        description =
            "Cycle pas TERMINE, mode pas MANUEL, bénéficiaire déjà désigné, ou aucun membre éligible"),
    @ApiResponse(responseCode = "401", description = "JWT manquant ou expiré"),
    @ApiResponse(responseCode = "403", description = "Accès interdit"),
    @ApiResponse(responseCode = "404", description = "Tontine, cycle ou membre introuvable"),
  })
  public ResponseEntity<CustomResponse> selectionnerBeneficiaire(
      @Parameter(description = "UUID de la tontine") @PathVariable UUID tontineId,
      @Parameter(description = "UUID du cycle TERMINE") @PathVariable UUID cycleId,
      @RequestBody SelectionnerBeneficiaireRequest request,
      HttpServletRequest httpRequest)
      throws CustomException {

    String keycloakId = headerParser.extractKeycloakId(httpRequest);
    CycleResponse response =
        cycleService.selectionnerBeneficiaire(keycloakId, tontineId, cycleId, request);

    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            "Bénéficiaire du jackpot désigné avec succès",
            response));
  }
}
