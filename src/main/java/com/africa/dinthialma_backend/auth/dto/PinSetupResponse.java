package com.africa.dinthialma_backend.auth.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Getter;

/**
 * Résultat de la configuration du PIN (B53). B55 : sur un appareil devenu de confiance, les jetons
 * de la nouvelle session hors ligne, à plat et sous les mêmes noms que {@code /login-pin} ; absents
 * sinon (un ancien front qui les ignore ne voit aucune différence).
 */
@Schema(description = "Résultat de la configuration du PIN (B53) et jetons de la session (B55)")
@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PinSetupResponse {

  @Schema(
      description =
          "true si cet appareil est désormais de confiance (mot de passe fourni) : le PIN y suffit"
              + " pendant des mois ; false sinon (PIN utilisable tant que la session dure)",
      example = "true")
  private boolean confiance;

  @Schema(
      description =
          "B55 : JWT d'accès de la nouvelle session hors ligne, à utiliser à la place de celui de"
              + " la connexion. Présent seulement si confiance = true.",
      nullable = true)
  @JsonProperty("access_token")
  private String accessToken;

  @Schema(
      description =
          "B55 : jeton de rafraîchissement hors ligne (/v1/auth/refresh), à conserver à la place de"
              + " celui de la connexion. Présent seulement si confiance = true.",
      nullable = true)
  @JsonProperty("refresh_token")
  private String refreshToken;

  @Schema(description = "B55 : durée de vie de l'access_token en secondes", nullable = true)
  @JsonProperty("expires_in")
  private Integer expiresIn;

  @Schema(
      description = "B55 : durée de vie du refresh_token en secondes (0 = hors ligne)",
      nullable = true)
  @JsonProperty("refresh_expires_in")
  private Integer refreshExpiresIn;

  @Schema(description = "B55 : type du jeton", example = "Bearer", nullable = true)
  @JsonProperty("token_type")
  private String tokenType;

  @Schema(description = "B55 : identifiant de session Keycloak", nullable = true)
  @JsonProperty("session_state")
  private String sessionState;

  @Schema(description = "B55 : scopes accordés", nullable = true)
  private String scope;
}
