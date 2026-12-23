package com.africa.dinthialma_backend.tontine.dto;

import com.africa.dinthialma_backend.caisse.codeList.VisibiliteCaisse;
import com.africa.dinthialma_backend.paiement.codeList.MoyenPaiement;
import com.africa.dinthialma_backend.tontine.codeList.ModeRemise;
import com.africa.dinthialma_backend.tontine.codeList.OuvertureTours;
import com.africa.dinthialma_backend.tontine.codeList.RegleRetrait;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Schema(
    description =
        "Réglages de la tontine modifiables à tout moment, y compris en cours (B33). Champ absent"
            + " = inchangé.")
@Getter
@Setter
public class ModifierReglagesRequest {

  @Schema(
      description =
          "Option de remise du jackpot par défaut : ATTENDRE, DISPONIBLE, AVANCE_COMMISSION ou"
              + " AVANCE_GESTIONNAIRE. S'applique aux prochaines remises ; le gestionnaire peut"
              + " encore en choisir une autre à chaque remise.",
      example = "DISPONIBLE",
      nullable = true)
  private ModeRemise modeRemise;

  @Schema(
      description =
          "Règle de retrait anticipé (B42, événementielle uniquement) : INTERDIT ou LIBRE, en"
              + " BROUILLON seulement (B54, sinon 400 REGLE_RETRAIT_NON_MODIFIABLE). Une rotative"
              + " → 400 RETRAIT_NON_DISPONIBLE.",
      example = "LIBRE",
      nullable = true)
  private RegleRetrait regleRetrait;

  @Schema(
      description =
          "Ouverture des tours (rotative et événementielle) : A_LA_DATE ou A_LA_REMISE. Passage à"
              + " A_LA_DATE : les tours dont la date est atteinte s'ouvrent au passage suivant (5"
              + " min au plus) ; retour à A_LA_REMISE : les tours déjà ouverts le restent.",
      example = "A_LA_DATE",
      nullable = true)
  private OuvertureTours ouvertureTours;

  @Schema(
      description =
          "Remise automatique du jackpot à l'échéance du tour (rotative seulement, sinon 400"
              + " REMISE_AUTOMATIQUE_NON_DISPONIBLE), avec l'option de remise par défaut.",
      example = "true",
      nullable = true)
  private Boolean remiseAutomatique;

  @Schema(
      description =
          "Qui voit la caisse (B29) : MEMBRES ou GESTIONNAIRE. Libre en BROUILLON ; ensuite seul"
              + " GESTIONNAIRE → MEMBRES est permis (sinon 400 VISIBILITE_CAISSE_NON_MODIFIABLE),"
              + " membres prévenus (CAISSE_OUVERTE, in-app). Modifiable aussi sur une tontine"
              + " TERMINEE.",
      example = "MEMBRES",
      nullable = true)
  private VisibiliteCaisse visibiliteCaisse;

  @Schema(
      description =
          "Moyens par lesquels le gestionnaire accepte les cotisations (B57) : CASH, WAVE,"
              + " ORANGE_MONEY, au moins un. En BROUILLON seulement (sinon 400 MOYENS_NON_MODIFIABLES, même liste acceptée) ; les numéros restent modifiables à tout moment, membres actifs prévenus (NUMERO_PAIEMENT_MODIFIE).",
      example = "[\"CASH\", \"WAVE\", \"ORANGE_MONEY\"]")
  @Size(min = 1, max = 3, message = "Entre 1 et 3 moyens de paiement")
  private List<MoyenPaiement> moyensPaiement;

  @Schema(
      description =
          "Moyens de réception du jackpot proposés aux membres (B57) : CASH, WAVE, ORANGE_MONEY,"
              + " au moins un. En BROUILLON seulement (sinon 400 MOYENS_NON_MODIFIABLES, même liste acceptée). Frais à la charge du membre qui reçoit (Wave : 1 % plafonné,"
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

  /** Un réglage autre que la visibilité de la caisse est demandé. */
  public boolean contientAutreQueVisibiliteCaisse() {
    return modeRemise != null
        || regleRetrait != null
        || ouvertureTours != null
        || remiseAutomatique != null
        || moyensPaiement != null
        || moyensRemise != null
        || numeroWave != null
        || numeroOrangeMoney != null;
  }
}
