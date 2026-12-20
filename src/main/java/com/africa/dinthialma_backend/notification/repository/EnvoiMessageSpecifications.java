package com.africa.dinthialma_backend.notification.repository;

import com.africa.dinthialma_backend.notification.codeList.CanalEnvoi;
import com.africa.dinthialma_backend.notification.codeList.CategorieWhatsapp;
import com.africa.dinthialma_backend.notification.codeList.StatutEnvoi;
import com.africa.dinthialma_backend.notification.entity.EnvoiMessage;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

/**
 * Critères combinables du journal des envois ; {@code null} quand le filtre est absent (ignoré par
 * {@link Specification#allOf}).
 */
public final class EnvoiMessageSpecifications {

  private EnvoiMessageSpecifications() {}

  public static Specification<EnvoiMessage> statutParmi(Collection<StatutEnvoi> statuts) {
    if (statuts == null || statuts.isEmpty()) return null;
    return (root, query, cb) -> root.get("statut").in(statuts);
  }

  public static Specification<EnvoiMessage> canal(CanalEnvoi canal) {
    if (canal == null) return null;
    return (root, query, cb) -> cb.equal(root.get("canal"), canal);
  }

  public static Specification<EnvoiMessage> famille(CategorieWhatsapp famille) {
    if (famille == null) return null;
    return (root, query, cb) -> cb.equal(root.get("famille"), famille);
  }

  public static Specification<EnvoiMessage> destinataire(UUID userId) {
    if (userId == null) return null;
    return (root, query, cb) -> cb.equal(root.get("user").get("id"), userId);
  }

  /** Depuis {@code depuis} inclus. */
  public static Specification<EnvoiMessage> depuis(LocalDateTime depuis) {
    if (depuis == null) return null;
    return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("createdAt"), depuis);
  }

  /** Avant {@code avant} exclu. */
  public static Specification<EnvoiMessage> avant(LocalDateTime avant) {
    if (avant == null) return null;
    return (root, query, cb) -> cb.lessThan(root.get("createdAt"), avant);
  }
}
