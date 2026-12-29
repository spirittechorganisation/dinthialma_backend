package com.africa.dinthialma_backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.africa.dinthialma_backend.notification.codeList.CanalNotification;
import com.africa.dinthialma_backend.notification.codeList.CategorieWhatsapp;
import com.africa.dinthialma_backend.notification.codeList.StatutEnvoi;
import com.africa.dinthialma_backend.notification.codeList.TypeMessage;
import com.africa.dinthialma_backend.notification.service.AiguillageMessages;
import com.africa.dinthialma_backend.notification.service.MessagerieService;
import com.africa.dinthialma_backend.notification.service.SmsService;
import com.africa.dinthialma_backend.notification.service.WhatsappService;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Aiguillage par type de message et façade {@link MessagerieService}. */
@DisplayName("MessagerieService et AiguillageMessages – canal par type de message")
class MessagerieServiceTest {

  private static final String TEL = "221700000001";

  private final SmsService sms = mock(SmsService.class);
  private final WhatsappService whatsapp = mock(WhatsappService.class);

  private static final Set<TypeMessage> SMS_PAR_DEFAUT =
      EnumSet.of(
          TypeMessage.OTP,
          TypeMessage.JACKPOT,
          TypeMessage.RETRAIT_ACCEPTE,
          TypeMessage.RETRAIT_REFUSE,
          TypeMessage.RAPPEL_ECHEANCE);

  private MessagerieService messagerie(Set<TypeMessage> parSms, Set<TypeMessage> parWhatsapp) {
    return new MessagerieService(new AiguillageMessages(parSms, parWhatsapp), sms, whatsapp);
  }

  /** Appelle chaque méthode de la façade une fois. */
  private static void toutEnvoyer(MessagerieService m) {
    m.sendOtp(TEL, "123456");
    m.sendCotisation(TEL, "Cotisation validée");
    m.sendContributionReminder(TEL, "T", "1000 FCFA");
    m.sendTontineInvite(TEL, "T");
    m.sendJackpotNotification(TEL, "T", "45000 FCFA");
    m.sendEvenementielleRappelAttente(TEL, "T", "E", 3, "1000 FCFA");
    m.sendEvenementielleRappelPeriode(TEL, "T", "E", 3, "1000 FCFA");
    m.sendEvenementielleUrgent(TEL, "T", "E", 3, "1000 FCFA");
    m.sendDistributionFinale(TEL, "T", "9000", "10000");
    m.sendDistributionFinaleAdmin(TEL, "T", "50000", 5);
    m.sendJackpotManuelAdmin(TEL, "Awa", 2, "T");
    m.sendRetraitRemis(TEL, "T", "1000", "0");
    m.sendRetraitDemande(TEL, "Awa", "T", "1000");
    m.sendRetraitAccepte(TEL, "T", "1000");
    m.sendRetraitRefuse(TEL, "T", "1000", "motif");
    m.sendSoldeDepart(TEL, "T", "1000", "01/01/2026");
  }

  @Nested
  @DisplayName("aiguillage par défaut : OTP, jackpot, retraits acceptés / refusés, rappel → SMS")
  class ParDefaut {

