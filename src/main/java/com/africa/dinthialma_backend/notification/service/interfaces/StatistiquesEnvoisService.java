package com.africa.dinthialma_backend.notification.service.interfaces;

import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.notification.dto.StatistiquesEnvoisResponse;
import java.time.LocalDate;

/** Compteurs des envois WhatsApp / SMS et solde SMS pour la console (SUPER_ADMIN). */
public interface StatistiquesEnvoisService {

  /**
   * Compteurs de {@code du} à {@code au} inclus (défaut : aujourd'hui, heure de Dakar) ; 403 sans
   * le rôle SUPER_ADMIN, 400 {@code INVALID_PARAMETER} si {@code du} est après {@code au}.
   */
  StatistiquesEnvoisResponse statistiques(String keycloakId, LocalDate du, LocalDate au)
      throws CustomException;
}
