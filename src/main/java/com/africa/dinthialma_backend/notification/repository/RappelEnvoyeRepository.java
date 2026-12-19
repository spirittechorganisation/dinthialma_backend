package com.africa.dinthialma_backend.notification.repository;

import com.africa.dinthialma_backend.notification.entity.RappelEnvoye;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface RappelEnvoyeRepository extends JpaRepository<RappelEnvoye, UUID> {

  /**
   * Réserve un rappel : insère la ligne si l'index unique {@code
   * uq_rappel_echeance_user_nature_canal} ne la connaît pas encore, sinon ne fait rien. Aucune
   * exception sur un doublon : une erreur levée ici marquerait la transaction à annuler et ferait
   * échouer tout le passage de l'échéance.
   *
   * @return 1 si la ligne a été créée (envoi à faire), 0 si elle existait déjà
   */
  @Modifying
  @Query(
      value =
          "INSERT INTO dinthialma.rappels_envoyes"
              + " (id, echeance_id, user_id, nature, canal, created_at, updated_at)"
              + " VALUES (:id, :echeanceId, :userId, :nature, :canal, :maintenant, :maintenant)"
              + " ON CONFLICT DO NOTHING",
      nativeQuery = true)
  int reserver(
      @Param("id") UUID id,
      @Param("echeanceId") UUID echeanceId,
      @Param("userId") UUID userId,
      @Param("nature") String nature,
      @Param("canal") String canal,
      @Param("maintenant") LocalDateTime maintenant);
}
