package com.africa.dinthialma_backend.common.util;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Empreinte non réversible d'une donnée personnelle (adresse IP) : HMAC-SHA-256 avec une clé
 * secrète. Sans la clé, une adresse IPv4 ne se retrouve pas en essayant toutes les valeurs.
 */
public final class Empreintes {

  private Empreintes() {}

  /** Empreinte hexadécimale (64 caractères) de {@code valeur} avec la clé {@code cle}. */
  public static String hmac(String cle, String valeur) {
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(cle.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
      return HexFormat.of().formatHex(mac.doFinal(valeur.getBytes(StandardCharsets.UTF_8)));
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("HMAC-SHA-256 indisponible", e);
    }
  }
}
