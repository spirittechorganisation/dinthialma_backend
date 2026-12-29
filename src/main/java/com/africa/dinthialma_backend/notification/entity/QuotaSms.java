package com.africa.dinthialma_backend.notification.entity;

import com.africa.dinthialma_backend.common.base.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/** Nombre de SMS d'un jour (heure de Dakar) pour une clé : « GLOBAL » ou empreinte d'un numéro. */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@Entity
@Table(name = "sms_quotas", schema = "dinthialma")
public class QuotaSms extends BaseEntity {

  @Column(name = "jour", nullable = false)
  private LocalDate jour;

  @Column(name = "cle", nullable = false, length = 80)
  private String cle;

  @Column(name = "nombre", nullable = false)
  private int nombre;
}
