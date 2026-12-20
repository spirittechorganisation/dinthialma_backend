package com.africa.dinthialma_backend.notification.controller;

import com.africa.dinthialma_backend.common.constants.Constants;
import com.africa.dinthialma_backend.common.constants.ResponseMessageConstants;
import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.common.response.CustomResponse;
import com.africa.dinthialma_backend.common.util.RequestHeaderParser;
import com.africa.dinthialma_backend.notification.codeList.CanalEnvoi;
import com.africa.dinthialma_backend.notification.codeList.CategorieWhatsapp;
import com.africa.dinthialma_backend.notification.codeList.StatutEnvoi;
import com.africa.dinthialma_backend.notification.dto.EnvoiMessageResponse;
import com.africa.dinthialma_backend.notification.dto.FiltresEnvois;
import com.africa.dinthialma_backend.notification.service.interfaces.EnvoiMessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Journal des envois WhatsApp / SMS pour la console (B59, R6). */
@RestController
@RequiredArgsConstructor
@Tag(
    name = "Journal des envois",
    description = "Envois WhatsApp et SMS, sans texte ni numéro (B59)")
@SecurityRequirement(name = "bearerAuth")
public class EnvoiMessageController {

  private final EnvoiMessageService envoiService;
  private final RequestHeaderParser headerParser;

  @GetMapping("/v1/admin/envois")
  @Operation(
      summary = "Journal des envois WhatsApp / SMS",
      description =
          "🔒 Rôle : SUPER_ADMIN. Un essai par ligne, conservé 90 jours : canal, famille, type,"
              + " destinataire (numéro masqué), statut ENVOYE | ECHEC | IGNORE (famille désactivée,"
              + " opération annulée) | SIMULE (mode mock), erreur courte, durée. Jamais le texte."
              + " Filtres cumulables ; `du` / `au` inclus (heure de Dakar). Exemple : envois en"
              + " échec du jour, `?statut=ECHEC&du=2026-12-20`. Tri par défaut : plus récents"
              + " d'abord.")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Page de lignes (`data.content`)",
        content = @Content(schema = @Schema(implementation = EnvoiMessageResponse.class))),
    @ApiResponse(responseCode = "403", description = "Rôle SUPER_ADMIN requis (`FORBIDDEN`)"),
  })
  public ResponseEntity<CustomResponse> lister(
      @Parameter(description = "Statuts (répétable : `?statut=ECHEC&statut=IGNORE`)")
          @RequestParam(required = false)
          List<StatutEnvoi> statut,
      @RequestParam(required = false) CanalEnvoi canal,
      @RequestParam(required = false) CategorieWhatsapp famille,
      @Parameter(description = "Destinataire (UUID) ; prioritaire sur `telephone`")
          @RequestParam(required = false)
          UUID userId,
      @Parameter(description = "Numéro du destinataire, avec ou sans « + » ; inconnu = liste vide")
          @RequestParam(required = false)
          String telephone,
      @Parameter(description = "Premier jour inclus (AAAA-MM-JJ)")
          @RequestParam(required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate du,
      @Parameter(description = "Dernier jour inclus (AAAA-MM-JJ)")
          @RequestParam(required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate au,
      @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
          Pageable pageable,
      HttpServletRequest httpRequest)
      throws CustomException {
    Page<EnvoiMessageResponse> page =
        envoiService.lister(
            headerParser.extractKeycloakId(httpRequest),
            new FiltresEnvois(statut, canal, famille, userId, telephone, du, au),
            pageable);
    return ResponseEntity.ok(
        new CustomResponse(
            Constants.Message.SUCCESS_BODY,
            Constants.Status.OK,
            ResponseMessageConstants.ENVOIS_LIST_SUCCESS,
            page));
  }
}
