package com.africa.dinthialma_backend.notification.dto;

import com.africa.dinthialma_backend.notification.codeList.CanalEnvoi;
import com.africa.dinthialma_backend.notification.codeList.CanalNotification;
import com.africa.dinthialma_backend.notification.codeList.CategorieWhatsapp;
import com.africa.dinthialma_backend.notification.codeList.CodeFournisseurSms;
import com.africa.dinthialma_backend.notification.codeList.EtatSolde;
import com.africa.dinthialma_backend.notification.codeList.StatutEnvoi;
import com.africa.dinthialma_backend.notification.codeList.TypeMessage;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.Builder;

/**
 * Compteurs des envois pour la console du SUPER_ADMIN : par canal sur la période, SMS du jour
 * (plafond, file de nuit) et solde du fournisseur.
 */
@Builder
@Schema(name = "StatistiquesEnvois")
public record StatistiquesEnvoisResponse(
    @Schema(description = "Premier jour inclus (heure de Dakar)") LocalDate du,
    @Schema(description = "Dernier jour inclus") LocalDate au,
    @Schema(description = "Un bloc par canal (SMS, WHATSAPP), même sans envoi") List<Canal> canaux,
    @Schema(description = "SMS du jour et solde du fournisseur") SmsDuJour sms,
    @Schema(description = "Types de message envoyés par canal (aiguillage en vigueur)")
        Map<CanalNotification, Set<TypeMessage>> aiguillage) {

  /** Compteurs d'un canal sur la période. */
  @Builder
  @Schema(name = "StatistiquesEnvoisCanal")
  public record Canal(
      CanalEnvoi canal,
      @Schema(description = "Essais journalisés, tous statuts") long total,
      @Schema(description = "Partis (ENVOYE)") long envoyes,
      @Schema(description = "Refusés par le fournisseur ou injoignable (ECHEC)") long echecs,
      @Schema(description = "Arrêtés par un garde-fou SMS (BLOQUE)") long bloques,
      @Schema(description = "Mis en file pour 6 h (DIFFERE)") long differes,
      @Schema(description = "Mode simulé (SIMULE)") long simules,
      @Schema(description = "Famille désactivée ou opération annulée (IGNORE)") long ignores,
      Map<StatutEnvoi, Long> parStatut,
      Map<CategorieWhatsapp, Long> parFamille,
      Map<TypeMessage, Long> parType) {}

  /** SMS du jour (heure de Dakar). */
  @Builder
  @Schema(name = "StatistiquesSmsDuJour")
  public record SmsDuJour(
      CodeFournisseurSms fournisseur,
      LocalDate jour,
      @Schema(description = "SMS autorisés par jour, tous destinataires") int plafondQuotidien,
      @Schema(description = "SMS comptés aujourd'hui sur le plafond (simulés compris)")
          long comptesAujourdhui,
      @Schema(description = "SMS encore possibles aujourd'hui avant le plafond")
          long restantsAujourdhui,
      @Schema(description = "SMS par numéro et par jour (dont 1 gardé pour un OTP)")
          int parNumeroParJour,
      @Schema(description = "SMS demandés pendant les heures calmes, en attente de 6 h")
          long enAttenteNuit,
      @Schema(
              description =
                  "Solde chez le fournisseur ; toujours présent, `etat` INCONNU s'il n'a"
                      + " pas pu être lu")
          SoldeFournisseur soldeFournisseur) {}

  /** Solde chez le fournisseur (Orange : contrats du Sénégal), lu au plus toutes les 5 min. */
  @Builder
  @Schema(name = "StatistiquesSoldeFournisseur")
  public record SoldeFournisseur(
      @Schema(description = "CONNU (lu chez le fournisseur) ou INCONNU (illisible ou non fourni)")
          EtatSolde etat,
      @Schema(description = "SMS restants (unités disponibles), absent si la lecture a échoué")
          Long unitesRestantes,
      @Schema(description = "Statut du contrat (ACTIVE, EXPIRED)") String statut,
      @Schema(description = "Expiration la plus proche du contrat") Instant expiration,
      String offre,
      @Schema(
              description =
                  "Motif court si INCONNU (ORANGE_401, DELAI_DEPASSE, SOLDE_NON_FOURNI…) ; jamais"
                      + " de jeton ni d'identifiant")
          String erreur,
      @Schema(description = "Moment de la lecture chez le fournisseur") Instant luLe) {}
}
