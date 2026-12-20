package com.africa.dinthialma_backend.notification.service.interfaces;

import com.africa.dinthialma_backend.notification.codeList.CanalEnvoi;
import com.africa.dinthialma_backend.notification.codeList.CategorieWhatsapp;
import com.africa.dinthialma_backend.notification.codeList.StatutEnvoi;
import com.africa.dinthialma_backend.notification.codeList.TypeMessage;

/**
 * Journal des envois WhatsApp / SMS (B59, R6) : une ligne par essai, sans le texte ni le numéro en
 * clair. N'échoue jamais : un journal indisponible n'empêche aucun envoi.
 */
@FunctionalInterface
public interface JournalEnvois {

  /** Aucun journal : services de messagerie construits hors de Spring (tests unitaires). */
  JournalEnvois AUCUN = trace -> {};

  /** Enregistre un essai, dans sa propre transaction. */
  void enregistrer(Trace trace);

  /**
   * Un essai d'envoi.
   *
   * @param telephone numéro du destinataire, servant seulement à retrouver l'utilisateur (jamais
   *     enregistré)
   * @param famille famille du message, {@code null} pour un message libre
   * @param erreur type d'exception ou motif court, {@code null} si aucun
   */
  record Trace(
      CanalEnvoi canal,
      CategorieWhatsapp famille,
      TypeMessage type,
      String telephone,
      StatutEnvoi statut,
      String erreur,
      long dureeMs) {}
}
