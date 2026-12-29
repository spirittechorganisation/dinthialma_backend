package com.africa.dinthialma_backend.common.constants;

/** Constantes des messages de réponse – convention : DOMAINE_OPERATION_SUCCES|FAILURE */
public final class ResponseMessageConstants {

  private ResponseMessageConstants() {}

  // Auth
  public static final String AUTH_LOGIN_SUCCESS = "Connexion réussie";
  public static final String AUTH_LOGIN_FAILURE = "Identifiants incorrects";
  public static final String AUTH_LOGOUT_SUCCESS = "Déconnexion réussie";
  public static final String AUTH_REGISTER_SUCCESS = "Inscription réussie";
  public static final String AUTH_OTP_SENT = "OTP envoyé avec succès";
  public static final String AUTH_OTP_VERIFIED = "OTP vérifié avec succès";
  public static final String AUTH_OTP_INVALID = "OTP invalide ou expiré";
  public static final String AUTH_OTP_RATE_LIMITED =
      "Trop de codes demandés pour ce numéro. Réessayez plus tard.";
  public static final String AUTH_OTP_IP_RATE_LIMITED =
      "Trop de codes demandés depuis cette connexion. Réessayez plus tard.";
  public static final String AUTH_OTP_TOO_MANY_ATTEMPTS =
      "Trop d'essais incorrects : ce code n'est plus valable, demandez-en un nouveau.";
  public static final String AUTH_PIN_DISABLED =
      "Code PIN désactivé après trop d'erreurs. Connectez-vous avec votre mot de passe puis"
          + " créez un nouveau code PIN.";
  public static final String AUTH_PASSWORD_RESET_SUCCESS = "Mot de passe réinitialisé avec succès";
  public static final String AUTH_PASSWORD_RESET_EMAIL_SENT = "Email de réinitialisation envoyé";
  public static final String AUTH_PROFILE_UPDATED = "Profil mis à jour avec succès";
  public static final String AUTH_USER_NOT_FOUND = "Utilisateur introuvable";
  public static final String AUTH_PHONE_ALREADY_USED = "Ce numéro de téléphone est déjà utilisé";
  public static final String AUTH_EMAIL_ALREADY_USED = "Cet email est déjà utilisé";
  public static final String AUTH_OTP_NOT_VERIFIED = "Veuillez d'abord vérifier votre OTP";
  public static final String AUTH_ACCOUNT_DISABLED = "Ce compte est désactivé";
  public static final String AUTH_ACCOUNT_NOT_ACTIVATED =
      "Votre compte a été créé par votre gestionnaire de tontine."
          + " Inscrivez-vous sur Dinthialma pour vous connecter et accéder à vos tontines.";

  // PIN
  public static final String AUTH_PIN_SETUP_SUCCESS = "Code PIN configuré avec succès";
  public static final String AUTH_PIN_ALREADY_SET =
      "Un code PIN est déjà configuré. Utilisez la réinitialisation pour le changer";
  public static final String AUTH_PIN_LOGIN_SUCCESS = "Connexion PIN réussie";
  public static final String AUTH_PIN_INVALID = "Code PIN incorrect";
  public static final String AUTH_PIN_LOCKED =
      "Code PIN verrouillé suite à trop de tentatives. Réessayez dans %d minutes";
  public static final String AUTH_PIN_NOT_CONFIGURED =
      "Aucun code PIN n'est configuré. Veuillez d'abord vous connecter avec votre mot de passe";
  public static final String AUTH_PIN_RESET_SUCCESS = "Code PIN réinitialisé avec succès";
  public static final String AUTH_PIN_MISMATCH = "Les deux codes PIN ne correspondent pas";
  public static final String AUTH_PIN_TOO_SIMPLE =
      "Ce code PIN est trop simple. Choisissez une combinaison plus unique";
  public static final String AUTH_PIN_INVALID_FORMAT =
      "Le code PIN doit contenir exactement 6 chiffres";

  // Session
  public static final String AUTH_SESSION_EXPIRED =
      "Session expirée. Veuillez vous reconnecter avec votre mot de passe";
  public static final String AUTH_SESSION_NOT_FOUND =
      "Aucune session active. Veuillez d'abord vous connecter avec votre mot de passe";
  public static final String AUTH_SESSION_REVOKED = "Session révoquée avec succès";
  public static final String AUTH_SESSION_ALL_REVOKED = "Toutes les sessions ont été révoquées";

