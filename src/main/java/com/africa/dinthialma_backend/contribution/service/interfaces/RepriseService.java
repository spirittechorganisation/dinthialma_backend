package com.africa.dinthialma_backend.contribution.service.interfaces;

import com.africa.dinthialma_backend.auth.entity.User;
import com.africa.dinthialma_backend.common.exception.CustomException;
import com.africa.dinthialma_backend.contribution.dto.RepriseImportResponse;
import com.africa.dinthialma_backend.contribution.dto.RepriseRequest;
import com.africa.dinthialma_backend.contribution.dto.RepriseResponse;
import com.africa.dinthialma_backend.tontine.entity.Tontine;
import java.util.UUID;
import org.springframework.web.multipart.MultipartFile;

/**
 * Reprise d'une tontine déjà commencée (B41, lot 1) : le gestionnaire reporte le solde de départ de
 * chaque membre, recopié du cahier. Les soldes sont des cotisations VALIDE d'origine REPRISE sur un
 * tour de reprise (n° 0, TERMINE, sans échéance) : ils comptent dans les soldes, récapitulatifs et
 * la distribution finale, sans rappel, ponctualité ni retard. Événementielles seulement.
 */
public interface RepriseService {

  /**
   * Reprise de la tontine : tous les soldes pour le gestionnaire et le SUPER_ADMIN, le sien (et le
   * total) pour un membre ; 403 pour un tiers.
   */
  RepriseResponse lire(String keycloakId, UUID tontineId) throws CustomException;

  /**
   * Enregistre la date du cahier et remplace les soldes de départ (créés, modifiés, retirés, chacun
   * audité), tant que la reprise n'est pas figée. Aucune notification. Créateur ou SUPER_ADMIN.
   */
  RepriseResponse enregistrer(String keycloakId, UUID tontineId, RepriseRequest request)
      throws CustomException;

  /**
   * Importe le cahier détaillé (B41, lot 3) : un versement par ligne du CSV (téléphone, date,
   * montant, note), enregistré comme cotisation VALIDE d'origine REPRISE sur le tour de reprise,
   * datée de son jour. Tout ou rien : une ligne rejetée et rien n'est écrit (400
   * REPRISE_IMPORT_REJETE, rapport dans data). {@code simulation} : rapport seul, rien n'est écrit.
   * Refusé si des lignes de reprise existent déjà (REPRISE_DEJA_SAISIE). Créateur ou SUPER_ADMIN ;
   * aucune notification.
   */
  RepriseImportResponse importer(
      String keycloakId, UUID tontineId, MultipartFile fichier, boolean simulation)
      throws CustomException;

  /**
   * Annule l'import du cahier tant que la reprise n'est pas figée : toutes les lignes importées
   * sont retirées (audité), un nouvel import devient possible. Sans effet sans import. Créateur ou
   * SUPER_ADMIN.
   */
  RepriseResponse annulerImport(String keycloakId, UUID tontineId) throws CustomException;

  /**
   * Fige la reprise : soldes plus modifiables, chaque membre prévenu de son solde de départ (in-app
   * + WhatsApp). Sans effet si déjà figée. Créateur ou SUPER_ADMIN.
   */
  RepriseResponse figer(String keycloakId, UUID tontineId) throws CustomException;

  /**
   * Gel automatique quand l'argent sort (premier retrait, distribution finale) : fige une reprise
   * encore ouverte, sans effet sinon. Les droits sont vérifiés par l'appelant.
   */
  void figerSiOuverte(User caller, Tontine tontine);
}
