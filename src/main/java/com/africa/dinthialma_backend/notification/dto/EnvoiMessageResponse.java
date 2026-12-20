package com.africa.dinthialma_backend.notification.dto;

import com.africa.dinthialma_backend.notification.codeList.CanalEnvoi;
import com.africa.dinthialma_backend.notification.codeList.CategorieWhatsapp;
import com.africa.dinthialma_backend.notification.codeList.StatutEnvoi;
import com.africa.dinthialma_backend.notification.codeList.TypeMessage;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.Builder;
import lombok.Getter;

/** Ligne du journal des envois WhatsApp / SMS (B59, R6) : ni texte ni numéro en clair. */
@Schema(description = "Essai d'envoi d'un message WhatsApp ou SMS")
@Getter
@Builder
public class EnvoiMessageResponse {

  @Schema(description = "UUID de la ligne")
  private UUID id;

  @Schema(description = "Date et heure de l'essai (heure de Dakar)")
  private LocalDateTime createdAt;

  @Schema(description = "WHATSAPP | SMS")
  private CanalEnvoi canal;

  @Schema(
      description = "Famille : OTP | INVITATION | JACKPOT | COTISATION | RAPPEL ; null = libre",
      nullable = true)
  private CategorieWhatsapp famille;

  @Schema(description = "Nature du message", example = "OTP")
  private TypeMessage type;

  @Schema(
      description =
          "ENVOYE | ECHEC | IGNORE (famille désactivée, opération annulée) | SIMULE (mode mock)")
  private StatutEnvoi statut;

  @Schema(
      description = "Type d'erreur ou motif court",
      nullable = true,
      example = "ResourceAccessException")
  private String erreur;

  @Schema(description = "Durée de l'appel au fournisseur, en millisecondes", example = "420")
  private long dureeMs;

  @Schema(description = "Destinataire, null si le numéro n'est pas en base", nullable = true)
  private UUID userId;

  @Schema(description = "Prénom et nom du destinataire", nullable = true, example = "Awa Diop")
  private String nomComplet;

  @Schema(description = "Numéro masqué", nullable = true, example = "221*******01")
  private String telephone;

  @Schema(description = "Tontine concernée, quand elle est connue", nullable = true)
  private UUID tontineId;
}
