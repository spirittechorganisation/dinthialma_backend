package com.africa.dinthialma_backend.tontine.controller;

import com.africa.dinthialma_backend.common.constants.Constants;
import com.africa.dinthialma_backend.common.constants.ResponseMessageConstants;
import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.common.response.CustomResponse;
import com.africa.dinthialma_backend.common.util.RequestHeaderParser;
import com.africa.dinthialma_backend.paiement.dto.ChoisirMoyenRequest;
import com.africa.dinthialma_backend.tontine.codeList.RoleFiltreTontine;
import com.africa.dinthialma_backend.tontine.codeList.TontineStatut;
import com.africa.dinthialma_backend.tontine.dto.ChangerOrdreBeneficiaireRequest;
import com.africa.dinthialma_backend.tontine.dto.ClotureEnSuspensResponse;
import com.africa.dinthialma_backend.tontine.dto.CloturerTontineRequest;
import com.africa.dinthialma_backend.tontine.dto.CreateTontineRequest;
import com.africa.dinthialma_backend.tontine.dto.DistributionFinaleResponse;
import com.africa.dinthialma_backend.tontine.dto.ModifierEcheanceRequest;
import com.africa.dinthialma_backend.tontine.dto.ModifierReglagesRequest;
import com.africa.dinthialma_backend.tontine.dto.SimulationCalendrierRequest;
import com.africa.dinthialma_backend.tontine.dto.SimulationCalendrierResponse;
import com.africa.dinthialma_backend.tontine.dto.TontineResponse;
import com.africa.dinthialma_backend.tontine.dto.UpdateTontineRequest;
import com.africa.dinthialma_backend.tontine.service.interfaces.CalendrierService;
import com.africa.dinthialma_backend.tontine.service.interfaces.ClotureTontineService;
import com.africa.dinthialma_backend.tontine.service.interfaces.DistributionService;
import com.africa.dinthialma_backend.tontine.service.interfaces.EcheanceService;
import com.africa.dinthialma_backend.tontine.service.interfaces.TontineService;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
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
 * Endpoints de gestion des tontines.
 *
 * <p>Accès :
 *
 * <ul>
 *   <li>Création → tout utilisateur authentifié (devient ADMIN de sa tontine)
 *   <li>Lecture → membre de la tontine, créateur, SUPER_ADMIN
 *   <li>Modification / suppression / activation → créateur ou SUPER_ADMIN
 * </ul>
 */
@RestController
@RequestMapping("/v1/tontines")
@RequiredArgsConstructor
@Tag(name = "Tontines", description = "Gestion des groupes de tontine (CRUD + cycle de vie)")
@SecurityRequirement(name = "bearerAuth")
public class TontineController {

  private final TontineService tontineService;
  private final CalendrierService calendrierService;
  private final EcheanceService echeanceService;
  private final ClotureTontineService clotureService;
  private final DistributionService distributionService;
  private final RequestHeaderParser headerParser;

  // ─── Création ────────────────────────────────────────────────────────────

