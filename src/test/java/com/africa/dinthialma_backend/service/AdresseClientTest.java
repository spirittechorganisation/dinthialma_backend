package com.africa.dinthialma_backend.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.africa.dinthialma_backend.common.security.AdresseClient;
import jakarta.servlet.http.HttpServletRequest;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.filter.ForwardedHeaderFilter;

/**
 * Adresse du client : seule la valeur posée par le proxy de confiance compte (la plus à droite de
 * X-Forwarded-For), jamais une valeur fournie par le client.
 */
@DisplayName("AdresseClient : adresse du client derrière le proxy de confiance")
class AdresseClientTest {

  private static final String PROXY = "172.18.0.5";
  private static final String CLIENT = "203.0.113.7";

  private final AdresseClient adresses = new AdresseClient(AdresseClient.PROXIES_PAR_DEFAUT);

  @AfterEach
  void nettoyer() {
    RequestContextHolder.resetRequestAttributes();
  }

  private static MockHttpServletRequest requete(String pair, String... xff) {
    MockHttpServletRequest requete =
        new MockHttpServletRequest("POST", "/v1/auth/register/send-otp");
    requete.setRemoteAddr(pair);
    for (String valeur : xff) {
      requete.addHeader("X-Forwarded-For", valeur);
    }
    return requete;
  }

  /** Requête telle que le contrôleur la voit, après le ForwardedHeaderFilter de Spring. */
  private static HttpServletRequest apresFiltre(MockHttpServletRequest requete) throws Exception {
    AtomicReference<HttpServletRequest> vue = new AtomicReference<>();
    new ForwardedHeaderFilter()
        .doFilter(
            requete, new MockHttpServletResponse(), (rq, rs) -> vue.set((HttpServletRequest) rq));
    return vue.get();
  }

  @Test
  @DisplayName("proxy de confiance : valeur la plus à droite (posée par le proxy)")
  void valeurDuProxy() {
    assertThat(adresses.de(requete(PROXY, CLIENT))).isEqualTo(CLIENT);
  }

  @Test
  @DisplayName(
      "X-Forwarded-For forgé par le client puis complété par le proxy : la valeur forgée est"
          + " ignorée, même après le ForwardedHeaderFilter (qui, lui, rend la plus à gauche)")
  void valeurForgee() throws Exception {
    MockHttpServletRequest brute = requete(PROXY, "1.2.3.4, 5.6.7.8, " + CLIENT);
    HttpServletRequest vue = apresFiltre(brute);

    assertThat(vue.getRemoteAddr()).isEqualTo("1.2.3.4"); // ce que lisait la 1re version
    assertThat(vue.getHeader("X-Forwarded-For")).isNull(); // en-tête masqué par le filtre
    assertThat(adresses.de(vue)).isEqualTo(CLIENT);
  }

  @Test
  @DisplayName("plusieurs en-têtes : le dernier ajouté est celui du proxy")
  void plusieursEntetes() {
    assertThat(adresses.de(requete(PROXY, "1.2.3.4", CLIENT))).isEqualTo(CLIENT);
  }

  @Test
  @DisplayName("chaîne de proxies de confiance sautée de droite à gauche")
  void chaineDeProxies() {
    assertThat(adresses.de(requete(PROXY, "9.9.9.9, " + CLIENT + ", 10.0.0.3, 192.168.1.2")))
        .isEqualTo(CLIENT);
  }

  @Test
  @DisplayName("connexion directe (hors proxies de confiance) : adresse TCP, en-têtes ignorés")
  void connexionDirecte() throws Exception {
    MockHttpServletRequest brute = requete("198.51.100.9", "1.2.3.4");
    brute.addHeader("X-Real-IP", "1.2.3.4");
    brute.addHeader("Forwarded", "for=1.2.3.4");

    assertThat(adresses.de(brute)).isEqualTo("198.51.100.9");
    assertThat(adresses.de(apresFiltre(brute))).isEqualTo("198.51.100.9");
  }

  @Test
  @DisplayName(
      "proxy sans X-Forwarded-For : null (pas de regroupement de tous sous l'adresse du proxy)")
  void sansEntete() throws Exception {
    assertThat(adresses.de(requete(PROXY))).isNull();
    assertThat(adresses.de(apresFiltre(requete(PROXY)))).isNull();
    assertThat(adresses.de(requete(PROXY, "10.0.0.3, 172.18.0.9"))).isNull();
  }

  @Test
  @DisplayName("X-Real-IP et Forwarded jamais lus, même depuis le proxy")
  void autresEntetes() {
    MockHttpServletRequest brute = requete(PROXY);
    brute.addHeader("X-Real-IP", CLIENT);
    brute.addHeader("Forwarded", "for=" + CLIENT);
    assertThat(adresses.de(brute)).isNull();
  }

  @Test
  @DisplayName("valeur qui n'est pas une adresse littérale : null, sans résolution DNS")
  void valeursInvalides() {
    assertThat(adresses.de(requete(PROXY, "exemple.sn"))).isNull();
    assertThat(adresses.de(requete(PROXY, "999.1.1.1"))).isNull();
    assertThat(adresses.de(requete(PROXY, "unknown"))).isNull();
    assertThat(adresses.de(requete(PROXY, " "))).isNull();
    assertThat(adresses.de(requete("pas-une-ip"))).isNull();
    assertThat(adresses.de(requete(null))).isNull();
  }

  @Test
  @DisplayName("IPv6 avec ou sans crochets")
  void ipv6() {
    assertThat(adresses.de(requete(PROXY, "[2001:db8::1]"))).isEqualTo("2001:db8:0:0:0:0:0:1");
    assertThat(adresses.de(requete("::1", "2001:db8::2"))).isEqualTo("2001:db8:0:0:0:0:0:2");
  }

  @Test
  @DisplayName("proxies de confiance configurés : une liste vide ne fait confiance à personne")
  void configuration() {
    AdresseClient sansProxy = new AdresseClient(" , ");
    assertThat(sansProxy.de(requete(PROXY, CLIENT))).isEqualTo(PROXY);
  }

  @Test
  @DisplayName("requête en cours lue depuis le contexte ; hors requête : null")
  void requeteCourante() {
    assertThat(adresses.courante()).isNull();
    RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(requete(PROXY, CLIENT)));
    assertThat(adresses.courante()).isEqualTo(CLIENT);
  }
}
