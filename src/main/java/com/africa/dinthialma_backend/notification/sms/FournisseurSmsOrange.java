package com.africa.dinthialma_backend.notification.sms;

import com.africa.dinthialma_backend.common.util.ClientsHttp;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

/**
 * API « SMS Senegal » d'Orange (developer.orange.com, documentation « SMS Africa and Middle East »
 * commune à tous les pays) :
 *
 * <ul>
 *   <li>jeton OAuth2 « client credentials » : {@code POST /oauth/v3/token}, en-tête {@code
 *       Authorization: Basic …} (celui que fournit Orange, ou base64 de {@code
 *       client_id:client_secret}), corps {@code grant_type=client_credentials} ; valable une heure
 *       ({@code expires_in}), gardé jusqu'à une minute de son expiration, renouvelé par un seul fil
 *       à la fois ;
 *   <li>envoi : {@code POST /smsmessaging/v1/outbound/tel%3A%2B2210000/requests} (numéro
 *       d'expéditeur du pays, Sénégal {@code tel:+2210000}), corps {@code
 *       outboundSMSMessageRequest} ; 201 attendu ; {@code senderName} seulement s'il est configuré
 *       (validé par Orange).
 * </ul>
 *
 * <p>Les codes d'erreur du solde épuisé et du contrat expiré ne sont pas documentés : ils sont
 * reconnus au texte de la réponse (« balance », « expired »…), sans jamais journaliser ce texte.
 * Aucune nouvelle tentative : un échec est rendu tel quel.
 */
@Slf4j
public class FournisseurSmsOrange implements FournisseurSms {

  /** Numéro d'expéditeur du Sénégal donné par la documentation Orange. */
  public static final String EXPEDITEUR_SENEGAL = "2210000";

  static final String CHEMIN_JETON = "/oauth/v3/token";
  static final String CHEMIN_ENVOI = "/smsmessaging/v1/outbound/tel%3A%2B";

  /** Contrats (solde) du pays : tableau d'objets {@code availableUnits}, {@code status}… */
  static final String CHEMIN_CONTRATS = "/sms/admin/v1/contracts?country=SEN";

  /** Le solde lu est gardé cinq minutes (la console ne sollicite pas Orange à chaque affichage). */
  static final Duration DUREE_SOLDE = Duration.ofMinutes(5);

  /** Le jeton est renouvelé une minute avant son expiration annoncée. */
  static final long MARGE_SECONDES = 60;

  /** Durée de vie par défaut si la réponse ne la donne pas (une heure d'après la documentation). */
  static final long DUREE_JETON_DEFAUT = 3600;

  static final String SOLDE_EPUISE = "SOLDE_EPUISE";
  static final String CONTRAT_EXPIRE = "CONTRAT_EXPIRE";
  static final String IDENTIFIANTS_ABSENTS = "IDENTIFIANTS_ORANGE_ABSENTS";
  static final String JETON_REFUSE = "JETON_ORANGE_REFUSE";
  static final String ACCES_REFUSE = "ORANGE_403_ACCES_REFUSE";
  static final String NOM_EXPEDITEUR_REFUSE = "NOM_EXPEDITEUR_REFUSE";
  static final String TROP_DE_REQUETES = "ORANGE_TROP_DE_REQUETES";
  static final String DELAI_DEPASSE = "DELAI_DEPASSE";
  static final String INJOIGNABLE = "ORANGE_INJOIGNABLE";

  private static final List<String> MOTS_SOLDE =
      List.of("balance", "solde", "insufficient", "not enough", "bundle", "no remaining");
  private static final List<String> MOTS_EXPIRE = List.of("expired contract", "contract expired");

  /**
   * Paramètres, tous fournis par variables d'environnement.
   *
   * @param enTeteAutorisation en-tête « Basic … » donné par Orange ; prioritaire sur l'identifiant
   *     et le secret
   */
  public record Parametres(
      String url,
      String clientId,
      String clientSecret,
      String enTeteAutorisation,
      String numeroExpediteur,
      String nomExpediteur) {}

