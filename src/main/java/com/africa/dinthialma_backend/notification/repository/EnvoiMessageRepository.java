package com.africa.dinthialma_backend.notification.repository;

import com.africa.dinthialma_backend.notification.entity.EnvoiMessage;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/** Journal des envois WhatsApp / SMS (B59, R6). */
@Repository
public interface EnvoiMessageRepository
    extends JpaRepository<EnvoiMessage, UUID>, JpaSpecificationExecutor<EnvoiMessage> {

  /** Liste filtrée, destinataire chargé avec la page (pas de requête par ligne). */
  @Override
  @EntityGraph(attributePaths = "user")
  Page<EnvoiMessage> findAll(Specification<EnvoiMessage> spec, Pageable pageable);

  /**
   * Compteurs de la période : une ligne {@code [canal, statut, type, nombre]} par combinaison
   * présente.
   */
  @Query(
      "SELECT e.canal, e.statut, e.type, COUNT(e) FROM EnvoiMessage e"
          + " WHERE e.createdAt >= :debut AND e.createdAt < :fin"
          + " GROUP BY e.canal, e.statut, e.type")
  List<Object[]> compter(@Param("debut") LocalDateTime debut, @Param("fin") LocalDateTime fin);

  /** Purge : supprime les lignes plus anciennes que {@code limite} (en une requête). */
  @Modifying
  @Query("DELETE FROM EnvoiMessage e WHERE e.createdAt < :limite")
  int purgerAvant(@Param("limite") LocalDateTime limite);
}
