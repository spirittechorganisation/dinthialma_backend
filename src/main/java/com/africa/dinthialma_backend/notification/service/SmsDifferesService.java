package com.africa.dinthialma_backend.notification.service;

import com.africa.dinthialma_backend.common.util.ApresCommit;
import com.africa.dinthialma_backend.common.util.Fuseau;
import com.africa.dinthialma_backend.notification.entity.SmsDiffere;
import com.africa.dinthialma_backend.notification.repository.SmsDiffereRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * File des SMS de nuit : toutes les 5 minutes, les SMS dont l'heure est venue (6 h) sont retirés de
 * la file puis envoyés après le commit (un SMS ne part qu'une fois, même entre plusieurs
 * instances). Les garde-fous du jour s'appliquent à l'envoi (3 par numéro, plafond global).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SmsDifferesService {

  /** SMS traités au plus par passage. */
  static final int LOT = 100;

  private final SmsDiffereRepository repository;
  private final SmsService smsService;
  private final Clock horloge;

  @Scheduled(cron = "0 */5 * * * *", zone = Fuseau.NOM)
  @Transactional
  public int envoyer() {
    LocalDateTime maintenant = LocalDateTime.now(horloge.withZone(Fuseau.DAKAR));
    if (!smsService.horsHeuresCalmes(maintenant)) {
      return 0;
    }
    List<SmsDiffere> sms = repository.aEnvoyer(maintenant, LOT);
    if (sms.isEmpty()) {
      return 0;
    }
    repository.deleteAll(sms);
    ApresCommit.executer(
        () -> sms.forEach(smsService::envoyerDiffere),
        () -> log.warn("SMS de nuit non envoyés : passage annulé, repris au suivant"));
    log.info("SMS de nuit envoyés : {}", sms.size());
    return sms.size();
  }
}
