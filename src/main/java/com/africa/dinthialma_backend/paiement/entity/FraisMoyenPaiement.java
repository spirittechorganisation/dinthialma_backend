package com.africa.dinthialma_backend.paiement.entity;

import com.africa.dinthialma_backend.common.base.BaseEntity;
import com.africa.dinthialma_backend.paiement.codeList.MoyenPaiement;
import com.africa.dinthialma_backend.paiement.codeList.OperationFrais;
import com.africa.dinthialma_backend.paiement.codeList.PayeurFrais;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * Frais d'un opérateur pour une opération (B57) : taux en %, plafond éventuel, qui les paie.
 * Référentiel modifiable par le SUPER_ADMIN, sans nouvelle version de l'application.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@Entity
@Table(name = "frais_moyens_paiement", schema = "dinthialma")
public class FraisMoyenPaiement extends BaseEntity {

  @Enumerated(EnumType.STRING)
  @Column(name = "moyen", nullable = false, length = 20)
  private MoyenPaiement moyen;

  @Enumerated(EnumType.STRING)
  @Column(name = "operation", nullable = false, length = 20)
  private OperationFrais operation;

  /** Taux en pourcentage (1.00 = 1 %). */
  @Column(name = "taux", nullable = false, precision = 5, scale = 2)
  private BigDecimal taux;

  /** Plafond des frais en francs ; null = sans plafond. */
  @Column(name = "plafond", precision = 12, scale = 2)
  private BigDecimal plafond;

  @Enumerated(EnumType.STRING)
  @Column(name = "paye_par", nullable = false, length = 20)
  private PayeurFrais payePar;

  @Column(name = "deleted_at")
  private LocalDateTime deletedAt;
}