  // Tontine
  public static final String TONTINE_CREATE_SUCCESS = "Tontine créée avec succès";
  public static final String TONTINE_UPDATE_SUCCESS = "Tontine mise à jour avec succès";
  public static final String TONTINE_DELETE_SUCCESS = "Tontine supprimée avec succès";
  public static final String TONTINE_GET_SUCCESS = "Tontine récupérée avec succès";
  public static final String TONTINE_LIST_SUCCESS = "Liste des tontines récupérée avec succès";
  public static final String TONTINE_SIMULATION_SUCCESS = "Calendrier simulé avec succès";
  public static final String ECHEANCE_UPDATED = "Échéance et rappels mis à jour";
  public static final String REGLAGES_UPDATED = "Réglages de la tontine mis à jour";
  public static final String REMISE_APERCU_SUCCESS = "Aperçu de la remise calculé";
  public static final String ECHEANCE_NOT_FOUND = "Échéance introuvable sur ce tour";
  public static final String CYCLE_PROPOSITION_SUCCESS = "Tour proposé selon le rythme";
  public static final String TONTINE_NOT_FOUND = "Tontine introuvable";
  public static final String TONTINE_ACCESS_DENIED = "Accès non autorisé à cette tontine";
  public static final String TONTINE_ACTIVATED = "Tontine activée avec succès";
  public static final String TONTINE_SUSPENDED = "Tontine suspendue avec succès";
  public static final String TONTINE_CLOTUREE = "Tontine clôturée avec succès";
  public static final String DISTRIBUTION_SUCCESS = "Répartition finale récupérée avec succès";
  public static final String DISTRIBUTION_NON_FAITE =
      "La distribution finale de cette tontine n'est pas encore faite";

  // Cycle
  public static final String CYCLE_LIST_SUCCESS = "Liste des cycles récupérée avec succès";
  public static final String CYCLE_GET_SUCCESS = "Cycle récupéré avec succès";
  public static final String CYCLE_NOT_FOUND = "Cycle introuvable";
  public static final String CYCLE_OPENED = "Cycle ouvert avec succès";
  public static final String CYCLE_CLOSED = "Cycle clôturé avec succès";
  public static final String BENEFICIAIRE_LIST_SUCCESS =
      "Historique des bénéficiaires récupéré avec succès";

  // User search
  public static final String USER_SEARCH_FOUND = "Utilisateur trouvé";
  public static final String USER_SEARCH_NOT_FOUND = "Aucun compte avec ce numéro de téléphone";
  public static final String MEMBER_NAME_REQUIRED =
      "Le prénom et le nom sont obligatoires pour ajouter un membre sans compte Dinthialma";
  public static final String MEMBER_IDENTIFIER_REQUIRED =
      "Indiquez soit le numéro de téléphone, soit le QR du membre (l'un ou l'autre)";

  // Membre
  public static final String MEMBER_ADD_SUCCESS = "Membre ajouté avec succès";
  public static final String MEMBER_REMOVE_SUCCESS = "Membre retiré avec succès";
  public static final String MEMBER_LIST_SUCCESS = "Liste des membres récupérée avec succès";
  public static final String MEMBER_NOT_FOUND = "Membre introuvable";
  public static final String MEMBER_ALREADY_EXISTS = "Ce membre est déjà dans la tontine";
  public static final String MEMBER_STATUT_UPDATED = "Statut du membre mis à jour avec succès";

  // Cotisation
  public static final String CONTRIBUTION_RECORD_SUCCESS = "Cotisation enregistrée avec succès";
  public static final String CONTRIBUTION_LIST_SUCCESS =
      "Historique des cotisations récupéré avec succès";
  public static final String CONTRIBUTION_GET_SUCCESS = "Cotisation récupérée avec succès";
  public static final String CONTRIBUTION_NOT_FOUND = "Cotisation introuvable";
  public static final String CONTRIBUTION_VALIDATED = "Cotisation validée avec succès";
  public static final String CONTRIBUTION_REFUSED = "Cotisation refusée";
  public static final String CONTRIBUTION_ADMIN_RECORD_SUCCESS =
      "Cotisation enregistrée et validée avec succès";
  public static final String CONTRIBUTION_SAISIE_GROUPEE = "Saisie groupée traitée";
  public static final String CONTRIBUTION_UPDATE_SUCCESS = "Cotisation mise à jour avec succès";
  public static final String CONTRIBUTION_RECAP_SUCCESS =
      "Récapitulatif des cotisations récupéré avec succès";
  public static final String CONTRIBUTION_RECAP_TOTAL_SUCCESS =
      "Total des cotisations par membre récupéré avec succès";
  public static final String CONTRIBUTION_CANNOT_EDIT =
      "Cette cotisation ne peut pas être modifiée" + " (cycle clôturé ou cotisation en retard)";

