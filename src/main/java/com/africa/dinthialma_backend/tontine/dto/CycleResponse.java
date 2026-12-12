package com.africa.dinthialma_backend.tontine.dto;

import com.africa.dinthialma_backend.paiement.codeList.MoyenPaiement;
import com.africa.dinthialma_backend.tontine.codeList.CycleStatut;
import com.africa.dinthialma_backend.tontine.codeList.ModeRemise;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import lombok.Builder;
import lombok.Getter;

@Schema(description = "Représentation d'un cycle de tontine")
@Getter
@Builder(toBuilder = true)
public class CycleResponse {

  @Schema(description = "UUID du cycle")
  private UUID id;

  @Schema(description = "UUID de la tontine parente")
  private UUID tontineId;

  @Schema(description = "Numéro de ce cycle dans la séquence (1 = premier)", example = "3")
  private int numeroCycle;

  @Schema(description = "Date de début du cycle", example = "2024-07-01")
  private LocalDate dateDebut;

  @Schema(description = "Date de fin prévue du cycle", example = "2024-07-31")
  private LocalDate dateFin;

  @Schema(
      description =
          "Limite de paiement du tour (B26) : dateFin + heure d'échéance, avec fuseau (Dakar = UTC)",
      example = "2024-07-31T23:59:00Z")
  private OffsetDateTime echeanceAt;

  @Schema(description = "Nombre d'échéances de cotisation du tour (B32)", example = "4")
  private int nombreEcheances;

  @Schema(description = "Échéances de cotisation du tour, dans l'ordre (B32)")
  private List<EcheanceResponse> echeances;

  @Schema(description = "Échéance ouverte en ce moment (absente si aucune)")
  private EcheanceResponse echeanceEnCours;

  @Schema(
      description =
          "Jackpot brut prévu du tour (B32) = montant par membre × membres ACTIFS × échéances du"
              + " tour, tous gagnants confondus (comparable à montantJackpot) ; null si montant"
              + " libre sans plancher",
      example = "200000",
      nullable = true)
  private BigDecimal montantJackpotPrevu;

  @Schema(
      description =
          "Tour EN_COURS dont chaque membre ACTIF a une cotisation VALIDÉE sur chaque échéance"
              + " (B32) : le jackpot peut être remis. Toujours false hors tour EN_COURS",
      example = "false")
  private boolean tousPayes;

  @Schema(
      description = "Jackpot brut = somme des cotisations VALIDÉES (calculé à la clôture)",
      example = "500000")
  private BigDecimal montantJackpot;

  @Schema(description = "Total des commissions déduites (calculé à la clôture)", example = "10000")
  private BigDecimal montantCommission;

  @Schema(
      description = "Montant net total = jackpot brut - commissions (calculé à la clôture)",
      example = "490000")
  private BigDecimal montantNet;

  @Schema(
      description = "Option de remise retenue à la clôture (B33) ; null avant la remise",
      nullable = true)
  private ModeRemise modeRemise;

  @Schema(
      description =
          "Complément encore dû aux bénéficiaires quand les retards seront payés (B33,"
              + " information de suivi) ; null si le tour n'est pas remis ou l'a été avant B33",
      example = "8000",
      nullable = true)
  private BigDecimal resteARecevoir;

  @Schema(
      description =
          "Avance de poche du gestionnaire encore à rembourser par les régularisations (B33,"
              + " information de suivi)",
      example = "0",
      nullable = true)
  private BigDecimal montantAvance;

  @Schema(
      description = "Statut courant du cycle",
      allowableValues = {"EN_ATTENTE", "EN_COURS", "TERMINE"})
  private CycleStatut statut;

  @Schema(description = "Date de clôture effective du cycle", example = "2024-07-31")
  private LocalDate dateRemise;

  @Schema(description = "Gagnants du jackpot (ROTATIVE) – vide si pas encore désignés")
  private List<GagnantInfo> gagnants;