    @Test
    @DisplayName(
        "les 4 catégories SMS partent en SMS avec leur modèle ; le reste : rien ; WhatsApp jamais")
    void routage() {
      MessagerieService m = messagerie(SMS_PAR_DEFAUT, Set.of());
      toutEnvoyer(m);

      verify(sms)
          .envoyer(
              TypeMessage.OTP,
              TEL,
              "Dinthialma : votre code est 123456. Valable 10 min. Ne le communiquez à personne.");
      verify(sms).envoyer(eq(TypeMessage.JACKPOT), eq(TEL), argThat(t -> t.contains("45 000 F")));
      verify(sms)
          .envoyer(eq(TypeMessage.RETRAIT_ACCEPTE), eq(TEL), argThat(t -> t.contains("acceptée")));
      verify(sms)
          .envoyer(eq(TypeMessage.RETRAIT_REFUSE), eq(TEL), argThat(t -> t.endsWith("motif")));
      verify(sms, never()).envoyer(eq(TypeMessage.COTISATION), any(), any());
      verify(sms, never()).envoyer(eq(TypeMessage.INVITATION_TONTINE), any(), any());
      verify(sms, never()).envoyer(eq(TypeMessage.RETRAIT_REMIS), any(), any());
      verify(sms, never()).envoyer(eq(TypeMessage.DISTRIBUTION_FINALE), any(), any());
      verifyNoInteractions(whatsapp);

      assertThat(m.canal(TypeMessage.OTP)).isEqualTo(CanalNotification.SMS);
      assertThat(m.canal(TypeMessage.COTISATION)).isEqualTo(CanalNotification.AUCUN);
    }

    @Test
    @DisplayName("rappel d'échéance : SMS tout de suite avec son texte SMS, issue renvoyée")
    void rappel() {
      when(sms.envoyerMaintenant(TypeMessage.RAPPEL_ECHEANCE, TEL, "texte SMS"))
          .thenReturn(StatutEnvoi.ENVOYE);
      assertThat(messagerie(SMS_PAR_DEFAUT, Set.of()).sendRappelEcheance(TEL, "wa", "texte SMS"))
          .isEqualTo(StatutEnvoi.ENVOYE);
      verifyNoInteractions(whatsapp);
    }

    @Test
    @DisplayName("plage ouverte : SMS hors 22 h – 6 h (OTP toujours) ; aucun canal : jamais")
    void plage() {
      MessagerieService m = messagerie(SMS_PAR_DEFAUT, Set.of());
      LocalDateTime nuit = LocalDateTime.of(2026, 12, 29, 23, 0);
      when(sms.horsHeuresCalmes(nuit)).thenReturn(false);
      assertThat(m.plageOuverte(TypeMessage.OTP, nuit)).isTrue();
      assertThat(m.plageOuverte(TypeMessage.RAPPEL_ECHEANCE, nuit)).isFalse();
      assertThat(m.plageOuverte(TypeMessage.COTISATION, nuit.withHour(12))).isFalse();
    }
  }

  @Nested
  @DisplayName("aiguillage configuré")
  class Configure {

    @Test
    @DisplayName("tout en WhatsApp : chaque message part par WhatsappService, aucun SMS")
    void toutWhatsapp() {
      MessagerieService m = messagerie(Set.of(), EnumSet.allOf(TypeMessage.class));
      toutEnvoyer(m);
      verify(whatsapp).sendOtp(TEL, "123456");
      verify(whatsapp).sendCotisation(TEL, "Cotisation validée");
      verify(whatsapp).sendContributionReminder(TEL, "T", "1000 FCFA");
      verify(whatsapp).sendTontineInvite(TEL, "T");
      verify(whatsapp).sendJackpotNotification(TEL, "T", "45000 FCFA");
      verify(whatsapp).sendEvenementielleRappelAttente(TEL, "T", "E", 3, "1000 FCFA");
      verify(whatsapp).sendEvenementielleRappelPeriode(TEL, "T", "E", 3, "1000 FCFA");
      verify(whatsapp).sendEvenementielleUrgent(TEL, "T", "E", 3, "1000 FCFA");
      verify(whatsapp).sendDistributionFinale(TEL, "T", "9000", "10000");
      verify(whatsapp).sendDistributionFinaleAdmin(TEL, "T", "50000", 5);
      verify(whatsapp).sendJackpotManuelAdmin(TEL, "Awa", 2, "T");
      verify(whatsapp).sendRetraitRemis(TEL, "T", "1000", "0");
      verify(whatsapp).sendRetraitDemande(TEL, "Awa", "T", "1000");
      verify(whatsapp).sendRetraitAccepte(TEL, "T", "1000");
      verify(whatsapp).sendRetraitRefuse(TEL, "T", "1000", "motif");
      verify(whatsapp).sendSoldeDepart(TEL, "T", "1000", "01/01/2026");
      verifyNoInteractions(sms);

      when(whatsapp.sendRappelEcheance(TEL, "wa")).thenReturn(StatutEnvoi.ECHEC);
      assertThat(m.sendRappelEcheance(TEL, "wa", null)).isEqualTo(StatutEnvoi.ECHEC);

      when(whatsapp.estActive(CategorieWhatsapp.RAPPEL)).thenReturn(true);
      assertThat(m.plageOuverte(TypeMessage.RAPPEL_ECHEANCE, LocalDateTime.of(2026, 12, 29, 9, 0)))
          .isTrue();
      assertThat(m.plageOuverte(TypeMessage.RAPPEL_ECHEANCE, LocalDateTime.of(2026, 12, 29, 21, 0)))
          .isFalse();
    }

