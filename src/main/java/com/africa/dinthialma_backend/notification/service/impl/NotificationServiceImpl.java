package com.africa.dinthialma_backend.notification.service.impl;

import com.africa.dinthialma_backend.auth.entity.User;
import com.africa.dinthialma_backend.auth.repository.UserRepository;
import com.africa.dinthialma_backend.common.constants.ResponseMessageConstants;
import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.common.exception.NotFoundException;
import com.africa.dinthialma_backend.notification.codeList.NotificationType;
import com.africa.dinthialma_backend.notification.dto.NotificationLiens;
import com.africa.dinthialma_backend.notification.dto.NotificationResponse;
import com.africa.dinthialma_backend.notification.entity.UserNotification;
import com.africa.dinthialma_backend.notification.mapper.NotificationMapper;
import com.africa.dinthialma_backend.notification.repository.NotificationRepository;
import com.africa.dinthialma_backend.notification.service.interfaces.NotificationService;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation du service de notifications in-app. */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class NotificationServiceImpl implements NotificationService {

  private final NotificationRepository notificationRepository;
  private final NotificationMapper notificationMapper;
  private final UserRepository userRepository;

  /** Tailles des colonnes {@code title} et {@code body} (V026). */
  static final int TITRE_MAX = 200;

  static final int CORPS_MAX = 500;

  @Override
  public void notify(
      UUID userId, NotificationType type, String title, String body, UUID tontineId) {
    notify(userId, type, title, body, tontineId, NotificationLiens.AUCUN);
  }

  @Override
  public void notify(
      UUID userId,
      NotificationType type,
      String title,
      String body,
      UUID tontineId,
      NotificationLiens liens) {
    NotificationLiens l = liens != null ? liens : NotificationLiens.AUCUN;
    // B59, R11 : notify() rejoint la transaction de l'appelant. Une exception levée par un
    // repository (findById(null)) la marquerait « rollback-only » même attrapée ici, et une valeur
    // refusée par la base (texte trop long, colonne NOT NULL) ne serait vue qu'au commit : dans les
    // deux cas l'opération métier échouerait. On contrôle donc tout avant d'écrire.
    if (userId == null || type == null) {
      log.warn("Notification ignorée : destinataire ou type absent (type={})", type);
      return;
    }
    try {
      Optional<User> user = userRepository.findById(userId);
      if (user.isEmpty()) {
        log.warn("Notification ignorée : utilisateur {} introuvable (type={})", userId, type);
        return;
      }
      UserNotification notif =
          UserNotification.builder()
              .user(user.get())
              .type(type)
              .title(ajuster(title, TITRE_MAX))
              .body(ajuster(body, CORPS_MAX))
              .isRead(false)
              .tontineId(tontineId)
              .cycleId(l.cycleId())
              .cotisationId(l.cotisationId())
              .membreId(l.membreId())
              .demandeId(l.demandeId())
              .build();
      notificationRepository.save(notif);
    } catch (Exception e) {
      log.warn(
          "Notification non créée – userId={} type={} : {}",
          userId,
          type,
          e.getClass().getSimpleName());
    }
  }

  /** Texte non nul et coupé à la taille de sa colonne, avec « … » s'il est tronqué. */
  private static String ajuster(String texte, int max) {
    if (texte == null) return "";
    return texte.length() <= max ? texte : texte.substring(0, max - 1) + "…";
  }

  @Override
  @Transactional(readOnly = true)
  public Page<NotificationResponse> getMyNotifications(String keycloakId, Pageable pageable)
      throws CustomException {
    User user = findUser(keycloakId);
    return notificationRepository
        .findByUser_IdAndDeletedAtIsNullOrderByCreatedAtDesc(user.getId(), pageable)
        .map(notificationMapper::toResponse);
  }

  @Override
  @Transactional(readOnly = true)
  public long countUnread(String keycloakId) throws CustomException {
    User user = findUser(keycloakId);
    return notificationRepository.countByUser_IdAndIsReadFalseAndDeletedAtIsNull(user.getId());
  }

  @Override
  public void markAsRead(String keycloakId, UUID notificationId) throws CustomException {
    User user = findUser(keycloakId);
    UserNotification notif =
        notificationRepository
            .findByIdAndUser_IdAndDeletedAtIsNull(notificationId, user.getId())
            .orElseThrow(() -> new NotFoundException("Notification introuvable"));
    notif.setRead(true);
    notificationRepository.save(notif);
  }

  @Override
  public void markAllAsRead(String keycloakId) throws CustomException {
    User user = findUser(keycloakId);
    notificationRepository.markAllReadByUserId(user.getId());
  }

  private User findUser(String keycloakId) throws CustomException {
    return userRepository
        .findByKeycloakId(keycloakId)
        .orElseThrow(() -> new NotFoundException(ResponseMessageConstants.AUTH_USER_NOT_FOUND));
  }
}