  @Schema(
      description =
          "Distribution individuelle (EVENEMENTIELLE – clôture finale uniquement)."
              + " Null pour les cycles ROTATIVE et les sous-cycles intermédiaires EVENEMENTIELLE.")
  private List<MembreDistributionInfo> distributionParMembre;

  @Schema(description = "Date de création du cycle")
  private LocalDateTime createdAt;

  @Schema(description = "Date de dernière modification")
  private LocalDateTime updatedAt;

  @Schema(
      name = "GagnantCycleInfo",
      description = "Informations d'un gagnant du jackpot (ROTATIVE)")
  @Getter
  @Builder
  public static class GagnantInfo {

    @Schema(description = "UUID du membre (tontine_membres.id)")
    private UUID membreId;

    @Schema(description = "UUID de l'utilisateur (users.id)")
    private UUID userId;

    @Schema(description = "Prénom", example = "Fatou")
    private String firstName;

    @Schema(description = "Nom de famille", example = "Sow")
    private String lastName;

    @Schema(description = "Numéro de téléphone normalisé", example = "221770000001")
    private String phone;

    @Schema(description = "Position dans la rotation des jackpots", example = "3")
    private Integer ordreJackpot;

    @Schema(
        description = "Montant reçu par ce gagnant = montantNet / nombreGagnants",
        example = "245000")
    private BigDecimal montantRecu;

    @Schema(description = "Date/heure de remise du jackpot")
    private LocalDateTime dateJackpot;

    @Schema(
        description = "Moyen de réception retenu (B57) ; absent pour une remise antérieure",
        nullable = true)
    private MoyenPaiement moyenRemise;

    @Schema(
        description = "Frais de l'opérateur retirés, compléments compris (B57)",
        example = "500",
        nullable = true)
    private BigDecimal fraisRemise;

    @Schema(
        description = "Somme versée au gagnant = montantRecu − fraisRemise (B57)",
        example = "49500",
        nullable = true)
    private BigDecimal montantVerse;
  }

  @Schema(description = "Part individuelle de chaque membre à la clôture finale (EVENEMENTIELLE)")
  @Getter
  @Builder
  public static class MembreDistributionInfo {

    @Schema(description = "UUID du membre (tontine_membres.id)")
    private UUID membreId;

    @Schema(description = "UUID de l'utilisateur (users.id)")
    private UUID userId;

    @Schema(description = "Prénom", example = "Aïssatou")
    private String firstName;

    @Schema(description = "Nom de famille", example = "Ba")
    private String lastName;

    @Schema(description = "Numéro de téléphone normalisé", example = "221770000002")
    private String phone;

    @Schema(description = "Somme totale des cotisations VALIDÉES de ce membre", example = "50000")
    private BigDecimal montantCotise;

    @Schema(
        description =
            "Quote-part de commission déduite, au prorata de ce qui lui est réellement distribué"
                + " (cotisé − retiré)",
        example = "1000")
    private BigDecimal montantCommission;

    @Schema(
        description = "Retraits anticipés déjà remis avant la distribution (B42)",
        example = "0")
    private BigDecimal montantRetire;

    @Schema(
        description =
            "Montant restitué à la distribution = cotisé − commission − retiré (0 pour un membre"
                + " soldé)",
        example = "49000")
    private BigDecimal montantNet;

    @Schema(
        description =
            "Moyen de réception retenu (B57) ; absent pour un membre soldé ou une distribution"
                + " antérieure",
        nullable = true)
    private MoyenPaiement moyenRemise;

    @Schema(
        description = "Frais de l'opérateur retirés de la part nette (Wave : 1 % plafonné, B57)",
        example = "490",
        nullable = true)
    private BigDecimal fraisRemise;

    @Schema(
        description = "Somme versée au membre = montantNet − fraisRemise (B57)",
        example = "48510",
        nullable = true)
    private BigDecimal montantVerse;
  }
}
