package com.africa.dinthialma_backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.africa.dinthialma_backend.auth.codeList.UserRole;
import com.africa.dinthialma_backend.common.exception.BadRequestException;
import com.africa.dinthialma_backend.common.exception.ErrorCode;
import com.africa.dinthialma_backend.common.exception.ForbiddenException;
import com.africa.dinthialma_backend.common.security.AccessControl;
import com.africa.dinthialma_backend.notification.codeList.CanalEnvoi;
import com.africa.dinthialma_backend.notification.codeList.CanalNotification;
import com.africa.dinthialma_backend.notification.codeList.CategorieWhatsapp;
import com.africa.dinthialma_backend.notification.codeList.CodeFournisseurSms;
import com.africa.dinthialma_backend.notification.codeList.EtatSolde;
import com.africa.dinthialma_backend.notification.codeList.StatutEnvoi;
import com.africa.dinthialma_backend.notification.codeList.TypeMessage;
import com.africa.dinthialma_backend.notification.dto.StatistiquesEnvoisResponse;
import com.africa.dinthialma_backend.notification.dto.StatistiquesEnvoisResponse.Canal;
import com.africa.dinthialma_backend.notification.repository.EnvoiMessageRepository;
import com.africa.dinthialma_backend.notification.repository.QuotaSmsRepository;
import com.africa.dinthialma_backend.notification.repository.SmsDiffereRepository;
import com.africa.dinthialma_backend.notification.service.AiguillageMessages;
import com.africa.dinthialma_backend.notification.service.QuotasSms;
import com.africa.dinthialma_backend.notification.service.impl.StatistiquesEnvoisServiceImpl;
import com.africa.dinthialma_backend.notification.sms.FournisseurSms;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
@DisplayName("Compteurs des envois et SMS restants (console SUPER_ADMIN)")
class StatistiquesEnvoisServiceImplTest {

  private static final String KC = "kc-super-admin";
  private static final LocalDate JOUR = LocalDate.of(2026, 12, 29);
  private static final Instant LU = Instant.parse("2026-12-29T10:00:00Z");

  @Mock private AccessControl accessControl;
  @Mock private EnvoiMessageRepository envois;
  @Mock private QuotaSmsRepository quotas;
  @Mock private SmsDiffereRepository differes;
  @Mock private FournisseurSms fournisseur;

  private StatistiquesEnvoisServiceImpl service;