  @PostMapping
  @Operation(
      summary = "Créer une tontine",
      description =
          "🔒 Rôles : tout utilisateur authentifié.\n\n"
              + "L'appelant devient automatiquement l'administrateur de la tontine et reçoit le"
              + " rôle DINTHIALMA_ADMIN. La tontine est créée en statut **BROUILLON**.\n\n"
              + "**Types disponibles :**\n\n"
              + "- `ROTATIVE` *(défaut)* – jackpot tournant. Champs obligatoires supplémentaires :"
              + " `ordreBeneficiaire`, `nombreMembres` (≥2), `modeCycle`, `montant`.\n"
              + "- `EVENEMENTIELLE` – épargne vers un événement (Tabaski, Korité…). Champs"
              + " obligatoires supplémentaires : `dateEcheance` (> `dateDebut`), `montant` si"
              + " `montantLibre=false`. Champ optionnel : `nomEvenement`, `montantMinimum`.\n\n"
              + "`dateDebut` : aujourd'hui ou future, heure de Dakar (B46), sinon 400"
              + " `DATE_DEBUT_PASSEE`.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "201",
        description = "Tontine créée en statut BROUILLON",
        content = @Content(schema = @Schema(implementation = TontineResponse.class))),
    @ApiResponse(
        responseCode = "400",
        description = "Données invalides (validation), `DATE_DEBUT_PASSEE`"),
    @ApiResponse(responseCode = "401", description = "JWT manquant ou expiré"),
  })
  public ResponseEntity<CustomResponse> createTontine(
      @RequestBody @Valid CreateTontineRequest request, HttpServletRequest httpRequest)
      throws CustomException {

    String keycloakId = headerParser.extractKeycloakId(httpRequest);
    TontineResponse response = tontineService.createTontine(keycloakId, request);

    return ResponseEntity.status(HttpStatus.CREATED)
        .body(
            new CustomResponse(
                Constants.Message.SUCCESS_BODY,
                Constants.Status.CREATED,
                ResponseMessageConstants.TONTINE_CREATE_SUCCESS,
                response));
  }

  // ─── Simulation du calendrier (B26) ──────────────────────────────────────

  @GetMapping("/simulation")
  @Operation(
      summary = "Simuler le calendrier des tours",
      description =
          "🔒 Rôles : tout utilisateur authentifié. Aucun effet en base.\n\n"
              + "Calcule les échéances avec les mêmes règles que l'activation (B26), pour l'écran"
              + " de création : `rythmeIntervalle` + `rythmeUnite` (ou `frequence`),"
              + " `jourEcheance`, `heureEcheance`, `dateDebut` ; ROTATIVE : `nombreMembres`"
              + " (+ `nombreGagnants`) ; EVENEMENTIELLE : `dateEcheance`. 400 échéances listées au"
              + " plus.\n\n"
              + "Erreurs : `RYTHME_INVALIDE`, `JOUR_ECHEANCE_INVALIDE`, `HEURE_ECHEANCE_INVALIDE`.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Calendrier simulé",
        content = @Content(schema = @Schema(implementation = SimulationCalendrierResponse.class))),
    @ApiResponse(responseCode = "400", description = "Rythme ou paramètres invalides"),
    @ApiResponse(responseCode = "401", description = "JWT manquant ou expiré"),
  })
  public ResponseEntity<CustomResponse> simulerCalendrier(
      @ParameterObject @Valid SimulationCalendrierRequest request) throws CustomException {
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.TONTINE_SIMULATION_SUCCESS,
            calendrierService.simuler(request)));
  }

  // ─── Liste ───────────────────────────────────────────────────────────────

  @GetMapping
  @Operation(
      summary = "Lister les tontines",
      description =
          "🔒 Rôles : tout utilisateur authentifié.\n\n"
              + "- **SUPER_ADMIN** : voit toutes les tontines de la plateforme.\n"
              + "- **Autres** : voit uniquement les tontines dont il est créateur + celles où il"
              + " est cotisant.\n\n"
              + "Chaque tontine indique la relation de l'appelant : `monRole`"
              + " (GESTIONNAIRE / MEMBRE / GESTIONNAIRE_ET_MEMBRE / LECTURE), `monMembreId` et"
              + " `monStatutMembre`.\n\n"
              + "Filtres optionnels :\n"
              + "- `role=GERE|COTISE` (s'applique aussi au SUPER_ADMIN, qui ne voit alors que ses"
              + " propres tontines)\n"
              + "- `statut` (BROUILLON, ACTIVE, SUSPENDUE, TERMINEE)\n"
              + "- `q` : nom de la tontine ou de l'événement, insensible à la casse\n\n"
              + "Pagination : `?page=0&size=20&sort=createdAt,desc`")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Page de tontines",
        content = @Content(schema = @Schema(implementation = TontineResponse.class))),
    @ApiResponse(responseCode = "401", description = "JWT manquant ou expiré"),
  })
  public ResponseEntity<CustomResponse> listTontines(
      @Parameter(description = "GERE = tontines créées par moi ; COTISE = tontines où je cotise")
          @RequestParam(required = false)
          RoleFiltreTontine role,
      @Parameter(description = "Filtre par statut (BROUILLON, ACTIVE, SUSPENDUE, TERMINEE)")
          @RequestParam(required = false)
          TontineStatut statut,
      @Parameter(description = "Recherche sur le nom de la tontine ou de l'événement")
          @RequestParam(required = false)
          String q,
      @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
          Pageable pageable,
      HttpServletRequest httpRequest)
      throws CustomException {

    String keycloakId = headerParser.extractKeycloakId(httpRequest);
    Page<TontineResponse> tontines =
        tontineService.listTontines(keycloakId, role, statut, q, pageable);

    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.TONTINE_LIST_SUCCESS,
            tontines));
  }

  // ─── Récupération ────────────────────────────────────────────────────────

  @GetMapping("/{id}")
  @Operation(
      summary = "Récupérer une tontine",
      description =
          "🔒 Rôles : créateur de la tontine, membres de la tontine, SUPER_ADMIN.\n\n"
              + "Retourne le détail complet de la tontine avec les informations du créateur et la"
              + " relation de l'appelant (`monRole`, `monMembreId`, `monStatutMembre`).")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Détail de la tontine",
        content = @Content(schema = @Schema(implementation = TontineResponse.class))),
    @ApiResponse(responseCode = "401", description = "JWT manquant ou expiré"),
    @ApiResponse(
        responseCode = "403",
        description = "Accès interdit – pas créateur ni membre ni SUPER_ADMIN"),
    @ApiResponse(responseCode = "404", description = "Tontine introuvable"),
  })
  public ResponseEntity<CustomResponse> getTontine(
      @Parameter(
              description = "UUID de la tontine",
              example = "550e8400-e29b-41d4-a716-446655440000")
          @PathVariable
          UUID id,
      HttpServletRequest httpRequest)
      throws CustomException {

    String keycloakId = headerParser.extractKeycloakId(httpRequest);
    TontineResponse response = tontineService.getTontine(keycloakId, id);

    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.TONTINE_GET_SUCCESS,
            response));
  }

  @GetMapping("/{id}/distribution")
  @Operation(
      summary = "Relire la répartition finale (événementielle)",
      description =
          "🔒 Rôles : créateur de la tontine, SUPER_ADMIN (toutes les lignes) ; membre de la"
              + " tontine (sa ligne seulement).\n\n"
              + "Répartition enregistrée à la distribution finale (clôture du dernier sous-cycle,"
              + " ou clôture forcée de la tontine) : par membre `montantCotise`,"
              + " `montantCommission`, `montantNet` et statut actuel du membre ; totaux de toute"
              + " la tontine et date de distribution, quel que soit l'appelant (B51).")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Répartition finale",
        content = @Content(schema = @Schema(implementation = DistributionFinaleResponse.class))),
    @ApiResponse(responseCode = "400", description = "Tontine non événementielle"),
    @ApiResponse(responseCode = "401", description = "JWT manquant ou expiré"),
    @ApiResponse(
        responseCode = "403",
        description = "Accès interdit – pas créateur ni membre ni SUPER_ADMIN"),
    @ApiResponse(
        responseCode = "404",
        description =
            "Tontine introuvable, ou `DISTRIBUTION_NON_FAITE` : distribution finale pas encore"
                + " faite"),
  })
  public ResponseEntity<CustomResponse> getDistribution(
      @Parameter(
              description = "UUID de la tontine",
              example = "550e8400-e29b-41d4-a716-446655440000")
          @PathVariable
          UUID id,
      HttpServletRequest httpRequest)
      throws CustomException {
    String keycloakId = headerParser.extractKeycloakId(httpRequest);
    DistributionFinaleResponse response = distributionService.lire(keycloakId, id);
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.DISTRIBUTION_SUCCESS,
            response));
  }

  @PatchMapping("/{id}/distribution/{membreId}/moyen-remise")
  @Operation(
      summary = "Changer le moyen de réception d'un membre à la répartition finale",
      description =
          "🔒 Rôles : créateur de la tontine, SUPER_ADMIN. Après la distribution finale, à la"
              + " demande du membre : frais de l'opérateur recalculés sur sa part nette et somme"
              + " versée mise à jour (B57). Moyen non proposé → 400 `MOYEN_REMISE_NON_ACCEPTE` ;"
              + " membre sans part → 404 ; distribution pas faite → 404"
              + " `DISTRIBUTION_NON_FAITE`. Réponse : la répartition relue.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Répartition relue (`data`)",
        content = @Content(schema = @Schema(implementation = DistributionFinaleResponse.class))),
    @ApiResponse(
        responseCode = "400",
        description = "MOYEN_REMISE_NON_ACCEPTE (data.moyensAcceptes)"),
  })
  public ResponseEntity<CustomResponse> changerMoyenRemiseDistribution(
      @PathVariable UUID id,
      @PathVariable UUID membreId,
      @RequestBody @Valid ChoisirMoyenRequest request,
      HttpServletRequest httpRequest)
      throws CustomException {
    DistributionFinaleResponse response =
        distributionService.changerMoyenRemise(
            headerParser.extractKeycloakId(httpRequest), id, membreId, request.getMoyen());
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.MOYEN_REMISE_UPDATED,
            response));
  }

  // ─── Mise à jour ─────────────────────────────────────────────────────────

  @PutMapping("/{id}")
  @Operation(
      summary = "Mettre à jour une tontine",
      description =
          "🔒 Rôles : créateur de la tontine, SUPER_ADMIN.\n\n"
              + "Modification autorisée **uniquement si la tontine est en statut BROUILLON**."
              + " Les champs null dans la requête ne sont pas modifiés. Une `dateDebut` passée"
              + " (heure de Dakar) → 400 `DATE_DEBUT_PASSEE` (B46).")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Tontine mise à jour",
        content = @Content(schema = @Schema(implementation = TontineResponse.class))),
    @ApiResponse(
        responseCode = "400",
        description = "Données invalides, tontine pas en BROUILLON, `DATE_DEBUT_PASSEE`"),
    @ApiResponse(responseCode = "401", description = "JWT manquant ou expiré"),
    @ApiResponse(
        responseCode = "403",
        description = "Accès interdit – pas le créateur ni SUPER_ADMIN"),
    @ApiResponse(responseCode = "404", description = "Tontine introuvable"),
  })
  public ResponseEntity<CustomResponse> updateTontine(
      @Parameter(
              description = "UUID de la tontine",
              example = "550e8400-e29b-41d4-a716-446655440000")
          @PathVariable
          UUID id,
      @RequestBody @Valid UpdateTontineRequest request,
      HttpServletRequest httpRequest)
      throws CustomException {

    String keycloakId = headerParser.extractKeycloakId(httpRequest);
    TontineResponse response = tontineService.updateTontine(keycloakId, id, request);

    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.TONTINE_UPDATE_SUCCESS,
            response));
  }

  // ─── Suppression ─────────────────────────────────────────────────────────

  @DeleteMapping("/{id}")
  @Operation(
      summary = "Supprimer une tontine (soft delete)",
      description =
          "🔒 Rôles : créateur de la tontine, SUPER_ADMIN.\n\n"
              + "Suppression logique (deletedAt renseigné) – la tontine disparaît des listes mais"
              + " les données restent en base. Autorisé **uniquement en statut BROUILLON**.")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Tontine supprimée"),
    @ApiResponse(responseCode = "400", description = "Tontine pas en statut BROUILLON"),
    @ApiResponse(responseCode = "401", description = "JWT manquant ou expiré"),
    @ApiResponse(responseCode = "403", description = "Accès interdit"),
    @ApiResponse(responseCode = "404", description = "Tontine introuvable"),
  })
  public ResponseEntity<CustomResponse> deleteTontine(
      @Parameter(
              description = "UUID de la tontine",
              example = "550e8400-e29b-41d4-a716-446655440000")
          @PathVariable
          UUID id,
      HttpServletRequest httpRequest)
      throws CustomException {

    String keycloakId = headerParser.extractKeycloakId(httpRequest);
    tontineService.deleteTontine(keycloakId, id);

    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.TONTINE_DELETE_SUCCESS,
            null));
  }

  // ─── Activation ──────────────────────────────────────────────────────────

  @PutMapping("/{id}/activer")
  @Operation(
      summary = "Activer une tontine",
      description =
          "🔒 Rôles : créateur de la tontine, SUPER_ADMIN.\n\n"
              + "Passe la tontine de **BROUILLON** (ou SUSPENDUE) à **ACTIVE**.\n\n"
              + "**ROTATIVE – Mode AUTOMATIQUE** : génère immédiatement tous les cycles"
              + " (N membres → N cycles), le premier passe EN_COURS.\n\n"
              + "**ROTATIVE – Mode MANUEL** : active la tontine sans générer de cycles."
              + " Ouvrir les cycles via `POST .../cycles`.\n\n"
              + "**EVENEMENTIELLE** : génère automatiquement tous les sous-cycles de"
              + " `dateDebut` à `dateEcheance` selon la `frequence` (JOURNALIERE, HEBDOMADAIRE,"
              + " BIMENSUEL, MENSUEL, TRIMESTRIEL). Le dernier sous-cycle se termine exactement"
              + " sur `dateEcheance`.\n\n"
              + "**Date de début passée (B46)** : quand l'activation génère les tours (événementielle"
              + " ou rotative AUTOMATIQUE) et que `dateDebut` est passée depuis la création → 400"
              + " `DATE_DEBUT_PASSEE` : modifier la date (`PUT /{id}`) puis réactiver. Aucun"
              + " décalage automatique.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Tontine activée",
        content = @Content(schema = @Schema(implementation = TontineResponse.class))),
    @ApiResponse(
        responseCode = "400",
        description = "Tontine déjà ACTIVE ou TERMINEE, `DATE_DEBUT_PASSEE`"),
    @ApiResponse(responseCode = "401", description = "JWT manquant ou expiré"),
    @ApiResponse(responseCode = "403", description = "Accès interdit"),
    @ApiResponse(responseCode = "404", description = "Tontine introuvable"),
  })
  public ResponseEntity<CustomResponse> activateTontine(
      @Parameter(
              description = "UUID de la tontine",
              example = "550e8400-e29b-41d4-a716-446655440000")
          @PathVariable
          UUID id,
      HttpServletRequest httpRequest)
      throws CustomException {

    String keycloakId = headerParser.extractKeycloakId(httpRequest);
    TontineResponse response = tontineService.activateTontine(keycloakId, id);

    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.TONTINE_ACTIVATED,
            response));
  }

  // ─── Suspension ──────────────────────────────────────────────────────────

  @PutMapping("/{id}/suspendre")
  @Operation(
      summary = "Suspendre une tontine",
      description =
          "🔒 Rôles : créateur de la tontine, SUPER_ADMIN.\n\n"
              + "Passe la tontine de **ACTIVE** à **SUSPENDUE**. Les cycles et cotisations existants"
              + " sont conservés. La tontine peut être réactivée via `PUT /{id}/activer`.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Tontine suspendue",
        content = @Content(schema = @Schema(implementation = TontineResponse.class))),
    @ApiResponse(responseCode = "400", description = "Tontine pas en statut ACTIVE"),
    @ApiResponse(responseCode = "401", description = "JWT manquant ou expiré"),
    @ApiResponse(responseCode = "403", description = "Accès interdit"),
    @ApiResponse(responseCode = "404", description = "Tontine introuvable"),
  })
  public ResponseEntity<CustomResponse> suspendTontine(
      @Parameter(
              description = "UUID de la tontine",
              example = "550e8400-e29b-41d4-a716-446655440000")
          @PathVariable
          UUID id,
      HttpServletRequest httpRequest)
      throws CustomException {

    String keycloakId = headerParser.extractKeycloakId(httpRequest);
    TontineResponse response = tontineService.suspendTontine(keycloakId, id);

    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.TONTINE_SUSPENDED,
            response));
  }

  // ─── Clôture ─────────────────────────────────────────────────────────────

  @PutMapping("/{id}/cloturer")
  @Operation(
      summary = "Clôturer une tontine",
      description =
          "🔒 Rôles : créateur de la tontine, SUPER_ADMIN.\n\n"
              + "Passe la tontine **ACTIVE** ou **SUSPENDUE** à **TERMINEE** (irréversible).\n\n"
              + "S'il reste des tours non remis, des gagnants à désigner, des retards, des"
              + " compléments ou des paiements à valider : 409 `TONTINE_CLOTURE_A_CONFIRMER` avec"
              + " le détail dans `data` ; renvoyer la demande avec `forcer: true` pour confirmer."
              + "\n\n**Effets** : événementielle arrêtée avant son terme → distribution finale"
              + " immédiate sur les cotisations validées (sous-cycles à venir retirés) ; demandes"
              + " d'adhésion en attente refusées et priorités de jackpot actives annulées ;"
              + " membres actifs notifiés (`TONTINE_CLOTUREE`).\n\n"
              + "**Après la clôture** : un tour déjà commencé se remet encore et les retards"
              + " s'encaissent toujours (suivi), mais plus aucun tour ne s'ouvre.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Tontine clôturée",
        content = @Content(schema = @Schema(implementation = TontineResponse.class))),
    @ApiResponse(
        responseCode = "400",
        description = "`TONTINE_NON_CLOTURABLE` : tontine en BROUILLON ou déjà TERMINEE"),
    @ApiResponse(responseCode = "401", description = "JWT manquant ou expiré"),
    @ApiResponse(responseCode = "403", description = "Accès interdit"),
    @ApiResponse(responseCode = "404", description = "Tontine introuvable"),
    @ApiResponse(
        responseCode = "409",
        description = "`TONTINE_CLOTURE_A_CONFIRMER` : points en suspens dans `data`",
        content = @Content(schema = @Schema(implementation = ClotureEnSuspensResponse.class))),
  })
  public ResponseEntity<CustomResponse> cloturerTontine(
      @Parameter(
              description = "UUID de la tontine",
              example = "550e8400-e29b-41d4-a716-446655440000")
          @PathVariable
          UUID id,
      @RequestBody(required = false) @Valid CloturerTontineRequest request,
      HttpServletRequest httpRequest)
      throws CustomException {

    String keycloakId = headerParser.extractKeycloakId(httpRequest);
    TontineResponse response = clotureService.cloturer(keycloakId, id, request);

    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.TONTINE_CLOTUREE,
            response));
  }

  @PatchMapping("/{id}/ordre-beneficiaire")
  @Operation(
      summary = "Changer l'ordre des bénéficiaires (y compris en cours de tontine)",
      description =
          "🔒 Rôles : créateur de la tontine, SUPER_ADMIN. Tontine ROTATIVE BROUILLON, ACTIVE ou"
              + " SUSPENDUE. Effet à la prochaine clôture de tour ; les gagnants déjà désignés ne"
              + " changent pas. Vers ROTATION ou ALEATOIRE : refusé (409 `DESIGNATION_EN_ATTENTE`)"
              + " tant qu'un tour clôturé attend ses gagnants. Membres actifs notifiés"
              + " (`ORDRE_BENEFICIAIRE_MODIFIE`).")
  public ResponseEntity<CustomResponse> changerOrdreBeneficiaire(
      @PathVariable UUID id,
      @RequestBody @Valid ChangerOrdreBeneficiaireRequest request,
      HttpServletRequest httpRequest)
      throws CustomException {
    String keycloakId = headerParser.extractKeycloakId(httpRequest);
    TontineResponse response = tontineService.changerOrdreBeneficiaire(keycloakId, id, request);
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.ORDRE_BENEFICIAIRE_UPDATED,
            response));
  }

  @PatchMapping("/{id}/reglages")
  @Operation(
      summary = "Modifier les réglages (y compris en cours)",
      description =
          "🔒 Rôles : créateur de la tontine, SUPER_ADMIN. Tontine non terminée. Champ absent ="
              + " inchangé ; chaque changement est audité.\n\n"
              + "`modeRemise` (rotative uniquement, sinon 400) : option de remise du jackpot par"
              + " défaut (B33), effective aux prochaines remises ; `CAISSE` → 400"
              + " `MODE_REMISE_INDISPONIBLE`.\n\n"
              + "`regleRetrait` (événementielle uniquement, sinon 400 `RETRAIT_NON_DISPONIBLE`) :"
              + " `INTERDIT` ou `LIBRE`, autorise les retraits anticipés (B42).\n\n"
              + "`ouvertureTours` (B33) : `A_LA_DATE` = chaque tour s'ouvre aussi à sa date de"
              + " début, remis ou non le précédent (traitement toutes les 5 min ; événementielle :"
              + " le sous-cycle précédent est clôturé, la distribution finale reste manuelle) ;"
              + " `A_LA_REMISE` = le tour suivant s'ouvre à la remise du précédent (les tours déjà"
              + " ouverts le restent).\n\n"
              + "`remiseAutomatique` (rotative uniquement, sinon 400"
              + " `REMISE_AUTOMATIQUE_NON_DISPONIBLE`) : à l'échéance du tour, remise avec"
              + " l'option par défaut ; impossible (ATTENDRE incomplet, commission insuffisante) →"
              + " rien n'est remis, `REMISE_AUTO_IMPOSSIBLE` au gestionnaire une fois, nouvel"
              + " essai à chaque passage.")
  public ResponseEntity<CustomResponse> modifierReglages(
      @PathVariable UUID id,
      @RequestBody @Valid ModifierReglagesRequest request,
      HttpServletRequest httpRequest)
      throws CustomException {
    String keycloakId = headerParser.extractKeycloakId(httpRequest);
    TontineResponse response = tontineService.modifierReglages(keycloakId, id, request);
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.REGLAGES_UPDATED,
            response));
  }

  @PatchMapping("/{id}/echeance")
  @Operation(
      summary = "Modifier le jour / l'heure d'échéance et les rappels (y compris en cours)",
      description =
          "🔒 Rôles : créateur de la tontine, SUPER_ADMIN. Tontine non terminée (sinon 400"
              + " `ECHEANCE_NON_MODIFIABLE`). Champ absent = inchangé ; `jourEcheance: \"\"` retire"
              + " le jour imposé. Le tour en cours et les tours terminés ne bougent pas ; les tours"
              + " pas encore commencés sont replanifiés (événementielle : jusqu'à la date de"
              + " l'événement). Changement d'échéance notifié aux membres actifs"
              + " (`REGLES_MODIFIEES`). Le rythme (intervalle, unité) ne se modifie qu'en"
              + " BROUILLON via PUT.")
  public ResponseEntity<CustomResponse> modifierEcheance(
      @PathVariable UUID id,
      @RequestBody @Valid ModifierEcheanceRequest request,
      HttpServletRequest httpRequest)
      throws CustomException {
    String keycloakId = headerParser.extractKeycloakId(httpRequest);
    TontineResponse response = echeanceService.modifierEcheance(keycloakId, id, request);
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.ECHEANCE_UPDATED,
            response));
  }
}