  private final String url;
  private final String autorisation;
  private final String numeroExpediteur;
  private final String nomExpediteur;
  private final Clock horloge;
  private final ReentrantLock verrou = new ReentrantLock();

  /** Délais d'expiration (B59, R2). */
  private RestClient restClient = ClientsHttp.avecDelais();

  private volatile String jeton;
  private volatile Instant expiration = Instant.MIN;
  private volatile Solde dernierSolde;

  public FournisseurSmsOrange(Parametres parametres, Clock horloge) {
    this.url = sansBarreFinale(parametres.url());
    this.autorisation =
        enTeteAutorisation(
            parametres.clientId(), parametres.clientSecret(), parametres.enTeteAutorisation());
    this.numeroExpediteur =
        estVide(parametres.numeroExpediteur())
            ? EXPEDITEUR_SENEGAL
            : parametres.numeroExpediteur().trim().replace("+", "").replace("tel:", "");
    this.nomExpediteur = estVide(parametres.nomExpediteur()) ? null : parametres.nomExpediteur();
    this.horloge = horloge;
    if (autorisation == null) {
      log.error(
          "SMS Orange : ni ORANGE_SMS_EN_TETE_AUTORISATION ni ORANGE_SMS_CLIENT_ID /"
              + " ORANGE_SMS_CLIENT_SECRET : aucun SMS ne partira");
    }
  }

  /**
   * Solde des contrats du Sénégal ({@code GET /sms/admin/v1/contracts?country=SEN}) : unités
   * disponibles additionnées, statut ACTIVE s'il y en a un, expiration la plus proche. Gardé {@link
   * #DUREE_SOLDE} ; un échec n'est pas gardé.
   */
  @Override
  public Optional<Solde> solde() {
    Solde courant = dernierSolde;
    Instant maintenant = horloge.instant();
    if (courant != null && courant.luLe().plus(DUREE_SOLDE).isAfter(maintenant)) {
      return Optional.of(courant);
    }
    Solde lu = lireSolde(maintenant);
    if (lu.erreur() == null) {
      dernierSolde = lu;
    }
    return Optional.of(lu);
  }

  private Solde lireSolde(Instant maintenant) {
    if (autorisation == null) {
      return soldeEnErreur(IDENTIFIANTS_ABSENTS, maintenant);
    }
    try {
      List<?> contrats =
          restClient
              .get()
              .uri(URI.create(url + CHEMIN_CONTRATS))
              .header(HttpHeaders.AUTHORIZATION, "Bearer " + jeton())
              .accept(MediaType.APPLICATION_JSON)
              .retrieve()
              .body(List.class);
      return resumer(contrats == null ? List.of() : contrats, maintenant);
    } catch (HttpStatusCodeException e) {
      if (e.getStatusCode().value() == 401) {
        invalider();
      }
      log.warn("SMS Orange : solde illisible (HTTP {})", e.getStatusCode().value());
      return soldeEnErreur("ORANGE_" + e.getStatusCode().value(), maintenant);
    } catch (Exception e) {
      log.warn("SMS Orange : solde illisible ({})", e.getClass().getSimpleName());
      return soldeEnErreur(erreurReseau(e).erreur(), maintenant);
    }
  }

