package com.africa.dinthialma_backend.paiement.repository;

import com.africa.dinthialma_backend.paiement.codeList.MoyenPaiement;
import com.africa.dinthialma_backend.paiement.codeList.OperationFrais;
import com.africa.dinthialma_backend.paiement.entity.FraisMoyenPaiement;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/** Référentiel des frais des opérateurs (B57). */
@Repository
public interface FraisMoyenPaiementRepository extends JpaRepository<FraisMoyenPaiement, UUID> {

  List<FraisMoyenPaiement> findByDeletedAtIsNullOrderByMoyenAscOperationAsc();

  Optional<FraisMoyenPaiement> findByIdAndDeletedAtIsNull(UUID id);

  Optional<FraisMoyenPaiement> findByMoyenAndOperationAndDeletedAtIsNull(
      MoyenPaiement moyen, OperationFrais operation);
}
