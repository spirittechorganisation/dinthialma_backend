package com.africa.dinthialma_backend.paiement.entity;

import com.africa.dinthialma_backend.paiement.codeList.MoyenPaiement;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/** Liste de moyens de paiement stockée en texte : {@code CASH,WAVE,ORANGE_MONEY} (B57). */
@Converter
public class MoyensPaiementConverter implements AttributeConverter<List<MoyenPaiement>, String> {

  @Override
  public String convertToDatabaseColumn(List<MoyenPaiement> moyens) {
    if (moyens == null) {
      return null;
    }
    return moyens.stream().map(MoyenPaiement::name).collect(Collectors.joining(","));
  }

  @Override
  public List<MoyenPaiement> convertToEntityAttribute(String valeur) {
    if (valeur == null || valeur.isBlank()) {
      return null;
    }
    return Arrays.stream(valeur.split(",")).map(String::trim).map(MoyenPaiement::valueOf).toList();
  }
}