  /** Additionne les contrats ; aucun contrat = 0 SMS restant, sans statut. */
  static Solde resumer(List<?> contrats, Instant maintenant) {
    List<Map<?, ?>> lignes =
        contrats.stream().filter(Map.class::isInstance).<Map<?, ?>>map(c -> (Map<?, ?>) c).toList();
    long unites =
        lignes.stream()
            .map(c -> nombre(c.get("availableUnits")))
            .filter(Objects::nonNull)
            .mapToLong(Long::longValue)
            .sum();
    String statut =
        lignes.stream()
            .map(c -> texte(c.get("status")))
            .filter(Objects::nonNull)
            .reduce(null, (a, b) -> "ACTIVE".equalsIgnoreCase(a) ? a : b);
    Instant expiration =
        lignes.stream()
            .map(c -> date(c.get("expirationDate")))
            .filter(Objects::nonNull)
            .min(Comparator.naturalOrder())
            .orElse(null);
    String offre =
        lignes.stream()
            .map(c -> texte(c.get("offerName")))
            .filter(Objects::nonNull)
            .findFirst()
            .orElse(null);
    return new Solde(unites, statut, expiration, offre, null, maintenant);
  }

  private static Solde soldeEnErreur(String erreur, Instant maintenant) {
    return new Solde(null, null, null, null, erreur, maintenant);
  }

  private static Long nombre(Object valeur) {
    if (valeur instanceof Number n) {
      return n.longValue();
    }
    try {
      return valeur == null ? null : Long.parseLong(valeur.toString().trim());
    } catch (NumberFormatException e) {
      return null;
    }
  }

  private static String texte(Object valeur) {
    return valeur == null || valeur.toString().isBlank() ? null : valeur.toString();
  }

  private static Instant date(Object valeur) {
    try {
      return valeur == null ? null : Instant.parse(valeur.toString().trim());
    } catch (java.time.format.DateTimeParseException e) {
      return null;
    }
  }

  /** Vrai si des identifiants sont configurés. */
  public boolean configure() {
    return autorisation != null;
  }

  /**
   * En-tête d'autorisation du jeton : celui d'Orange s'il est fourni (« Basic » ajouté s'il
   * manque), sinon base64 de {@code client_id:client_secret} ; {@code null} sans identifiants.
   */
  static String enTeteAutorisation(String clientId, String clientSecret, String enTete) {
    if (!estVide(enTete)) {
      String e = enTete.trim();
      return e.regionMatches(true, 0, "Basic ", 0, 6) ? e : "Basic " + e;
    }
    if (estVide(clientId) || estVide(clientSecret)) {
      return null;
    }
    return "Basic "
        + Base64.getEncoder()
            .encodeToString((clientId + ":" + clientSecret).getBytes(StandardCharsets.UTF_8));
  }

