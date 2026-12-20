package com.africa.dinthialma_backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.africa.dinthialma_backend.auth.codeList.UserRole;
import com.africa.dinthialma_backend.auth.entity.User;
import com.africa.dinthialma_backend.auth.repository.UserRepository;
import com.africa.dinthialma_backend.common.exception.ForbiddenException;
import com.africa.dinthialma_backend.common.security.AccessControl;
import com.africa.dinthialma_backend.common.util.Fuseau;
import com.africa.dinthialma_backend.notification.codeList.CanalEnvoi;
import com.africa.dinthialma_backend.notification.codeList.CategorieWhatsapp;
import com.africa.dinthialma_backend.notification.codeList.StatutEnvoi;
import com.africa.dinthialma_backend.notification.codeList.TypeMessage;
import com.africa.dinthialma_backend.notification.dto.EnvoiMessageResponse;
import com.africa.dinthialma_backend.notification.dto.FiltresEnvois;
import com.africa.dinthialma_backend.notification.entity.EnvoiMessage;
import com.africa.dinthialma_backend.notification.mapper.NotificationMapper;
import com.africa.dinthialma_backend.notification.repository.EnvoiMessageRepository;
import com.africa.dinthialma_backend.notification.service.impl.EnvoiMessageServiceImpl;
import com.africa.dinthialma_backend.notification.service.interfaces.EnvoiMessageService;
import com.africa.dinthialma_backend.support.Fixtures;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

@ExtendWith(MockitoExtension.class)
@DisplayName("EnvoiMessageServiceImpl – console et purge du journal des envois (B59, R6)")
class EnvoiMessageServiceImplTest {

  @Mock private EnvoiMessageRepository repository;
  @Mock private UserRepository userRepository;
  @Mock private AccessControl accessControl;
  private EnvoiMessageServiceImpl service;

  private static final Pageable PAGE = PageRequest.of(0, 20);
  private static final FiltresEnvois AUCUN_FILTRE =
      new FiltresEnvois(null, null, null, null, null, null, null);

  @BeforeEach
  void preparer() {
    service =
        new EnvoiMessageServiceImpl(
            repository, userRepository, accessControl, Mappers.getMapper(NotificationMapper.class));
  }

  @Test
  @DisplayName("SUPER_ADMIN seulement : un autre rôle reçoit 403, rien n'est lu")
  void reserveAuSuperAdmin() throws Exception {
    when(accessControl.exigerUnRole("kc", UserRole.SUPER_ADMIN))
        .thenThrow(new ForbiddenException("interdit"));
    assertThatThrownBy(() -> service.lister("kc", AUCUN_FILTRE, PAGE))
        .isInstanceOf(ForbiddenException.class);
    verify(repository, never()).findAll(any(Specification.class), any(Pageable.class));
  }

  @Test
  @DisplayName("ligne : destinataire nommé, numéro masqué, jamais en clair")
  @SuppressWarnings("unchecked")
  void ligne() throws Exception {
    User awa = Fixtures.user("Awa");
    EnvoiMessage envoi =
        EnvoiMessage.builder()
            .id(UUID.randomUUID())
            .createdAt(LocalDateTime.now())
            .canal(CanalEnvoi.WHATSAPP)
            .famille(CategorieWhatsapp.RAPPEL)
            .type(TypeMessage.RAPPEL_ECHEANCE)
            .user(awa)
            .statut(StatutEnvoi.ECHEC)
            .erreur("ResourceAccessException")
            .dureeMs(10_000)
            .build();
    EnvoiMessage anonyme =
        EnvoiMessage.builder()
            .canal(CanalEnvoi.SMS)
            .type(TypeMessage.LIBRE)
            .statut(StatutEnvoi.SIMULE)
            .user(User.builder().id(UUID.randomUUID()).build())
            .build();
    when(repository.findAll(any(Specification.class), eq(PAGE)))
        .thenReturn(new PageImpl<>(List.of(envoi, anonyme)));

    Page<EnvoiMessageResponse> page =
        service.lister(
            "kc",
            new FiltresEnvois(
                List.of(StatutEnvoi.ECHEC),
                CanalEnvoi.WHATSAPP,
                CategorieWhatsapp.RAPPEL,
                awa.getId(),
                "+221700000000",
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 20)),
            PAGE);

    EnvoiMessageResponse r = page.getContent().get(0);
    assertThat(r.getUserId()).isEqualTo(awa.getId());
    assertThat(r.getNomComplet()).isEqualTo("Awa Test");
    assertThat(r.getTelephone()).contains("*").isNotEqualTo(awa.getPhone());
    assertThat(r.getStatut()).isEqualTo(StatutEnvoi.ECHEC);
    assertThat(r.getErreur()).isEqualTo("ResourceAccessException");
    EnvoiMessageResponse sansNom = page.getContent().get(1);
    assertThat(sansNom.getNomComplet()).isNull();
    assertThat(sansNom.getTelephone()).isNull();
    // userId prioritaire : le numéro n'est pas cherché
    verify(userRepository, never()).findByPhone(any());
  }

  @Test
  @DisplayName("filtre par numéro : inconnu = page vide ; connu = destinataire retrouvé")
  @SuppressWarnings("unchecked")
  void filtreTelephone() throws Exception {
    when(userRepository.findByPhone("221700000000")).thenReturn(Optional.empty());
    assertThat(
            service.lister(
                "kc", new FiltresEnvois(null, null, null, null, "+221700000000", null, null), PAGE))
        .isEmpty();
    verify(repository, never()).findAll(any(Specification.class), any(Pageable.class));

    User awa = Fixtures.user("Awa");
    when(userRepository.findByPhone(awa.getPhone())).thenReturn(Optional.of(awa));
    when(repository.findAll(any(Specification.class), eq(PAGE))).thenReturn(Page.empty());
    service.lister(
        "kc", new FiltresEnvois(null, null, null, null, awa.getPhone(), null, null), PAGE);
    service.lister("kc", new FiltresEnvois(List.of(), null, null, null, " ", null, null), PAGE);
    verify(repository, org.mockito.Mockito.times(2)).findAll(any(Specification.class), eq(PAGE));
  }

  @Test
  @DisplayName("purge : lignes de plus de 90 jours, nombre renvoyé")
  void purge() {
    ArgumentCaptor<LocalDateTime> limite = ArgumentCaptor.forClass(LocalDateTime.class);
    when(repository.purgerAvant(limite.capture())).thenReturn(4, 0);

    assertThat(service.purger()).isEqualTo(4);
    assertThat(service.purger()).isZero();
    assertThat(limite.getValue())
        .isBetween(
            Fuseau.maintenant().minusDays(EnvoiMessageService.CONSERVATION_JOURS).minusMinutes(1),
            Fuseau.maintenant().minusDays(EnvoiMessageService.CONSERVATION_JOURS).plusMinutes(1));
  }
}
