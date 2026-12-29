package com.africa.dinthialma_backend.notification.service;

import com.africa.dinthialma_backend.notification.codeList.CanalNotification;
import com.africa.dinthialma_backend.notification.codeList.TypeMessage;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Canal externe de chaque type de message, par configuration (variables {@code NOTIFICATIONS_SMS}
 * et {@code NOTIFICATIONS_WHATSAPP}, prises en compte au redémarrage, sans nouvelle image) ; un
 * type absent des deux listes : notification dans l'application seulement. Démarrage refusé si un
 * type est dans les deux listes, ou en SMS sans modèle SMS.
 */
@Slf4j
@Component
public class AiguillageMessages {

  /**
   * Types qui ont un modèle SMS ({@link com.africa.dinthialma_backend.notification.sms.TextesSms}).
   */
  public static final Set<TypeMessage> MODELES_SMS =
      EnumSet.of(
          TypeMessage.OTP,
          TypeMessage.JACKPOT,
          TypeMessage.RETRAIT_ACCEPTE,
          TypeMessage.RETRAIT_REFUSE,
          TypeMessage.RAPPEL_ECHEANCE,
          TypeMessage.RETRAIT_REMIS,
          TypeMessage.DISTRIBUTION_FINALE,
          TypeMessage.INVITATION_TONTINE);

  private final Set<TypeMessage> sms;
  private final Set<TypeMessage> whatsapp;

  public AiguillageMessages(
      @Value("${notifications.sms:OTP,JACKPOT,RETRAIT_ACCEPTE,RETRAIT_REFUSE,RAPPEL_ECHEANCE}")
          Set<TypeMessage> sms,
      @Value("${notifications.whatsapp:}") Set<TypeMessage> whatsapp) {
    this.sms = copie(sms);
    this.whatsapp = copie(whatsapp);
    Set<TypeMessage> deux = EnumSet.noneOf(TypeMessage.class);
    deux.addAll(this.sms);
    deux.retainAll(this.whatsapp);
    if (!deux.isEmpty()) {
      throw new IllegalStateException(
          "NOTIFICATIONS_SMS et NOTIFICATIONS_WHATSAPP : types dans les deux listes " + deux);
    }
    Set<TypeMessage> sansModele = EnumSet.noneOf(TypeMessage.class);
    sansModele.addAll(this.sms);
    sansModele.removeAll(MODELES_SMS);
    if (!sansModele.isEmpty()) {
      throw new IllegalStateException(
          "NOTIFICATIONS_SMS : pas de modèle SMS pour "
              + sansModele
              + " (possibles : "
              + MODELES_SMS.stream().map(Enum::name).collect(Collectors.joining(","))
              + ")");
    }
    log.info("Aiguillage des messages – SMS : {} ; WhatsApp : {}", this.sms, this.whatsapp);
  }

  /** Canal externe du type de message. */
  /** Types envoyés par ce canal (copie). */
  public Set<TypeMessage> types(CanalNotification canal) {
    return switch (canal) {
      case SMS -> copie(sms);
      case WHATSAPP -> copie(whatsapp);
      case AUCUN -> {
        Set<TypeMessage> reste = EnumSet.allOf(TypeMessage.class);
        reste.removeAll(sms);
        reste.removeAll(whatsapp);
        yield reste;
      }
    };
  }

  public CanalNotification canal(TypeMessage type) {
    if (sms.contains(type)) {
      return CanalNotification.SMS;
    }
    if (whatsapp.contains(type)) {
      return CanalNotification.WHATSAPP;
    }
    return CanalNotification.AUCUN;
  }

  private static Set<TypeMessage> copie(Set<TypeMessage> types) {
    return types == null || types.isEmpty()
        ? EnumSet.noneOf(TypeMessage.class)
        : EnumSet.copyOf(types);
  }
}
