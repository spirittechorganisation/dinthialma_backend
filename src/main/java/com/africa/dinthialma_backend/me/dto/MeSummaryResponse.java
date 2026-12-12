package com.africa.dinthialma_backend.me.dto;

import com.africa.dinthialma_backend.contribution.codeList.Ponctualite;
import com.africa.dinthialma_backend.epargne.codeList.NatureRetrait;
import com.africa.dinthialma_backend.epargne.codeList.StatutRetrait;
import com.africa.dinthialma_backend.me.codeList.StatutCotisationDue;
import com.africa.dinthialma_backend.member.codeList.MembreStatut;
import com.africa.dinthialma_backend.paiement.codeList.MoyenPaiement;
import com.africa.dinthialma_backend.tontine.codeList.DeclenchementJackpot;
import com.africa.dinthialma_backend.tontine.codeList.TontineStatut;
import com.africa.dinthialma_backend.tontine.codeList.TontineType;
import com.africa.dinthialma_backend.tontine.codeList.UniteRythme;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.Builder;
import lombok.Getter;

@Schema(
    description =
        "Résumé « Je cotise » de l'utilisateur connecté, toutes tontines confondues"
            + " (uniquement celles où il est inscrit comme cotisant).")
@Getter
@Builder
public class MeSummaryResponse {

  @Schema(description = "Total de mes cotisations VALIDÉES, toutes tontines, en FCFA")
  private BigDecimal totalCotiseValide;

  @Schema(description = "Total de mes cotisations EN_ATTENTE de validation, en FCFA")
  private BigDecimal totalEnAttente;

  @Schema(
      description =
          "Total que j'ai reçu, toutes tontines, en FCFA : jackpots (ROTATIVE) + distributions"
              + " finales (EVENEMENTIELLE)")
  private BigDecimal totalJackpotsRecus;

  @Schema(description = "Nombre de cotisations du tour en cours restant A_PAYER", example = "2")
  private long nombreCotisationsDues;

  @Schema(
      description =
          "Somme des montants dus connus (tours en cours A_PAYER), en FCFA. Les tontines à"
              + " montant libre sans plancher n'y contribuent pas.",
      example = "10000")
  private BigDecimal montantDu;

  @Schema(description = "Détail par tontine où je cotise (non paginé : liste courte par nature)")
  private List<TontineCotisant> tontines;

  @Schema(description = "Ma situation dans une tontine où je cotise")
  @Getter
  @Builder
  public static class TontineCotisant {

    @Schema(description = "UUID de la tontine")
    private UUID tontineId;

    @Schema(description = "Nom de la tontine", example = "Famille")
    private String nom;

    @Schema(
        description = "Type de tontine",
        allowableValues = {"ROTATIVE", "EVENEMENTIELLE"})
    private TontineType tontineType;

    @Schema(
        description = "Statut de la tontine",
        allowableValues = {"BROUILLON", "ACTIVE", "SUSPENDUE", "TERMINEE"})
    private TontineStatut statut;

    @Schema(description = "Fréquence de cotisation", example = "MENSUEL")
    private String frequence;

    @Schema(description = "« Tous les N … » (B26)", example = "1")
    private Integer rythmeIntervalle;

    @Schema(description = "Unité du rythme (B26)", example = "MOIS")
    private UniteRythme rythmeUnite;

    @Schema(description = "Jour d'échéance (LUNDI…DIMANCHE, 1…31, DERNIER)", example = "30")
    private String jourEcheance;

    @Schema(description = "Heure limite de paiement HH:mm (Dakar)", example = "23:59")
    private String heureEcheance;

    @Schema(description = "Cotisations (échéances) par tour (B32)", example = "4")
    private Integer cotisationsParTour;

    @Schema(description = "Remise du jackpot possible (B32)", example = "FIN_DU_TOUR")
    private DeclenchementJackpot declenchementJackpot;

    @Schema(description = "Nom de l'événement (EVENEMENTIELLE)", nullable = true)
    private String nomEvenement;

    @Schema(description = "Date d'échéance (EVENEMENTIELLE)", nullable = true)
    private LocalDate dateEcheance;

    @Schema(description = "UUID de mon membership (tontine_membres.id)")
    private UUID monMembreId;

    @Schema(
        description = "Statut de mon membership",
        allowableValues = {"ACTIF", "SUSPENDU", "SORTI"})
    private MembreStatut monStatutMembre;

    @Schema(
        description =
            "Mon moyen de réception du jackpot (B57) ; absent = espèces si proposées, sinon le"
                + " premier moyen proposé",
        nullable = true)
    private MoyenPaiement moyenRemisePrefere;

    @Schema(description = "Moyens de cotisation acceptés par le gestionnaire (B57)")
    private List<MoyenPaiement> moyensPaiement;

    @Schema(description = "Moyens de réception du jackpot proposés aux membres (B57)")
    private List<MoyenPaiement> moyensRemise;

    @Schema(
        description =
            "Numéro Wave de réception du gestionnaire (B57), si Wave est accepté ; null sinon",
        nullable = true)
    private String numeroWave;

