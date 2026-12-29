package com.africa.dinthialma_backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.africa.dinthialma_backend.auth.entity.EnvoiOtp;
import com.africa.dinthialma_backend.auth.repository.EnvoiOtpRepository;
import com.africa.dinthialma_backend.auth.repository.OtpVerificationRepository;
import com.africa.dinthialma_backend.auth.repository.PhoneChangeRequestRepository;
import com.africa.dinthialma_backend.auth.service.impl.OtpGardeServiceImpl;
import com.africa.dinthialma_backend.common.constants.Constants;
import com.africa.dinthialma_backend.common.constants.ResponseMessageConstants;
import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.common.exception.ErrorCode;
import com.africa.dinthialma_backend.common.exception.TooManyRequestsException;
import com.africa.dinthialma_backend.common.security.AdresseClient;
import com.africa.dinthialma_backend.common.util.Empreintes;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@ExtendWith(MockitoExtension.class)
@DisplayName("OtpGardeService : limite des envois d'OTP par adresse IP (anti-pompage des SMS)")
class OtpLimiteParIpTest {

  private static final LocalDateTime MAINTENANT = LocalDateTime.of(2026, 12, 29, 10, 0);
  private static final String TEL = "221700000001";
  private static final String ADRESSE = "198.51.100.7";
  private static final String CLE = "cle-de-test-de-32-caracteres-min";
  private static final String EMPREINTE = Empreintes.hmac(CLE, ADRESSE);

  @Mock private EnvoiOtpRepository envoiRepository;
  @Mock private OtpVerificationRepository otpRepository;
  @Mock private PhoneChangeRequestRepository phoneChangeRepository;

  private OtpGardeServiceImpl service;

