package com.africa.dinthialma_backend.caisse.dto;

import com.africa.dinthialma_backend.caisse.codeList.ReferenceMouvement;
import com.africa.dinthialma_backend.caisse.codeList.SensMouvement;
import com.africa.dinthialma_backend.caisse.codeList.TypeMouvement;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.Builder;
import lombok.Getter;

@Schema(description = "Mouvement de la caisse commune (B29)")
@Getter
@Builder(toBuilder = true)
public class MouvementCaisseResponse {

  private UUID id;
  private UUID tontineId;

  @Schema(example = "ENTREE")
  private SensMouvement sens;

  @Schema(example = "COTISATION")
  private TypeMouvement type;

  @Schema(description = "Montant, toujours positif (FCFA)", example = "5000")
  private BigDecimal montant;

  @Schema(description = "Date de l'opération (validation, remise, gel…)")
  private LocalDateTime date;

  @Schema(description = "Membership concerné (tontine_membres.id) ; absent sinon", nullable = true)
  private UUID membreId;

  @Schema(nullable = true)
  private String firstName;

  @Schema(nullable = true)
  private String lastName;

  @Schema(example = "COTISATION")
  private ReferenceMouvement referenceType;

  @Schema(
      description = "Objet à l'origine du mouvement ; absent pour un ajustement",
      nullable = true)
  private UUID referenceId;

  @Schema(example = "Cotisation validée · tour 3")
  private String libelle;

  @Schema(description = "Auteur (users.id) ; absent pour une écriture automatique", nullable = true)
  private UUID creeParId;

  @Schema(description = "Mouvement corrigé par celui-ci (mouvement inverse)", nullable = true)
  private UUID inverseDe;

  @Schema(description = "Recréé à partir de l'historique (migration V054)")
  private boolean reconstitue;
}
