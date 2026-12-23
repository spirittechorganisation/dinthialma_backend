package com.africa.dinthialma_backend.tontine.dto;

import com.africa.dinthialma_backend.caisse.codeList.VisibiliteCaisse;
import com.africa.dinthialma_backend.member.codeList.MembreStatut;
import com.africa.dinthialma_backend.paiement.codeList.MoyenPaiement;
import com.africa.dinthialma_backend.tontine.codeList.DeclenchementJackpot;
import com.africa.dinthialma_backend.tontine.codeList.ModeCycle;
import com.africa.dinthialma_backend.tontine.codeList.ModeRemise;
import com.africa.dinthialma_backend.tontine.codeList.MonRoleTontine;
import com.africa.dinthialma_backend.tontine.codeList.OuvertureTours;
import com.africa.dinthialma_backend.tontine.codeList.RegleRetrait;
import com.africa.dinthialma_backend.tontine.codeList.TontineStatut;
import com.africa.dinthialma_backend.tontine.codeList.TontineType;
import com.africa.dinthialma_backend.tontine.codeList.UniteRythme;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.Builder;
import lombok.Getter;

@Schema(description = "Représentation complète d'une tontine")
@Getter
@Builder(toBuilder = true)
public class TontineResponse {

  @Schema(description = "UUID de la tontine")
  private UUID id;

  @Schema(
      description = "Type de tontine",
      allowableValues = {"ROTATIVE", "EVENEMENTIELLE"})
  private TontineType tontineType;

  @Schema(description = "Nom du groupe de tontine", example = "Tontine Famille Diallo")
  private String nom;

  @Schema(description = "Description du groupe")
  private String description;

  @Schema(description = "Montant fixe de cotisation par cycle en FCFA", example = "5000")
  private BigDecimal montant;

  @Schema(
      description =
          "Fréquence historique si le rythme y correspond, sinon PERSONNALISEE (lire le rythme)",
      example = "MENSUEL")
  private String frequence;

  @Schema(description = "« Tous les N … » (B26)", example = "1")
  private Integer rythmeIntervalle;

  @Schema(description = "Unité du rythme (B26)", example = "MOIS")
  private UniteRythme rythmeUnite;

  @Schema(
      description = "Jour d'échéance (LUNDI…DIMANCHE, 1…31, DERNIER) ; absent = aucun jour imposé",
      example = "30")
  private String jourEcheance;

  @Schema(description = "Heure limite de paiement HH:mm, heure de Dakar", example = "23:59")
  private String heureEcheance;

  @Schema(description = "Rappels avant échéance")
  private RappelsEcheance rappels;

  @Schema(description = "Cotisations (échéances) par tour (B32)", example = "4")
  private Integer cotisationsParTour;

  @Schema(description = "Remise du jackpot possible (B32)", example = "FIN_DU_TOUR")
  private DeclenchementJackpot declenchementJackpot;

  @Schema(description = "Option de remise du jackpot par défaut (B33)", example = "DISPONIBLE")
  private ModeRemise modeRemise;

  @Schema(
      description =
          "Règle de retrait anticipé (B42) : LIBRE (nouvelle événementielle) ou INTERDIT"
              + " (rotative, tontines antérieures)",
      example = "LIBRE")
  private RegleRetrait regleRetrait;

  @Schema(
      description =
          "Ouverture des tours (B33) : A_LA_DATE (nouvelles tontines) ou A_LA_REMISE (tontines"
              + " antérieures)",
      example = "A_LA_DATE")
  private OuvertureTours ouvertureTours;

  @Schema(
      description = "Remise automatique du jackpot à l'échéance du tour (B33, rotative)",
      example = "false")
  private boolean remiseAutomatique;

  @Schema(
      description =
          "Qui voit la caisse (B29) : MEMBRES (défaut d'une nouvelle tontine) ou GESTIONNAIRE"
              + " (tontines antérieures) ; le gestionnaire et le super-admin la voient toujours",
      example = "MEMBRES")
  private VisibiliteCaisse visibiliteCaisse;

  @Schema(
      description =
          "Date de début du cahier quand la tontine a commencé avant l'application (B41) ; null"
              + " sinon",
      example = "2026-11-01")
  private LocalDate dateDebutReelle;

  @Schema(
      description = "Reprise figée : soldes de départ plus modifiables (B41)",
      example = "false")
  private boolean repriseFigee;

  @Schema(description = "Moyens de cotisation acceptés par le gestionnaire (B57)")
  private List<MoyenPaiement> moyensPaiement;

  @Schema(description = "Moyens de réception du jackpot proposés aux membres (B57)")
  private List<MoyenPaiement> moyensRemise;