    @Schema(
        description =
            "Numéro Orange Money de réception du gestionnaire (B57), si Orange Money est accepté ;"
                + " null sinon",
        nullable = true)
    private String numeroOrangeMoney;

    @Schema(
        description =
            "Somme à envoyer pour une cotisation, par moyen accepté (B57), comme"
                + " `TontineResponse.montantAEnvoyer` : la cotisation, plus les frais de retrait"
                + " Orange Money du gestionnaire. Absent si le montant est libre.",
        example = "{\"CASH\": 5000, \"WAVE\": 5000, \"ORANGE_MONEY\": 5040}",
        nullable = true)
    private Map<MoyenPaiement, BigDecimal> montantAEnvoyer;

    @Schema(description = "Ma position dans l'ordre des jackpots (ROTATIVE)", nullable = true)
    private Integer ordreJackpot;

    @Schema(description = "true si j'ai déjà reçu le jackpot dans cette tontine")
    @JsonProperty("aRecuJackpot")
    private boolean aRecuJackpot;

    /** Getter explicite : cf. {@code MembreResponse#isARecuJackpot()}. */
    @JsonProperty("aRecuJackpot")
    public boolean isARecuJackpot() {
      return aRecuJackpot;
    }

    @Schema(description = "Mes cotisations VALIDÉES dans cette tontine, en FCFA")
    private BigDecimal totalCotiseValide;

    @Schema(description = "Mes cotisations EN_ATTENTE dans cette tontine, en FCFA")
    private BigDecimal totalEnAttente;

    @Schema(
        description = "Mes retraits anticipés remis (B42, événementielle) ; absent en rotative",
        example = "10000",
        nullable = true)
    private BigDecimal totalRetire;

    @Schema(
        description =
            "Mon solde d'épargne = totalCotiseValide − totalRetire (B42, événementielle) ; absent"
                + " en rotative",
        example = "36000",
        nullable = true)
    private BigDecimal solde;

    @Schema(
        description =
            "Date de mon retrait total (B42) : je ne cotise plus dans cette tontine ; null sinon",
        nullable = true)
    private LocalDateTime soldeLe;

    @Schema(
        description =
            "Mon solde de départ repris du cahier (B41), déjà inclus dans totalCotiseValide ;"
                + " absent sans reprise",
        example = "42000",
        nullable = true)
    private BigDecimal soldeReprise;

    @Schema(
        description = "Ma demande de retrait en cours (DEMANDE ou ACCEPTE, B42) ; absente sinon",
        nullable = true)
    private RetraitEnCours retraitEnCours;

    @Schema(
        description = "Début du cahier quand la tontine a commencé avant l'application (B41)",
        example = "2026-11-01",
        nullable = true)
    private LocalDate dateDebutReelle;

    @Schema(
        description =
            "Total reçu dans cette tontine (FCFA) : jackpots (ROTATIVE) ou part de la"
                + " distribution finale (EVENEMENTIELLE, mise moins commission). 0 si rien.",
        example = "50000")
    private BigDecimal totalJackpotsRecus;

    @Schema(
        description =
            "Nombre de jackpots reçus (ROTATIVE) ou 1 si la distribution finale est faite"
                + " (EVENEMENTIELLE). 0 si rien.",
        example = "1")
    private long nombreJackpotsRecus;

    @Schema(
        description =
            "Nombre de tours entièrement payés : ma cotisation VALIDÉE sur chaque échéance du"
                + " tour (B32)",
        example = "4")
    private long toursPayes;

    @Schema(
        description = "Nombre de tours générés à ce jour (croît en mode MANUEL)",
        example = "12")
    private long toursTotal;

    @Schema(description = "Tour EN_COURS – null si aucun", nullable = true)
    private CycleEnCours cycleEnCours;

    @Schema(
        description =
            "Échéances de tours déjà remis que je n'ai pas payées (B33, ROTATIVE, depuis mon"
                + " adhésion) : elles restent payables en désignant `cycleId` et `echeanceId`."
                + " Liste vide si rien")
    private List<EcheanceARegulariser> echeancesARegulariser;

    @Schema(
        description =
            "Cotisation attendue sur le tour en cours – null si aucun tour en cours, tontine non"
                + " ACTIVE ou membership non ACTIF",
        nullable = true)
    private CotisationDue cotisationDue;

    @Schema(description = "Gestionnaire (créateur) de la tontine")
    private Gestionnaire gestionnaire;
  }

  @Schema(description = "Échéance impayée d'un tour déjà remis, encore payable (B33)")
  @Getter
  @Builder
  public static class EcheanceARegulariser {

    @Schema(description = "UUID du tour (à passer dans `cycleId`)")
    private UUID cycleId;

    @Schema(description = "Numéro du tour", example = "2")
    private int numeroCycle;

    @Schema(description = "UUID de l'échéance (à passer dans `echeanceId`)")
    private UUID echeanceId;

