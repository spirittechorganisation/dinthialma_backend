package com.africa.dinthialma_backend.caisse.repository;

import com.africa.dinthialma_backend.caisse.codeList.ReferenceMouvement;
import com.africa.dinthialma_backend.caisse.codeList.SensMouvement;
import com.africa.dinthialma_backend.caisse.codeList.TypeMouvement;
import com.africa.dinthialma_backend.caisse.entity.MouvementCaisse;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Mouvements de caisse (B29) : écriture seule, jamais de mise à jour. */
public interface MouvementCaisseRepository
    extends JpaRepository<MouvementCaisse, UUID>, JpaSpecificationExecutor<MouvementCaisse> {

  /** Total des mouvements d'un sens pour une tontine (0 si aucun). */
  @Query(
      "SELECT COALESCE(SUM(m.montant), 0) FROM MouvementCaisse m"
          + " WHERE m.tontine.id = :tontineId AND m.sens = :sens")
  BigDecimal totalParSens(@Param("tontineId") UUID tontineId, @Param("sens") SensMouvement sens);

  /** Mouvements d'un type écrits pour un objet, les plus récents d'abord. */
  List<MouvementCaisse> findByReferenceTypeAndReferenceIdAndTypeOrderByCreatedAtDesc(
      ReferenceMouvement referenceType, UUID referenceId, TypeMouvement type);

  /** Le mouvement a déjà été corrigé par un mouvement inverse. */
  boolean existsByInverseDe(UUID mouvementId);
}
