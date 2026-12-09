package com.africa.dinthialma_backend.paiement.mapper;

import com.africa.dinthialma_backend.paiement.dto.FraisMoyenPaiementResponse;
import com.africa.dinthialma_backend.paiement.entity.FraisMoyenPaiement;
import org.mapstruct.Mapper;

/** Conversions du référentiel des frais (B57). */
@Mapper
public interface FraisPaiementMapper {

  FraisMoyenPaiementResponse toResponse(FraisMoyenPaiement frais);
}
