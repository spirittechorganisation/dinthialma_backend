package com.africa.dinthialma_backend.caisse.service.interfaces;

import com.africa.dinthialma_backend.caisse.codeList.TypeMouvement;
import com.africa.dinthialma_backend.caisse.dto.AjustementCaisseRequest;
import com.africa.dinthialma_backend.caisse.dto.CaisseResponse;
import com.africa.dinthialma_backend.caisse.dto.MouvementCaisseResponse;
import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.common.util.FichierExport;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Lecture de la caisse commune d'une tontine et ajustement du super-admin (B29, lot 1). Lecture :
 * gestionnaire et super-admin toujours ; membres (ACTIF, SUSPENDU, SORTI) si {@code
 * visibiliteCaisse = MEMBRES}, sinon 403 {@code CAISSE_NON_VISIBLE}.
 */
public interface CaisseService {

  /** Solde, totaux et reprise encore ouverte. */
  CaisseResponse lire(String keycloakId, UUID tontineId) throws CustomException;

  /** Mouvements, filtres facultatifs (types, période incluse). */
  Page<MouvementCaisseResponse> mouvements(
      String keycloakId,
      UUID tontineId,
      List<TypeMouvement> types,
      LocalDate du,
      LocalDate au,
      Pageable pageable)
      throws CustomException;

  /** Export CSV des mouvements (mêmes filtres et mêmes droits que la liste). */
  FichierExport exporter(
      String keycloakId,
      UUID tontineId,
      List<TypeMouvement> types,
      LocalDate du,
      LocalDate au,
      String format)
      throws CustomException;

  /** Ajustement (SUPER_ADMIN seulement), motif obligatoire, audité. */
  MouvementCaisseResponse ajuster(
      String keycloakId, UUID tontineId, AjustementCaisseRequest request) throws CustomException;
}
