package com.africa.dinthialma_backend.tontine.dto;

import com.africa.dinthialma_backend.caisse.codeList.VisibiliteCaisse;
import com.africa.dinthialma_backend.paiement.codeList.MoyenPaiement;
import com.africa.dinthialma_backend.tontine.codeList.DeclenchementJackpot;
import com.africa.dinthialma_backend.tontine.codeList.ModeCycle;
import com.africa.dinthialma_backend.tontine.codeList.ModeRemise;
import com.africa.dinthialma_backend.tontine.codeList.OuvertureTours;
import com.africa.dinthialma_backend.tontine.codeList.RegleRetrait;
import com.africa.dinthialma_backend.tontine.codeList.TontineType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Schema(
    description =
        "Corps de la requête de création d'une tontine."
            + " L'utilisateur appelant devient automatiquement l'administrateur (créateur) de la"
            + " tontine. La tontine est créée en statut BROUILLON.\n\n"
            + "**ROTATIVE** : ordreBeneficiaire, nombreMembres, modeCycle et montant sont"
            + " obligatoires.\n"
            + "**EVENEMENTIELLE** : dateEcheance est obligatoire ; montant est obligatoire si"
            + " montantLibre=false ; ordreBeneficiaire et nombreMembres sont ignorés.\n\n"
            + "**commissions** (optionnel) : enregistrées dans la même transaction que la"
            + " tontine ; si l'une est refusée, rien n'est créé.")
@Getter
@Setter
public class CreateTontineRequest {

  @Schema(
      description = "Type de tontine",
      example = "ROTATIVE",
      allowableValues = {"ROTATIVE", "EVENEMENTIELLE"})
  @NotNull
  private TontineType tontineType = TontineType.ROTATIVE;

  @Schema(
      description = "Nom du groupe de tontine (max 150 caractères)",
      example = "Tontine Famille Diallo")
  @NotBlank
  @Size(max = 150)
  private String nom;

  @Schema(
      description = "Description optionnelle du groupe",
      example = "Tontine mensuelle de la famille Diallo")
  private String description;

  @Schema(description = "Montant fixe de cotisation par cycle en FCFA", example = "5000")
  @Positive
  private BigDecimal montant;

  @Schema(
      description =
          "Fréquence historique (compatibilité) : JOURNALIERE, HEBDOMADAIRE, BIMENSUEL, MENSUEL,"
              + " TRIMESTRIEL. Traduite en rythme ; ignorée si rythmeIntervalle / rythmeUnite"
              + " sont fournis. L'un ou l'autre est obligatoire (sinon 400 RYTHME_INVALIDE).",
      example = "MENSUEL")
  private String frequence;

  // ─── Rythme et échéance (B26) ───────────────────────────────────────────

  @Schema(
      description =
          "« Tous les N … » (B26) : JOUR 1 à 90, SEMAINE 1 à 26, MOIS 1 à 12. À fournir avec"
              + " rythmeUnite ; prime sur frequence.",
      example = "3")
  private Integer rythmeIntervalle;

  @Schema(
      description = "Unité du rythme (B26)",
      allowableValues = {"JOUR", "SEMAINE", "MOIS"},
      example = "JOUR")
  private String rythmeUnite;

  @Schema(
      description =
          "Jour d'échéance facultatif : SEMAINE → LUNDI…DIMANCHE ; MOIS → \"1\"…\"31\" ou"
              + " \"DERNIER\" (29–31 absents du mois → dernier jour) ; JOUR → aucun. 1ʳᵉ échéance"
              + " = prochaine occurrence strictement après dateDebut.",
      example = "DIMANCHE")
  private String jourEcheance;

  @Schema(
      description = "Heure limite de paiement HH:mm, heure de Dakar (défaut 23:59)",
      example = "23:59")
  private String heureEcheance;

