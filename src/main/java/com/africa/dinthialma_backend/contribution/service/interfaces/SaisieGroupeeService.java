package com.africa.dinthialma_backend.contribution.service.interfaces;

import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.contribution.dto.SaisieGroupeeRequest;
import com.africa.dinthialma_backend.contribution.dto.SaisieGroupeeResponse;
import java.util.UUID;

/** Saisie groupée des encaissements par le gestionnaire (B49). */
public interface SaisieGroupeeService {

  /**
   * Enregistre une cotisation VALIDE par ligne, comme {@code POST /cotisations/admin}, chacune dans
   * sa propre transaction : une ligne refusée n'annule pas les autres (résultat et code par ligne).
   * Tontine introuvable : 404 ; appelant ni créateur ni SUPER_ADMIN : 403, pour tout le lot.
   */
  SaisieGroupeeResponse enregistrer(String keycloakId, UUID tontineId, SaisieGroupeeRequest request)
      throws CustomException;
}