  // Commission
  public static final String COMMISSION_CREATE_SUCCESS = "Commission créée avec succès";
  public static final String COMMISSION_UPDATE_SUCCESS = "Commission mise à jour avec succès";
  public static final String COMMISSION_DELETE_SUCCESS = "Commission supprimée avec succès";
  public static final String COMMISSION_LIST_SUCCESS =
      "Liste des commissions récupérée avec succès";
  public static final String COMMISSION_NOT_FOUND = "Commission introuvable";
  public static final String COMMISSION_ALREADY_EXISTS =
      "Une commission de ce type existe déjà sur cette tontine";
  public static final String COMMISSION_TYPE_EN_DOUBLE =
      "Chaque type de commission ne peut figurer qu'une seule fois";
  public static final String COMMISSION_POURCENTAGE_TROP_ELEVE =
      "Une commission en pourcentage du jackpot ne peut pas dépasser 100 %";

  // Espace personnel (/v1/me)
  public static final String ME_SUMMARY_SUCCESS = "Résumé de mes cotisations récupéré avec succès";
  public static final String ME_VALIDATION_GROUPEE_SUCCESS = "Validation groupée traitée";
  public static final String ME_JACKPOTS_SUCCESS = "Mes jackpots récupérés avec succès";
  public static final String ME_QR_SUCCESS = "QR membre récupéré avec succès";
  public static final String ME_ACTIVITE_SUCCESS = "Fil d'activité récupéré avec succès";
  public static final String QR_RESOLVE_SUCCESS = "QR résolu avec succès";
  public static final String QR_NOT_FOUND = "QR inconnu ou révoqué";
  public static final String ME_PASSWORD_CHANGED = "Mot de passe modifié avec succès";
  public static final String ME_SESSIONS_SUCCESS = "Appareils connectés récupérés avec succès";
  public static final String ME_SESSION_REVOKED = "Appareil déconnecté";
  public static final String ME_PREFERENCES_SUCCESS = "Préférences récupérées avec succès";
  public static final String SESSION_NOT_FOUND = "Session introuvable";
  public static final String PUBLIC_CONFIG_SUCCESS = "Configuration publique récupérée";

  // Invitations / demandes d'adhésion
  public static final String INVITATION_SUCCESS = "Invitation récupérée avec succès";
  public static final String INVITATION_REVOKED = "Invitation révoquée";
  public static final String INVITATION_NOT_FOUND = "Invitation introuvable ou révoquée";
  public static final String DEMANDE_CREATED = "Demande d'adhésion envoyée";
  public static final String DEMANDE_LIST_SUCCESS = "Demandes d'adhésion récupérées avec succès";
  public static final String DEMANDE_ACCEPTED = "Demande acceptée : le membre a été ajouté";
  public static final String DEMANDE_REFUSED = "Demande refusée";
  public static final String DEMANDE_NOT_FOUND = "Demande d'adhésion introuvable";

  // Priorités de jackpot / ordre des bénéficiaires
  public static final String PRIORITE_CREATED = "Demande de priorité envoyée au gestionnaire";
  public static final String PRIORITE_ATTRIBUEE =
      "Priorité attribuée : le membre recevra le prochain jackpot";
  public static final String PRIORITE_LIST_SUCCESS = "Priorités de jackpot récupérées avec succès";
  public static final String PRIORITE_ACCEPTED =
      "Priorité acceptée : le membre recevra le prochain jackpot";
  public static final String PRIORITE_REFUSED = "Priorité refusée";
  public static final String PRIORITE_CANCELLED = "Priorité annulée";
  public static final String PRIORITE_NOT_FOUND = "Priorité de jackpot introuvable";

