package com.africa.dinthialma_backend.notification.sms;

import com.africa.dinthialma_backend.common.util.ClientsHttp;
import com.africa.dinthialma_backend.common.util.PhoneUtils;
import java.net.URI;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

/** LAfricaMobile (LAMPUSH) : code d'envoi historique de {@code SmsService}, conservé. */
@Slf4j
public class FournisseurSmsLam implements FournisseurSms {

  private final String apiUrl;
  private final String accountId;
  private final String password;
  private final String sender;

  /** Délais d'expiration (B59, R2). */
  private RestClient restClient = ClientsHttp.avecDelais();

  public FournisseurSmsLam(String apiUrl, String accountId, String password, String sender) {
    this.apiUrl = apiUrl;
    this.accountId = accountId;
    this.password = password;
    this.sender = sender;
  }

  @Override
  public Resultat envoyer(Message message) {
    try {
      // Encodage strict et unique des paramètres (le message contient « : », « + », accents…)
      URI uri =
          UriComponentsBuilder.fromUriString(apiUrl + "/push/send")
              .queryParam("account_id", "{accountId}")
              .queryParam("password", "{password}")
              .queryParam("to", "{to}")
              .queryParam("from", "{from}")
              .queryParam("msg", "{msg}")
              .encode()
              .buildAndExpand(
                  Map.of(
                      "accountId", accountId,
                      "password", password,
                      "to", message.telephone(),
                      "from", sender,
                      "msg", message.texte()))
              .toUri();
      restClient.get().uri(uri).retrieve().toBodilessEntity();
      return Resultat.envoye();
    } catch (Exception e) {
      // Pas e.getMessage() : il reprend l'URL, donc le mot de passe du compte et le numéro
      log.error(
          "Échec envoi SMS LAM à {} : {}",
          PhoneUtils.masquer(message.telephone()),
          e.getClass().getSimpleName());
      return Resultat.echec(e.getClass().getSimpleName());
    }
  }
}
