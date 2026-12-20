package com.africa.dinthialma_backend.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.africa.dinthialma_backend.common.util.Masquage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Masquage des identifiants dans les journaux (B59, R10)")
class MasquageTest {

  @Test
  @DisplayName("numéro : 3 premiers et 2 derniers chiffres ; e-mail : initiale et domaine")
  void identifiants() {
    assertThat(Masquage.identifiant("221770000101")).isEqualTo("221*******01");
    assertThat(Masquage.identifiant(" +221770000101 ")).isEqualTo("221*******01");
    assertThat(Masquage.identifiant("awa.diop@exemple.sn")).isEqualTo("a***@exemple.sn");
    assertThat(Masquage.identifiant(null)).isNull();
  }
}
