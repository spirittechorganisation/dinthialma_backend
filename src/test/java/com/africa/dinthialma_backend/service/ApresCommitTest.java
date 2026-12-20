package com.africa.dinthialma_backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.africa.dinthialma_backend.common.util.ApresCommit;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@DisplayName("ApresCommit – effets externes après l'enregistrement en base (B59, R5)")
class ApresCommitTest {

  private final List<String> faits = new ArrayList<>();

  @AfterEach
  void nettoyer() {
    if (TransactionSynchronizationManager.isSynchronizationActive()) {
      TransactionSynchronizationManager.clearSynchronization();
    }
    TransactionSynchronizationManager.setActualTransactionActive(false);
  }

  private static void ouvrir() {
    TransactionSynchronizationManager.initSynchronization();
    TransactionSynchronizationManager.setActualTransactionActive(true);
  }

  private static void fermer(int statut) {
    List<TransactionSynchronization> s = TransactionSynchronizationManager.getSynchronizations();
    TransactionSynchronizationManager.clearSynchronization();
    TransactionSynchronizationManager.setActualTransactionActive(false);
    s.forEach(x -> x.afterCompletion(statut));
  }

  @Test
  @DisplayName("sans transaction : exécuté tout de suite")
  void sansTransaction() {
    ApresCommit.executer(() -> faits.add("envoi"), () -> faits.add("annulé"));
    assertThat(faits).containsExactly("envoi");
  }

  @Test
  @DisplayName("transaction validée : exécuté après le commit, pas avant")
  void commit() {
    ouvrir();
    ApresCommit.executer(() -> faits.add("envoi"), () -> faits.add("annulé"));
    assertThat(faits).isEmpty();
    fermer(TransactionSynchronization.STATUS_COMMITTED);
    assertThat(faits).containsExactly("envoi");
  }

  @Test
  @DisplayName("transaction annulée ou issue inconnue : seulement l'action d'annulation")
  void annulation() {
    ouvrir();
    ApresCommit.executer(() -> faits.add("envoi"), () -> faits.add("annulé"));
    fermer(TransactionSynchronization.STATUS_ROLLED_BACK);
    ouvrir();
    ApresCommit.executer(() -> faits.add("envoi"), () -> faits.add("inconnu"));
    fermer(TransactionSynchronization.STATUS_UNKNOWN);
    assertThat(faits).containsExactly("annulé", "inconnu");
  }

  @Test
  @DisplayName("synchronisation sans vraie transaction (SUPPORTS) : exécuté tout de suite")
  void synchronisationSansTransaction() {
    TransactionSynchronizationManager.initSynchronization();
    ApresCommit.executer(() -> faits.add("envoi"), () -> faits.add("annulé"));
    assertThat(faits).containsExactly("envoi");
  }

  @Test
  @DisplayName("une action qui lève : aucune exception chez l'appelant ni au commit")
  void erreurAvalee() {
    Runnable panne =
        () -> {
          throw new IllegalStateException("panne");
        };
    assertThatCode(() -> ApresCommit.executer(panne, panne)).doesNotThrowAnyException();
    ouvrir();
    ApresCommit.executer(panne, panne);
    assertThatCode(() -> fermer(TransactionSynchronization.STATUS_COMMITTED))
        .doesNotThrowAnyException();
  }
}
