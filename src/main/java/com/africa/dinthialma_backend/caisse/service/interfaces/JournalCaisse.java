package com.africa.dinthialma_backend.caisse.service.interfaces;

import com.africa.dinthialma_backend.auth.entity.User;
import com.africa.dinthialma_backend.caisse.codeList.SensMouvement;
import com.africa.dinthialma_backend.caisse.entity.MouvementCaisse;
import com.africa.dinthialma_backend.contribution.entity.Cotisation;
import com.africa.dinthialma_backend.epargne.entity.RetraitEpargne;
import com.africa.dinthialma_backend.tontine.entity.CycleGagnant;
import com.africa.dinthialma_backend.tontine.entity.CycleTontine;
import com.africa.dinthialma_backend.tontine.entity.DistributionEvenementielle;
import com.africa.dinthialma_backend.tontine.entity.Tontine;
import java.math.BigDecimal;
import java.util.List;

/**
 * Écriture des mouvements de la caisse commune (B29, lot 1). Chaque méthode rejoint la transaction
 * de l'opération qui la provoque : opération annulée, mouvement annulé. Un mouvement n'est jamais
 * modifié ; une correction est un mouvement inverse. Montant nul : rien n'est écrit. {@code par}
 * vide = écriture automatique.
 */
public interface JournalCaisse {

  /** Entrée COTISATION : la cotisation vient de devenir VALIDE (validation ou saisie admin). */
  MouvementCaisse cotisationValidee(Cotisation cotisation, User par);

  /**
   * Montant d'une cotisation VALIDE corrigé : mouvement inverse de l'entrée en cours, puis nouvelle
   * entrée au nouveau montant.
   */
  void cotisationCorrigee(Cotisation cotisation, BigDecimal ancienMontant, User par);

  /**
   * Cotisation VALIDE annulée (refus ou suppression après validation) : mouvement inverse de son
   * entrée en cours. Aucun chemin ne le permet au lot 1 ; prêt pour les suivants.
   */
  void cotisationAnnulee(Cotisation cotisation, User par, String motif);

  /** Entrées SOLDE_DEPART au gel de la reprise (B41) : une par cotisation REPRISE. */
  void soldesDepartFiges(Tontine tontine, List<Cotisation> soldes, User par);

  /**
   * Remise d'un tour rotatif : sortie COMMISSION_GESTIONNAIRE et entrée AVANCE_GESTIONNAIRE (B33).
   */
  void tourRemis(CycleTontine cycle, User par);

  /** Sortie JACKPOT vers un gagnant (montant brut : remise ou complément de régularisation). */
  void jackpotRemis(CycleGagnant gagnant, BigDecimal montant, boolean complement, User par);

  /**
   * Régularisation d'un tour remis (B33) : écart de commission (sortie si elle augmente) et écart
   * d'avance (AVANCE_GESTIONNAIRE si elle augmente, REMBOURSEMENT_AVANCE si elle baisse).
   */
  void tourRegularise(CycleTontine cycle, BigDecimal ecartCommission, BigDecimal ecartAvance);

  /** Répartition finale : une sortie DISTRIBUTION par part, puis la commission totale. */
  void distributionFinale(CycleTontine cycle, List<DistributionEvenementielle> parts, User par);

  /** Sortie RETRAIT : retrait d'épargne remis (montant brut). */
  MouvementCaisse retraitRemis(RetraitEpargne retrait, User par);

  /** Retrait remis puis annulé : mouvement inverse (entrée). */
  void retraitAnnule(RetraitEpargne retrait, User par, String motif);

  /** AJUSTEMENT du super-admin. */
  MouvementCaisse ajustement(
      Tontine tontine, SensMouvement sens, BigDecimal montant, String motif, User par);
}
