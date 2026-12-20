package com.africa.dinthialma_backend.common.util;

import java.time.Duration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Clients HTTP sortants (WhatsApp OpenWA, SMS LAfricaMobile) <b>avec délais d'expiration</b> (B59,
 * R2). Sans délai, un fournisseur qui ne répond plus bloquait indéfiniment le fil appelant, souvent
 * dans une transaction et parfois sous le verrou d'une tontine.
 */
public final class ClientsHttp {

  /** Délai d'établissement de la connexion. */
  public static final Duration CONNEXION = Duration.ofSeconds(3);

  /** Délai d'attente de la réponse. */
  public static final Duration LECTURE = Duration.ofSeconds(10);

  private ClientsHttp() {}

  /** Client avec les délais par défaut ({@link #CONNEXION}, {@link #LECTURE}). */
  public static RestClient avecDelais() {
    return avecDelais(CONNEXION, LECTURE);
  }

  public static RestClient avecDelais(Duration connexion, Duration lecture) {
    SimpleClientHttpRequestFactory fabrique = new SimpleClientHttpRequestFactory();
    fabrique.setConnectTimeout(connexion);
    fabrique.setReadTimeout(lecture);
    return RestClient.builder().requestFactory(fabrique).build();
  }
}
