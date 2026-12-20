package com.africa.dinthialma_backend.notification.service.interfaces;

import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.notification.dto.EnvoiMessageResponse;
import com.africa.dinthialma_backend.notification.dto.FiltresEnvois;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/** Lecture et conservation du journal des envois WhatsApp / SMS (B59, R6). */
public interface EnvoiMessageService {

  /** Durée de conservation du journal. */
  int CONSERVATION_JOURS = 90;

  /** Journal filtré, SUPER_ADMIN seulement (403 sinon). */
  Page<EnvoiMessageResponse> lister(String keycloakId, FiltresEnvois filtres, Pageable pageable)
      throws CustomException;

  /** Supprime les lignes de plus de {@link #CONSERVATION_JOURS} jours ; renvoie leur nombre. */
  int purger();
}