  @Schema(description = "Rappels avant échéance (défaut : veille 18h00 + 3 h avant)")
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
          "Ouverture des tours (B33) : A_LA_DATE (défaut) = chaque tour s'ouvre à sa date, remis"
              + " ou non ; A_LA_REMISE = le tour suivant s'ouvre à la remise du précédent."
              + " Modifiable à tout moment (PATCH /reglages)",
      example = "A_LA_DATE")
  private OuvertureTours ouvertureTours;

  @Schema(
      description =
          "Retrait anticipé (EVENEMENTIELLE, B42/B54) : LIBRE (défaut, l'argent peut être rendu"
              + " avant la fin) ou INTERDIT (rendu à la distribution finale seulement). Convenue avec"
              + " les participants : modifiable en BROUILLON seulement. Ignorée pour une rotative"
              + " (INTERDIT)",
      example = "LIBRE")
  private RegleRetrait regleRetrait;

  @Schema(
      description =
          "Moyens par lesquels le gestionnaire accepte les cotisations (B57) : CASH, WAVE,"
              + " ORANGE_MONEY, au moins un. Défaut : les trois. Modifiables en BROUILLON seulement.",
      example = "[\"CASH\", \"WAVE\", \"ORANGE_MONEY\"]")
  @Size(min = 1, max = 3, message = "Entre 1 et 3 moyens de paiement")
  private List<MoyenPaiement> moyensPaiement;

  @Schema(
      description =
          "Moyens de réception du jackpot proposés aux membres (B57) : CASH, WAVE, ORANGE_MONEY,"
              + " au moins un. Défaut : les trois. Modifiables en BROUILLON seulement. Frais à la charge du membre qui reçoit (Wave : 1 % plafonné,"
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

  @Schema(
      description =
          "Remise automatique du jackpot à l'échéance du tour (B33, ROTATIVE), avec l'option de"
              + " remise par défaut ; défaut false (le gestionnaire remet lui-même). Modifiable à"
              + " tout moment (PATCH /reglages)",
      example = "false")
  private Boolean remiseAutomatique;

  @Schema(
      description =
          "Qui voit la caisse de la tontine (B29) : MEMBRES (défaut) ou GESTIONNAIRE. Modifiable"
              + " librement en BROUILLON ; ensuite, seul le passage GESTIONNAIRE → MEMBRES est"
              + " permis (PATCH /reglages)",
      example = "MEMBRES",
      nullable = true)
  private VisibiliteCaisse visibiliteCaisse;

  @Schema(
      description =
          "Désignation des gagnants (ROTATIVE, obligatoire) : ROTATION (ordre des membres,"
              + " automatique à la clôture), ALEATOIRE (tirage automatique à la clôture), MANUEL"
              + " (choisis par le gestionnaire après la clôture), HYBRIDE (à chaque tour, le"
              + " gestionnaire choisit après la clôture : tirage au sort ou choix manuel)."
              + " Autre valeur → 400 INVALID_PARAMETER.",
      allowableValues = {"ROTATION", "ALEATOIRE", "MANUEL", "HYBRIDE"},
      example = "ROTATION")
  private String ordreBeneficiaire;

  @Schema(
      description =
          "Mode de gestion des cycles (ROTATIVE uniquement)."
              + " AUTOMATIQUE = cycles générés à l'activation, MANUEL = l'admin ouvre chaque cycle.",
      example = "AUTOMATIQUE",
      allowableValues = {"AUTOMATIQUE", "MANUEL"})
  private ModeCycle modeCycle;

  @Schema(
      description =
          "Date de démarrage du premier cycle : aujourd'hui ou dans le futur, heure de Dakar"
              + " (sinon 400 DATE_DEBUT_PASSEE). Elle doit l'être encore à l'activation qui génère"
              + " les tours.",
      example = "2026-12-01")
  @NotNull
  private LocalDate dateDebut;

  @Schema(
      description =
          "Nombre total de membres attendus (ROTATIVE uniquement, min 2, max 100)."
              + " Détermine le nombre de cycles en mode AUTOMATIQUE.",
      example = "10",
      minimum = "2",
      maximum = "100")
  @Min(0)
  private Integer nombreMembres;

  @Schema(
      description =
          "Nombre de membres qui reçoivent le jackpot à chaque cycle (ROTATIVE, défaut 1).",
      example = "2",
      minimum = "1")
  @Min(1)
  private int nombreGagnants = 1;

  // ─── Champs EVENEMENTIELLE ──────────────────────────────────────────────

  @Schema(
      description =
          "Date cible de l'événement (EVENEMENTIELLE obligatoire)."
              + " Exemples : Tabaski, Korité, mariage, baptême.",
      example = "2026-03-20")
  private LocalDate dateEcheance;

  @Schema(
      description = "Nom de l'événement (optionnel, max 200 caractères)",
      example = "Tabaski 2026")
  @Size(max = 200)
  private String nomEvenement;

  @Schema(
      description =
          "Si true, chaque membre cotise librement le montant qu'il souhaite."
              + " Si false (défaut), le champ montant est imposé à tous.",
      example = "false")
  private boolean montantLibre = false;

  @Schema(
      description =
          "Montant minimum de cotisation (EVENEMENTIELLE + montantLibre=true uniquement)."
              + " Null = aucun plancher.",
      example = "500")
  @Positive
  private BigDecimal montantMinimum;

  // ─── Commissions (B30) ──────────────────────────────────────────────────

  @Schema(
      description =
          "Commissions du gestionnaire, enregistrées avec la tontine (mêmes règles que POST"
              + " /v1/tontines/{id}/commissions). Absent ou vide = aucune commission. Un type au"
              + " plus une fois (409 COMMISSION_ALREADY_EXISTS) ; POURCENTAGE_JACKPOT ≤ 100"
              + " (400 COMMISSION_PERCENTAGE_TOO_HIGH) ; valeur ≤ 0 → 400 VALIDATION_ERROR.")
  private List<@NotNull @Valid CreateCommissionRequest> commissions;
}
