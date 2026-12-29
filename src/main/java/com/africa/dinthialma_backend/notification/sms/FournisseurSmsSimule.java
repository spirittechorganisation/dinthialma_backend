package com.africa.dinthialma_backend.notification.sms;

import com.africa.dinthialma_backend.common.util.PhoneUtils;
import com.africa.dinthialma_backend.notification.codeList.TypeMessage;
import lombok.extern.slf4j.Slf4j;

/**
 * Rien ne part : le SMS est affiché dans les journaux, numéro masqué. Le code d'un OTP n'apparaît
 * que si l'option de développement {@code dinthialma.otp.afficher-dans-logs} est active (profil
 * {@code local} ; refusée en production par {@code GardeSmsProduction}).
 */
@Slf4j
public class FournisseurSmsSimule implements FournisseurSms {

  private final boolean afficherOtp;

  public FournisseurSmsSimule(boolean afficherOtp) {
    this.afficherOtp = afficherOtp;
  }

  @Override
  public Resultat envoyer(Message message) {
    String texte =
        message.type() == TypeMessage.OTP && !afficherOtp
            ? message.texte().replaceAll("\\d", "*")
            : message.texte();
    log.info("╔══════════════════════════════════════════╗");
    log.info("║            SMS SIMULÉ (non envoyé)       ║");
    log.info("║  À      : {}", PhoneUtils.masquer(message.telephone()));
    log.info("║  Type   : {}", message.type());
    log.info("║  Message: {}", texte);
    log.info("╚══════════════════════════════════════════╝");
    return Resultat.simule();
  }
}
