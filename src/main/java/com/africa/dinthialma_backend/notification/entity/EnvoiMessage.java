package com.africa.dinthialma_backend.notification.entity;

import com.africa.dinthialma_backend.auth.entity.User;
import com.africa.dinthialma_backend.common.base.BaseEntity;
import com.africa.dinthialma_backend.notification.codeList.CanalEnvoi;
import com.africa.dinthialma_backend.notification.codeList.CategorieWhatsapp;
import com.africa.dinthialma_backend.notification.codeList.StatutEnvoi;
import com.africa.dinthialma_backend.notification.codeList.TypeMessage;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * Essai d'envoi d'un message WhatsApp ou SMS (B59, R6) : jamais le texte ni le numéro. Conservé 90
 * jours.
 */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@Entity
@Table(name = "envois_messages", schema = "dinthialma")
public class EnvoiMessage extends BaseEntity {

  @Enumerated(EnumType.STRING)
  @Column(name = "canal", nullable = false, length = 20)
  private CanalEnvoi canal;

  /** Famille du message ; vide pour un message libre. */
  @Enumerated(EnumType.STRING)
  @Column(name = "famille", length = 20)
  private CategorieWhatsapp famille;

  @Enumerated(EnumType.STRING)
  @Column(name = "type", nullable = false, length = 40)
  private TypeMessage type;

  /** Destinataire retrouvé par son numéro ; vide si le numéro n'est pas en base. */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "user_id")
  private User user;

  /** Tontine concernée, quand l'appelant la connaît. */
  @Column(name = "tontine_id")
  private UUID tontineId;

  @Enumerated(EnumType.STRING)
  @Column(name = "statut", nullable = false, length = 20)
  private StatutEnvoi statut;

  /** Type d'exception ou motif court, sans donnée personnelle. */
  @Column(name = "erreur", length = 200)
  private String erreur;

  @Column(name = "duree_ms", nullable = false)
  private long dureeMs;
}
