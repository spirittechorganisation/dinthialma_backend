package com.africa.dinthialma_backend.config;

import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Refuse de démarrer en production (profil {@code docker}) avec un secret laissé à sa valeur de
 * développement (B59, R12) : clé de chiffrement des refresh tokens vide, trop courte ou connue,
 * bootstrap du super admin activé avec le mot de passe par défaut. Aucune valeur n'est affichée.
 */
@Slf4j
@Component
@Profile("docker")
public class GardeSecretsProduction {

  /** Clé de développement d'{@code application.yml} : connue de tous, jamais en production. */
  static final String CLE_DEVELOPPEMENT = "dinthialma-default-key-change-in-prod!";

  static final String MOT_DE_PASSE_DEVELOPPEMENT = "password123";

  /** Longueur minimale de la clé de chiffrement. */
  static final int CLE_LONGUEUR_MIN = 32;

  public GardeSecretsProduction(
      @Value("${app.security.token-encryption-key:}") String cleChiffrement,
      BootstrapProperties bootstrap) {
    List<String> problemes =
        problemes(cleChiffrement, bootstrap.isEnabled(), bootstrap.getPassword());
    if (!problemes.isEmpty()) {
      problemes.forEach(p -> log.error("Configuration de production refusée : {}", p));
      throw new IllegalStateException(
          "Secrets de production manquants ou par défaut : " + String.join(" ; ", problemes));
    }
  }

  /** Problèmes de configuration, vide si tout est en ordre (testable sans Spring). */
  public static List<String> problemes(
      String cleChiffrement, boolean bootstrapActif, String motDePasseBootstrap) {
    List<String> problemes = new ArrayList<>();
    if (cleChiffrement == null || cleChiffrement.isBlank()) {
      problemes.add("TOKEN_ENCRYPTION_KEY absente ou vide");
    } else if (CLE_DEVELOPPEMENT.equals(cleChiffrement)) {
      problemes.add("TOKEN_ENCRYPTION_KEY égale à la clé de développement");
    } else if (cleChiffrement.length() < CLE_LONGUEUR_MIN) {
      problemes.add(
          "TOKEN_ENCRYPTION_KEY trop courte (" + CLE_LONGUEUR_MIN + " caractères au moins)");
    }
    if (bootstrapActif
        && (motDePasseBootstrap == null
            || motDePasseBootstrap.isBlank()
            || MOT_DE_PASSE_DEVELOPPEMENT.equals(motDePasseBootstrap))) {
      problemes.add(
          "BOOTSTRAP_ENABLED=true avec BOOTSTRAP_SUPER_ADMIN_PASSWORD vide ou par défaut");
    }
    return problemes;
  }
}
