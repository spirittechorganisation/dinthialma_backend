package com.africa.dinthialma_backend.notification.service.impl;

import com.africa.dinthialma_backend.auth.codeList.UserRole;
import com.africa.dinthialma_backend.common.exception.BadRequestException;
import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.common.exception.ErrorCode;
import com.africa.dinthialma_backend.common.security.AccessControl;
import com.africa.dinthialma_backend.notification.codeList.CanalEnvoi;
import com.africa.dinthialma_backend.notification.codeList.CanalNotification;
import com.africa.dinthialma_backend.notification.codeList.CategorieWhatsapp;
import com.africa.dinthialma_backend.notification.codeList.CodeFournisseurSms;
import com.africa.dinthialma_backend.notification.codeList.StatutEnvoi;
import com.africa.dinthialma_backend.notification.codeList.TypeMessage;
import com.africa.dinthialma_backend.notification.dto.StatistiquesEnvoisResponse;
import com.africa.dinthialma_backend.notification.dto.StatistiquesEnvoisResponse.Canal;
import com.africa.dinthialma_backend.notification.dto.StatistiquesEnvoisResponse.SmsDuJour;
import com.africa.dinthialma_backend.notification.dto.StatistiquesEnvoisResponse.SoldeFournisseur;
import com.africa.dinthialma_backend.notification.repository.EnvoiMessageRepository;
import com.africa.dinthialma_backend.notification.repository.QuotaSmsRepository;
import com.africa.dinthialma_backend.notification.repository.SmsDiffereRepository;
import com.africa.dinthialma_backend.notification.service.AiguillageMessages;
import com.africa.dinthialma_backend.notification.service.QuotasSms;
import com.africa.dinthialma_backend.notification.service.interfaces.StatistiquesEnvoisService;
import com.africa.dinthialma_backend.notification.sms.FournisseurSms;
import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Compteurs des envois (journal B59, R6), SMS du jour ({@code sms_quotas}, file de nuit) et solde
 * du fournisseur. Aucun numéro ni texte : des nombres seulement.
 */
@Service
public class StatistiquesEnvoisServiceImpl implements StatistiquesEnvoisService {

  private final AccessControl accessControl;
  private final EnvoiMessageRepository envois;
  private final QuotaSmsRepository quotas;
  private final SmsDiffereRepository differes;
  private final FournisseurSms fournisseur;
  private final AiguillageMessages aiguillage;
  private final Clock horloge;
  private final CodeFournisseurSms codeFournisseur;
  private final int plafondQuotidien;
  private final int parNumero;

  public StatistiquesEnvoisServiceImpl(
      AccessControl accessControl,
      EnvoiMessageRepository envois,
      QuotaSmsRepository quotas,
      SmsDiffereRepository differes,
      FournisseurSms fournisseur,
      AiguillageMessages aiguillage,
      Clock horloge,
      @Value("${sms.fournisseur:SIMULE}") CodeFournisseurSms codeFournisseur,
      @Value("${sms.plafond-quotidien:200}") int plafondQuotidien,
      @Value("${sms.par-numero-par-jour:3}") int parNumero) {
    this.accessControl = accessControl;
    this.envois = envois;
    this.quotas = quotas;
    this.differes = differes;
    this.fournisseur = fournisseur;
    this.aiguillage = aiguillage;
    this.horloge = horloge;
    this.codeFournisseur = codeFournisseur;
    this.plafondQuotidien = plafondQuotidien;
    this.parNumero = parNumero;
  }