    @Schema(description = "Rang de l'échéance dans le tour", example = "3")
    private int numeroEcheance;

    @Schema(
        description = "Limite de paiement dépassée, avec fuseau",
        example = "2026-10-31T23:59:00Z")
    private OffsetDateTime echeanceAt;

    @Schema(description = "Montant attendu en FCFA", example = "5000", nullable = true)
    private BigDecimal montant;
  }

  @Schema(description = "Demande de retrait en cours du membre (B42, lot 2)")
  @Getter
  @Builder
  public static class RetraitEnCours {

    @Schema(description = "UUID du retrait (pour l'annuler : DELETE …/retraits/{retraitId})")
    private UUID retraitId;

    @Schema(description = "DEMANDE (à traiter) ou ACCEPTE (remise à venir)")
    private StatutRetrait statut;

    @Schema(description = "PARTIEL ou TOTAL")
    private NatureRetrait nature;

    @Schema(description = "Montant demandé, en FCFA", example = "10000")
    private BigDecimal montant;

    @Schema(description = "Date de la demande")
    private LocalDateTime demandeLe;
  }

  @Schema(description = "Tour EN_COURS d'une tontine")
  @Getter
  @Builder
  public static class CycleEnCours {

    @Schema(description = "UUID du cycle")
    private UUID cycleId;

    @Schema(description = "Numéro du tour", example = "5")
    private int numeroCycle;

    @Schema(description = "Début du tour")
    private LocalDate dateDebut;

    @Schema(description = "Fin du tour")
    private LocalDate dateFin;

    @Schema(
        description = "Limite de paiement du tour (B26), avec fuseau",
        example = "2026-11-30T23:59:00Z")
    private OffsetDateTime echeanceAt;

    @Schema(description = "Nombre d'échéances de cotisation du tour (B32)", example = "4")
    private int nombreEcheances;

    @Schema(
        description =
            "Jackpot brut prévu du tour (montant × membres ACTIFS × échéances, tous gagnants"
                + " confondus, B32) – null si montant libre sans plancher",
        example = "200000",
        nullable = true)
    private BigDecimal montantJackpotPrevu;

    @Schema(
        description = "Chaque membre ACTIF a payé (VALIDÉ) chaque échéance du tour (B32)",
        example = "false")
    private boolean tousPayes;
  }

  @Schema(
      description =
          "Ma cotisation attendue sur le tour en cours, à l'échéance courante du tour (B32)")
  @Getter
  @Builder
  public static class CotisationDue {

    @Schema(
        description =
            "Montant attendu en FCFA : montant fixe, ou plancher en mode libre – null si libre"
                + " sans plancher",
        example = "5000",
        nullable = true)
    private BigDecimal montant;

    @Schema(description = "true = je choisis le montant (EVENEMENTIELLE)")
    private boolean montantLibre;

    @Schema(description = "Plancher en mode libre", nullable = true)
    private BigDecimal montantMinimum;

    @Schema(description = "Date limite de l'échéance courante (= fin du tour s'il n'en a qu'une)")
    private LocalDate dateLimite;

    @Schema(description = "Échéance courante du tour (à payer par défaut)", nullable = true)
    private UUID echeanceId;

    @Schema(description = "Rang de l'échéance courante (1 à N)", example = "2", nullable = true)
    private Integer numeroEcheance;

    @Schema(description = "Nombre d'échéances du tour", example = "4")
    private int nombreEcheances;

    @Schema(
        description = "Limite de paiement de l'échéance courante, avec fuseau",
        example = "2026-11-29T20:00:00Z",
        nullable = true)
    private OffsetDateTime echeanceAt;

    @Schema(
        description =
            "Échéances échues du tour sans déclaration retenue (à régulariser avec echeanceId)",
        example = "1")
    private int echeancesEnRetard;

    @Schema(
        description = "Situation de ma cotisation sur ce tour",
        allowableValues = {"A_PAYER", "EN_ATTENTE", "VALIDE"})
    private StatutCotisationDue statut;

    @Schema(description = "UUID de ma cotisation sur ce tour – null si A_PAYER", nullable = true)
    private UUID cotisationId;

    @Schema(
        description = "Ponctualité de ma cotisation sur ce tour (NON_DECLAREE si A_PAYER)",
        allowableValues = {"A_TEMPS", "EN_RETARD", "NON_DECLAREE"})
    private Ponctualite ponctualite;

    @Schema(
        description = "A_PAYER après un refus : motif du dernier refus sur ce tour (null sinon)",
        example = "Transfert non reçu",
        nullable = true)
    private String motifDernierRefus;
  }

  @Schema(description = "Gestionnaire d'une tontine")
  @Getter
  @Builder
  public static class Gestionnaire {

    @Schema(description = "UUID de l'utilisateur")
    private UUID id;

    @Schema(description = "Prénom", example = "Moussa")
    private String firstName;

    @Schema(description = "Nom de famille", example = "Diop")
    private String lastName;

    @Schema(description = "Téléphone normalisé (sans +)", example = "221770000001")
    private String phone;
  }
}
