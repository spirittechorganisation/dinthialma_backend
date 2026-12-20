package com.africa.dinthialma_backend.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.africa.dinthialma_backend.common.exception.ApiExceptionHandler;
import com.africa.dinthialma_backend.common.exception.ErrorCode;
import com.africa.dinthialma_backend.common.response.CustomResponse;
import java.sql.SQLException;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@DisplayName("Contrainte en base violée → 409 avec code métier (B59, R8)")
class ContraintesEnBaseTest {

  private final ApiExceptionHandler handler = new ApiExceptionHandler();

  private CustomResponse reponse(DataIntegrityViolationException ex) {
    ResponseEntity<CustomResponse> r = handler.handleDataIntegrityViolation(ex);
    assertThat(r.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    return r.getBody();
  }

  @Test
  @DisplayName("contrainte nommée par Hibernate : code métier correspondant")
  void parHibernate() {
    DataIntegrityViolationException ex =
        new DataIntegrityViolationException(
            "x",
            new ConstraintViolationException(
                "doublon", new SQLException("dup"), "uq_retrait_en_cours_membre"));

    assertThat(reponse(ex).getCode()).isEqualTo(ErrorCode.RETRAIT_DEJA_EN_COURS);
  }

  @Test
  @DisplayName("contrainte citée dans le message PostgreSQL : code métier correspondant")
  void parMessage() {
    DataIntegrityViolationException ex =
        new DataIntegrityViolationException(
            "could not execute statement",
            new SQLException(
                "ERROR: duplicate key value violates unique constraint"
                    + " \"uq_cot_echeance_membre_actif\""));

    CustomResponse r = reponse(ex);
    assertThat(r.getCode()).isEqualTo(ErrorCode.COTISATION_ALREADY_EXISTS);
    assertThat(r.getStatusCode()).isEqualTo(409);
  }

  @Test
  @DisplayName("contrainte inconnue ou absente : 409 CONFLICT générique, jamais 500")
  void inconnue() {
    assertThat(
            reponse(
                    new DataIntegrityViolationException(
                        "x",
                        new ConstraintViolationException(
                            "autre", new SQLException("dup"), "uq_inconnue")))
                .getCode())
        .isEqualTo(ErrorCode.CONFLICT);
    assertThat(reponse(new DataIntegrityViolationException("sans cause")).getCode())
        .isEqualTo(ErrorCode.CONFLICT);
  }
}
