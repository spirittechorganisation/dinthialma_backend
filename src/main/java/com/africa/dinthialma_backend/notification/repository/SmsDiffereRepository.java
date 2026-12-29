package com.africa.dinthialma_backend.notification.repository;

import com.africa.dinthialma_backend.notification.entity.SmsDiffere;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface SmsDiffereRepository extends JpaRepository<SmsDiffere, UUID> {

  /**
   * SMS dont l'heure est venue, verrouillés pour cette instance ({@code SKIP LOCKED} : une autre
   * instance prend les suivants, aucun SMS ne part deux fois).
   */
  @Query(
      value =
          "SELECT * FROM dinthialma.sms_differes WHERE envoyer_apres <= :maintenant"
              + " ORDER BY envoyer_apres, created_at LIMIT :nombre FOR UPDATE SKIP LOCKED",
      nativeQuery = true)
  List<SmsDiffere> aEnvoyer(
      @Param("maintenant") LocalDateTime maintenant, @Param("nombre") int nombre);
}