  @BeforeEach
  void preparer() {
    service =
        new OtpGardeServiceImpl(
            envoiRepository,
            otpRepository,
            phoneChangeRepository,
            Clock.fixed(MAINTENANT.toInstant(ZoneOffset.UTC), ZoneOffset.UTC),
            new AdresseClient(AdresseClient.PROXIES_PAR_DEFAUT));
    ReflectionTestUtils.setField(service, "limiteIpActive", true);
    ReflectionTestUtils.setField(service, "maxParIpHeure", 30);
    ReflectionTestUtils.setField(service, "maxParIpJour", 100);
    ReflectionTestUtils.setField(service, "cleEmpreinteIp", CLE);
    MockHttpServletRequest requete = new MockHttpServletRequest();
    requete.setRemoteAddr(ADRESSE);
    RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(requete));
  }

  @AfterEach
  void nettoyer() {
    RequestContextHolder.resetRequestAttributes();
  }

  @Test
  @DisplayName("sous les limites : adresse verrouillée, empreinte enregistrée (jamais l'adresse)")
  void autorise() throws Exception {
    when(envoiRepository.countByIpEmpreinteAndCreatedAtAfter(EMPREINTE, MAINTENANT.minusHours(1)))
        .thenReturn(29L);
    when(envoiRepository.countByIpEmpreinteAndCreatedAtAfter(EMPREINTE, MAINTENANT.minusDays(1)))
        .thenReturn(99L);

    service.autoriserEnvoi(TEL, Constants.OtpPurpose.REGISTRATION);

    verify(envoiRepository).verrouillerNumero("ip:" + EMPREINTE);
    ArgumentCaptor<EnvoiOtp> envoi = ArgumentCaptor.forClass(EnvoiOtp.class);
    verify(envoiRepository).save(envoi.capture());
    assertThat(envoi.getValue().getIpEmpreinte()).isEqualTo(EMPREINTE).hasSize(64);
    assertThat(envoi.getValue().getIpEmpreinte()).doesNotContain(ADRESSE);
  }

  @Test
  @DisplayName("31ᵉ demande de l'heure depuis la même adresse, autre numéro → 429 OTP_RATE_LIMITED")
  void limiteHoraire() {
    when(envoiRepository.countByIpEmpreinteAndCreatedAtAfter(EMPREINTE, MAINTENANT.minusHours(1)))
        .thenReturn(30L);
    EnvoiOtp ancien = EnvoiOtp.builder().createdAt(MAINTENANT.minusMinutes(45)).build();
    when(envoiRepository.findTopByIpEmpreinteAndCreatedAtAfterOrderByCreatedAtAsc(
            EMPREINTE, MAINTENANT.minusHours(1)))
        .thenReturn(Optional.of(ancien));

    assertThatThrownBy(() -> service.autoriserEnvoi(TEL, Constants.OtpPurpose.REGISTRATION))
        .isInstanceOf(TooManyRequestsException.class)
        .hasMessage(ResponseMessageConstants.AUTH_OTP_IP_RATE_LIMITED)
        .satisfies(
            e -> {
              CustomException ce = (CustomException) e;
              assertThat(ce.getCode()).isEqualTo(ErrorCode.OTP_RATE_LIMITED);
              assertThat(ce.getDetails()).containsEntry("retryAfterSeconds", 900L);
            });
    verify(envoiRepository, never()).save(any());
  }

  @Test
  @DisplayName("101ᵉ demande sur 24 h → 429, attente jusqu'à la sortie de la plus ancienne")
  void limiteQuotidienne() {
    when(envoiRepository.countByIpEmpreinteAndCreatedAtAfter(EMPREINTE, MAINTENANT.minusHours(1)))
        .thenReturn(2L);
    when(envoiRepository.countByIpEmpreinteAndCreatedAtAfter(EMPREINTE, MAINTENANT.minusDays(1)))
        .thenReturn(100L);
    EnvoiOtp ancien = EnvoiOtp.builder().createdAt(MAINTENANT.minusHours(20)).build();
    when(envoiRepository.findTopByIpEmpreinteAndCreatedAtAfterOrderByCreatedAtAsc(
            EMPREINTE, MAINTENANT.minusDays(1)))
        .thenReturn(Optional.of(ancien));

    assertThatThrownBy(() -> service.autoriserEnvoi(TEL, Constants.OtpPurpose.RESET_PIN))
        .satisfies(
            e ->
                assertThat(((CustomException) e).getDetails())
                    .containsEntry("retryAfterSeconds", 4L * 3600));
  }

  @Test
  @DisplayName("plus ancienne introuvable : attente de toute la fenêtre")
  void sansPlusAncienne() {
    when(envoiRepository.countByIpEmpreinteAndCreatedAtAfter(EMPREINTE, MAINTENANT.minusHours(1)))
        .thenReturn(31L);
    when(envoiRepository.findTopByIpEmpreinteAndCreatedAtAfterOrderByCreatedAtAsc(
            EMPREINTE, MAINTENANT.minusHours(1)))
        .thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.autoriserEnvoi(TEL, Constants.OtpPurpose.REGISTRATION))
        .satisfies(
            e ->
                assertThat(((CustomException) e).getDetails())
                    .containsEntry("retryAfterSeconds", 3600L));
  }

  @Test
  @DisplayName("la limite par numéro passe d'abord : un numéro bloqué ne consomme rien sur l'IP")
  void numeroDAbord() {
    when(envoiRepository.countByPhoneAndCreatedAtAfter(TEL, MAINTENANT.minusHours(1)))
        .thenReturn(3L);

    assertThatThrownBy(() -> service.autoriserEnvoi(TEL, Constants.OtpPurpose.REGISTRATION))
        .hasMessage(ResponseMessageConstants.AUTH_OTP_RATE_LIMITED);
    verify(envoiRepository, never()).countByIpEmpreinteAndCreatedAtAfter(anyString(), any());
  }

  @Test
  @DisplayName("désactivée (défaut, IN42) : aucune lecture d'adresse, envoi sans empreinte")
  void desactivee() throws Exception {
    ReflectionTestUtils.setField(service, "limiteIpActive", false);

    service.autoriserEnvoi(TEL, Constants.OtpPurpose.REGISTRATION);

    verify(envoiRepository, never()).countByIpEmpreinteAndCreatedAtAfter(anyString(), any());
    ArgumentCaptor<EnvoiOtp> envoi = ArgumentCaptor.forClass(EnvoiOtp.class);
    verify(envoiRepository).save(envoi.capture());
    assertThat(envoi.getValue().getIpEmpreinte()).isNull();
  }

  @Test
  @DisplayName("hors requête HTTP ou sans clé : pas de limite par IP, envoi sans empreinte")
  void sansAdresse() throws Exception {
    RequestContextHolder.resetRequestAttributes();
    service.autoriserEnvoi(TEL, Constants.OtpPurpose.REGISTRATION);

    MockHttpServletRequest requete = new MockHttpServletRequest();
    requete.setRemoteAddr(" ");
    RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(requete));
    service.autoriserEnvoi(TEL, Constants.OtpPurpose.REGISTRATION);

    requete.setRemoteAddr(ADRESSE);
    ReflectionTestUtils.setField(service, "cleEmpreinteIp", "");
    service.autoriserEnvoi(TEL, Constants.OtpPurpose.REGISTRATION);

    verify(envoiRepository, never()).countByIpEmpreinteAndCreatedAtAfter(anyString(), any());
    verify(envoiRepository, never()).verrouillerNumero(eq("ip:" + EMPREINTE));
  }
}
