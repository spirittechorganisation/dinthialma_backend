package com.africa.dinthialma_backend.tontine.service.interfaces;

import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.paiement.codeList.MoyenPaiement;
import com.africa.dinthialma_backend.tontine.dto.DistributionFinaleResponse;
import java.util.UUID;

/** Relecture de la distribution finale d'une tontine événementielle (B51). */
public interface DistributionService {

  /**
   * Répartition finale enregistrée (clôture du dernier sous-cycle ou clôture forcée de la tontine).
   * Gestionnaire et SUPER_ADMIN : toutes les lignes ; membre : sa ligne et les totaux.
   *
   * @throws CustomException 404 tontine inconnue, 400 tontine non événementielle, 403 ni
   *     gestionnaire ni membre, 404 {@code DISTRIBUTION_NON_FAITE}
   */
  DistributionFinaleResponse lire(String keycloakId, UUID tontineId) throws CustomException;

  /**
   * Change le moyen de réception d'un membre après la distribution (B57, lot 3) : frais recalculés
   * sur sa part nette, somme versée mise à jour. Créateur ou SUPER_ADMIN ; audité.
   *
   * @throws CustomException 404 tontine, membre sans part ou {@code DISTRIBUTION_NON_FAITE}, 400
   *     tontine non événementielle ou {@code MOYEN_REMISE_NON_ACCEPTE}, 403 non gestionnaire
   */
  DistributionFinaleResponse changerMoyenRemise(
      String keycloakId, UUID tontineId, UUID membreId, MoyenPaiement moyen) throws CustomException;
}
