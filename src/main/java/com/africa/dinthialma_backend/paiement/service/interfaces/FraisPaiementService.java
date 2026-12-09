package com.africa.dinthialma_backend.paiement.service.interfaces;

import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.paiement.codeList.MoyenPaiement;
import com.africa.dinthialma_backend.paiement.dto.FraisMoyenPaiementResponse;
import com.africa.dinthialma_backend.paiement.dto.ModifierFraisRequest;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Référentiel des frais des opérateurs et montants à envoyer (B57). */
public interface FraisPaiementService {

  /** Frais en vigueur (public : le front les affiche, sans taux en dur). */
  List<FraisMoyenPaiementResponse> lister();

  /** Modifie le taux et le plafond d'une ligne du référentiel (SUPER_ADMIN), audité. */
  FraisMoyenPaiementResponse modifier(String keycloakId, UUID fraisId, ModifierFraisRequest request)
      throws CustomException;

  /**
   * Somme que le membre envoie pour une cotisation, par moyen accepté : la cotisation, plus les
   * frais de retrait que le gestionnaire paiera chez l'opérateur (Orange Money : 0,8 %, arrondi au
   * franc supérieur : 5 000 → 5 040). Les frais de transfert payés par celui qui envoie (Wave) sont
   * prélevés par l'opérateur à part : rien à ajouter. Le montant enregistré reste la cotisation.
   *
   * @return montant à envoyer par moyen, dans l'ordre des moyens ; vide sans cotisation fixe
   */
  Map<MoyenPaiement, BigDecimal> montantsAEnvoyer(
      BigDecimal cotisation, Collection<MoyenPaiement> moyens);
}
