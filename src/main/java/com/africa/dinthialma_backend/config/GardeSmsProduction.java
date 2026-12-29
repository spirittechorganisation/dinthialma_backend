package com.africa.dinthialma_backend.config;

import com.africa.dinthialma_backend.notification.codeList.CodeFournisseurSms;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Production (profil {@code docker}) : refuse de démarrer si les codes OTP s'affichent dans les
 * journaux ({@code dinthialma.otp.afficher-dans-logs}) ; signale (ERROR) un fournisseur SMS simulé,
 * qui n'enverrait aucun SMS.
 */
@Slf4j
@Component
@Profile("docker")
public class GardeSmsProduction {

  public GardeSmsProduction(
      @Value("${dinthialma.otp.afficher-dans-logs:false}") boolean afficherOtp,
      @Value("${sms.fournisseur:SIMULE}") CodeFournisseurSms fournisseur) {
    List<String> problemes = problemes(afficherOtp);
    if (!problemes.isEmpty()) {
      problemes.forEach(p -> log.error("Configuration de production refusée : {}", p));
      throw new IllegalStateException(String.join(" ; ", problemes));
    }
    if (fournisseur == CodeFournisseurSms.SIMULE) {
      log.error("SMS_FOURNISSEUR=SIMULE en production : aucun SMS ne part (OTP compris)");
    }
  }

  /** Problèmes bloquants, vide si tout est en ordre (testable sans Spring). */
  public static List<String> problemes(boolean afficherOtp) {
    List<String> problemes = new ArrayList<>();
    if (afficherOtp) {
      problemes.add(
          "dinthialma.otp.afficher-dans-logs=true : codes OTP lisibles dans les journaux");
    }
    return problemes;
  }
}
