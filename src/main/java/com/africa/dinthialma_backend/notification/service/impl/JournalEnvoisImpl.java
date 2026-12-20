package com.africa.dinthialma_backend.notification.service.impl;

import com.africa.dinthialma_backend.auth.repository.UserRepository;
import com.africa.dinthialma_backend.notification.entity.EnvoiMessage;
import com.africa.dinthialma_backend.notification.repository.EnvoiMessageRepository;
import com.africa.dinthialma_backend.notification.service.interfaces.JournalEnvois;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Écrit le journal des envois (B59, R6) dans une transaction séparée : appelé après le commit de
 * l'opération (R5) ou pendant un passage planifié, il ne touche jamais à la transaction de
 * l'appelant. Une erreur d'écriture est journalisée et ignorée.
 */
@Slf4j
@Service
public class JournalEnvoisImpl implements JournalEnvois {

  /** Longueur de la colonne {@code erreur}. */
  static final int ERREUR_MAX = 200;

  private final EnvoiMessageRepository repository;
  private final UserRepository userRepository;
  private final TransactionTemplate transaction;

  public JournalEnvoisImpl(
      EnvoiMessageRepository repository,
      UserRepository userRepository,
      PlatformTransactionManager transactionManager) {
    this.repository = repository;
    this.userRepository = userRepository;
    this.transaction = new TransactionTemplate(transactionManager);
    this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
  }

  @Override
  public void enregistrer(Trace trace) {
    try {
      transaction.executeWithoutResult(statut -> repository.save(ligne(trace)));
    } catch (RuntimeException e) {
      log.warn(
          "Journal des envois non écrit ({} {}) : {}",
          trace.canal(),
          trace.type(),
          e.getClass().getSimpleName());
    }
  }

  private EnvoiMessage ligne(Trace trace) {
    return EnvoiMessage.builder()
        .canal(trace.canal())
        .famille(trace.famille())
        .type(trace.type())
        .user(
            trace.telephone() == null
                ? null
                : userRepository.findByPhone(trace.telephone()).orElse(null))
        .statut(trace.statut())
        .erreur(tronquer(trace.erreur()))
        .dureeMs(trace.dureeMs())
        .build();
  }

  private static String tronquer(String erreur) {
    return erreur == null || erreur.length() <= ERREUR_MAX
        ? erreur
        : erreur.substring(0, ERREUR_MAX);
  }
}
