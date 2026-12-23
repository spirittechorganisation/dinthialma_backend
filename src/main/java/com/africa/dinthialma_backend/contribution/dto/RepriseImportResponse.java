package com.africa.dinthialma_backend.contribution.dto;

import com.africa.dinthialma_backend.contribution.codeList.MotifRejetCahier;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.Builder;
import lombok.Getter;

@Schema(
    description =
        "Rapport d'import du cahier (B41, lot 3), ligne par ligne. Tout ou rien : une seule ligne"
            + " rejetée et rien n'est écrit (400 `REPRISE_IMPORT_REJETE`, ce rapport dans `data`).")
@Getter
@Builder
public class RepriseImportResponse {

  @Schema(description = "true : simulation, rien n'a été écrit")
  private boolean simulation;

  @Schema(description = "true : les lignes ont été enregistrées")
  private boolean importe;

  @Schema(description = "Lignes de versement lues (hors en-tête et lignes vides)", example = "312")
  private int nombreLignes;

  @Schema(example = "312")
  private int lignesAcceptees;

  @Schema(example = "0")
  private int lignesRejetees;

  @Schema(description = "Total des lignes acceptées, en FCFA", example = "624000")
  private BigDecimal total;

  @Schema(description = "Membres concernés par les lignes acceptées", example = "12")
  private int nombreMembres;

  @Schema(
      description = "Date du premier versement accepté : nouveau début du cahier",
      example = "2026-09-01")
  private LocalDate premiereDate;

  @Schema(description = "Date du dernier versement accepté", example = "2026-12-18")
  private LocalDate derniereDate;

  @Schema(description = "Toutes les lignes, dans l'ordre du fichier")
  private List<Ligne> lignes;

  @Schema(name = "LigneImportCahier", description = "Une ligne du fichier et son sort")
  @Getter
  @Builder
  public static class Ligne {

    @Schema(description = "Numéro de la ligne dans le fichier (l'en-tête est la ligne 1)")
    private int numero;

    @Schema(description = "Téléphone tel qu'écrit dans le fichier")
    private String telephone;

    @Schema(description = "Membre reconnu ; null si la ligne est rejetée avant")
    private UUID membreId;

    private String firstName;

    private String lastName;

    @Schema(description = "Date lue ; null si illisible")
    private LocalDate date;

    @Schema(description = "Montant lu, en FCFA ; null si illisible")
    private BigDecimal montant;

    private String note;

    @Schema(description = "true : ligne acceptée")
    private boolean acceptee;

    @Schema(description = "Motif du rejet ; null si acceptée")
    private MotifRejetCahier motif;

    @Schema(description = "Explication du rejet, lisible par le gestionnaire")
    private String message;
  }
}
