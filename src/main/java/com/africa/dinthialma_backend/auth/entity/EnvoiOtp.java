package com.africa.dinthialma_backend.auth.entity;

import com.africa.dinthialma_backend.common.base.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * Demande d'envoi d'OTP (SE07, V045) : journal servant à limiter les envois par numéro et par
 * heure, tous motifs confondus, et par adresse IP (V056). Le code lui-même n'y figure pas.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@Entity
@Table(name = "envois_otp", schema = "dinthialma")
public class EnvoiOtp extends BaseEntity {

  @Column(name = "phone", nullable = false, length = 30)
  private String phone;

  @Column(name = "purpose", nullable = false, length = 30)
  private String purpose;

  /**
   * Empreinte de l'adresse IP du demandeur (HMAC, jamais l'adresse en clair) ; vide hors requête
   * HTTP et pour les envois antérieurs à V056.
   */
  @Column(name = "ip_empreinte", length = 64)
  private String ipEmpreinte;
}