  // ─── Retraits anticipés d'épargne (B42) ──────────────────────────────────
  public static final String RETRAIT_CREATED = "Retrait enregistré";
  public static final String RETRAIT_LIST_SUCCESS = "Retraits récupérés avec succès";
  public static final String RETRAIT_CANCELLED = "Retrait annulé";
  public static final String RETRAIT_NOT_FOUND = "Retrait introuvable";
  public static final String RETRAIT_DEMANDE = "Demande de retrait envoyée";
  public static final String RETRAIT_ACCEPTE = "Demande de retrait acceptée";
  public static final String RETRAIT_REMIS = "Retrait remis";
  public static final String RETRAIT_REFUSE = "Demande de retrait refusée";
  public static final String REPRISE_SUCCESS = "Reprise récupérée avec succès";
  public static final String FRAIS_PAIEMENT_SUCCESS = "Frais récupérés";
  public static final String FRAIS_PAIEMENT_UPDATED = "Frais modifiés";
  public static final String FRAIS_PAIEMENT_NOT_FOUND = "Frais introuvables";
  public static final String MOYEN_REMISE_UPDATED = "Moyen de réception enregistré";
  public static final String REPRISE_UPDATED = "Soldes de départ enregistrés";
  public static final String REPRISE_FIGEE = "Reprise figée";
  public static final String REPRISE_IMPORT = "Import du cahier traité";
  public static final String REPRISE_IMPORT_ANNULE = "Import du cahier annulé";
  public static final String SOLDE_SUCCESS = "Solde récupéré avec succès";
  public static final String ORDRE_BENEFICIAIRE_UPDATED = "Ordre des bénéficiaires mis à jour";
  public static final String ME_GESTION_COTISATIONS_SUCCESS =
      "Paiements de mes tontines gérées récupérés avec succès";

  // Admin Dashboard
  public static final String ADMIN_DASHBOARD_SUCCESS = "Dashboard récupéré avec succès";
  public static final String ADMIN_MY_DASHBOARD_SUCCESS =
      "Mon tableau de bord récupéré avec succès";
  public static final String ADMIN_USERS_LIST_SUCCESS =
      "Liste des utilisateurs récupérée avec succès";
  public static final String ADMIN_USER_GET_SUCCESS = "Utilisateur récupéré avec succès";
  public static final String ADMIN_TONTINES_LIST_SUCCESS =
      "Liste des tontines de la plateforme récupérée avec succès";
  public static final String ADMIN_CONTRIBUTIONS_LIST_SUCCESS =
      "Liste des cotisations de la plateforme récupérée avec succès";
  public static final String ADMIN_USER_DISABLED = "Compte utilisateur désactivé avec succès";
  public static final String ADMIN_USER_ENABLED = "Compte utilisateur réactivé avec succès";
  public static final String ADMIN_USER_ROLES_UPDATED = "Rôles mis à jour avec succès";
  public static final String ADMIN_ACCESS_DENIED = "Accès refusé – rôle SUPER_ADMIN requis";

  // Notification
  public static final String NOTIFICATION_SENT = "Notification envoyée avec succès";
  public static final String NOTIFICATION_SEND_FAILURE = "Échec de l'envoi de la notification";

  // CodeList
  public static final String CODELIST_GET_SUCCESS = "Référentiel récupéré avec succès";
  public static final String CODELIST_GET_FAILURE_NOT_FOUND = "Code list introuvable";
  public static final String CODELIST_GET_FAILURE_BAD_REQUEST = "Identifiant de code list invalide";
  public static final String CODELIST_POST_SUCCESS = "Code list créé avec succès";
  public static final String CODELIST_POST_FAILURE = "Échec de la création du code list";
  public static final String CODELIST_POST_DUPLICATE = "Ce couple type/valeur existe déjà";
  public static final String CODELIST_DELETE_SUCCESS = "Valeur de liste supprimée";
  public static final String CODELIST_PUT_SUCCESS = "Code list mis à jour avec succès";
  public static final String CODELIST_PUT_FAILURE = "Échec de la mise à jour du code list";
  public static final String CODELIST_PUT_FAILURE_BAD_REQUEST =
      "L'id du body ne correspond pas à l'id du path";

  // ─── Journal des envois WhatsApp / SMS (B59, R6) ───────────────────────────
  public static final String ENVOIS_LIST_SUCCESS = "Journal des envois récupéré avec succès";
  public static final String ENVOIS_STATISTIQUES_SUCCESS =
      "Compteurs des envois récupérés avec succès";

  // ─── Caisse de la tontine (B29) ────────────────────────────────────────────
  public static final String CAISSE_SUCCESS = "Caisse récupérée avec succès";
  public static final String CAISSE_MOUVEMENTS_SUCCESS =
      "Mouvements de caisse récupérés avec succès";
  public static final String CAISSE_AJUSTEMENT_CREATED = "Ajustement de caisse enregistré";
  public static final String CAISSE_NON_VISIBLE =
      "La caisse de cette tontine est réservée au gestionnaire";
}
