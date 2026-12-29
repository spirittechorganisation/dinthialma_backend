package com.africa.dinthialma_backend.common.security;

import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletRequestWrapper;
import jakarta.servlet.http.HttpServletRequest;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.web.util.matcher.IpAddressMatcher;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Adresse IP du client de la requête en cours, pour la limite des OTP par adresse.
 *
 * <p>On ne fait confiance qu'à ce que pose un proxy de confiance : la requête <b>d'origine</b> est
 * lue (sous le {@code ForwardedHeaderFilter} de Spring, dont {@code getRemoteAddr()} rend la valeur
 * la plus à <b>gauche</b> de {@code X-Forwarded-For}, fournie par le client). Règle :
 *
 * <ul>
 *   <li>connexion TCP venant d'une adresse hors {@code proxies-de-confiance} : cette adresse, les
 *       en-têtes sont ignorés (le client ne peut rien imposer) ;
 *   <li>connexion venant d'un proxy de confiance : {@code X-Forwarded-For} lu de droite à gauche,
 *       les proxies de confiance sautés ; la première adresse restante est celle que le dernier
 *       proxy a vue ;
 *   <li>proxy de confiance sans {@code X-Forwarded-For} exploitable : {@code null} (aucune limite
 *       par adresse plutôt que tous les utilisateurs regroupés sous l'adresse du proxy).
 * </ul>
 *
 * {@code Forwarded} et {@code X-Real-IP} ne sont jamais lus. Une valeur qui n'est pas une adresse
 * IP littérale donne {@code null} (jamais de résolution DNS).
 */
@Component
public class AdresseClient {

  /** Réseaux privés et boucle locale : le proxy (Traefik, nginx) sur le réseau Docker. */
  public static final String PROXIES_PAR_DEFAUT =
      "127.0.0.0/8,::1/128,10.0.0.0/8,172.16.0.0/12,192.168.0.0/16,fc00::/7";

  private static final Pattern IPV4 = Pattern.compile("^\\d{1,3}(\\.\\d{1,3}){3}$");

  /** IPv6 (éventuellement terminée par une IPv4) : chiffres hexadécimaux, « : » et « . ». */
  private static final Pattern IPV6 = Pattern.compile("^(?=.*:)[0-9A-Fa-f:.]{2,45}$");

  private final List<IpAddressMatcher> proxies;

  public AdresseClient(
      @Value("${dinthialma.otp.limite-par-ip.proxies-de-confiance:" + PROXIES_PAR_DEFAUT + "}")
          String proxiesDeConfiance) {
    List<IpAddressMatcher> liste = new ArrayList<>();
    for (String reseau : proxiesDeConfiance.split(",")) {
      if (!reseau.isBlank()) {
        liste.add(new IpAddressMatcher(reseau.trim()));
      }
    }
    this.proxies = Collections.unmodifiableList(liste);
  }

  /** Adresse du client de la requête HTTP en cours ; {@code null} hors requête ou si inconnue. */
  public String courante() {
    RequestAttributes attributs = RequestContextHolder.getRequestAttributes();
    return attributs instanceof ServletRequestAttributes servlet ? de(servlet.getRequest()) : null;
  }

  /** Adresse du client de {@code requete} (voir la règle de la classe). */
  public String de(HttpServletRequest requete) {
    HttpServletRequest origine = origine(requete);
    String pair = litterale(origine.getRemoteAddr());
    if (pair == null) {
      return null;
    }
    if (!deConfiance(pair)) {
      return pair;
    }
    List<String> chaine = new ArrayList<>();
    for (Enumeration<String> e = origine.getHeaders("X-Forwarded-For");
        e != null && e.hasMoreElements(); ) {
      chaine.addAll(Arrays.asList(e.nextElement().split(",")));
    }
    for (int i = chaine.size() - 1; i >= 0; i--) {
      String adresse = litterale(chaine.get(i));
      if (adresse == null) {
        return null;
      }
      if (!deConfiance(adresse)) {
        return adresse;
      }
    }
    return null;
  }

  private boolean deConfiance(String adresse) {
    return proxies.stream().anyMatch(m -> m.matches(adresse));
  }

  /** Requête reçue par le serveur, sous les enveloppes des filtres. */
  private static HttpServletRequest origine(HttpServletRequest requete) {
    ServletRequest courante = requete;
    HttpServletRequest derniere = requete;
    while (courante instanceof ServletRequestWrapper enveloppe) {
      courante = enveloppe.getRequest();
      if (courante instanceof HttpServletRequest http) {
        derniere = http;
      }
    }
    return derniere;
  }

  /** Adresse IP littérale (crochets IPv6 retirés), sinon {@code null}. */
  private static String litterale(String valeur) {
    if (valeur == null) {
      return null;
    }
    String v = valeur.trim();
    if (v.startsWith("[") && v.endsWith("]")) {
      v = v.substring(1, v.length() - 1);
    }
    if (!IPV4.matcher(v).matches() && !IPV6.matcher(v).matches()) {
      return null;
    }
    try {
      // Littéral déjà vérifié : aucune résolution DNS, seulement le contrôle des valeurs (999…)
      return InetAddress.getByName(v).getHostAddress();
    } catch (UnknownHostException e) {
      return null;
    }
  }
}
