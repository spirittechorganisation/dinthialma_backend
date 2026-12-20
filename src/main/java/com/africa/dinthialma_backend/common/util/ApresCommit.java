package com.africa.dinthialma_backend.common.util;

import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Effets externes après l'enregistrement en base (B59, R5) : un message WhatsApp ou SMS ne part
 * qu'une fois la transaction validée, jamais pour une opération annulée. Synchrone : l'envoi a lieu
 * dans la même requête, verrous de la base déjà relâchés.
 */
@Slf4j
public final class ApresCommit {

  private ApresCommit() {}

  /**
   * Exécute {@code action} après le commit de la transaction en cours, ou tout de suite s'il n'y en
   * a pas. Si la transaction est annulée (ou son issue inconnue), exécute {@code siAnnulee} à la
   * place. Aucune exception ne remonte à l'appelant.
   */
  public static void executer(Runnable action, Runnable siAnnulee) {
    if (TransactionSynchronizationManager.isActualTransactionActive()
        && TransactionSynchronizationManager.isSynchronizationActive()) {
      TransactionSynchronizationManager.registerSynchronization(
          new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
              sansErreur(status == STATUS_COMMITTED ? action : siAnnulee);
            }
          });
      return;
    }
    sansErreur(action);
  }

  private static void sansErreur(Runnable action) {
    try {
      action.run();
    } catch (RuntimeException e) {
      log.error("Action après commit en échec : {}", e.getClass().getSimpleName());
    }
  }
}
