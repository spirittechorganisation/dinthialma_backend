package com.africa.dinthialma_backend.paiement.service.interfaces;

import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.paiement.codeList.MoyenPaiement;
import com.africa.dinthialma_backend.paiement.dto.FraisMoyenPaiementResponse;
import com.africa.dinthialma_backend.paiement.dto.ModifierFraisRequest;
import com.africa.dinthialma_backend.paiement.dto.RemiseParMoyen;
import com.africa.dinthialma_backend.paiement.dto.SimulationFraisRequest;
import com.africa.dinthialma_backend.paiement.dto.SimulationFraisResponse;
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

  /**
   * Frais retirés d'une somme remise à un membre par ce moyen (B57, lot 2) : frais de transfert
   * payés par celui qui envoie (Wave : 1 % arrondi au franc supérieur, plafonné), à la charge du
   * membre qui reçoit ; 0 pour les espèces et Orange Money (transfert gratuit).
   */
  BigDecimal fraisRemise(MoyenPaiement moyen, BigDecimal montant);

  /** Somme versée pour chaque moyen proposé : brut, frais retirés, versé, retrait indicatif. */
  List<RemiseParMoyen> remises(BigDecimal montant, Collection<MoyenPaiement> moyens);

  /**
   * Frais pour un montant quelconque (B58), sans effet en base : somme à envoyer pour le cotiser et
   * somme versée si on le remet, par moyen (les trois par défaut).
   */
  SimulationFraisResponse simuler(SimulationFraisRequest request);
}
