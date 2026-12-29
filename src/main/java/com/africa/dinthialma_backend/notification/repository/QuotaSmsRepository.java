package com.africa.dinthialma_backend.notification.repository;

import com.africa.dinthialma_backend.notification.entity.QuotaSms;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface QuotaSmsRepository extends JpaRepository<QuotaSms, UUID> {

  /**
   * Réserve un SMS sur le compteur du jour : crée la ligne à 1, ou l'augmente de 1 tant qu'elle est
   * sous {@code limite} (atomique, index unique {@code uq_sms_quotas_jour_cle}).
   *
   * @return 1 si réservé, 0 si la limite est atteinte
   */
  @Modifying
  @Query(
      value =
          "INSERT INTO dinthialma.sms_quotas (id, jour, cle, nombre, created_at, updated_at)"
              + " VALUES (:id, :jour, :cle, 1, :maintenant, :maintenant)"
              + " ON CONFLICT (jour, cle) DO UPDATE"
              + " SET nombre = dinthialma.sms_quotas.nombre + 1, updated_at = :maintenant"
              + " WHERE dinthialma.sms_quotas.nombre < :limite",
      nativeQuery = true)
  int reserver(
      @Param("id") UUID id,
      @Param("jour") LocalDate jour,
      @Param("cle") String cle,
      @Param("limite") int limite,
      @Param("maintenant") LocalDateTime maintenant);

  /** Rend un SMS réservé mais non parti (échec du fournisseur, plafond global atteint). */
  @Modifying
  @Query(
      "UPDATE QuotaSms q SET q.nombre = q.nombre - 1"
          + " WHERE q.jour = :jour AND q.cle = :cle AND q.nombre > 0")
  int liberer(@Param("jour") LocalDate jour, @Param("cle") String cle);

  /** Nombre réservé ce jour sur ce compteur (0 sans ligne). */
  @Query("SELECT COALESCE(SUM(q.nombre), 0) FROM QuotaSms q WHERE q.jour = :jour AND q.cle = :cle")
  long nombre(@Param("jour") LocalDate jour, @Param("cle") String cle);

  /** Compteurs des jours antérieurs à {@code jour}. */
  @Modifying
  @Query("DELETE FROM QuotaSms q WHERE q.jour < :jour")
  int purgerAvant(@Param("jour") LocalDate jour);
}
