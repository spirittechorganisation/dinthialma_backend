package com.africa.dinthialma_backend.caisse.entity;

import com.africa.dinthialma_backend.auth.entity.User;
import com.africa.dinthialma_backend.caisse.codeList.ReferenceMouvement;
import com.africa.dinthialma_backend.caisse.codeList.SensMouvement;
import com.africa.dinthialma_backend.caisse.codeList.TypeMouvement;
import com.africa.dinthialma_backend.common.base.BaseEntity;
import com.africa.dinthialma_backend.member.entity.TontineMembre;
import com.africa.dinthialma_backend.tontine.entity.Tontine;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * Mouvement de la caisse commune d'une tontine (B29, V054). Écrit dans la transaction de
 * l'opération qui le provoque, jamais modifié ensuite : une correction est un mouvement inverse
 * ({@link #inverseDe}). Montant toujours positif, en francs entiers ; le sens dit s'il entre ou
 * sort.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@Entity
@Table(name = "mouvements_caisse", schema = "dinthialma")
public class MouvementCaisse extends BaseEntity {

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "tontine_id", nullable = false, updatable = false)
  private Tontine tontine;

  @Enumerated(EnumType.STRING)
  @Column(name = "sens", nullable = false, length = 10, updatable = false)
  private SensMouvement sens;

  @Enumerated(EnumType.STRING)
  @Column(name = "type", nullable = false, length = 30, updatable = false)
  private TypeMouvement type;

  /** Montant (francs entiers, > 0). */
  @Column(name = "montant", nullable = false, precision = 12, scale = 2, updatable = false)
  private BigDecimal montant;

  /** Date de l'opération (validation, remise, gel…), pas celle de l'écriture. */
  @Column(name = "date_mouvement", nullable = false, updatable = false)
  private LocalDateTime dateMouvement;

  /** Membre concerné ; vide pour une commission, une avance ou un ajustement. */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "membre_id", updatable = false)
  private TontineMembre membre;

  @Enumerated(EnumType.STRING)
  @Column(name = "reference_type", nullable = false, length = 20, updatable = false)
  private ReferenceMouvement referenceType;

  /** Objet à l'origine du mouvement ; vide pour un ajustement. */
  @Column(name = "reference_id", updatable = false)
  private UUID referenceId;

  @Column(name = "libelle", nullable = false, length = 300, updatable = false)
  private String libelle;

  /** Auteur ; vide pour une écriture automatique (régularisation, reconstitution). */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "cree_par", updatable = false)
  private User creePar;

  /** Mouvement corrigé par celui-ci (mouvement inverse) ; vide sinon. */
  @Column(name = "inverse_de", updatable = false)
  private UUID inverseDe;

  /** Recréé par la migration V054 à partir de l'historique (pas écrit en direct). */
  @Column(name = "reconstitue", nullable = false, updatable = false)
  private boolean reconstitue;
}
