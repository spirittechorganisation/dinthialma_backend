package com.africa.dinthialma_backend.tontine.dto;

import com.africa.dinthialma_backend.paiement.codeList.MoyenPaiement;
import com.africa.dinthialma_backend.tontine.codeList.DeclenchementJackpot;
import com.africa.dinthialma_backend.tontine.codeList.ModeRemise;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Schema(
    description =
        "Corps de la requête de mise à jour d'une tontine."
            + " Tous les champs sont optionnels – seuls les champs non nuls sont mis à jour."
            + " Modification autorisée uniquement si la tontine est en statut BROUILLON.")
@Getter
@Setter
public class UpdateTontineRequest {

  @Schema(
      description = "Nouveau nom du groupe (2 à 150 caractères)",
      example = "Tontine Famille Diallo 2024")
  @Size(min = 2, max = 150)
  private String nom;

  @Schema(
      description = "Nouvelle description (null = inchangée)",
      example = "Tontine mensuelle mise à jour")
  private String description;

  @Schema(
      description = "Nouveau montant de cotisation par cycle en FCFA (doit être positif)",
      example = "10000")
  @Positive
  private BigDecimal montant;

  @Schema(
      description =
          "Nouvelle fréquence historique (null = inchangée), traduite en rythme ; ignorée si"
              + " rythmeIntervalle ou rythmeUnite est fourni",
      example = "HEBDOMADAIRE")
  private String frequence;

  // ─── Rythme et échéance (B26) ───────────────────────────────────────────

  @Schema(
      description =
          "Nouvel intervalle du rythme (null = inchangé). Rythme modifiable seulement en"
              + " BROUILLON (sinon 400 RYTHME_NON_MODIFIABLE).",
      example = "3")
  private Integer rythmeIntervalle;

  @Schema(
      description = "Nouvelle unité du rythme (null = inchangée)",
      allowableValues = {"JOUR", "SEMAINE", "MOIS"},
      example = "JOUR")
  private String rythmeUnite;

  @Schema(
      description = "Nouveau jour d'échéance (null = inchangé, \"\" = aucun jour imposé)",
      example = "DIMANCHE")
  private String jourEcheance;

  @Schema(description = "Nouvelle heure d'échéance HH:mm (null = inchangée)", example = "20:00")
  private String heureEcheance;

  @Schema(description = "Rappels avant échéance (champ absent = inchangé)")
  @Valid
  private RappelsEcheance rappels;

  // ─── Rythme du jackpot (B32) ─────────────────────────────────────────────

  @Schema(
      description =
          "ROTATIVE : nombre de cotisations par tour (≥ 1, défaut 1). Ex. chaque semaine, jackpot"
              + " toutes les 4 cotisations → 4. EVENEMENTIELLE : 1 seulement (sinon 400"
              + " COTISATIONS_PAR_TOUR_INVALIDE). Modifiable en BROUILLON seulement.",
      example = "4")
  private Integer cotisationsParTour;

  @Schema(
      description =
          "Jackpot visé, brut avant commission (ROTATIVE) : l'app en déduit cotisationsParTour ="
              + " jackpotVise ÷ (montant × nombreMembres ÷ nombreGagnants), arrondi au plus proche."
              + " Ignoré si cotisationsParTour est fourni.",
      example = "500000")
  @Positive
  private BigDecimal jackpotVise;

  @Schema(
      description = "Remise possible : FIN_DU_TOUR (défaut) ou TOUS_PAYES",
      example = "FIN_DU_TOUR")
  private DeclenchementJackpot declenchementJackpot;

  @Schema(
      description =
          "Option de remise du jackpot par défaut (B33) : ATTENDRE, DISPONIBLE (défaut),"
              + " AVANCE_COMMISSION ou AVANCE_GESTIONNAIRE ; modifiable à chaque remise",
      example = "DISPONIBLE")
  private ModeRemise modeRemise;

  @Schema(
      description =
          "Nouvel ordre des bénéficiaires : ROTATION, ALEATOIRE, MANUEL ou HYBRIDE (null ="
              + " inchangé ; autre valeur → 400 INVALID_PARAMETER)",
      allowableValues = {"ROTATION", "ALEATOIRE", "MANUEL", "HYBRIDE"},
      example = "HYBRIDE")
  private String ordreBeneficiaire;

  @Schema(
      description =
          "Nouvelle date de démarrage, aujourd'hui ou future (null = inchangée ; passée → 400"
              + " DATE_DEBUT_PASSEE)",
      example = "2026-12-01")
  private LocalDate dateDebut;

  @Schema(
      description = "Nouveau nombre de membres attendus (min 2, max 100, null = inchangé)",
      example = "15",
      minimum = "2",
      maximum = "100")
  @Min(2)
  @Max(100)
  private Integer nombreMembres;

  @Schema(
      description = "Nouveau nombre de gagnants par cycle (min 1, null = inchangé)",
      example = "2",
      minimum = "1")
  @Min(1)
  private Integer nombreGagnants;

  // ─── Champs EVENEMENTIELLE ──────────────────────────────────────────────

  @Schema(
      description = "Nouvelle date d'échéance de l'événement (EVENEMENTIELLE, doit être future)",
      example = "2026-06-06")
  @Future
  private LocalDate dateEcheance;

  @Schema(description = "Nouveau nom de l'événement (max 200 caractères)", example = "Korité 2026")
  @Size(max = 200)
  private String nomEvenement;

  @Schema(
      description = "Nouveau montant minimum de cotisation (EVENEMENTIELLE libre, null = inchangé)",
      example = "1000")
  @Positive
  private BigDecimal montantMinimum;

  @Schema(description = "Basculer entre cotisation libre et cotisation fixe (null = inchangé)")
  private Boolean montantLibre;

  @Schema(
      description =
          "Moyens par lesquels le gestionnaire accepte les cotisations (B57) : CASH, WAVE,"
              + " ORANGE_MONEY, au moins un. Null = inchangé.",
      example = "[\"CASH\", \"WAVE\", \"ORANGE_MONEY\"]")
  @Size(min = 1, max = 3, message = "Entre 1 et 3 moyens de paiement")
  private List<MoyenPaiement> moyensPaiement;

  @Schema(
      description =
          "Moyens de réception du jackpot proposés aux membres (B57) : CASH, WAVE, ORANGE_MONEY,"
              + " au moins un. Null = inchangé. Frais à la charge du membre qui reçoit (Wave : 1 % plafonné,"
              + " retiré du jackpot).",
      example = "[\"CASH\", \"WAVE\", \"ORANGE_MONEY\"]")
  @Size(min = 1, max = 3, message = "Entre 1 et 3 moyens de réception")
  private List<MoyenPaiement> moyensRemise;

  @Schema(
      description =
          "Numéro Wave de réception des cotisations (B57) ; absent = téléphone du compte du"
              + " gestionnaire. Visible des seuls membres.",
      example = "221770000000",
      nullable = true)
  @Size(max = 20, message = "Numéro trop long")
  private String numeroWave;

  @Schema(
      description =
          "Numéro Orange Money de réception des cotisations (B57) ; absent = téléphone du compte"
              + " du gestionnaire. Visible des seuls membres.",
      example = "221770000000",
      nullable = true)
  @Size(max = 20, message = "Numéro trop long")
  private String numeroOrangeMoney;
}