  @BeforeEach
  void preparer() {
    AiguillageMessages aiguillage =
        new AiguillageMessages(
            EnumSet.of(TypeMessage.OTP, TypeMessage.JACKPOT), EnumSet.of(TypeMessage.COTISATION));
    service =
        new StatistiquesEnvoisServiceImpl(
            accessControl,
            envois,
            quotas,
            differes,
            fournisseur,
            aiguillage,
            Clock.fixed(JOUR.atTime(10, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC),
            CodeFournisseurSms.ORANGE,
            200,
            3);
  }

  private static Object[] ligne(CanalEnvoi canal, StatutEnvoi statut, TypeMessage type, long n) {
    return new Object[] {canal, statut, type, n};
  }

  private static Canal canal(StatistiquesEnvoisResponse r, CanalEnvoi canal) {
    return r.canaux().stream().filter(c -> c.canal() == canal).findFirst().orElseThrow();
  }

  @Test
  @DisplayName("par canal, statut, famille et type ; SMS du jour, file de nuit et solde Orange")
  void compteurs() throws Exception {
    when(envois.compter(JOUR.atStartOfDay(), JOUR.plusDays(1).atStartOfDay()))
        .thenReturn(
            List.of(
                ligne(CanalEnvoi.SMS, StatutEnvoi.ENVOYE, TypeMessage.OTP, 40),
                ligne(CanalEnvoi.SMS, StatutEnvoi.ENVOYE, TypeMessage.JACKPOT, 5),
                ligne(CanalEnvoi.SMS, StatutEnvoi.ECHEC, TypeMessage.OTP, 2),
                ligne(CanalEnvoi.SMS, StatutEnvoi.BLOQUE, TypeMessage.JACKPOT, 3),
                ligne(CanalEnvoi.SMS, StatutEnvoi.DIFFERE, TypeMessage.JACKPOT, 1),
                ligne(CanalEnvoi.SMS, StatutEnvoi.SIMULE, TypeMessage.LIBRE, 4),
                ligne(CanalEnvoi.SMS, StatutEnvoi.IGNORE, TypeMessage.OTP, 1)));
    when(quotas.nombre(JOUR, QuotasSms.GLOBAL)).thenReturn(47L);
    when(differes.count()).thenReturn(6L);
    when(fournisseur.solde())
        .thenReturn(
            Optional.of(
                new FournisseurSms.Solde(
                    850L, "ACTIVE", Instant.parse("2027-03-01T00:00:00Z"), "SMS_OCB", null, LU)));

    StatistiquesEnvoisResponse r = service.statistiques(KC, null, null);

    verify(accessControl).exigerUnRole(KC, UserRole.SUPER_ADMIN);
    assertThat(r.du()).isEqualTo(JOUR);
    assertThat(r.au()).isEqualTo(JOUR);
    Canal sms = canal(r, CanalEnvoi.SMS);
    assertThat(sms.total()).isEqualTo(56);
    assertThat(sms.envoyes()).isEqualTo(45);
    assertThat(sms.echecs()).isEqualTo(2);
    assertThat(sms.bloques()).isEqualTo(3);
    assertThat(sms.differes()).isEqualTo(1);
    assertThat(sms.simules()).isEqualTo(4);
    assertThat(sms.ignores()).isEqualTo(1);
    assertThat(sms.parType())
        .containsEntry(TypeMessage.OTP, 43L)
        .containsEntry(TypeMessage.JACKPOT, 9L);
    assertThat(sms.parFamille())
        .containsEntry(CategorieWhatsapp.OTP, 43L)
        .containsEntry(CategorieWhatsapp.JACKPOT, 9L)
        .hasSize(2);
    Canal whatsapp = canal(r, CanalEnvoi.WHATSAPP);
    assertThat(whatsapp.total()).isZero();
    assertThat(whatsapp.parStatut()).isEmpty();

    assertThat(r.sms().fournisseur()).isEqualTo(CodeFournisseurSms.ORANGE);
    assertThat(r.sms().jour()).isEqualTo(JOUR);
    assertThat(r.sms().plafondQuotidien()).isEqualTo(200);
    assertThat(r.sms().comptesAujourdhui()).isEqualTo(47);
    assertThat(r.sms().restantsAujourdhui()).isEqualTo(153);
    assertThat(r.sms().parNumeroParJour()).isEqualTo(3);
    assertThat(r.sms().enAttenteNuit()).isEqualTo(6);
    assertThat(r.sms().soldeFournisseur().etat()).isEqualTo(EtatSolde.CONNU);
    assertThat(r.sms().soldeFournisseur().unitesRestantes()).isEqualTo(850);
    assertThat(r.sms().soldeFournisseur().erreur()).isNull();
    assertThat(r.sms().soldeFournisseur().statut()).isEqualTo("ACTIVE");
    assertThat(r.sms().soldeFournisseur().offre()).isEqualTo("SMS_OCB");
    assertThat(r.sms().soldeFournisseur().luLe()).isEqualTo(LU);

    assertThat(r.aiguillage().get(CanalNotification.SMS))
        .containsExactlyInAnyOrder(TypeMessage.OTP, TypeMessage.JACKPOT);
    assertThat(r.aiguillage().get(CanalNotification.WHATSAPP))
        .containsExactly(TypeMessage.COTISATION);
    assertThat(r.aiguillage().get(CanalNotification.AUCUN))
        .contains(TypeMessage.RETRAIT_REMIS)
        .doesNotContain(TypeMessage.OTP, TypeMessage.JACKPOT, TypeMessage.COTISATION);
  }

  @Test
  @DisplayName("plafond dépassé : 0 restant ; fournisseur sans solde : INCONNU ; période choisie")
  void periodeEtPlafond() throws Exception {
    LocalDate du = JOUR.minusDays(6);
    when(envois.compter(du.atStartOfDay(), JOUR.plusDays(1).atStartOfDay())).thenReturn(List.of());
    when(quotas.nombre(JOUR, QuotasSms.GLOBAL)).thenReturn(250L);
    when(fournisseur.solde()).thenReturn(Optional.empty());

    StatistiquesEnvoisResponse r = service.statistiques(KC, du, JOUR);

    assertThat(r.du()).isEqualTo(du);
    assertThat(r.sms().restantsAujourdhui()).isZero();
    assertThat(r.sms().soldeFournisseur().etat()).isEqualTo(EtatSolde.INCONNU);
    assertThat(r.sms().soldeFournisseur().erreur()).isEqualTo("SOLDE_NON_FOURNI");
    assertThat(r.sms().soldeFournisseur().unitesRestantes()).isNull();
  }

  @Test
  @DisplayName("un seul bout donné : période d'un jour ; solde illisible : INCONNU + motif")
  void unSeulBout() throws Exception {
    LocalDate jour = JOUR.minusDays(3);
    when(envois.compter(any(LocalDateTime.class), any(LocalDateTime.class))).thenReturn(List.of());
    when(fournisseur.solde())
        .thenReturn(
            Optional.of(new FournisseurSms.Solde(null, null, null, null, "ORANGE_401", LU)));

    assertThat(service.statistiques(KC, jour, null).au()).isEqualTo(jour);
    StatistiquesEnvoisResponse r = service.statistiques(KC, null, jour);
    assertThat(r.du()).isEqualTo(jour);
    assertThat(r.sms().soldeFournisseur().etat()).isEqualTo(EtatSolde.INCONNU);
    assertThat(r.sms().soldeFournisseur().erreur()).isEqualTo("ORANGE_401");
    assertThat(r.sms().soldeFournisseur().luLe()).isEqualTo(LU);
    assertThat(r.sms().soldeFournisseur().unitesRestantes()).isNull();
  }

  @Test
  @DisplayName(
      "fournisseur qui lève une exception ou rend un solde sans unités : INCONNU, jamais d'erreur")
  void soldeEnPanne() throws Exception {
    when(envois.compter(any(LocalDateTime.class), any(LocalDateTime.class))).thenReturn(List.of());
    when(fournisseur.solde())
        .thenThrow(new IllegalStateException("panne"))
        .thenReturn(Optional.of(new FournisseurSms.Solde(null, null, null, null, null, LU)));

    StatistiquesEnvoisResponse.SoldeFournisseur panne =
        service.statistiques(KC, null, null).sms().soldeFournisseur();
    StatistiquesEnvoisResponse.SoldeFournisseur vide =
        service.statistiques(KC, null, null).sms().soldeFournisseur();

    assertThat(panne.etat()).isEqualTo(EtatSolde.INCONNU);
    assertThat(panne.erreur()).isEqualTo("LECTURE_IMPOSSIBLE");
    assertThat(vide.etat()).isEqualTo(EtatSolde.INCONNU);
    assertThat(vide.erreur()).isEqualTo("LECTURE_IMPOSSIBLE");
  }

  @Test
  @DisplayName("réponse JSON : aucun champ de jeton, d'identifiant ni de secret")
  void aucunSecret() throws Exception {
    when(envois.compter(any(LocalDateTime.class), any(LocalDateTime.class))).thenReturn(List.of());
    when(fournisseur.solde())
        .thenReturn(
            Optional.of(new FournisseurSms.Solde(12L, "ACTIVE", null, "SMS_OCB", null, LU)));

    String json =
        new com.fasterxml.jackson.databind.ObjectMapper()
            .findAndRegisterModules()
            .writeValueAsString(service.statistiques(KC, null, null))
            .toLowerCase(java.util.Locale.ROOT);

    assertThat(json)
        .doesNotContain("token")
        .doesNotContain("jeton")
        .doesNotContain("secret")
        .doesNotContain("client")
        .doesNotContain("authorization")
        .doesNotContain("developerid")
        .doesNotContain("applicationid");
  }

  @Test
  @DisplayName("du après au → 400 INVALID_PARAMETER, rien n'est lu")
  void periodeInvalide() {
    assertThatThrownBy(() -> service.statistiques(KC, JOUR, JOUR.minusDays(1)))
        .isInstanceOf(BadRequestException.class)
        .satisfies(
            e ->
                assertThat(((BadRequestException) e).getCode())
                    .isEqualTo(ErrorCode.INVALID_PARAMETER));
    verify(envois, never()).compter(any(), any());
  }

  @Test
  @DisplayName("sans le rôle SUPER_ADMIN → 403, rien n'est lu")
  void interdit() throws Exception {
    doThrow(new ForbiddenException("interdit"))
        .when(accessControl)
        .exigerUnRole(KC, UserRole.SUPER_ADMIN);

    assertThatThrownBy(() -> service.statistiques(KC, null, null))
        .isInstanceOf(ForbiddenException.class);
    verify(envois, never()).compter(any(), any());
    verify(fournisseur, never()).solde();
  }
}
