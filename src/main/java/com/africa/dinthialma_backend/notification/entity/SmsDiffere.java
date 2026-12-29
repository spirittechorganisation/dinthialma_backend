package com.africa.dinthialma_backend.notification.entity;

import com.africa.dinthialma_backend.common.base.BaseEntity;
import com.africa.dinthialma_backend.notification.codeList.TypeMessage;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * SMS demandé pendant les heures calmes (22 h – 6 h), envoyé à partir de {@link #envoyerApres} puis
 * supprimé. Jamais un OTP.
 */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@Entity
@Table(name = "sms_differes", schema = "dinthialma")
public class SmsDiffere extends BaseEntity {

  @Column(name = "telephone", nullable = false, length = 20)
  private String telephone;

  @Enumerated(EnumType.STRING)
  @Column(name = "type", nullable = false, length = 40)
  private TypeMessage type;

  @Column(name = "texte", nullable = false, length = 400)
  private String texte;

  @Column(name = "envoyer_apres", nullable = false)
  private LocalDateTime envoyerApres;
}