  @Override
  public Resultat envoyer(Message message) {
    if (autorisation == null) {
      return Resultat.alerte(IDENTIFIANTS_ABSENTS);
    }
    String acces;
    try {
      acces = jeton();
    } catch (HttpStatusCodeException e) {
      int statut = e.getStatusCode().value();
      return statut == 400 || statut == 401 || statut == 403
          ? Resultat.alerte(JETON_REFUSE)
          : Resultat.echec("JETON_ORANGE_" + statut);
    } catch (Exception e) {
      return erreurReseau(e);
    }
    try {
      restClient
          .post()
          .uri(URI.create(url + CHEMIN_ENVOI + numeroExpediteur + "/requests"))
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + acces)
          .contentType(MediaType.APPLICATION_JSON)
          .accept(MediaType.APPLICATION_JSON)
          .body(corps(message))
          .retrieve()
          .toBodilessEntity();
      return Resultat.envoye();
    } catch (HttpStatusCodeException e) {
      return classer(e);
    } catch (Exception e) {
      return erreurReseau(e);
    }
  }

  private Map<String, Object> corps(Message message) {
    Map<String, Object> requete = new LinkedHashMap<>();
    requete.put("address", "tel:+" + message.telephone());
    requete.put("senderAddress", "tel:+" + numeroExpediteur);
    if (nomExpediteur != null) {
      requete.put("senderName", nomExpediteur);
    }
    requete.put("outboundSMSTextMessage", Map.of("message", message.texte()));
    return Map.of("outboundSMSMessageRequest", requete);
  }

  /** Erreur HTTP d'Orange : motif court ; alerte si l'exploitant doit agir. */
  private Resultat classer(HttpStatusCodeException e) {
    int statut = e.getStatusCode().value();
    String reponse = e.getResponseBodyAsString().toLowerCase(Locale.ROOT);
    if (contientUn(reponse, MOTS_SOLDE)) {
      return Resultat.alerte(SOLDE_EPUISE);
    }
    if (contientUn(reponse, MOTS_EXPIRE)) {
      return Resultat.alerte(CONTRAT_EXPIRE);
    }
    if (statut == 401) {
      // Jeton expiré ou révoqué : le prochain envoi en demandera un nouveau (pas de nouvel essai)
      invalider();
      return Resultat.echec("ORANGE_401");
    }
    if (statut == 429 || reponse.contains("too many requests")) {
      return Resultat.echec(TROP_DE_REQUETES);
    }
    if (statut == 403) {
      return Resultat.alerte(ACCES_REFUSE);
    }
    if (statut == 400 && nomExpediteur != null && reponse.contains("sender")) {
      return Resultat.alerte(NOM_EXPEDITEUR_REFUSE);
    }
    return Resultat.echec("ORANGE_" + statut);
  }

  private static Resultat erreurReseau(Exception e) {
    if (e instanceof ResourceAccessException) {
      return Resultat.echec(
          e.getCause() instanceof SocketTimeoutException ? DELAI_DEPASSE : INJOIGNABLE);
    }
    return Resultat.echec(e.getClass().getSimpleName());
  }

  // ─── Jeton ───────────────────────────────────────────────────────────────

  /** Jeton en cache, ou un nouveau ; un seul renouvellement à la fois. */
  private String jeton() {
    String courant = jeton;
    if (courant != null && horloge.instant().isBefore(expiration)) {
      return courant;
    }
    verrou.lock();
    try {
      if (jeton != null && horloge.instant().isBefore(expiration)) {
        return jeton;
      }
      return renouveler();
    } finally {
      verrou.unlock();
    }
  }

  private String renouveler() {
    Map<?, ?> reponse =
        restClient
            .post()
            .uri(URI.create(url + CHEMIN_JETON))
            .header(HttpHeaders.AUTHORIZATION, autorisation)
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .accept(MediaType.APPLICATION_JSON)
            .body("grant_type=client_credentials")
            .retrieve()
            .body(Map.class);
    Object valeur = reponse == null ? null : reponse.get("access_token");
    if (valeur == null || valeur.toString().isBlank()) {
      throw new IllegalStateException("Réponse de jeton sans access_token");
    }
    long duree = dureeSecondes(reponse.get("expires_in"));
    expiration = horloge.instant().plusSeconds(Math.max(0, duree - MARGE_SECONDES));
    jeton = valeur.toString();
    log.info("SMS Orange : nouveau jeton, valable {} s", duree);
    return jeton;
  }

  private void invalider() {
    verrou.lock();
    try {
      jeton = null;
      expiration = Instant.MIN;
    } finally {
      verrou.unlock();
    }
  }

  /** {@code expires_in} : nombre ou texte (« 3600 » dans la documentation). */
  private static long dureeSecondes(Object expiresIn) {
    if (expiresIn == null) {
      return DUREE_JETON_DEFAUT;
    }
    try {
      return Long.parseLong(expiresIn.toString().trim());
    } catch (NumberFormatException e) {
      return DUREE_JETON_DEFAUT;
    }
  }

  private static boolean contientUn(String texte, List<String> mots) {
    return mots.stream().anyMatch(texte::contains);
  }

  private static boolean estVide(String valeur) {
    return valeur == null || valeur.isBlank();
  }

  private static String sansBarreFinale(String valeur) {
    String v = estVide(valeur) ? "https://api.orange.com" : valeur.trim();
    return v.endsWith("/") ? v.substring(0, v.length() - 1) : v;
  }
}
