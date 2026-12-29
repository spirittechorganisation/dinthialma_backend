package com.africa.dinthialma_backend.common.util;

import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Adresse IP du client de la requête HTTP en cours. Derrière Traefik, {@code
 * server.forward-headers-strategy: framework} reprend l'adresse d'origine de {@code
 * X-Forwarded-For} (Traefik remplace cet en-tête quand il vient d'un client non approuvé).
 */
public final class AdresseClient {

  private AdresseClient() {}

  /** Adresse du client, {@code null} hors requête HTTP (tâche planifiée, test unitaire). */
  public static String courante() {
    RequestAttributes attributs = RequestContextHolder.getRequestAttributes();
    if (attributs instanceof ServletRequestAttributes servlet) {
      String adresse = servlet.getRequest().getRemoteAddr();
      return adresse == null || adresse.isBlank() ? null : adresse;
    }
    return null;
  }
}
