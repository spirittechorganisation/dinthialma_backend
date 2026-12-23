package com.africa.dinthialma_backend.caisse.mapper;

import com.africa.dinthialma_backend.caisse.dto.MouvementCaisseResponse;
import com.africa.dinthialma_backend.caisse.entity.MouvementCaisse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/** Conversions des mouvements de caisse (B29). */
@Mapper
public interface MouvementCaisseMapper {

  @Mapping(target = "tontineId", source = "tontine.id")
  @Mapping(target = "date", source = "dateMouvement")
  @Mapping(target = "membreId", source = "membre.id")
  @Mapping(target = "firstName", source = "membre.user.firstName")
  @Mapping(target = "lastName", source = "membre.user.lastName")
  @Mapping(target = "creeParId", source = "creePar.id")
  MouvementCaisseResponse toResponse(MouvementCaisse mouvement);
}
