package com.africa.dinthialma_backend.notification.repository;

import com.africa.dinthialma_backend.notification.codeList.CanalRappel;
import com.africa.dinthialma_backend.notification.codeList.NatureRappel;
import com.africa.dinthialma_backend.notification.codeList.StatutRappel;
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

  /** Essais au plus pour un rappel WhatsApp (B59, R7). */
  int ESSAIS_MAX = 3;

  /**
   * Réserve un rappel : insère la ligne si l'index unique {@code
   * uq_rappel_echeance_user_nature_canal} ne la connaît pas encore ; sinon, rouvre un essai si le
   * précédent a échoué et qu'il en reste (B59, R7), ou ne fait rien. Aucune exception sur un
   * doublon : une erreur levée ici marquerait la transaction à annuler et ferait échouer tout le
   * passage de l'échéance.
   *
   * <p>In-app : envoyé dès la réservation ({@code notify} ne lève jamais). WhatsApp : en cours
   * jusqu'à l'issue de l'appel ({@link #terminer}).
   *
   * @return 1 si un envoi est à faire (ligne créée ou essai rouvert), 0 sinon
   */
  @Modifying
  @Query(
      value =
          "INSERT INTO dinthialma.rappels_envoyes"
              + " (id, echeance_id, user_id, nature, canal, statut, tentatives, created_at,"
              + " updated_at)"
              + " VALUES (:id, :echeanceId, :userId, :nature, :canal,"
              + " CASE WHEN :canal = 'IN_APP' THEN 'ENVOYE' ELSE 'EN_COURS' END, 1,"
              + " :maintenant, :maintenant)"
              + " ON CONFLICT (echeance_id, user_id, nature, canal) DO UPDATE"
              + " SET statut = 'EN_COURS', tentatives = rappels_envoyes.tentatives + 1,"
              + " updated_at = :maintenant"
              + " WHERE rappels_envoyes.statut = 'ECHEC'"
              + " AND rappels_envoyes.tentatives < "
              + ESSAIS_MAX,
      nativeQuery = true)
  int reserver(
      @Param("id") UUID id,
      @Param("echeanceId") UUID echeanceId,
      @Param("userId") UUID userId,
      @Param("nature") String nature,
      @Param("canal") String canal,
      @Param("maintenant") LocalDateTime maintenant);

  /** Issue d'un essai : ENVOYE, ou ECHEC (retenté au passage suivant s'il reste des essais). */
  @Modifying
  @Query(
      "UPDATE RappelEnvoye r SET r.statut = :statut, r.updatedAt = :maintenant"
          + " WHERE r.echeanceId = :echeanceId AND r.userId = :userId"
          + " AND r.nature = :nature AND r.canal = :canal")
  int terminer(
      @Param("echeanceId") UUID echeanceId,
      @Param("userId") UUID userId,
      @Param("nature") NatureRappel nature,
      @Param("canal") CanalRappel canal,
      @Param("statut") StatutRappel statut,
      @Param("maintenant") LocalDateTime maintenant);
}
