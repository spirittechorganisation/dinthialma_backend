package com.africa.dinthialma_backend.notification.sms;

import com.africa.dinthialma_backend.notification.codeList.CodeFournisseurSms;
import java.time.Clock;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Fournisseur SMS choisi par {@code sms.fournisseur} ({@code SMS_FOURNISSEUR}) : ORANGE, LAM ou
 * SIMULE (défaut hors production). Secrets uniquement par variables d'environnement.
 */
@Slf4j
@Configuration
public class ConfigurationSms {

  @Bean
  public FournisseurSms fournisseurSms(
      @Value("${sms.fournisseur:SIMULE}") CodeFournisseurSms code,
      @Value("${sms.orange.url:https://api.orange.com}") String orangeUrl,
      @Value("${sms.orange.client-id:}") String orangeClientId,
      @Value("${sms.orange.client-secret:}") String orangeClientSecret,
      @Value("${sms.orange.en-tete-autorisation:}") String orangeEnTete,
      @Value("${sms.orange.numero-expediteur:" + FournisseurSmsOrange.EXPEDITEUR_SENEGAL + "}")
          String orangeExpediteur,
      @Value("${sms.orange.nom-expediteur:}") String orangeNomExpediteur,
      @Value("${lam.sms.api-url:}") String lamUrl,
      @Value("${lam.sms.account-id:}") String lamCompte,
      @Value("${lam.sms.password:}") String lamMotDePasse,
      @Value("${lam.sms.sender:DINTHIALMA}") String lamExpediteur,
      @Value("${dinthialma.otp.afficher-dans-logs:false}") boolean afficherOtp,
      Clock horloge) {
    log.info("Fournisseur SMS : {}", code);
    return switch (code) {
      case ORANGE ->
          new FournisseurSmsOrange(
              new FournisseurSmsOrange.Parametres(
                  orangeUrl,
                  orangeClientId,
                  orangeClientSecret,
                  orangeEnTete,
                  orangeExpediteur,
                  orangeNomExpediteur),
              horloge);
      case LAM -> new FournisseurSmsLam(lamUrl, lamCompte, lamMotDePasse, lamExpediteur);
      case SIMULE -> new FournisseurSmsSimule(afficherOtp);
    };
  }
}