    @Test
    @DisplayName("tous les modèles SMS : invitation, retrait remis, distribution finale en SMS")
    void tousLesModelesSms() {
      MessagerieService m = messagerie(AiguillageMessages.MODELES_SMS, Set.of());
      toutEnvoyer(m);
      verify(sms)
          .envoyer(
              eq(TypeMessage.INVITATION_TONTINE),
              eq(TEL),
              argThat(t -> t.contains("https://www.dinthialma.com")));
      verify(sms).envoyer(eq(TypeMessage.RETRAIT_REMIS), eq(TEL), anyString());
      verify(sms)
          .envoyer(
              eq(TypeMessage.DISTRIBUTION_FINALE), eq(TEL), argThat(t -> t.contains("9 000 F")));
      verifyNoInteractions(whatsapp);
    }

    @Test
    @DisplayName("aucun canal : rien ne part, rappel IGNORE")
    void aucun() {
      MessagerieService m = messagerie(Set.of(), null);
      toutEnvoyer(m);
      assertThat(m.sendRappelEcheance(TEL, "wa", "sms")).isEqualTo(StatutEnvoi.IGNORE);
      verifyNoInteractions(sms, whatsapp);
    }

    @Test
    @DisplayName("démarrage refusé : type dans les deux listes, ou en SMS sans modèle")
    void configurationInvalide() {
      assertThatThrownBy(
              () -> new AiguillageMessages(Set.of(TypeMessage.OTP), Set.of(TypeMessage.OTP)))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("deux listes");
      assertThatThrownBy(() -> new AiguillageMessages(Set.of(TypeMessage.COTISATION), Set.of()))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("pas de modèle SMS pour [COTISATION]");
    }

    @Test
    @DisplayName("erreur inattendue : jamais d'exception vers le métier")
    void robustesse() {
      doThrow(new IllegalStateException("boum")).when(sms).envoyer(any(), any(), any());
      assertThatCode(() -> messagerie(SMS_PAR_DEFAUT, Set.of()).sendOtp(TEL, "1"))
          .doesNotThrowAnyException();
    }
  }

  @Test
  @DisplayName("famille de chaque type pour le journal des envois")
  void familles() {
    assertThat(TypeMessage.OTP.famille()).isEqualTo(CategorieWhatsapp.OTP);
    assertThat(TypeMessage.INVITATION_TONTINE.famille()).isEqualTo(CategorieWhatsapp.INVITATION);
    assertThat(TypeMessage.COTISATION.famille()).isEqualTo(CategorieWhatsapp.COTISATION);
    assertThat(TypeMessage.RAPPEL_ECHEANCE.famille()).isEqualTo(CategorieWhatsapp.RAPPEL);
    assertThat(TypeMessage.RETRAIT_REFUSE.famille()).isEqualTo(CategorieWhatsapp.JACKPOT);
    assertThat(TypeMessage.LIBRE.famille()).isNull();
  }
}
