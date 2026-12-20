package com.africa.dinthialma_backend.common.util;

/**
 * Masquage des identifiants personnels dans les journaux (B59, R10) : un identifiant de connexion
 * peut être un numéro ou un e-mail.
 */
public final class Masquage {

  private Masquage() {}

  /**
   * Identifiant masqué : e-mail → première lettre et domaine ({@code a***@exemple.sn}), sinon
   * numéro masqué ({@link PhoneUtils#masquer}).
   */
  public static String identifiant(String identifiant) {
    if (identifiant == null) return null;
    String id = identifiant.trim();
    int arobase = id.indexOf('@');
    if (arobase > 0) {
      return id.charAt(0) + "***" + id.substring(arobase);
    }
    return PhoneUtils.masquer(id);
  }
}
