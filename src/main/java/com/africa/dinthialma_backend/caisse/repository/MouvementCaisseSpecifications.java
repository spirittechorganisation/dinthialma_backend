package com.africa.dinthialma_backend.caisse.repository;

import com.africa.dinthialma_backend.caisse.codeList.TypeMouvement;
import com.africa.dinthialma_backend.caisse.entity.MouvementCaisse;
import java.time.LocalDate;
import java.util.Collection;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

/**
 * Critères combinables de la liste des mouvements ; {@code null} quand le filtre est absent (ignoré
 * par {@link Specification#allOf}).
 */
public final class MouvementCaisseSpecifications {

  private MouvementCaisseSpecifications() {}

  public static Specification<MouvementCaisse> deTontine(UUID tontineId) {
    return (root, query, cb) -> cb.equal(root.get("tontine").get("id"), tontineId);
  }

  public static Specification<MouvementCaisse> typeParmi(Collection<TypeMouvement> types) {
    if (types == null || types.isEmpty()) return null;
    return (root, query, cb) -> root.get("type").in(types);
  }

  /** À partir de ce jour inclus. */
  public static Specification<MouvementCaisse> depuis(LocalDate du) {
    if (du == null) return null;
    return (root, query, cb) ->
        cb.greaterThanOrEqualTo(root.get("dateMouvement"), du.atStartOfDay());
  }

  /** Jusqu'à ce jour inclus. */
  public static Specification<MouvementCaisse> jusquA(LocalDate au) {
    if (au == null) return null;
    return (root, query, cb) ->
        cb.lessThan(root.get("dateMouvement"), au.plusDays(1).atStartOfDay());
  }
}
