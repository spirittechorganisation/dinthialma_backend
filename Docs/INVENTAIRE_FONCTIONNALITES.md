# Inventaire des fonctionnalités — dinthialma-backend

> État au **19/12/2026** — branche `feature/log-otp-local`, tout ce qui est fusionné jusqu'à **B58 (PR #75)**.
> Dernière migration : **V052** (prochaine : V053). 20 contrôleurs, 33 types de notification, 94 codes d'erreur.
>
> Stack : Spring Boot 3.4.5 · Java 21 · PostgreSQL 17 · Keycloak 26 — API sur `:8081/api`, Swagger : `/api/swagger-ui.html`.

---

## Sommaire

1. [Rôles et principes d'accès](#1-rôles-et-principes-daccès)
2. [Authentification et sécurité du compte](#2-authentification-et-sécurité-du-compte)
3. [Profil et compte](#3-profil-et-compte)
4. [Tontines](#4-tontines)
5. [Rythme, échéances et calendrier](#5-rythme-échéances-et-calendrier)
6. [Membres](#6-membres)
7. [Invitations et demandes d'adhésion](#7-invitations-et-demandes-dadhésion)
8. [Cotisations](#8-cotisations)
9. [Tours (cycles) et jackpots — rotative](#9-tours-cycles-et-jackpots--rotative)
10. [Désignation des gagnants et priorités](#10-désignation-des-gagnants-et-priorités)
11. [Options de remise et régularisation](#11-options-de-remise-et-régularisation)
12. [Tontine événementielle et distribution finale](#12-tontine-événementielle-et-distribution-finale)
13. [Retraits d'épargne](#13-retraits-dépargne)
14. [Reprise d'une tontine tenue sur cahier](#14-reprise-dune-tontine-tenue-sur-cahier)
15. [Clôture de la tontine](#15-clôture-de-la-tontine)
16. [Commissions](#16-commissions)
17. [Moyens de paiement et frais des opérateurs](#17-moyens-de-paiement-et-frais-des-opérateurs)
18. [Mon espace (`/v1/me`)](#18-mon-espace-v1me)
19. [QR codes](#19-qr-codes)
20. [Notifications (in-app, WhatsApp, SMS)](#20-notifications-in-app-whatsapp-sms)
21. [Tâches planifiées](#21-tâches-planifiées)
22. [Administration](#22-administration)
23. [Public / configuration / listes de référence](#23-public--configuration--listes-de-référence)
24. [Exports CSV](#24-exports-csv)
25. [Qualité, tests et infrastructure](#25-qualité-tests-et-infrastructure)
26. [Reste à faire](#26-reste-à-faire)

---

## 1. Rôles et principes d'accès

| Rôle | Rôle Keycloak | Qui |
|---|---|---|
| `SUPER_ADMIN` | `DINTHIALMA_SUPER_ADMIN` | Équipe Dinthialma, accès total |
| `ADMIN` | `DINTHIALMA_ADMIN` | Créateur / gestionnaire d'une tontine |
| `MEMBER` | `DINTHIALMA_MEMBER` | Cotisant d'une tontine |
| `USER` | `DINTHIALMA_USER` | Tout compte inscrit |

- Les rôles se cumulent. Tout utilisateur connecté peut créer une tontine et en devient gestionnaire.
- L'accès à une tontine est **applicatif** : il faut en être le **créateur** (gestion) ou un **membre** (lecture / ses propres données). Le SUPER_ADMIN passe partout.
- Deux chaînes de sécurité : routes publiques (sans JWT) et toutes les autres (JWT Keycloak obligatoire).
- Toute erreur porte un `code` stable (`ErrorCode`) que le front peut distinguer ; détails éventuels dans `data`.
- Réponses toujours au format `CustomResponse { status, statusCode, message, data }`, UTF-8 forcé.
- Listes paginées : `{ content, page: { size, number, totalElements, totalPages } }`.

---

## 2. Authentification et sécurité du compte

Préfixe `/v1/auth`.

### Connexion
| Fonction | Endpoint | Détails |
|---|---|---|
| Connexion mot de passe | `POST /login` | identifiant = téléphone ou e-mail ; `clientType` (WEB / MOBILE) ; avec `appareilId` + PIN configuré (hors SUPER_ADMIN) → **jeton hors ligne**, session de confiance |
| Déconnexion | `POST /logout` | révoque la session Keycloak |
| Renouvellement | `POST /refresh` | refresh token normal ou hors ligne ; rotation du jeton stocké pour l'appareil |
| Blocage pré-inscrit | — | compte `PRE_ENROLLED` → 403 avec message invitant à s'inscrire |

### Inscription (3 étapes OTP)
| Étape | Endpoint |
|---|---|
| Envoi du code | `POST /register/send-otp` |
| Vérification | `POST /register/verify-otp` |
| Finalisation | `POST /register/complete` — avec `clientType` (+ `deviceInfo`) : **connexion automatique**, jetons renvoyés comme `/login` |

- Un numéro pré-inscrit est accepté : l'inscription **active** le compte (rôles USER + MEMBER, `keycloakId`) en conservant ses tontines.

### Mot de passe oublié
`POST /forgot-password/send-otp` → `/verify-otp` → `/reset` ; réponse identique que le numéro existe ou non (anti-énumération).

### Code PIN (appareil de confiance, B53)
| Fonction | Endpoint | Détails |
|---|---|---|
| Créer / changer le PIN | `POST /pin/setup` 🔒 | facultatif : `motDePasse` + `appareilId` + `clientType` → appareil de confiance (`{confiance}`) |
| Connexion par PIN | `POST /login-pin` | uniquement avec la session **de cet appareil** ; pas de session ou refus Keycloak → `PIN_SESSION_EXPIRED` |
| PIN oublié | `POST /pin/reset/send-otp` → `/verify-otp` → `/pin/reset` | |

- Verrouillage : 5 échecs → `PIN_LOCKED` 15 min (`data.retryAfterSeconds`) ; 10 échecs cumulés → `PIN_DISABLED`.
- Expiration du PIN : 90 jours.

### Protection des OTP (SE07)
- 3 envois par numéro et par heure, tous motifs confondus → `OTP_RATE_LIMITED`.
- 5 essais par code → `OTP_TOO_MANY_ATTEMPTS`.
- En local uniquement : le code OTP est écrit dans les logs.

---

## 3. Profil et compte

| Fonction | Endpoint | Détails |
|---|---|---|
| Voir son profil | `GET /v1/profile` | |
| Modifier | `PUT /v1/profile` | prénom, nom, e-mail (unicité vérifiée, espaces ignorés) |
| Changer de numéro | `POST /v1/profile/phone/request-change` → `POST /phone/verify` | OTP envoyé au **nouveau** numéro ; les tontines sont liées à l'id, rien ne casse |
| Changer de mot de passe | `POST /v1/me/password` | ancien vérifié ; option `deconnecterAutresAppareils` ; `CURRENT_PASSWORD_INVALID`, `PASSWORD_UNCHANGED` |
| Appareils connectés | `GET /v1/me/sessions` | une session par `appareilId` ; `courante`, `confiance`, `derniereUtilisation` |
| Déconnexion à distance | `DELETE /v1/me/sessions/{id}` | révocation Keycloak (jeton hors ligne compris) |
| Préférences synchronisées | `GET / PUT /v1/me/preferences` | JSONB : favoris (50 max), dernier mode, montants masqués, dernier moyen de paiement, dernière tontine gérée |
| Recherche d'un utilisateur | `GET /v1/users/search?phone=` | actifs + pré-inscrits, hors supprimés ; 404 si inconnu |

---

## 4. Tontines

Préfixe `/v1/tontines`.

### Types
- **ROTATIVE** : chaque tour, un ou plusieurs membres reçoivent le jackpot.
- **ÉVÉNEMENTIELLE** : chacun épargne jusqu'à une date (`dateEcheance`, `nomEvenement`), puis récupère sa part ; montant fixe ou **libre** (avec `montantMinimum` facultatif).

### Cycle de vie
`BROUILLON` → `ACTIVE` ⇄ `SUSPENDUE` → `TERMINEE` (irréversible).

| Fonction | Endpoint | Règles |
|---|---|---|
| Créer | `POST /` | tout utilisateur ; commissions facultatives créées dans la même transaction (une refusée = rien créé) ; rythme, N cotisations par tour ou jackpot visé, option de remise, moyens de paiement / de réception, numéros Wave / OM |
| Simuler le calendrier | `GET /simulation` | sans effet en base : nombre de tours, première / dernière échéance, échéances (400 max), tours et jackpot par tour |
| Lister | `GET /` | SUPER_ADMIN : toutes ; sinon les siennes ; `?role=GERE\|COTISE` ; chaque tontine porte `monRole`, `monMembreId`, `monStatutMembre` |
| Détail | `GET /{id}` | membre ou créateur ; `montantAEnvoyer` par moyen, numéros visibles des seuls membres et du gestionnaire |
| Modifier | `PUT /{id}` | BROUILLON seulement |
| Supprimer | `DELETE /{id}` | suppression logique, BROUILLON seulement |
| Activer | `PUT /{id}/activer` | BROUILLON / SUSPENDUE → ACTIVE ; génère les tours (rotative automatique) ou les sous-tours (événementielle) |
| Suspendre | `PUT /{id}/suspendre` | ACTIVE → SUSPENDUE |
| Clôturer | `PUT /{id}/cloturer` | voir §15 |
| Ordre des bénéficiaires | `PATCH /{id}/ordre-beneficiaire` | voir §10 |
| Réglages | `PATCH /{id}/reglages` | voir ci-dessous |
| Échéance et rappels | `PATCH /{id}/echeance` | voir §5 |
| Répartition finale | `GET /{id}/distribution` | voir §12 |

### Réglages (`PATCH /{id}/reglages`, audité, tontine non terminée)
| Réglage | Portée | Quand |
|---|---|---|
| `modeRemise` | rotative | à tout moment, effet aux prochaines remises (`CAISSE` → `MODE_REMISE_INDISPONIBLE`) |
| `ouvertureTours` (`A_LA_DATE` / `A_LA_REMISE`) | toutes | à tout moment |
| `remiseAutomatique` | rotative (`REMISE_AUTOMATIQUE_NON_DISPONIBLE` sinon) | à tout moment |
| `regleRetrait` | événementielle (`RETRAIT_NON_DISPONIBLE` sinon) | BROUILLON seulement (`REGLE_RETRAIT_NON_MODIFIABLE`) |
| `moyensPaiement`, `moyensRemise` | toutes | BROUILLON seulement (`MOYENS_NON_MODIFIABLES`) |
| `numeroWave`, `numeroOrangeMoney` | toutes | à tout moment ; membres actifs prévenus (`NUMERO_PAIEMENT_MODIFIE`) |

### Audit
Toutes les mutations importantes d'une tontine sont tracées dans `tontine_audit_log` (création, modifications, réglages, statuts, remises…).

---

## 5. Rythme, échéances et calendrier

(B26 / B32)

- **Rythme** : `rythmeIntervalle` + `rythmeUnite` (`JOUR` 1–90, `SEMAINE` 1–26, `MOIS` 1–12), `jourEcheance` (lundi…dimanche, ou 1…31 / `DERNIER`), `heureEcheance` (défaut 23:59, heure de Dakar).
- Compatibilité avec l'ancien champ `frequence` (JOURNALIERE, HEBDOMADAIRE, BIMENSUEL, MENSUEL, TRIMESTRIEL ; `PERSONNALISEE` en lecture).
- Chaque tour commence le lendemain de l'échéance du précédent ; jour 29–31 absent → dernier jour du mois.
- **N cotisations par tour** (rotative) : `cotisationsParTour`, ou `jackpotVise` → N calculé ; un tour regroupe N échéances.
- **Déclenchement du jackpot** : `FIN_DU_TOUR` (le gestionnaire remet) ou `TOUS_PAYES` (dès que tout le monde a payé : remise automatique en mode AUTOMATIQUE, notification `JACKPOT_PRET` en MANUEL).
- **Modifier l'échéance en cours** (`PATCH /echeance`) : jour, heure, rappels ; le tour en cours ne bouge pas, les tours à venir sont replanifiés ; membres notifiés (`REGLES_MODIFIEES`).
- Le rythme lui-même n'est modifiable qu'en BROUILLON (`RYTHME_NON_MODIFIABLE`).
- **Rappels configurables** : veille à 18 h et/ou N heures avant (0–24, défaut 3).
- Codes : `RYTHME_INVALIDE`, `JOUR_ECHEANCE_INVALIDE`, `HEURE_ECHEANCE_INVALIDE`, `COTISATIONS_PAR_TOUR_INVALIDE`, `COTISATIONS_PAR_TOUR_NON_MODIFIABLE`, `ECHEANCE_NON_MODIFIABLE`.

---

## 6. Membres

Préfixe `/v1/tontines/{tontineId}/membres`.

| Fonction | Endpoint | Détails |
|---|---|---|
| Lister | `GET /` | membres + créateur ; filtres `?statut=`, `?q=` (nom, téléphone), `?cycleId=&aPaye=`, `?echeanceId=&aPaye=` ; expose `accountStatus`, `aRecuJackpot`, `dateJackpot` |
| Ajouter | `POST /` | par **téléphone** (+ prénom / nom si numéro inconnu) **ou** par **QR** (`m_…`, numéro jamais exposé) ; exactement l'un des deux (`MEMBER_IDENTIFIER_REQUIRED`) ; `ordreJackpot` facultatif |
| Retirer | `DELETE /{membreId}` | suppression logique, statut SORTI |
| Changer le statut | `PATCH /{membreId}/statut` | ACTIF / SUSPENDU / SORTI ; membre notifié (`STATUT_MEMBRE`) |
| Moyen de réception préféré | `PATCH /{membreId}/moyen-remise` | le membre (pour lui) ou le gestionnaire ; parmi les moyens acceptés (`MOYEN_REMISE_NON_ACCEPTE` + `data.moyensAcceptes`) |

### Pré-inscription (PRE_ENROLLED)
- Numéro inconnu → compte créé sans Keycloak, visible tout de suite dans la tontine, **SMS / WhatsApp d'invitation**.
- Nom vide sur un pré-inscrit existant → complété ; un compte actif n'est jamais modifié.
- À l'inscription de la personne : activation, rôles USER + MEMBER, tontines conservées.

---

## 7. Invitations et demandes d'adhésion

(B16 / B17)

| Fonction | Endpoint | Accès |
|---|---|---|
| Créer / régénérer l'invitation | `POST /v1/tontines/{id}/invitation` (`?regenerer=true`) | créateur ; code `XXXX-XXXX` + lien + QR `t_<code>` ; tontine BROUILLON / ACTIVE |
| Révoquer | `DELETE /v1/tontines/{id}/invitation` | créateur ; lien et QR → 404 |
| Aperçu public | `GET /v1/public/invitations/{code}` | public, sans données des membres ; `placesRestantes`, `ouverte` ; avec JWT : `dejaMembre`, `estGestionnaire`, `demandeEnAttente`, `tontineId` |
| Demander à rejoindre | `POST /v1/invitations/{code}/demandes` | tout connecté ; `DEMANDE_DEJA_EN_ATTENTE`, `MEMBER_ALREADY_IN_TONTINE`, `TONTINE_FULL`, `TONTINE_NOT_OPEN` ; gestionnaire notifié (`DEMANDE_ADHESION`) |
| Accepter | `PUT /v1/tontines/{id}/demandes/{demandeId}/accepter` | créateur ; `ordreJackpot` facultatif ; `DEMANDE_NOT_PENDING` |
| Refuser | `PUT …/refuser` | créateur ; motif facultatif ; demandeur notifié (`ADHESION_REFUSEE`) |
| Demandes reçues | `GET /v1/me/gestion/demandes` | `?statut=`, `?tontineId=`, avec téléphone |
| Mes demandes envoyées | `GET /v1/me/demandes` | |

---

## 8. Cotisations

Préfixe `/v1/tontines/{tontineId}/cotisations`. Statuts : `EN_ATTENTE`, `VALIDE`, `REFUSE`, `EN_RETARD`.

| Fonction | Endpoint | Détails |
|---|---|---|
| Déclarer son paiement | `POST /` | le membre ; `echeanceId` facultatif (défaut : échéance courante) ; une cotisation active par membre et par échéance (409) ; `ECHEANCE_NON_OUVERTE`, `ECHEANCE_INTROUVABLE` ; possible sur un tour terminé (régularisation) ; `NO_CYCLE_IN_PROGRESS`, `REGULARISATION_IMPOSSIBLE` |
| Saisie du gestionnaire | `POST /admin` | pour n'importe quel membre (pré-inscrits compris), **directement VALIDE** ; `datePaiement` facultative pour la ponctualité |
| Corriger | `PATCH /{id}` | EN_ATTENTE, EN_RETARD, ou VALIDE sur un tour en cours |
| Valider | `PUT /{id}/valider` | EN_ATTENTE / EN_RETARD → VALIDE ; peut déclencher la remise `TOUS_PAYES`, une régularisation ou une remise automatique |
| Refuser | `PUT /{id}/refuser` | motif obligatoire ; membre notifié ; il peut redéclarer |
| Validation groupée | `POST /v1/me/gestion/cotisations/valider` | 1 à 100 ids, chacun dans sa transaction, résultat par id ; toujours 200 |
| Lister | `GET /` | membre : les siennes ; filtres `?cycleId=`, `?membreId=`, `?statut=` (multi), `?q=` (nom, téléphone, référence) |
| Détail | `GET /{id}` | |
| Récap d'un tour | `GET /recap/{cycleId}` | statut par membre, par échéance (`?echeanceId=`), `echeancesDues` / `echeancesPayees` |
| Total cumulé | `GET /recap-total` | total validé par membre, tous tours |
| File « À valider » | `GET /v1/me/gestion/cotisations` | paiements de toutes mes tontines gérées ; `?statut=`, `?tontineId=`, `?q=` |
| Export CSV | `GET /export` | voir §24 |

### Règles
- **Montant** : fixe strict, ou libre ≥ minimum (événementielle).
- **Ponctualité** distincte du statut : `A_TEMPS`, `EN_RETARD`, `NON_DECLAREE` (`REPRISE` pour les soldes repris) — date de paiement sinon date de saisie, comparée à l'échéance.
- À la clôture d'un tour, les cotisations encore EN_ATTENTE passent EN_RETARD ; elles restent validables.
- **Origine** : `DECLARATION` (membre), `SAISIE` (gestionnaire), `REPRISE` (cahier).

---

## 9. Tours (cycles) et jackpots — rotative

Préfixe `/v1/tontines/{tontineId}/cycles`. Statuts : `EN_ATTENTE`, `EN_COURS`, `TERMINE`.

| Fonction | Endpoint | Détails |
|---|---|---|
| Lister | `GET /` | |
| Détail | `GET /{cycleId}` | échéances (A_VENIR / EN_COURS / ECHUE), `montantJackpotPrevu`, `tousPayes`, `modeRemise`, `resteARecevoir`, `montantAvance`, gagnants (moyen, frais, versé) |
| Historique des bénéficiaires | `GET /beneficiaires` | tours terminés avec gagnants |
| Proposition de tour | `GET /proposition` | mode MANUEL : dates et échéances proposées, sans effet en base |
| Ouvrir un tour | `POST /` | mode MANUEL ; `dateFin` facultative ; `CYCLE_ALREADY_IN_PROGRESS` selon le mode d'ouverture ; membres notifiés (`CYCLE_OUVERT`) |
| Aperçu avant remise | `GET /{cycleId}/remise/apercu` | jackpot prévu, collecté, manquant, retardataires, une ligne par option de remise, frais par moyen de réception |
| Remettre (clôturer le tour) | `PUT /{cycleId}/cloturer` | calcul jackpot + commissions ; `modeRemise` facultatif ; gagnants désignés selon la règle ; tour suivant ouvert |
| Désigner les gagnants | `PATCH /{cycleId}/beneficiaire` | voir §10 |
| Changer le moyen d'un gagnant | `PATCH /{cycleId}/gagnants/{membreId}/moyen-remise` | frais recalculés, `montantVerse` mis à jour |

### Fonctionnement
- **Mode AUTOMATIQUE** : tous les tours générés à l'activation ; **MANUEL** : le gestionnaire ouvre chaque tour.
- **Ouverture** : `A_LA_REMISE` (le suivant s'ouvre à la remise) ou `A_LA_DATE` (chaque tour s'ouvre à sa date, plusieurs tours en cours possibles ; « tour en cours » = le plus récent).
- **Jackpot prévu** = montant × membres actifs × échéances du tour ; partagé entre `nombreGagnants` (montants en francs entiers, reste réparti sans perte).
- **Remise automatique** à l'échéance (réglage) : avec l'option de la tontine ; si impossible, `REMISE_AUTO_IMPOSSIBLE` au gestionnaire (une fois par tour), nouvel essai à chaque paiement validé.
- **Verrou** par tontine (`SELECT … FOR UPDATE`) : une seule remise / ouverture à la fois.

---

## 10. Désignation des gagnants et priorités

### Règle convenue (`ordreBeneficiaire`)
| Règle | À la remise |
|---|---|
| `ROTATION` | automatique : priorités accordées, puis ordre de passage |
| `ALEATOIRE` | automatique : priorités accordées, puis tirage au sort |
| `MANUEL` / `HYBRIDE` | aucun gagnant ; `GAGNANTS_A_DESIGNER` au gestionnaire, qui tire au sort (liste vide) ou choisit (`PATCH /beneficiaire`) |

- Désignation : refuse doublons, membres non actifs, membres ayant déjà reçu.
- **Changer la règle en cours** : `PATCH /v1/tontines/{id}/ordre-beneficiaire` ; effet à la prochaine remise ; refusé vers un ordre automatique si un tour attend ses gagnants (`DESIGNATION_EN_ATTENTE`) ; membres notifiés.

### Priorités de jackpot (membre dans le besoin)
Préfixe `/v1/tontines/{tontineId}/priorites`.

| Fonction | Endpoint | Détails |
|---|---|---|
| Demander | `POST /` | le membre, motif facultatif → EN_ATTENTE ; gestionnaire notifié ; `PRIORITE_NON_DISPONIBLE`, `MEMBRE_NON_ELIGIBLE_JACKPOT`, `PRIORITE_DEJA_ACTIVE` |
| Attribuer directement | `POST /attribuer` | gestionnaire → ACCEPTEE d'emblée |
| Lister | `GET /` | `?statut=` ; motif visible du gestionnaire et du membre concerné seulement |
| Accepter | `PUT /{id}/accepter` | membre + autres membres notifiés |
| Refuser | `PUT /{id}/refuser` | motif facultatif |
| Annuler | `DELETE /{id}` | le membre (la sienne) ou le gestionnaire |

- Une priorité active par membre ; servies dans l'ordre d'acceptation, dans la limite des gagnants du tour ; passent SERVIE quand le membre gagne.

---

## 11. Options de remise et régularisation

(B33)

| Option (`modeRemise`) | Effet |
|---|---|
| `ATTENDRE` | remise refusée tant qu'il manque de l'argent (`REMISE_JACKPOT_INCOMPLETE`) |
| `DISPONIBLE` (défaut historique) | remise de ce qui est validé ; `resteARecevoir` suivi |
| `AVANCE_COMMISSION` | les bénéficiaires reçoivent le net prévu, le gestionnaire comble sur sa commission |
| `AVANCE_GESTIONNAIRE` | idem, et au-delà de la commission il avance de sa poche (`montantAvance`) |
| `CAISSE` | indisponible (en attente de B29) |

**Régularisation** : un retard payé sur un tour déjà remis augmente le collecté ; les bénéficiaires reçoivent un complément (`JACKPOT_DISTRIBUE`, `COMPLEMENT_A_REMETTRE` au gestionnaire), puis l'avance du gestionnaire et sa commission sont remboursées. Dinthialma ne détient aucun fonds : ce sont des montants de suivi.

---

## 12. Tontine événementielle et distribution finale

- À l'activation : sous-tours générés selon le rythme jusqu'à `dateEcheance`.
- Clôture d'un sous-tour : pas de distribution, le suivant s'ouvre ; en `A_LA_DATE`, ouverture / clôture automatiques.
- **Distribution finale** (dernier sous-tour ou clôture anticipée) :
  1. total validé par membre (soldes repris compris) ;
  2. commissions au prorata (pourcentage + frais fixes ; frais d'adhésion exclus), calculées sur cotisé − retiré ;
  3. part nette = cotisé − commission − retiré ; membre soldé : ligne à 0 ;
  4. moyen de réception du membre, frais (Wave 1 % plafonné) et montant versé ;
  5. part enregistrée (`distributions_evenementielles`), notification in-app + WhatsApp individuelle + résumé au gestionnaire.
- `GET /v1/tontines/{id}/distribution` : lignes + totaux (`totalFraisRemise`) + date ; membre : sa ligne seulement ; `DISTRIBUTION_NON_FAITE` si pas encore faite.
- `PATCH /v1/tontines/{id}/distribution/{membreId}/moyen-remise` : changer le moyen après coup, frais recalculés.

---

## 13. Retraits d'épargne

(B42 lots 1–2, événementielle) — préfixe `/v1/tontines/{tontineId}`.

| Fonction | Endpoint | Détails |
|---|---|---|
| Saisie du gestionnaire | `POST /retraits/admin` | retrait déjà remis → `REMIS` ; date passée permise |
| Demande du membre | `POST /retraits` | → `DEMANDE` ; une seule en cours (`RETRAIT_DEJA_EN_COURS`) ; gestionnaire notifié |
| Accepter | `PUT /retraits/{id}/accepter` | facultatif → `ACCEPTE` |
| Remettre | `PUT /retraits/{id}/remettre` | → `REMIS` ; contrôles refaits à la remise |
| Refuser | `PUT /retraits/{id}/refuser` | motif obligatoire, transmis au membre |
| Annuler | `DELETE /retraits/{id}` | demande : membre ou gestionnaire ; retrait remis : gestionnaire, motif obligatoire → `ANNULE` |
| Lister | `GET /retraits` | `?membreId=&statut=` ; membre : les siens |
| Export CSV | `GET /retraits/export` | |
| Solde d'un membre | `GET /membres/{membreId}/solde` | cotisé validé, retiré, solde, `soldeLe`, frais par moyen pour tout le solde |

- **Règle de retrait** de la tontine : `INTERDIT` (aucun retrait avant la distribution finale, tontines existantes) ou `LIBRE` (retraits permis, nouvelles événementielles) ; règle interdite → `RETRAIT_INTERDIT`.
- `PARTIEL` ≤ solde (`RETRAIT_SOLDE_INSUFFISANT`) ; `TOTAL` = tout le solde → membre **soldé** (refusé s'il reste des cotisations en attente).
- Moyen de réception (B57) : frais Wave déduits, `montantVerse` = montant − frais.
- Codes : `RETRAIT_NON_DISPONIBLE`, `RETRAIT_NOT_PENDING`, `RETRAIT_NON_ANNULABLE`, `MEMBRE_SOLDE`, `RETRAIT_COTISATIONS_EN_ATTENTE`.

---

## 14. Reprise d'une tontine tenue sur cahier

(B41 lots 1–2, événementielle) — préfixe `/v1/tontines/{tontineId}/reprise`.

| Fonction | Endpoint | Détails |
|---|---|---|
| Consulter | `GET /` | statut AUCUNE / OUVERTE / FIGEE, date de début réelle, total, soldes (membre : le sien + total) |
| Saisir les soldes | `PUT /` | `{dateDebutReelle, soldes[]}` remplace l'ensemble, audité, sans notification |
| Figer | `POST /figer` | plus modifiable ; chaque membre reçoit son solde (`SOLDE_DEPART`, in-app + WhatsApp) |

- Tour n° 0 « de reprise » (terminé, aucun paiement dessus : `TOUR_DE_REPRISE`).
- Gel automatique au premier retrait et à la distribution finale.
- Soldes comptés dans le solde, les récaps et la distribution ; visibles dans l'activité (type `REPRISE`), l'export (colonne `Origine`) et `/me/summary` (`soldeReprise`, `dateDebutReelle`).
- Codes : `REPRISE_NON_AUTORISEE`, `REPRISE_FIGEE`, `REPRISE_DATE_INVALIDE`.

---

## 15. Clôture de la tontine

(B33 lot 4) — `PUT /v1/tontines/{id}/cloturer`.

- ACTIVE / SUSPENDUE → TERMINEE, **par le gestionnaire seulement** (jamais automatique).
- **Suggestion** `TONTINE_PRETE_A_CLOTURER` quand tout est terminé (dernier tour remis, ou distribution finale faite).
- **Points en suspens** → 409 `TONTINE_CLOTURE_A_CONFIRMER` avec le détail : tours non remis, tours sans gagnant, retards, compléments dus, paiements à valider ; confirmation avec `forcer: true`.
- Effets : demandes d'adhésion refusées, priorités annulées, membres notifiés (`TONTINE_CLOTUREE`) ; événementielle arrêtée avant terme → distribution immédiate.
- Après clôture (rotative) : un tour commencé se remet encore, les retards s'encaissent toujours ; aucun nouveau tour.
- `TONTINE_NON_CLOTURABLE` si BROUILLON ou déjà terminée.

---

## 16. Commissions

Préfixe `/v1/tontines/{tontineId}/commissions`.

| Type | Effet |
|---|---|
| `POURCENTAGE_JACKPOT` | % du jackpot (≤ 100, `COMMISSION_PERCENTAGE_TOO_HIGH`) |
| `FRAIS_FIXES_PAR_CYCLE` | montant fixe par tour |
| `FRAIS_ADHESION` | ne touche pas le jackpot |

- Créer (`POST /`, une par type : `COMMISSION_ALREADY_EXISTS`), lister, modifier (valeur + description), supprimer (logique).
- Aussi possible dès la création de la tontine.
- Calcul automatique à chaque remise (`montantCommission`, `montantNet`) et au prorata à la distribution finale.

---

## 17. Moyens de paiement et frais des opérateurs

(B57 / B58)

- **Moyens** : `CASH`, `WAVE`, `ORANGE_MONEY` — séparément pour **cotiser** (`moyensPaiement`) et pour **recevoir** (`moyensRemise`), les trois par défaut.
- **Numéros de réception** du gestionnaire (Wave, OM), par défaut son téléphone.
- **Frais** (référentiel `frais_moyens_paiement`) :
  - Wave transfert : 1 % plafonné à 5 000 F (retiré du montant reçu) ;
  - Orange Money transfert : 0 % ; retrait OM : 0,8 % (ajouté au montant à envoyer, arrondi au franc supérieur).
- `montantAEnvoyer` par moyen sur la tontine et dans `/me/summary` (absent si montant libre).
- À chaque remise (jackpot, distribution, retrait) : `moyenRemise`, `fraisRemise`, `montantVerse`.
- `GET /v1/public/frais-paiement` : référentiel public.
- `GET /v1/public/frais-paiement/simulation?montant=&moyens=` : calcul pour un montant quelconque.
- `PUT /v1/admin/frais-paiement/{id}` (SUPER_ADMIN) : nouveau taux / plafond, audité, effet immédiat.

---

## 18. Mon espace (`/v1/me`)

| Fonction | Endpoint | Contenu |
|---|---|---|
| Résumé « Je cotise » | `GET /summary` | par tontine : membership, totaux, tours, tour en cours, cotisation due (A_PAYER / EN_ATTENTE / VALIDE), échéances à régulariser, gestionnaire, solde repris, moyens et numéros, montant à envoyer, retrait en cours, jackpots reçus |
| Mes jackpots | `GET /jackpots` | reçus (jackpot / distribution finale, avec moyen, frais, versé) + à venir (rang, tour et date estimés en ROTATION) |
| Fil d'activité | `GET /activite` | cotisations, jackpots, distributions, soldes repris ; `?mode=COTISE\|GERE`, `?tontineId=`, `?type=` (répétable), `?statut=` |
| Export du fil | `GET /activite/export` | CSV |
| File « À valider » | `GET /gestion/cotisations` + `POST /gestion/cotisations/valider` | voir §8 |
| Demandes d'adhésion | `GET /gestion/demandes`, `GET /demandes` | voir §7 |
| QR, mot de passe, sessions, préférences | voir §3 et §19 | |

---

## 19. QR codes

| Fonction | Endpoint | Détails |
|---|---|---|
| Mon QR | `GET /v1/me/qr` | jeton opaque stable `m_…` + url, sans téléphone |
| Régénérer | `POST /v1/me/qr/regenerer` | l'ancien → 404 |
| Résoudre un QR | `GET /v1/qr/{token}` | identité sans téléphone + `dansMesTontines` (membreId, statut, `aPayeCycleEnCours`) ; préfixe `t_` réservé aux invitations |

---

## 20. Notifications (in-app, WhatsApp, SMS)

### Notifications in-app (`/v1/notifications`)
- Liste paginée (lues + non lues), compteur de non-lues, marquer une / toutes comme lues.
- Liens précis : `tontineId`, `cycleId`, `cotisationId`, `membreId`, `demandeId`.
- Envoi non bloquant (jamais d'annulation de l'opération en cas d'échec).

### Les 33 types
| Domaine | Types |
|---|---|
| Cotisations | `COTISATION_SOUMISE`, `PAIEMENT_RECU`, `COTISATION_VALIDEE`, `COTISATION_REFUSEE`, `PAIEMENT_EN_RETARD`, `RAPPEL_COTISATION`, `COTISATIONS_MANQUANTES` |
| Tours / jackpots | `CYCLE_OUVERT`, `CYCLE_BIENTOT_CLOTURE`, `TOUR_PROCHE`, `JACKPOT_PRET`, `JACKPOT_DISTRIBUE`, `GAGNANTS_A_DESIGNER`, `COMPLEMENT_A_REMETTRE`, `REMISE_AUTO_IMPOSSIBLE`, `DISTRIBUTION_FINALE` |
| Priorités | `PRIORITE_JACKPOT_DEMANDEE`, `PRIORITE_JACKPOT_ACCORDEE`, `PRIORITE_JACKPOT_REFUSEE` |
| Membres / adhésion | `INVITATION_TONTINE`, `STATUT_MEMBRE`, `DEMANDE_ADHESION`, `ADHESION_REFUSEE` |
| Règles de la tontine | `ORDRE_BENEFICIAIRE_MODIFIE`, `REGLES_MODIFIEES`, `NUMERO_PAIEMENT_MODIFIE`, `TONTINE_PRETE_A_CLOTURER`, `TONTINE_CLOTUREE` |
| Épargne | `RETRAIT_DEMANDE`, `RETRAIT_ACCEPTE`, `RETRAIT_REFUSE`, `RETRAIT_REMIS`, `SOLDE_DEPART` |

### WhatsApp (OpenWA) — familles activables (`OPENWA_CATEGORIES`)
| Famille | Messages | Par défaut |
|---|---|---|
| `OTP` | inscription, mot de passe / PIN oublié, changement de numéro | ✅ |
| `INVITATION` | pré-inscrit ajouté à une tontine | ✅ |
| `JACKPOT` | gagnants, désignation, distribution finale, retraits, solde de départ | ✅ |
| `COTISATION` | déclaration, encaissement, validation, refus | ❌ |
| `RAPPEL` | rappels quotidiens et d'échéance | ❌ |

- Pas d'envoi WhatsApp de rappel entre 21 h et 8 h (reporté).

### SMS (LAfricaMobile)
OTP (simulé en dev) et invitation des membres pré-inscrits.

---

## 21. Tâches planifiées

(fuseau `Africa/Dakar`, pool de 4 fils)

| Tâche | Fréquence | Rôle |
|---|---|---|
| Rappel quotidien | 8 h | cotisations en attente (rotative), J-X et jours clés J-30/7/3/1 (événementielle), `CYCLE_BIENTOT_CLOTURE` (J-2), `TOUR_PROCHE` (J-3) |
| Rappels d'échéance | toutes les 5 min | veille 18 h, N h avant ; une fois par échéance / membre / canal (anti-doublon en base) ; `COTISATIONS_MANQUANTES` après l'échéance |
| Tours planifiés | toutes les 5 min | ouverture des tours à leur date, remise automatique à l'échéance |

---

## 22. Administration

### SUPER_ADMIN (`/v1/admin`)
| Fonction | Endpoint |
|---|---|
| Statistiques globales | `GET /dashboard` |
| Toutes les tontines | `GET /dashboard/tontines` (`?statut=`, `?q=`) |
| Tous les utilisateurs | `GET /dashboard/users` (`?accountStatus=`, `?role=`, `?q=`) |
| Détail utilisateur | `GET /dashboard/users/{id}` |
| Désactiver / réactiver | `POST /dashboard/users/{id}/disable` · `/enable` |
| Modifier les rôles | `PUT /dashboard/users/{id}/roles` |
| Toutes les cotisations | `GET /dashboard/contributions` (`?statut=`, `?tontineId=`) |
| Frais des opérateurs | `PUT /frais-paiement/{id}` |

### Gestionnaire (`GET /v1/admin/my-dashboard`)
- Agrégats : tontines gérées, total validé, membres, cotisations en attente / en retard, demandes, collecté et attendu des tours en cours.
- Par tontine : gagnants à désigner, demandes, priorités, retraits en attente, tours à remettre, tour en cours (collecté, en attente, attendu, `tousPayes`, échéance courante, membres ayant payé / en attente).

### Bootstrap
Création du premier SUPER_ADMIN au démarrage (`BOOTSTRAP_ENABLED`).

---

## 23. Public / configuration / listes de référence

| Fonction | Endpoint | Accès |
|---|---|---|
| Configuration de l'app | `GET /v1/public/config` | public : support WhatsApp / e-mail, version minimale (bloquante) et recommandée (bandeau), SemVer strict |
| Listes de référence | `GET /v1/code-list/type/{type}` | public |
| Gestion des listes | `GET /v1/code-list`, `/{id}`, `/admin/type/{type}`, `POST`, `PUT /{id}`, `DELETE /{id}` | SUPER_ADMIN ; suppression logique, valeurs système protégées (`CODE_LIST_SYSTEM_VALUE`) |
| Frais des opérateurs | `GET /v1/public/frais-paiement` (+ `/simulation`) | public |
| Aperçu d'invitation | `GET /v1/public/invitations/{code}` | public |
| Santé | `GET /actuator/health` | public |
| Documentation API | `/swagger-ui.html`, `/api-docs` | public |

---

## 24. Exports CSV

(séparateur `;`, BOM UTF-8)

| Export | Endpoint | Contenu |
|---|---|---|
| Cotisations d'une tontine | `GET /v1/tontines/{id}/cotisations/export` | colonnes historiques + échéance, ponctualité, payée le, rythme, origine ; filtres `cycleId`, `statut` |
| Retraits | `GET /v1/tontines/{id}/retraits/export` | + frais de transfert, versé |
| Mon fil d'activité | `GET /v1/me/activite/export` | mêmes filtres que le fil, 10 000 lignes max |

---

## 25. Qualité, tests et infrastructure

- **Tests unitaires** (Mockito + AssertJ) sur tous les services ; **tests d'intégration** Testcontainers (PostgreSQL 17 + Keycloak 26).
- **Seuil JaCoCo** : 90 % d'instructions / 80 % de branches sur les services et la sécurité.
- **CI GitHub** : tests unitaires + JaCoCo à chaque push ; publication Docker.
- **Formatage** Google Java Format ; **MapStruct** pour tout le mapping ; contrôleurs sans logique.
- **Flyway** : 52 migrations, schéma `dinthialma`.
- **Montants** en francs CFA entiers, partages exacts (aucun franc perdu).
- **Suppression logique** partout (`deletedAt`).
- **Docker local** : PostgreSQL (5434), Keycloak (8280), pgAdmin (5051), Dozzle (8889).

---

## 26. Reste à faire

| Élément | Statut |
|---|---|
| Consultation du journal d'audit (SUPER_ADMIN) | 🔲 les données sont enregistrées, pas d'endpoint de lecture |
| B42 lot 3 : règles de délai et de frais sur les retraits, export, activité | 🔲 |
| B41 lot 3 : import détaillé du cahier (membre × jour) ; reprise des rotatives | 🔲 |
| Option de remise `CAISSE` (dépend de B29) | 🔲 |
| B31 | ⏸ en attente de l'API LAfricaMobile |
| Notifications push (Web Push, clés VAPID) | ⏸ en suspens |
| ShedLock avant une 2ᵉ instance du serveur | 🔲 à prévoir |