  @Override
  @Transactional(readOnly = true)
  public StatistiquesEnvoisResponse statistiques(String keycloakId, LocalDate du, LocalDate au)
      throws CustomException {
    accessControl.exigerUnRole(keycloakId, UserRole.SUPER_ADMIN);
    LocalDate aujourdhui = LocalDate.now(horloge);
    LocalDate debut = du == null ? (au == null ? aujourdhui : au) : du;
    LocalDate fin = au == null ? (du == null ? aujourdhui : du) : au;
    if (debut.isAfter(fin)) {
      throw new BadRequestException(
          "La date de début doit précéder la date de fin", ErrorCode.INVALID_PARAMETER);
    }

    Map<CanalEnvoi, Compteurs> parCanal = new EnumMap<>(CanalEnvoi.class);
    for (CanalEnvoi canal : CanalEnvoi.values()) {
      parCanal.put(canal, new Compteurs());
    }
    for (Object[] ligne : envois.compter(debut.atStartOfDay(), fin.plusDays(1).atStartOfDay())) {
      parCanal
          .get((CanalEnvoi) ligne[0])
          .ajouter((StatutEnvoi) ligne[1], (TypeMessage) ligne[2], ((Number) ligne[3]).longValue());
    }

    Map<CanalNotification, Set<TypeMessage>> routes = new EnumMap<>(CanalNotification.class);
    for (CanalNotification canal : CanalNotification.values()) {
      routes.put(canal, aiguillage.types(canal));
    }

    return StatistiquesEnvoisResponse.builder()
        .du(debut)
        .au(fin)
        .canaux(parCanal.entrySet().stream().map(e -> e.getValue().versCanal(e.getKey())).toList())
        .sms(smsDuJour(aujourdhui))
        .aiguillage(routes)
        .build();
  }

  private SmsDuJour smsDuJour(LocalDate aujourdhui) {
    long comptes = quotas.nombre(aujourdhui, QuotasSms.GLOBAL);
    SoldeFournisseur solde =
        fournisseur
            .solde()
            .map(
                s ->
                    SoldeFournisseur.builder()
                        .unitesRestantes(s.unitesRestantes())
                        .statut(s.statut())
                        .expiration(s.expiration())
                        .offre(s.offre())
                        .erreur(s.erreur())
                        .luLe(s.luLe())
                        .build())
            .orElse(null);
    return SmsDuJour.builder()
        .fournisseur(codeFournisseur)
        .jour(aujourdhui)
        .plafondQuotidien(plafondQuotidien)
        .comptesAujourdhui(comptes)
        .restantsAujourdhui(Math.max(0, plafondQuotidien - comptes))
        .parNumeroParJour(parNumero)
        .enAttenteNuit(differes.count())
        .soldeFournisseur(solde)
        .build();
  }

  /** Compteurs d'un canal, alimentés ligne à ligne. */
  private static final class Compteurs {
    private final Map<StatutEnvoi, Long> parStatut = new EnumMap<>(StatutEnvoi.class);
    private final Map<CategorieWhatsapp, Long> parFamille = new EnumMap<>(CategorieWhatsapp.class);
    private final Map<TypeMessage, Long> parType = new EnumMap<>(TypeMessage.class);
    private long total;

    void ajouter(StatutEnvoi statut, TypeMessage type, long nombre) {
      total += nombre;
      parStatut.merge(statut, nombre, Long::sum);
      parType.merge(type, nombre, Long::sum);
      if (type.famille() != null) {
        parFamille.merge(type.famille(), nombre, Long::sum);
      }
    }

    long statut(StatutEnvoi statut) {
      return parStatut.getOrDefault(statut, 0L);
    }

    Canal versCanal(CanalEnvoi canal) {
      return Canal.builder()
          .canal(canal)
          .total(total)
          .envoyes(statut(StatutEnvoi.ENVOYE))
          .echecs(statut(StatutEnvoi.ECHEC))
          .bloques(statut(StatutEnvoi.BLOQUE))
          .differes(statut(StatutEnvoi.DIFFERE))
          .simules(statut(StatutEnvoi.SIMULE))
          .ignores(statut(StatutEnvoi.IGNORE))
          .parStatut(parStatut)
          .parFamille(parFamille)
          .parType(parType)
          .build();
    }
  }
}
