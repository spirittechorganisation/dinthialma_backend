package com.africa.dinthialma_backend.notification.service.impl;

import com.africa.dinthialma_backend.auth.codeList.UserRole;
import com.africa.dinthialma_backend.auth.entity.User;
import com.africa.dinthialma_backend.auth.repository.UserRepository;
import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.common.security.AccessControl;
import com.africa.dinthialma_backend.common.util.Fuseau;
import com.africa.dinthialma_backend.common.util.PhoneUtils;
import com.africa.dinthialma_backend.notification.dto.EnvoiMessageResponse;
import com.africa.dinthialma_backend.notification.dto.FiltresEnvois;
import com.africa.dinthialma_backend.notification.entity.EnvoiMessage;
import com.africa.dinthialma_backend.notification.mapper.NotificationMapper;
import com.africa.dinthialma_backend.notification.repository.EnvoiMessageRepository;
import com.africa.dinthialma_backend.notification.repository.EnvoiMessageSpecifications;
import com.africa.dinthialma_backend.notification.service.interfaces.EnvoiMessageService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Journal des envois WhatsApp / SMS (B59, R6) : console du SUPER_ADMIN et purge à 90 jours. */
@Slf4j
@Service
@RequiredArgsConstructor
public class EnvoiMessageServiceImpl implements EnvoiMessageService {

  private final EnvoiMessageRepository repository;
  private final UserRepository userRepository;
  private final AccessControl accessControl;
  private final NotificationMapper mapper;

  @Override
  @Transactional(readOnly = true)
  public Page<EnvoiMessageResponse> lister(
      String keycloakId, FiltresEnvois filtres, Pageable pageable) throws CustomException {
    accessControl.exigerUnRole(keycloakId, UserRole.SUPER_ADMIN);

    UUID destinataire = filtres.userId();
    if (destinataire == null && filtres.telephone() != null && !filtres.telephone().isBlank()) {
      User user =
          userRepository.findByPhone(PhoneUtils.normalize(filtres.telephone())).orElse(null);
      if (user == null) return Page.empty(pageable);
      destinataire = user.getId();
    }

    Specification<EnvoiMessage> spec =
        Specification.allOf(
            EnvoiMessageSpecifications.statutParmi(filtres.statuts()),
            EnvoiMessageSpecifications.canal(filtres.canal()),
            EnvoiMessageSpecifications.famille(filtres.famille()),
            EnvoiMessageSpecifications.destinataire(destinataire),
            EnvoiMessageSpecifications.depuis(
                filtres.du() == null ? null : filtres.du().atStartOfDay()),
            EnvoiMessageSpecifications.avant(
                filtres.au() == null ? null : filtres.au().plusDays(1).atStartOfDay()));
    return repository.findAll(spec, pageable).map(mapper::versReponse);
  }

  /** Chaque nuit à 3h30 (heure de Dakar) ; sans effet si une autre instance est passée avant. */
  @Override
  @Scheduled(cron = "0 30 3 * * *", zone = Fuseau.NOM)
  @Transactional
  public int purger() {
    int supprimees = repository.purgerAvant(Fuseau.maintenant().minusDays(CONSERVATION_JOURS));
    if (supprimees > 0) {
      log.info(
          "Journal des envois : {} ligne(s) de plus de {} jours supprimée(s)",
          supprimees,
          CONSERVATION_JOURS);
    }
    return supprimees;
  }
}