  @Schema(
      description =
          "Numéro Wave de réception du gestionnaire (B57), si Wave est accepté ; visible des seuls"
              + " membres et du gestionnaire",
      nullable = true)
  private String numeroWave;

  @Schema(
      description =
          "Numéro Orange Money de réception du gestionnaire (B57), si Orange Money est accepté ;"
              + " visible des seuls membres et du gestionnaire",
      nullable = true)
  private String numeroOrangeMoney;

  @Schema(
      description =
          "Somme à envoyer pour une cotisation, par moyen accepté (B57) : la cotisation, plus les"
              + " frais de retrait du gestionnaire en Orange Money (0,8 %, arrondi au franc"
              + " supérieur). Le montant enregistré reste la cotisation. Absent si le montant est"
              + " libre.",
      example = "{\"CASH\": 5000, \"WAVE\": 5000, \"ORANGE_MONEY\": 5040}",
      nullable = true)
  private Map<MoyenPaiement, BigDecimal> montantAEnvoyer;

  @Schema(description = "Code de l'ordre des bénéficiaires (ROTATIVE uniquement)", example = "FIXE")
  private String ordreBeneficiaire;

  @Schema(
      description = "Mode de gestion des cycles (ROTATIVE uniquement)",
      example = "AUTOMATIQUE",
      allowableValues = {"AUTOMATIQUE", "MANUEL"})
  private ModeCycle modeCycle;

  @Schema(description = "Date de démarrage du premier cycle", example = "2024-07-01")
  private LocalDate dateDebut;

  @Schema(description = "Nombre total de membres attendus (ROTATIVE)", example = "10")
  private int nombreMembres;

  @Schema(description = "Nombre de gagnants du jackpot par cycle (ROTATIVE)", example = "2")
  private int nombreGagnants;

  @Schema(description = "Nombre de cotisants actuellement actifs dans la tontine", example = "8")
  private int nombreMembresActuels;

  @Schema(
      description = "Statut courant de la tontine",
      allowableValues = {"BROUILLON", "ACTIVE", "SUSPENDUE", "TERMINEE"})
  private TontineStatut statut;

  // ─── Champs EVENEMENTIELLE ──────────────────────────────────────────────

  @Schema(description = "Date cible de l'événement (EVENEMENTIELLE)", example = "2026-03-20")
  private LocalDate dateEcheance;

  @Schema(description = "Nom de l'événement cible", example = "Tabaski 2026")
  private String nomEvenement;

  @Schema(
      description = "true = cotisation libre par le membre, false = montant fixe imposé",
      example = "false")
  private boolean montantLibre;

  @Schema(description = "Montant minimum de cotisation en mode libre (null = aucun plancher)")
  private BigDecimal montantMinimum;

  @Schema(description = "Informations résumées du créateur")
  private CreateurInfo creePar;

  // ─── Relation de l'appelant avec la tontine ─────────────────────────────

  @Schema(
      description =
          "Rôle de l'appelant dans cette tontine (null dans les listes SUPER_ADMIN de la console)",
      allowableValues = {"GESTIONNAIRE", "MEMBRE", "GESTIONNAIRE_ET_MEMBRE", "LECTURE"},
      nullable = true)
  private MonRoleTontine monRole;

  @Schema(
      description =
          "UUID du membership de l'appelant (tontine_membres.id) – null s'il ne cotise pas",
      nullable = true)
  private UUID monMembreId;

  @Schema(
      description = "Statut du membership de l'appelant – null s'il ne cotise pas",
      allowableValues = {"ACTIF", "SUSPENDU", "SORTI"},
      nullable = true)
  private MembreStatut monStatutMembre;

  @Schema(
      description =
          "Répartition finale par membre (B51), présente seulement dans la réponse de PUT"
              + " /cloturer quand la clôture d'une événementielle a fait la distribution ; absente"
              + " sinon. Elle se relit ensuite avec GET /v1/tontines/{id}/distribution.",
      nullable = true)
  private List<CycleResponse.MembreDistributionInfo> distributionParMembre;

  @Schema(description = "Date de création de la tontine")
  private LocalDateTime createdAt;

  @Schema(description = "Date de dernière modification")
  private LocalDateTime updatedAt;

  @Schema(description = "Informations résumées du créateur de la tontine")
  @Getter
  @Builder
  public static class CreateurInfo {

    @Schema(description = "UUID interne du créateur")
    private UUID id;

    @Schema(description = "Prénom", example = "Mamadou")
    private String firstName;

    @Schema(description = "Nom de famille", example = "Diallo")
    private String lastName;

    @Schema(description = "Numéro de téléphone normalisé", example = "221783703310")
    private String phone;
  }
}
