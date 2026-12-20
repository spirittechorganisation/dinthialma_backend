package com.africa.dinthialma_backend.notification.mapper;

import com.africa.dinthialma_backend.auth.entity.User;
import com.africa.dinthialma_backend.common.util.PhoneUtils;
import com.africa.dinthialma_backend.notification.dto.EnvoiMessageResponse;
import com.africa.dinthialma_backend.notification.dto.NotificationResponse;
import com.africa.dinthialma_backend.notification.entity.EnvoiMessage;
import com.africa.dinthialma_backend.notification.entity.UserNotification;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

/** Conversions des notifications in-app et du journal des envois (B59, R6). */
@Mapper
public interface NotificationMapper {

  @Mapping(target = "isRead", source = "read")
  NotificationResponse toResponse(UserNotification notification);

  /** Ligne du journal : numéro du destinataire masqué, jamais en clair. */
  @Mapping(target = "userId", source = "user.id")
  @Mapping(target = "nomComplet", source = "user", qualifiedByName = "nomComplet")
  @Mapping(target = "telephone", source = "user.phone", qualifiedByName = "masquer")
  EnvoiMessageResponse versReponse(EnvoiMessage envoi);

  @Named("masquer")
  default String masquer(String telephone) {
    return PhoneUtils.masquer(telephone);
  }

  @Named("nomComplet")
  default String nomComplet(User user) {
    if (user == null) return null;
    String nom =
        ((user.getFirstName() == null ? "" : user.getFirstName())
                + " "
                + (user.getLastName() == null ? "" : user.getLastName()))
            .trim();
    return nom.isEmpty() ? null : nom;
  }
}
