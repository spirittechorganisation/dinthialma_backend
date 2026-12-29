# Besoins backend pour le nouveau front (brief v2 « logique Wave »)

> Comparaison entre ce que demande `docs/BRIEF_ECRANS.md` et ce que décrit la spécification `api-docs.json` (OpenAPI du backend, 64 opérations), complétée par l'usage réel du front actuel.
> Chaque besoin indique : écrans concernés · ce qui existe · contournement possible côté front · proposition d'endpoint · priorité.
> Les endpoints proposés sont des **suggestions de contrat** à discuter avec l'équipe backend (noms et formes modifiables).

**Priorités**
- **P0 — bloquant** : sans lui, un écran du brief ne peut pas fonctionner correctement ou de façon fiable.
- **P1 — fortement conseillé** : faisable côté front en contournant, mais lent (beaucoup d'appels sur réseau faible), fragile ou incomplet.
- **P2 — v2 / confort** : fonctionnalité prévue plus tard ou amélioration.

---

## 0. Synthèse

| # | Besoin | Écrans | Priorité |
|---|---|---|---|
| B01 | Mon rôle et mon identifiant de membre dans chaque tontine | Accueil, Fiche Tontine, Payer, toutes | **P0** |
| B02 | Codes d'erreur stables (au lieu de textes à analyser) | Connexion, Code secret, Ajout membre, Payer | **P0** |
| B03 | Encodage UTF-8 correct des réponses (accents) | Toutes | **P0** |
| B04 | Résumé « Je cotise » toutes tontines (total, cotisations dues) | Accueil (bandeau, carte d'action), feuille Montants | **P0** |
| B05 | Résumé « Je gère » : collecté / attendu du tour en cours | Accueil (bandeau), feuille Collecte | **P0** |
| B06 | File « À valider » de toutes mes tontines gérées | À valider, Accueil (carte, badge) | **P0** |
| B07 | Filtre par statut sur les paiements d'une tontine | Fiche Tontine, Historique, À valider | **P0** |
| B08 | Mettre la documentation à jour sur ce que le front utilise déjà | — | **P0** |
| B09 | Fil d'activité agrégé (mes mouvements toutes tontines) | Accueil (fil), Historique | P1 |
| B10 | Mes jackpots : reçus + prochain tour estimé | Mes jackpots, feuille Montants | P1 |
| B11 | Recherche et filtres côté serveur sur les listes | Mes tontines, Membres, Utilisateurs, Historique | P1 |
| B12 | Droits de gestionnaire actifs juste après création d'une tontine | Créer une tontine | P1 (à tester) |
| B13 | Connexion automatique après inscription | Création de compte | P1 |
| B14 | Validation groupée de paiements | À valider (« Tout valider ») | P1 |
| B15 | Identifiant opaque pour le QR membre + résolution d'un QR | Carte QR, Scanner | P1 |
| B16 | Code d'invitation de tontine + aperçu public | Partager, Invitation, Scanner | P2 |
| B17 | Demandes d'adhésion (envoyer, accepter, refuser) | Invitation, À valider | P2 |
| B18 | Refuser un paiement déclaré | À valider, Reçu | P1 |
| B19 | Notifications : liens précis + notifications push | Alertes | P1 / P2 — liens précis **faits** ; push (P2) **gelé** (2026-12-19, FR11 gelé) |
| B20 | Appareils connectés (liste, déconnexion à distance) | Paramètres | P2 |
| B21 | Changer de mot de passe connecté (ancien + nouveau) | Paramètres | P2 |
| B22 | Préférences utilisateur synchronisées (favoris, mode, montant masqué) | Accueil, Mes tontines | P2 |
| B23 | Suppression d'une valeur de liste | Listes de valeurs | P2 — **fini** côté backend (V030) ; écran FR12 gelé |
| B24 | Export des paiements (CSV) | Historique | P2 — **fini** côté backend (cotisations, retraits, fil d'activité) ; écran FR13 gelé |
| B25 | Canal d'assistance (contact configurable) | Paramètres > Support | P2 |
| B26 | Rythme libre (« tous les 3 jours ») + jour et heure d'échéance + rappels avant échéance | Créer, Modifier, Réglages, Fiche, Tours | P1 |
| B27 | Amendes de retard (tontines rotatives), avec validation du gestionnaire | Réglages, À valider, Fiche, Payer, Mes tontines | P1 |
| B28 | Prêts sur la cagnotte (tontines événementielles) | Fiche, Demande de prêt, À valider, Distribution | P1 |
| B29 | Caisses de la tontine (commune, amendes, frais de prêt) et mouvements | Fiche (rubrique Caisse), Réglages | P1 (socle de B27/B28) — lot 1 caisse COMMUNE **fait** (V054, 2026-12-23) ; lots AMENDES et FRAIS_PRET **gelés** |
| B30 | Commission du gestionnaire enregistrée dans la création | Créer une tontine | P1 |
| B31 | Canaux de notification : in-app, push, WhatsApp (+ SMS pour les jackpots) | Toutes les alertes | P1 — **gelée** (2026-12-19, FR10 gelé) ; volet SMS fait le 2026-12-29 (API SMS d'Orange, aiguillage par type, §7.12) ; push et préférences restent gelés |
| B32 | Rythme du jackpot distinct du rythme de cotisation (N cotisations par tour, rotatives) | Créer, Modifier, Réglages, Fiche, Tours, Payer, Encaisser, À valider, Invitation, Accueil, Mes jackpots | P1 (après B26) |
| B33 | Cotisation séparée de la remise : retards régularisables, options de remise du jackpot, clôture de la tontine | Tours, Remise du jackpot, Payer, Encaisser, À valider, Réglages, Fiche | P1 (avec B32) |
| B34 | Tontine groupée : achat groupé d'un produit unique, remis à la fin (sans commission) | Créer, Fiche, Membres, Payer, Encaisser, À valider, Mon espace | P1 (après B33) |
| B35 | Plusieurs parts par membre (rotatives, groupées si configuré) : parts max par adhérent, personnes requises pour démarrer, retrait encadré par le gestionnaire | Créer, Réglages, Membres, Invitation, Payer, Encaisser, Mes jackpots | P1 (après B33) |
| S01 | Socle : ponctualité d'une cotisation (à temps / en retard / non déclarée), distincte du statut | Récap tour, Je cotise, Amendes | P1 (prérequis B26/B27) |
| S02 | Socle : montants en francs entiers, partages exacts (aucun franc perdu) | Clôture, Distribution, Caisses | P1 (prérequis B27/B28/B29) |
| B41 | Reprise d'une tontine déjà commencée (cahier papier) : soldes d'ouverture, puis import détaillé | Créer, Membres, Fiche, Historique | P1 — lot 1 **fait** (V048, dans `main`, à mettre en production) ; lot 2 **fait** (branche `feature/b41-lot2-affichage-reprise`, à mettre en production) ; lot 3 import détaillé **fait** (branche `feature/b41-lot3-import-cahier`, sans migration) |
| B42 | Retraits anticipés (épargne événementielle) : solde, retrait total ou partiel, distribution sur le solde | Fiche, Mon espace, À valider, Distribution | P1 — lot 1 **fait** (V044, dans `main`, à mettre en production) ; lot 2 demande du membre **fait** (V049, branche `feature/b41-lot2-affichage-reprise`, à mettre en production) ; lot 3 délai, activité, export **à faire** (frais : voir B56) ; lot 3 (règle de délai, activité) **gelé** (2026-12-19) |
| B43 | Correctif : distribution finale de toutes les cotisations validées, quel que soit le statut du membre | Clôture, Distribution, Mes jackpots | **P0 — fait** (2026-11-21, à mettre en production) |
| B44 | Correctif : aucune nouvelle cotisation pour un membre SORTI ou SUSPENDU (`MEMBRE_INACTIF`) | Payer, Encaisser | **P0 — fait** (2026-11-21, à mettre en production) |
| B45 | Correctif : garde-fou de date à la clôture d'un tour (`TOUR_NON_COMMENCE`, `CLOTURE_FINALE_PREMATUREE`) | Tours, Remise du jackpot, Clôture | **P0 — fait** (2026-11-21, à mettre en production) |
| B46 | Correctif : date de début passée refusée à la création, la modification et l'activation (`DATE_DEBUT_PASSEE`) | Créer, Modifier, Activer | **P0 — fait** (2026-11-21, à mettre en production) |
| B47 | Pas de paiement sur un sous-cycle événementiel pas encore commencé | Payer, Encaisser | P1 — fait (2026-11-21, branche `fix/b43-b46-distribution-cloture`) |
| B48 | Récapitulatifs cohérents avec la distribution : membres SORTI qui ont cotisé | Récap tour, Total par membre | P1 — fait (2026-11-21, branche `feature/b48-recap-inclure-sortis`) |
| B49 | Saisie groupée des encaissements : une ligne par membre, un seul envoi (suite de FR23, épargne journalière) | Encaisser | **à faire** (priorité à confirmer) |
| B50 | Mise à jour du `CLAUDE.md` du backend : codes d'erreur ajoutés depuis B43, règles B43 à B48, `?inclureSortis` (déjà dans Swagger, absent de `CLAUDE.md`) | — (documentation) | P1 — **fait** (2026-12-19, branche `docs/b50-claude-md`) |
| B51 | Répartition finale relisible (FR23) : `GET /distribution`, dans le cycle et la clôture forcée | Distribution, Fiche, Clôture | P1 — **fait** (2026-11-23, dans `main`, à mettre en production) |
| B52 | Note dans le fil d'activité (amélioration de confort) | Historique, Accueil (fil) | P2 — **gelée** (2026-12-19) |
| B53 | Session longue par appareil de confiance (jeton hors ligne, PIN par appareil) | Connexion, Code secret, Paramètres | P1 — **fait** (V046, dans `main`, à mettre en production) |
| B54 | Petites suites de FR29 : champ `montant` dans la notification `RETRAIT_REMIS`, `soldeLe` dans `recap/{cycleId}` | Alertes, Récap tour | P2 — **gelée** (2026-12-19) ; peut partir avec B55 (0,25 j, voir 7.5) |
| B55 | Renvoyer les jetons de la nouvelle session hors ligne dans la réponse de `POST /v1/auth/pin/setup` | Code secret | P2 — **fait** le 2026-12-19 (sans migration, branche `feature/b55-jetons-pin-setup`) : avec `confiance` = true, `access_token`, `refresh_token`, `expires_in`, `refresh_expires_in`, `token_type`, `session_state`, `scope` (noms de `/login-pin`) ; absents sinon |
| B57 | Moyens de paiement des cotisations et de réception du jackpot, choisis par le gestionnaire ; frais des opérateurs | Créer, Payer, Encaisser, Remise, Réglages | P1 — lots 1, 2 et 3 **faits** (V050, V051, V052, branche `feature/b57-moyens-paiement`, à mettre en production) (voir 7.6) |
| B58 | Retours du front pour FR39 : moyens de paiement dans `/me/summary`, simulation publique des frais, somme versée dans `/me/jackpots`, schémas OpenAPI dédoublonnés | Payer, Je cotise, Mes jackpots, assistant de création | P1 — **fait** le 2026-12-12 (sans migration, branche `feature/b57-moyens-paiement`, à mettre en production) (voir 7.7) |
| B59 | Audit P0 de fiabilité (cotisation, jackpot, retraits, WhatsApp, journaux) : diagnostic `Docs/diagnostic/2026-12-audit-p0-fiabilite.md` | — (backend) | R1–R4 **faits** (branche `fix/b59-r1-r4-fiabilite`, voir 7.8), R7b fait (branche `fix/rappels-reservation-doublon`), R8–R10 **faits** (branche `fix/b59-r8-r10-fiabilite`, voir 7.9), tous sans migration ; R5–R7 (envoi après commit, journal des envois, rappels retentés) **faits** (2026-12-20, branche `fix/b59-r5-r7-envois`, V053, voir 7.10) ; R11–R12 **faits** (2026-12-20, branche `fix/b59-r11-r12`, sans migration, voir 7.11) — B59 terminé |
| B56 | Règles d'abandon déclarées à la création : remboursement à la clôture ou immédiat, commission de retrait, tour de remboursement en rotative | Créer, Réglages, Membres, Retraits, Clôture | P1 — **spécifié** (2026-11-28, voir 7.4) ; `regleRetrait` figée hors BROUILLON **faite** (branche `feature/b41-lot2-affichage-reprise`) ; lots 1 et 2 **à faire** |

---

## 1. Fondations (P0)

### B01 — Mon rôle et mon identifiant de membre dans chaque tontine
- **Écrans** : Accueil (bascule Je cotise / Je gère, filtre), Fiche Tontine (vue gestionnaire ou membre), Payer, Mes jackpots.
- **Existant** : `TontineResponse` contient `creePar` mais **ni mon rôle ni mon `membreId`**. `GET /v1/tontines` renvoie, pour un non-super-admin, « les tontines créées + celles où il cotise », sans dire laquelle est laquelle.
- **Contournement actuel** : le front compare le téléphone de `creePar` avec celui du jeton, et retrouve son `membreId` en parcourant la liste des membres, en retirant l'indicatif « 221 » pour comparer. Fragile (formats différents, changement de numéro) et coûteux (1 appel de liste de membres par tontine).
- **Proposition** : ajouter à `TontineResponse` (dans la liste **et** dans le détail) :
  ```json
  "monRole": "GESTIONNAIRE" | "MEMBRE" | "GESTIONNAIRE_ET_MEMBRE" | "LECTURE",
  "monMembreId": "uuid | null",
  "monStatutMembre": "ACTIF | SUSPENDU | SORTI | null"
  ```
  et un filtre `GET /v1/tontines?role=GERE|COTISE`.

### B02 — Codes d'erreur stables
- **Écrans** : Connexion, Déverrouillage, Code SMS, Ajouter un membre, Payer.
- **Existant** : le front lit le **texte** du message d'erreur pour décider quoi faire : « pré-inscrit / gestionnaire / pas encore inscrit » (connexion 403), « session », « expiré », « simple » (code secret), « position / ordre » (ajout membre, 409). Toute reformulation côté backend casse le front.
- **Proposition** : un champ `code` dans `CustomResponse` en cas d'erreur, par exemple :
  | Code | Cas |
  |---|---|
  | `ACCOUNT_PRE_ENROLLED` | Connexion d'un compte créé par un gestionnaire |
  | `INVALID_CREDENTIALS` | Mauvais identifiants |
  | `PIN_INVALID`, `PIN_EXPIRED`, `PIN_TOO_SIMPLE`, `PIN_LOCKED` (+ `retryAfterSeconds`) | Code secret |
  | `PIN_SESSION_EXPIRED` | Session du code secret expirée → connexion complète |
  | `OTP_INVALID`, `OTP_EXPIRED`, `OTP_RATE_LIMITED` | Codes SMS |
  | `PHONE_ALREADY_USED` | Inscription / changement de numéro |
  | `MEMBER_ALREADY_IN_TONTINE`, `JACKPOT_POSITION_TAKEN`, `TONTINE_FULL` | Ajout d'un membre |
  | `COTISATION_ALREADY_EXISTS` | 2ᵉ déclaration sur le même tour (409 actuel) |
  | `NO_CYCLE_IN_PROGRESS`, `AMOUNT_BELOW_MINIMUM` | Payer / Encaisser |
  | `CYCLE_ALREADY_IN_PROGRESS` | Démarrer un tour |

### B03 — Encodage UTF-8 des réponses
- **Existant** : le front contient un correcteur qui répare les noms accentués mal encodés (« AÃ¯cha » → « Aïcha ») dans **toutes** les réponses : le texte est lu en Latin-1 quelque part entre la base et l'API.
- **Proposition** : corriger l'encodage côté backend / base de données (connexion JDBC, collation, en-tête `Content-Type: application/json; charset=UTF-8`) et nettoyer les données existantes. Le correcteur front pourra alors être retiré.

### B04 — Résumé « Je cotise » toutes tontines
- **Écrans** : Accueil (bandeau « TOTAL COTISÉ », carte d'action « À payer 5.000F · Famille »), feuille « Mes montants par tontine ».
- **Existant** : rien d'agrégé. Il faut, pour chaque tontine : `GET /tontines/{id}/cycles` (trouver le tour en cours) + `GET /tontines/{id}/cotisations` (mes paiements) puis additionner côté front → **2 appels × nombre de tontines** à chaque ouverture de l'app, sur réseau faible.
- **Proposition** : `GET /v1/me/summary` (ou `/v1/me/cotisant`) :
  ```json
  {
    "totalCotiseValide": 85000,
    "totalEnAttente": 5000,
    "totalJackpotsRecus": 57000,
    "tontines": [{
      "tontineId": "…", "nom": "Famille", "tontineType": "ROTATIVE",
      "monMembreId": "…", "totalCotiseValide": 20000,
      "toursPayes": 4, "toursTotal": 12,
      "cycleEnCours": { "cycleId": "…", "numeroCycle": 5, "dateFin": "2026-11-30" },
      "cotisationDue": { "montant": 5000, "montantLibre": false, "montantMinimum": null,
                         "dateLimite": "2026-11-30", "statut": "A_PAYER | EN_ATTENTE | VALIDE" },
      "gestionnaire": { "firstName": "Moussa", "lastName": "Diop", "phone": "+22177…" }
    }]
  }
  ```

### B05 — Résumé « Je gère » : collecté et attendu du tour en cours
- **Écrans** : Accueil mode Je gère (bandeau « COLLECTÉ CE TOUR », carte « 4 n'ont pas payé »), feuille « Collecte par tontine ».
- **Existant** : `GET /v1/admin/my-dashboard` donne par tontine `cotisationsEnAttente`, `cotisationsEnRetard`, `montantTotalValide` (toutes périodes) et `cycleEnCours` — mais **pas** le montant collecté sur le tour en cours, le montant attendu, ni le nombre de membres ayant payé.
- **Proposition** : enrichir `TontineStats` (et la racine de `MyDashboardResponse` pour les totaux) :
  ```json
  "cycleEnCours": { …existant…, "montantCollecte": 40000, "montantAttendu": 60000,
                    "membresAyantPaye": 8, "membresActifs": 12 },
  "tontineType": "ROTATIVE", "montant": 5000, "dateEcheance": null,
  "gagnantsADesigner": false
  ```
  Racine : `totalCollecteToursEnCours`, `totalAttenduToursEnCours`, `totalCotisationsEnAttente`, `totalCotisationsEnRetard`.

### B06 — File « À valider » de toutes mes tontines gérées
- **Écrans** : À valider, badge de la case « À valider », carte d'action « 3 paiements à valider ».
- **Existant** : `GET /v1/admin/dashboard/contributions?statut=` existe mais est **réservé au super-admin**. Pour un gestionnaire, il faut appeler `GET /tontines/{id}/cotisations` pour chaque tontine puis filtrer « EN_ATTENTE » côté front (voir B07).
- **Proposition** : `GET /v1/me/gestion/cotisations?statut=EN_ATTENTE&tontineId=&page&size` → paiements de **toutes les tontines que je gère**, chacun avec `tontineId` + `tontineNom`. Même forme que `CotisationResponse`.

### B07 — Filtre par statut sur les paiements d'une tontine
- **Écrans** : Fiche Tontine (pastilles de statut), Historique, À valider.
- **Existant** : `GET /tontines/{tontineId}/cotisations` accepte `cycleId` et `membreId`, **pas `statut`**. Le front filtre donc la page en cours seulement → résultats incomplets dès qu'il y a plus de 20 paiements.
- **Proposition** : paramètre `statut` (multi-valeurs : `statut=EN_ATTENTE&statut=EN_RETARD`) et `q` (nom du membre ou référence).

### B08 — Documentation à aligner avec ce que le front utilise déjà
Des champs ou paramètres sont utilisés par le front mais **absents de `api-docs.json`**. Soit ils existent et la doc est en retard, soit le front se trompe. À vérifier un par un :
| Élément | Utilisé par le front | Dans la doc |
|---|---|---|
| `MyDashboardResponse` : `montantTotalValide`, `totalMembres`, `totalCotisationsEnAttente`, `totalCotisationsEnRetard` | Accueil gestionnaire | ❌ (seulement `nombreTontinesGerees`, `tontines`) |
| `TontineStats` : `tontineType`, `montant`, `dateEcheance`, `nombreMembresCotise` | Accueil gestionnaire | ❌ |
| `GET /admin/dashboard/users?accountStatus=ACTIVE\|PRE_ENROLLED` | Utilisateurs | ❌ (seulement pagination) |
| `AdminUserResponse.accountStatus` | Utilisateurs | ❌ |
| `MembreResponse.dateJackpot` (ou équivalent « a reçu ») | Membres | ❌ |
| Réponse de `POST /auth/register/complete` (`role`) | Inscription | ❌ (schéma non décrit) |
| Réponse de `POST /auth/login` (`access_token`, `refresh_token`, `pin_configured`) | Connexion | ❌ (schéma non décrit) |
| `NotificationResponse` (`type`, `tontineId`, `read`, `title`, `body`) | Alertes | ❌ (schéma non décrit) |
| `POST /tontines/{id}/cycles` : la description parle d'un `beneficiaireId`, absent de `OpenCycleRequest` | Démarrer un tour | ⚠️ incohérence |

---

## 2. Performance et fiabilité (P1)

### B09 — Fil d'activité agrégé
- **Écrans** : Accueil (fil), Historique.
- **Existant** : aucun flux transverse ; il faudrait fusionner les cotisations et les jackpots de chaque tontine côté front.
- **Proposition** : `GET /v1/me/activite?mode=COTISE|GERE&tontineId=&type=&statut=&page&size` → lignes normalisées :
  ```json
  { "id": "…", "type": "COTISATION_DECLAREE | COTISATION_VALIDEE | COTISATION_ENCAISSEE | COTISATION_EN_RETARD | JACKPOT_RECU | TOUR_CLOTURE | MEMBRE_AJOUTE",
    "date": "…", "montant": 5000, "sens": "EPARGNE | GAIN", "statut": "EN_ATTENTE | VALIDE | EN_RETARD",
    "tontineId": "…", "tontineNom": "Famille", "cycleId": "…", "cotisationId": "…", "libelle": "Cotisation Famille" }
  ```

### B10 — Mes jackpots : reçus + prochain tour estimé
- **Écrans** : Mes jackpots, Fiche Tontine (« Mon tour »), bandeau d'info « Votre prochain tour : décembre ».
- **Existant** : `GET /tontines/{id}/cycles/beneficiaires` par tontine (historique) ; `ordreJackpot` du membre. **Aucune date estimée** de mon prochain tour, ni « prochain gagnant » du tour en cours hors `cycleEnCours.beneficiaireNom` (dashboard gestionnaire seulement).
- **Proposition** : `GET /v1/me/jackpots` :
  ```json
  { "totalRecu": 57000,
    "recus": [{ "tontineId": "…", "tontineNom": "Amis", "numeroCycle": 3, "dateRemise": "…", "montantRecu": 57000 }],
    "aVenir": [{ "tontineId": "…", "tontineNom": "Famille", "position": 7, "numeroCycleEstime": 7,
                 "dateEstimee": "2026-12-01", "montantEstime": 60000, "modeAttribution": "ORDRE | TIRAGE | CHOIX" }] }
  ```
  `dateEstimee` = null si l'ordre est tiré au sort ou choisi. Ajouter aussi `prochainBeneficiaire` (nom) dans `CycleResponse` quand il est connu.

### B11 — Recherche et filtres côté serveur
Aujourd'hui les recherches se font sur la page affichée uniquement.
| Liste | Paramètres à ajouter |
|---|---|
| `GET /v1/tontines` | `q` (nom), `statut`, `role` (B01) |
| `GET /v1/tontines/{id}/membres` | `q` (nom, téléphone), `statut`, `aPayeCycleId` (membres ayant / n'ayant pas payé un tour) |
| `GET /v1/admin/dashboard/users` | `q` (nom, téléphone, email), `role`, `accountStatus` (B08) |
| `GET /v1/admin/dashboard/tontines` | `q` |
| `GET /v1/tontines/{id}/cotisations` | `statut`, `q` (B07) |

Le filtre `aPayeCycleId=false` alimente directement l'écran **Encaisser** (« membres pas encore payés en tête ») et la liste **Pas encore payé** de l'écran **Tour**.

### B12 — Droits de gestionnaire juste après la création d'une tontine
- **Écran** : Créer une tontine → passage immédiat en mode « Je gère ».
- **Existant** : `POST /v1/tontines` attribue le rôle `DINTHIALMA_ADMIN`, mais le jeton en cours ne le contient pas ; le front affiche « Reconnectez-vous ».
- **Piste** : appeler `POST /v1/auth/refresh` juste après la création ; si Keycloak renvoie un jeton avec le nouveau rôle, **aucun développement backend** n'est nécessaire. **À tester.** Sinon, renvoyer de nouveaux jetons dans la réponse de création. Avec B01 (`monRole` par tontine), le front n'a d'ailleurs plus besoin du rôle global pour afficher la vue gestionnaire.

### B13 — Connexion automatique après inscription
- **Écran** : Création de compte → Code secret → Accueil, sans repasser par la connexion.
- **Existant** : `POST /auth/register/complete` ne renvoie pas de jetons (d'après l'usage du front) ; l'utilisateur doit se reconnecter.
- **Proposition** : renvoyer `access_token`, `refresh_token`, `pin_configured: false` dans la réponse (paramètres `clientType`, `deviceInfo` dans la requête).

### B14 — Validation groupée
- **Écran** : À valider (« Tout valider (6) »).
- **Existant** : un `PUT …/valider` par paiement.
- **Proposition** : `POST /v1/me/gestion/cotisations/valider` avec `{ "cotisationIds": [...] }` → résultat par identifiant (`VALIDE` / erreur), pour ne pas perdre toute la série en cas d'échec partiel.

### B15 — QR membre : identifiant opaque + résolution
- **Écrans** : Carte QR (mode Je cotise), Scanner.
- **Existant** : `GET /v1/users/search?phone=` permet de retrouver quelqu'un par numéro. Mettre le **numéro en clair** dans le QR fonctionne mais expose le numéro à quiconque photographie l'écran.
- **Proposition** :
  - `GET /v1/me/qr` → `{ "qrToken": "m_8fK2…", "url": "https://<domaine>/q/m_8fK2…" }` (jeton stable, révocable).
  - `GET /v1/qr/{token}` (authentifié) → `{ "type": "MEMBRE", "user": { "id", "firstName", "lastName", "accountStatus" }, "dansMesTontines": [{ "tontineId", "membreId", "aPayeCycleEnCours": false }] }` ; pour un QR tontine (B16) : `{ "type": "TONTINE", "code": "…" }`.

### B18 — Refuser un paiement déclaré
- **Écrans** : À valider, Reçu.
- **Existant** : statuts `EN_ATTENTE / VALIDE / EN_RETARD` uniquement ; un paiement déclaré par erreur ne peut qu'être modifié. Comme le backend n'accepte qu'**une cotisation par membre et par tour** (409), un paiement erroné bloque le membre.
- **Proposition** : `PUT /v1/tontines/{id}/cotisations/{cotisationId}/refuser` avec `{ "motif": "Transfert non reçu" }` → nouveau statut `REFUSE`, notification au membre, et le membre peut déclarer à nouveau.

### B19 — Notifications (P1 : liens ; P2 : push)
- **P1** : ajouter à chaque notification `cycleId`, `cotisationId`, `membreId` quand ils existent, pour ouvrir l'écran exact (reçu, tour, fiche membre) au lieu de la seule tontine. Documenter `NotificationResponse` (B08).
- **P2** : notifications push Web : `POST /v1/me/push-subscriptions` (abonnement Web Push), `DELETE /v1/me/push-subscriptions/{id}`, envoi côté serveur pour les rappels de cotisation, validations et jackpots.

---

## 3. Fonctionnalités v2 (P2)

### B16 — Code d'invitation de tontine + aperçu public
- **Écrans** : Partager (invitation tontine), Invitation, Scanner.
- **Proposition** :
  - `POST /v1/tontines/{id}/invitation` (gestionnaire) → `{ "code": "FAM-7Q2K", "url": "https://<domaine>/q/t/FAM-7Q2K", "expireLe": null }` ; `DELETE` pour révoquer / régénérer.
  - `GET /v1/public/invitations/{code}` (**sans authentification**) → `{ "nom", "tontineType", "montant", "frequence", "montantLibre", "nomEvenement", "dateEcheance", "placesRestantes", "gestionnairePrenom" }` — aucune donnée personnelle des membres.
- **Repli v1 sans backend** : page d'invitation + bouton WhatsApp vers le gestionnaire.

### B17 — Demandes d'adhésion
- **Écrans** : Invitation (« Demander à rejoindre »), À valider (section « Demandes »).
- **Proposition** :
  - `POST /v1/invitations/{code}/demandes` (authentifié) → crée une demande `EN_ATTENTE`, notifie le gestionnaire (nouveau type `DEMANDE_ADHESION`).
  - `GET /v1/me/gestion/demandes?statut=EN_ATTENTE` ; `PUT /v1/tontines/{id}/demandes/{demandeId}/accepter` (avec `ordreJackpot` facultatif) ; `PUT …/refuser`.
  - Remplace aussi la fonctionnalité inachevée « Rejoindre avec un code ».

### B20 — Appareils connectés
- `GET /v1/me/sessions` → `[{ "id", "clientType", "deviceInfo", "derniereActivite", "courante": true }]` ; `DELETE /v1/me/sessions/{id}` (déconnexion à distance).

### B21 — Changer de mot de passe connecté
- `POST /v1/me/password` `{ "ancienMotDePasse", "nouveauMotDePasse" }`. Aujourd'hui on passe par le flux « mot de passe oublié » (SMS), acceptable mais plus long.

### B22 — Préférences utilisateur synchronisées
- `GET/PUT /v1/me/preferences` → `{ "tontinesFavorites": [...], "dernierMode": "COTISE|GERE", "masquerMontant": true, "dernierMoyenPaiement": "WAVE" }`. Sans cela, ces réglages restent propres à chaque appareil (acceptable en v1).
- **Ajout (2026-11-12)** : champ facultatif `"derniereTontineGeree": "uuid | null"` — dernière tontine choisie dans l'espace Gestionnaire de l'accueil (l'accueil gestionnaire a toujours une tontine sélectionnée, dont il affiche le QR d'invitation).
  - accepté en `PUT` et renvoyé en `GET` ; absent ou null = aucune ;
  - **contrôle** : si l'identifiant ne correspond pas à une tontine dont l'utilisateur est gestionnaire, le serveur l'enregistre à null (ou renvoie null en lecture) plutôt que de refuser tout l'objet ;
  - le `PUT` remplace l'objet complet : tant que ce champ n'est pas accepté, le front le garde seulement sur l'appareil (il ne l'envoie pas, pour ne pas faire échouer la sauvegarde des autres préférences).
  - ✅ **Livré** (branche `feature/socles-ponctualite-montants`) : gestionnaire = créateur de la tontine, tontine non supprimée.

### B23 — Supprimer une valeur de liste
- `DELETE /v1/code-list/{id}` (refusé pour les valeurs système). Annoncé dans la documentation projet, absent de l'API.

### B24 — Export des paiements
- `GET /v1/me/activite/export?format=csv&…` et `GET /v1/tontines/{id}/cotisations/export?format=csv&cycleId=` (gestionnaire).

### B25 — Canal d'assistance
- `GET /v1/public/config` → `{ "supportWhatsapp": "+221…", "supportEmail": "…", "versionMinimaleApp": "…" }` (permet aussi de forcer une mise à jour).

---

## 4. Ce qui existe déjà et suffit (pour mémoire)

Aucun développement backend nécessaire pour : inscription / connexion / code secret / mot de passe oublié par SMS ; changement de numéro ; profil ; création, modification et suppression d'un brouillon, activation, suspension ; ajout (avec pré-inscription + SMS), suspension, retrait de membres ; ouverture, clôture de tours, désignation et tirage des gagnants, répartition finale ; déclaration, encaissement, validation, modification d'un paiement ; récapitulatif par tour et total par membre ; commissions (création, modification, suppression) ; notifications (liste, compteur, lu, tout lu) ; console plateforme (tableau de bord, utilisateurs, rôles, activation, tontines, paiements, listes de valeurs en création / modification) ; invitation à l'app par lien (aucune API) ; QR membre en v1 avec le numéro de téléphone (si on accepte de l'exposer).

---

## 5. Ordre de livraison suggéré

1. **Sprint 1 (P0)** : B01, B02, B03, B07, B08 — corrections et ajouts de champs/paramètres sur des endpoints existants.
2. **Sprint 2 (P0)** : B04, B05, B06 — les 3 agrégats qui alimentent l'accueil.
3. **Sprint 3 (P1)** : B09, B10, B11, B13, B14, B18, B19 (liens) ; tester B12 ; B15.
4. **Plus tard (P2)** : B16 + B17 (invitations), B19 (push), B20 à B25.
5. **Lot « réalité des tontines » (B26 à B31)**, dans cet ordre de dépendance :
   0. S01 et S02 (socles, voir 6.1) : ponctualité et montants entiers, **avant tout le reste** ;
   1. B30 (petit, indépendant) et B31 (canaux, utilisé par tous les suivants) ;
   2. B26 (rythme + échéance) : **prérequis de B27** (l'amende se déclenche à l'échéance) ;
   3. B29 (caisses) : **prérequis de B27 et B28** (destination des amendes et des frais de prêt) ;
   4. B27 (amendes) ;
   5. B28 (prêts).
6. **Ajouts du 2026-11-13** : B32 (N cotisations par tour) puis B33 (cotisation séparée de la remise, retards régularisables, options de remise, clôture de la tontine), **après B26 et avant B29/B27** : B27 compte une amende par échéance manquée (B32), B29 reçoit les régularisations en option D (B33). Puis B34 (tontine groupée), qui réutilise B26, B32 et B33, B35 (plusieurs parts par membre) passe **avant** B34, qui en a besoin pour les parts en groupée.
7. **Ajouts du 2026-11-21** (diagnostic d'une épargne journalière déjà commencée, voir section 7) : B43 à B46 (correctifs P0) **faits le 2026-11-21, à mettre en production avant la mise en service du 24-25/11** ; puis B47 (petit, indépendant) ; B48 dès qu'il est décidé ; B42 lot 1 (retraits saisis par le gestionnaire) et B41 lot 1 (soldes d’ouverture ; le lot 0 est couvert par B46) pour servir ce client sans contournement ; B42 se branche ensuite sur B29 (un retrait = un mouvement sortant de la caisse commune).

---

## 6. Lot « réalité des tontines » (B26 à B31)

> Décisions prises avec le porteur du projet le 2026-11-12 :
> - les **prêts** concernent uniquement les tontines **événementielles** pour l'instant ; pas de garant pour l'instant ;
> - un prêt n'est visible que par **le gestionnaire et l'emprunteur** ; les autres membres voient seulement les **totaux** ;
> - les **amendes** concernent les tontines **rotatives** ; **une seule amende par tour manqué** ; application **avec validation du gestionnaire** ;
> - l'argent des amendes et des frais de prêt va, **au choix du gestionnaire**, dans la **caisse commune** ou dans une **caisse dédiée** (caisse amendes / caisse frais de prêt) ;
> - canaux : **in-app, push et WhatsApp** ; **pas de SMS**, sauf pour annoncer la **réception d'un jackpot** ou d'une distribution (à confirmer, voir B31).
>
> Règles communes à tout le lot :
> - **montants en francs CFA entiers** (pas de décimales), arrondis au franc le plus proche ;
> - **fuseau horaire** : `Africa/Dakar` (UTC+0, sans heure d'été) pour toutes les échéances, rappels et détections ;
> - **droits** : seul le **gestionnaire de la tontine** (son créateur) configure, valide, accorde, annule ; le super-admin lit tout ; un membre ne voit que ce qui le concerne + les totaux ;
> - **traçabilité** : chaque action enregistre son auteur et sa date ; rien n'est supprimé physiquement (annulation = statut + motif) ;
> - **règles connues avant d'adhérer** : les règles (rythme, échéance, amendes, prêts) sont renvoyées dans l'aperçu d'invitation (B16) et dans `TontineResponse` ;
> - **changement de règles en cours de tontine** : il ne s'applique qu'aux tours **pas encore commencés** ; chaque élément (amende, prêt) garde une **copie de la règle** en vigueur au moment où il est créé ; les membres reçoivent une notification `REGLES_MODIFIEES` ;
> - **codes d'erreur** stables au format B02 (listés dans chaque besoin).

### 6.1 Socles décidés le 2026-11-12 (sans rien casser)

Principe : **ajouter, jamais modifier**. Aucun champ, statut ni code n'est renommé ou retiré ; aucune
donnée passée n'est recalculée.

#### S01 — Ponctualité d'une cotisation (distincte du statut)
- **Constat** : `statut = EN_RETARD` signifie aujourd'hui « **non validée à la clôture du tour** »
  (clôture : jackpot calculé sur les VALIDE, puis EN_ATTENTE → EN_RETARD). Ce sens est utilisé par la
  validation, le refus, la correction, les tableaux de bord, le fil d'activité et les filtres. Il est
  **conservé tel quel**.
- **Ajout** : `ponctualite` = `A_TEMPS` | `EN_RETARD` | `NON_DECLAREE`, calculée et non stockée :
  `datePaiement` (si renseignée, sinon date de déclaration `createdAt`) comparée à l'échéance du tour
  (`echeanceAt` de B26 ; en attendant : `dateFin` à 23h59, fuseau `Africa/Dakar`) + délai de tolérance
  (B27). Une déclaration refusée ne compte pas (la redéclaration crée une nouvelle ligne datée).
- **Base** : une seule colonne `cotisations.date_paiement` (facultative), renseignée lors d'un
  encaissement par le gestionnaire (`POST /cotisations/admin`, champ `datePaiement` : ≤ maintenant).
- **API** (champs ajoutés uniquement) : `ponctualite` dans `CotisationResponse`, dans le récapitulatif
  par tour (`recap/{cycleId}`, `NON_DECLAREE` si aucune cotisation) et dans `cotisationDue` de
  `/v1/me/summary`.
- **Notification** `PAIEMENT_EN_RETARD` : type inchangé ; texte corrigé quand le paiement avait été
  déclaré à temps (« déclaré à temps, non validé avant la clôture » au lieu de « n'a pas cotisé »).
- **Front** : afficher `statut = EN_RETARD` comme « non validée à la clôture » et `ponctualite`
  comme « à temps / en retard ».
- **Estimation** : 1,5 j.

#### S02 — Montants en francs entiers et partages exacts
- **Constat** : calculs à 2 décimales ; un net de 1 000 F partagé entre 3 gagnants donne
  333,33 × 3 = 999,99 F (un centime perdu) ; même défaut sur la répartition au prorata de la
  distribution événementielle. Bloquant pour le contrôle de cohérence des caisses (B29).
- **Ajout** : utilitaire unique `Montants` : `arrondir` (franc le plus proche), `repartir(total, n)`
  (somme exacte, le reste aux premiers dans l'ordre de désignation : 1 000 / 3 → 334 + 333 + 333),
  `repartirAuProrata(total, poids)` (somme exacte, plus forts restes).
- **Application** : commission arrondie au franc, net = jackpot − commission, partage du jackpot,
  distribution finale ; **uniquement pour les tours clôturés après la mise en production**. Pas de
  migration de schéma (colonnes `scale 2` conservées, valeurs entières `1600.00`).
- **Saisies** : les nouveaux endpoints (amendes, prêts, caisses) refusent les décimales ; les
  endpoints existants (cotisation, commission) continuent de les accepter (compatibilité).
- **Effet visible** : au plus 1 F d'écart par bénéficiaire, totaux exacts.
- **Estimation** : 1,5 j.

### 6.2 Estimations et impacts (revue backend du 2026-11-12)

Estimations pour un développeur, tests unitaires et d'intégration compris (seuil JaCoCo), doc à jour.

| Besoin | Estimation | Ce qui pèse |
|---|---|---|
| S01 + S02 | 3 j | voir 6.1 |
| B30 | 0,5 j | réutilise la création de commission dans la même transaction |
| B26 | 6 à 8 j | modèle de rythme, migration, génération des tours, simulation, `echeanceAt`, traitement planifié fin (toutes les 5–15 min, anti-doublon, verrou multi-instance), fuseau `Africa/Dakar` (JVM, Jackson, `@Scheduled(zone)`) |
| B29 | 6 à 8 j | journal de mouvements branché sur cotisations, jackpots, distributions, commissions ; reprise de l'historique ; test de cohérence |
| B27 | 7 à 9 j | détection planifiée, ~12 endpoints, lots, paiement, déduction au jackpot (à la clôture **et** à `PATCH /beneficiaire`, nouvel endpoint de prévisualisation), résumés B04/B05/B09 |
| B28 | 9 à 12 j | éligibilité, 8 statuts, remboursements au prorata, distribution finale (colonnes ajoutées à `distributions_evenementielles`, découpage préalable de `computeFinalDistribution`) |
| B31 | 5 à 7 j + 3 à 4 j (push, B19) + 2 à 4 j (WhatsApp Business) | aiguillage, préférences, heures calmes, regroupement, journal d'envoi |
| **Total** | **≈ 43 à 58 j (9 à 12 semaines)** | |

Points d'attention :
- **WhatsApp** : le backend utilise aujourd'hui **OpenWA** (API non officielle, texte libre). Les modèles
  approuvés par Meta supposent **WhatsApp Business** : changement de fournisseur, vérification
  d'entreprise et approbation des modèles (1 à 3 semaines de délai externe), envoi payant. **Lancer la
  démarche Meta dès maintenant**, en parallèle.
- **Push** : dépend de B19 (abonnements Web Push, clés VAPID par environnement), en stand-by.
- **`REGLES_MODIFIEES`** : nouveau type générique (rythme, amendes, prêts) ; `ORDRE_BENEFICIAIRE_MODIFIE`
  (déjà livré) est conservé.
- **Caisses (B29)** : la reprise de l'historique est exacte pour les rotatives ; pour les événementielles
  clôturées **avant V034**, les parts par membre n'ont pas été enregistrées.
- **`frequence` (B26)** : nouvelle valeur `PERSONNALISEE` ; `calculateEndDate` et les rappels
  événementiels passent au rythme.
- **Migrations** : à partir de **V038**.

### B26 — Rythme libre, jour et heure d'échéance, rappels avant échéance
- **Écrans** : Créer une tontine (étape « rythme »), Modifier, Réglages, Fiche Tontine, Tours, Invitation.
- **Existant** : `frequence` n'accepte que 5 codes (`JOURNALIERE`, `HEBDOMADAIRE`, `BIMENSUEL`, `MENSUEL`, `TRIMESTRIEL`). Impossible de dire « tous les 3 jours », « tous les 10 jours », « tous les 2 mois », « tous les 6 mois », ni « chaque dimanche avant 23h59 » ou « chaque mois le 30 (après le salaire) ». Les tours n'ont qu'une `dateFin` (jour), sans heure limite.
- **Contournement front** : aucun possible (le backend génère les tours, les retards et les rappels).
- **Proposition — nouveaux champs** (dans `CreateTontineRequest`, `UpdateTontineRequest`, `TontineResponse`, `InvitationApercuResponse`, `TontineCotisant`, `TontineStats`) :
  ```json
  "rythmeIntervalle": 3,              // entier ≥ 1
  "rythmeUnite": "JOUR",              // JOUR | SEMAINE | MOIS
  "jourEcheance": "DIMANCHE",         // SEMAINE : LUNDI…DIMANCHE ; MOIS : "1"…"31" ou "DERNIER" ; JOUR : null
  "heureEcheance": "23:59",           // HH:mm, défaut 23:59
  "rappels": { "veille": true, "heuresAvant": 3 }   // défaut : veille + 3 h avant
  ```
  - Bornes : `JOUR` 1 à 90, `SEMAINE` 1 à 26, `MOIS` 1 à 12.
  - **Compatibilité** : `frequence` reste renvoyé (lecture) : code historique si le rythme correspond, sinon `PERSONNALISEE`. En écriture, `frequence` seul reste accepté (traduit selon le tableau ci-dessous) ; si les deux sont envoyés, les nouveaux champs priment.
    | `frequence` historique | `rythmeIntervalle` | `rythmeUnite` |
    |---|---|---|
    | `JOURNALIERE` | 1 | `JOUR` |
    | `HEBDOMADAIRE` | 1 | `SEMAINE` |
    | `BIMENSUEL` | 2 | `SEMAINE` |
    | `MENSUEL` | 1 | `MOIS` |
    | `TRIMESTRIEL` | 3 | `MOIS` |
  - **Migration** des tontines existantes : traduction ci-dessus, `jourEcheance` = null, `heureEcheance` = 23:59, `rappels` par défaut. Aucun tour existant n'est modifié.
- **Génération des tours** (activation, mode automatique et sous-cycles événementiels) :
  - tour *k* : `dateDebut` = lendemain de l'échéance du tour *k−1* (le 1ᵉʳ commence à `dateDebut` de la tontine) ;
  - **échéance** du tour *k* : `dateDebut` du tour + intervalle, puis ramenée au **prochain `jourEcheance`** s'il est défini ; si `jourEcheance` = 29, 30 ou 31 et que le mois est plus court → **dernier jour du mois** ; `DERNIER` = dernier jour du mois ;
  - événementielle : le **dernier sous-cycle se termine sur `dateEcheance`** (règle actuelle conservée), même si l'intervalle n'est pas complet ;
  - mode manuel : à l'ouverture d'un tour, les dates proposées par défaut suivent le même calcul (le gestionnaire peut toujours les changer).
- **Nouveau champ sur les tours** (`CycleResponse`, `CycleEnCours`, `CycleEnCoursInfo`) : `echeanceAt` (date-heure ISO avec fuseau, ex. `2026-11-22T23:59:00Z`) = jour de fin + `heureEcheance`. C'est **la** limite de paiement du tour.
- **Simulation pour l'écran de création** (évite que le front calcule différemment du backend) :
  `GET /v1/tontines/simulation?rythmeIntervalle=3&rythmeUnite=JOUR&jourEcheance=&heureEcheance=23:59&dateDebut=2026-11-12&nombreMembres=10&tontineType=ROTATIVE&dateEcheance=` →
  ```json
  { "nombreTours": 10, "premiereEcheance": "2026-11-14T23:59:00Z", "derniereEcheance": "2026-12-11T23:59:00Z",
    "echeances": ["2026-11-14T23:59:00Z", "…"] }   // 400 échéances maximum
  ```
  Authentifié, sans effet en base.
- **Retard d'une cotisation** (règle unique, utilisée aussi par B27) :
  - une cotisation **n'est pas en retard** si elle a été **déclarée** (statut `EN_ATTENTE` puis `VALIDE`) **avant `echeanceAt`** (+ délai de tolérance de B27 le cas échéant) : c'est la **date de déclaration** qui compte, **pas la date de validation** ;
  - une déclaration **refusée** (B18) ne compte pas : si le refus arrive après l'échéance, le membre est en retard (à partir du refus) ;
  - pour un paiement **encaissé par le gestionnaire** (espèces remises en main propre), ajouter un champ facultatif `datePaiement` (date-heure, ≤ maintenant, ≥ début du tour, défaut maintenant) dans la requête d'encaissement et dans `Cotisation` : c'est elle qui compte pour le retard ;
  - le passage en `EN_RETARD` se fait par un traitement planifié à `echeanceAt` (pas seulement à la lecture), pour pouvoir notifier.
- **Rappels avant échéance** : traitement planifié qui envoie, aux membres **actifs** n'ayant **pas encore déclaré** pour le tour en cours :
  - la **veille** à 18h00 (si `rappels.veille`) ;
  - **N heures avant** `echeanceAt` (si `rappels.heuresAvant` > 0, 1 à 24) ;
  - type `RAPPEL_COTISATION` (existant), canaux selon B31 ; pas d'envoi WhatsApp entre 21h00 et 8h00 (reporté à 8h00) ; jamais deux fois le même rappel pour le même tour.
- **Modification** : rythme (intervalle, unité) modifiable seulement en `BROUILLON` ; `jourEcheance`, `heureEcheance`, `rappels` modifiables quand la tontine est active, **pour les tours pas encore commencés** (notification `REGLES_MODIFIEES`).
- **Exports CSV** (B24) : ajouter le rythme lisible (« tous les 3 jours, avant 23h59 ») et `echeanceAt` par tour.
- **Codes d'erreur** : `RYTHME_INVALIDE` (unité ou intervalle hors bornes), `JOUR_ECHEANCE_INVALIDE` (incohérent avec l'unité), `HEURE_ECHEANCE_INVALIDE`, `RYTHME_NON_MODIFIABLE` (tontine non brouillon).
- **Critères d'acceptation** :
  - « tous les 3 jours » à partir du 12/11, 10 membres → 10 tours, échéances 14/11, 17/11… à 23h59 ;
  - « chaque semaine le dimanche » à partir d'un mercredi → 1ʳᵉ échéance le dimanche suivant ;
  - « chaque mois le 31 » → 30/11, 31/12, 28/02 (ou 29), 31/03 ;
  - une déclaration à 23h58 le jour d'échéance, validée le lendemain → **pas en retard** ;
  - une tontine créée avec l'ancien `frequence: "MENSUEL"` fonctionne comme avant.
- **✅ Livré (2026-11-14)**, en 4 lots : rythme, échéances et simulation (V039) ; échéance et rappels modifiables en cours (`PATCH /tontines/{id}/echeance`, `REGLES_MODIFIEES`) ; rappels veille / N h avant et `COTISATIONS_MANQUANTES` (V040) ; export CSV (colonnes ajoutées en fin de ligne).
  - **Écarts assumés** : à l'échéance, le statut ne passe pas `EN_RETARD` (règle S01 : seulement à la clôture), seule la notification `COTISATIONS_MANQUANTES` part ; avec un jour d'échéance fixe, la 1ʳᵉ échéance est l'occurrence **suivante** (jamais le jour même du démarrage) ; `rappels` n'est exposé que dans `TontineResponse` ; le statut d'une échéance (A_VENIR / EN_COURS / ECHUE) sera calculé avec B32 ; WhatsApp des rappels envoyé hors 21h–8h (aiguillage complet avec B31) ; l'export du fil d'activité (`/me/activite/export`) n'a pas reçu ces colonnes.

### B27 — Amendes de retard (tontines rotatives)
- **Écrans** : Créer une tontine et Réglages (règle d'amende), À valider (section « Retards à traiter »), Fiche Tontine (membre : « À régler »), Payer (payer une amende), Historique, Caisse (B29).
- **Existant** : rien (seul le statut `EN_RETARD` existe).
- **Dépendances** : B26 (échéance `echeanceAt`), B29 (caisse de destination), B31 (notifications).
- **Règle d'amende par tontine** — `reglesAmende` dans `CreateTontineRequest`, `TontineResponse`, aperçu d'invitation, et modifiable par `PUT /v1/tontines/{id}/regles-amende` :
  ```json
  "reglesAmende": {
    "active": true,
    "mode": "FIXE",                     // FIXE (montant en F) | POURCENTAGE (de la cotisation du tour)
    "valeur": 500,                      // F si FIXE ; 1 à 100 si POURCENTAGE
    "delaiToleranceMinutes": 0,         // 0 à 1440, après echeanceAt
    "application": "VALIDATION_GESTIONNAIRE",   // seule valeur pour l'instant (AUTOMATIQUE réservé pour plus tard)
    "caisse": "COMMUNE",                // COMMUNE | AMENDES (voir B29)
    "deductionJackpot": "PROPOSEE"      // PROPOSEE (proposée au gestionnaire au moment du jackpot) | JAMAIS
  }
  ```
  - Refusé sur une tontine événementielle (`AMENDE_NON_DISPONIBLE`).
  - Inactive par défaut (`active: false`).
  - Une modification s'applique aux tours pas encore commencés ; chaque amende garde une copie de la règle (mode, valeur, caisse).
- **Amende** (nouvelle ressource) :
  ```json
  { "id", "tontineId", "membreId", "membre": { "firstName", "lastName", "phone" }, "cycleId", "numeroCycle",
    "montant": 500, "statut": "PROPOSEE", "caisse": "COMMUNE",
    "detecteeLe", "confirmeeLe", "confirmeePar", "motifRejet", "motifAnnulation", "annuleeLe", "annuleePar",
    "paiement": { "statut": "EN_ATTENTE|VALIDE|REFUSE", "methodePaiement", "reference", "declareLe", "valideLe", "motifRefus" },
    "deduiteDuJackpotCycleId": null }
  ```
  - **Statuts** :
    - `PROPOSEE` : détectée par le système, en attente de décision du gestionnaire ; le membre **ne la voit pas** ;
    - `REJETEE` : le gestionnaire l'a écartée (ex. il avait reçu l'argent en main propre) ; pas visible du membre ;
    - `CONFIRMEE` : due par le membre ;
    - `PAYEE` : paiement validé (ou déduite du jackpot) ;
    - `ANNULEE` : exonération après confirmation (motif **obligatoire** : maladie, deuil…), visible du membre.
  - **Unicité** : une seule amende par (membre, tour), quel que soit le statut sauf `REJETEE`.
  - Montant `POURCENTAGE` : calculé sur le montant de cotisation du tour, arrondi au franc.
- **Détection** (traitement planifié à `echeanceAt` + `delaiToleranceMinutes`, et au moment d'un refus de paiement après l'échéance) :
  - pour chaque membre **actif** du tour, **inscrit avant le début du tour**, sans cotisation déclarée à temps (règle de retard B26) → amende `PROPOSEE` ;
  - le bénéficiaire du tour est traité comme les autres (il doit cotiser) ;
  - si le membre déclare ou paie plus tard, l'amende **reste proposée** (le gestionnaire décide) ;
  - notification au gestionnaire **groupée par tontine et par tour** (« 3 retards sur le tour 5 ») : `AMENDE_DETECTEE`.
- **Endpoints gestionnaire** :
  - `GET /v1/tontines/{id}/amendes?statut=&membreId=&cycleId=&page=&size=` ;
  - `GET /v1/me/gestion/amendes?statut=PROPOSEE` : file de toutes ses tontines (alimente « À valider » et le compteur d'accueil B05) ;
  - `PUT /v1/tontines/{id}/amendes/{amendeId}/confirmer` ;
  - `PUT /v1/tontines/{id}/amendes/{amendeId}/rejeter` `{ "motif"?: string }` ;
  - `POST /v1/tontines/{id}/amendes/confirmer-lot` `{ "ids": [...] }` et `…/rejeter-lot` (comme B14) ;
  - `PUT /v1/tontines/{id}/amendes/{amendeId}/annuler` `{ "motif": string }` (exonération d'une amende confirmée, non payée) ;
  - `POST /v1/tontines/{id}/amendes` `{ "membreId", "cycleId" }` : amende manuelle pour un tour échu (cas où le système n'a pas pu détecter), créée directement `CONFIRMEE` ;
  - `POST /v1/tontines/{id}/amendes/{amendeId}/encaisser` `{ "methodePaiement", "reference"?, "datePaiement"? }` : paiement reçu en main propre, directement `PAYEE`.
- **Endpoints membre** :
  - `GET /v1/me/amendes?tontineId=&statut=` : ses amendes `CONFIRMEE`, `PAYEE`, `ANNULEE` (jamais `PROPOSEE` ni `REJETEE`) ;
  - `POST /v1/tontines/{id}/amendes/{amendeId}/paiement` `{ "methodePaiement", "reference"? }` : déclare le paiement (**à tout moment**, y compris avant le tour suivant) ; le gestionnaire le valide ou le refuse :
    - `PUT /v1/tontines/{id}/amendes/{amendeId}/paiement/valider` ;
    - `PUT /v1/tontines/{id}/amendes/{amendeId}/paiement/refuser` `{ "motif" }`.
  - Le paiement de l'amende est **séparé** de la cotisation, en **une fois** (montant total de l'amende).
- **Règle fondamentale — ne jamais bloquer** : aucun endpoint de cotisation (déclarer, encaisser, valider) ne vérifie les amendes. Un membre avec des amendes impayées **cotise normalement** les tours suivants et **reste éligible** au jackpot.
- **Au moment du jackpot du membre** (désignation du bénéficiaire / clôture du tour où il reçoit) :
  - si `deductionJackpot` = `PROPOSEE` et que le bénéficiaire a des amendes `CONFIRMEE` non payées, la réponse de prévisualisation / clôture renvoie `amendesImpayees: { nombre, montant }` ;
  - la requête de clôture accepte `deduireAmendes: true` → les amendes passent `PAYEE` (`methodePaiement: "DEDUCTION_JACKPOT"`, `deduiteDuJackpotCycleId`), le montant remis au bénéficiaire est diminué d'autant (`BeneficiaireResponse.montantDeduitAmendes`), mouvement de caisse (B29) ;
  - sans `deduireAmendes`, rien n'est déduit (jamais de déduction silencieuse).
- **Fin de tontine** : les amendes confirmées non payées restent dues (listées dans `GET /v1/tontines/{id}/amendes?statut=CONFIRMEE`), visibles du gestionnaire et du membre.
- **Confidentialité** : un membre ne voit que **ses** amendes ; la caisse (B29) montre aux autres le **total** des amendes encaissées, sans nom.
- **Résumés et fil** :
  - B04 (Je cotise) : par tontine et au total, `amendesDues: { nombre, montant }` ;
  - B05 (Je gère) : `amendesAConfirmer`, `paiementsAmendeAValider` ;
  - B09 (activité) : nouveaux types `AMENDE_INFLIGEE`, `AMENDE_PAYEE`, `AMENDE_ANNULEE` (membre) ; `AMENDE_DETECTEE`, `AMENDE_PAIEMENT_DECLARE` (gestionnaire).
- **Notifications** (canaux B31) :
  - `AMENDE_DETECTEE` → gestionnaire (groupée) ;
  - `AMENDE_INFLIGEE` → membre, à la confirmation : « Vous n'avez pas cotisé avant dimanche 23h59 (tour 5) : amende de 500 F. Vous pouvez continuer à cotiser normalement. » ;
  - `AMENDE_ANNULEE` → membre ;
  - `AMENDE_PAIEMENT_DECLARE` → gestionnaire ;
  - `AMENDE_PAYEE` / `AMENDE_PAIEMENT_REFUSE` → membre.
- **Export** : `GET /v1/tontines/{id}/amendes/export?format=csv&statut=`.
- **Codes d'erreur** : `AMENDE_NON_DISPONIBLE`, `AMENDE_DEJA_EXISTANTE`, `AMENDE_STATUT_INVALIDE` (ex. payer une amende proposée), `AMENDE_TOUR_NON_ECHU`, `AMENDE_MOTIF_REQUIS`.
- **Critères d'acceptation** :
  - échéance dimanche 23h59, aucun paiement déclaré → lundi 00h00, amende `PROPOSEE`, gestionnaire notifié, membre **non** notifié ;
  - le gestionnaire confirme → membre notifié, amende dans « À régler » ;
  - le membre déclare sa cotisation du tour suivant sans payer l'amende → **accepté** ;
  - au tour où il reçoit le jackpot, le gestionnaire choisit de déduire → jackpot diminué, amende payée ;
  - un deuxième passage du traitement planifié ne crée pas de doublon.

### B28 — Prêts sur la cagnotte (tontines événementielles)
- **Écrans** : Fiche Tontine (« Emprunter », « Mon prêt »), Demande de prêt, À valider (section « Demandes de prêt » et « Remboursements »), Caisse (B29), Distribution finale.
- **Existant** : rien.
- **Dépendances** : B29 (caisse, disponible), B31 (notifications), distribution finale existante (`distributionParMembre`).
- **Règle de prêt par tontine** — `reglesPret` dans `CreateTontineRequest`, `TontineResponse`, aperçu d'invitation, et `PUT /v1/tontines/{id}/regles-pret` :
  ```json
  "reglesPret": {
    "active": true,
    "fraisPourcentage": 0,              // 0 par défaut (point sensible : tontine religieuse) ; 0 à 50 ; frais fixes sur le montant accordé
    "caisseFrais": "COMMUNE",           // COMMUNE | FRAIS_PRET (voir B29)
    "plafondMultipleCotise": 1.0,       // prêt ≤ X fois ce que le membre a déjà cotisé (validé) ; null = pas de plafond
    "plafondMontant": null,             // plafond absolu en F ; null = aucun
    "partMaxCagnottePct": 50,           // part maximum de la cagnotte prêtée en même temps (1 à 100)
    "dureeMaxJours": 60,                // durée maximum d'un prêt
    "margeAvantEvenementJours": 7       // tout prêt doit être remboursé au plus tard X jours avant dateEcheance
  }
  ```
  - Refusé sur une tontine rotative (`PRET_NON_DISPONIBLE`). Inactif par défaut.
- **Éligibilité d'un membre** : tontine `ACTIVE` ; membre `ACTIF` ; **à jour** (aucune cotisation `EN_RETARD` sur les sous-cycles échus) ; **aucun prêt** `DEMANDE`, `ACCORDE` ou `EN_COURS` ; aujourd'hui + 1 jour ≤ `dateEcheance` − `margeAvantEvenementJours`.
  - `GET /v1/tontines/{id}/prets/eligibilite` (membre) →
    ```json
    { "eligible": false, "motifs": ["COTISATION_EN_RETARD"], "montantMax": 40000, "dateLimiteMax": "2027-05-20",
      "fraisPourcentage": 0, "exemple": { "montant": 20000, "frais": 0, "aRembourser": 20000 } }
    ```
  - `montantMax` = minimum de (plafond multiple × cotisé validé, `plafondMontant`, **disponible** de la caisse commune − réserve liée à `partMaxCagnottePct`).
- **Prêt** (nouvelle ressource) :
  ```json
  { "id", "tontineId", "membreId", "membre": {…},
    "montantDemande", "montantAccorde", "fraisPourcentage", "montantFrais", "montantDu", "montantRembourse", "resteDu",
    "motif", "dureeSouhaiteeJours", "dateLimiteRemboursement",
    "statut": "DEMANDE", "enRetard": false,
    "demandeLe", "decideLe", "decidePar", "motifRefus",
    "remise": { "methodePaiement", "reference", "remisLe", "remisPar" },
    "caisseFrais": "COMMUNE", "soldeLe", "deduitDistributionLe" }
  ```
  - `montantFrais` = arrondi(`montantAccorde` × `fraisPourcentage` / 100) ; `montantDu` = accordé + frais ; `resteDu` = dû − remboursé (validé).
  - **Statuts** :
    - `DEMANDE` : envoyée par le membre ;
    - `REFUSE` : refusée par le gestionnaire (motif facultatif) ;
    - `ANNULE` : retirée par le membre avant la remise de l'argent ;
    - `ACCORDE` : acceptée, argent pas encore remis (le montant est **réservé** dans le disponible) ;
    - `EN_COURS` : argent remis ;
    - `REMBOURSE` : `resteDu` = 0 ;
    - `DEDUIT` : soldé par déduction sur la part de l'emprunteur à la distribution finale ;
    - `DEFAUT` : part insuffisante à la distribution, un reste dû subsiste.
  - `enRetard` = `EN_COURS` et date du jour > `dateLimiteRemboursement` (pas de pénalité pour l'instant).
- **Endpoints membre** :
  - `POST /v1/tontines/{id}/prets` `{ "montant", "dureeJours"?, "motif"? }` : crée une `DEMANDE` (contrôle d'éligibilité) ;
  - `GET /v1/me/prets?tontineId=&statut=` ;
  - `PUT /v1/tontines/{id}/prets/{pretId}/annuler` (seulement `DEMANDE` ou `ACCORDE`) ;
  - `POST /v1/tontines/{id}/prets/{pretId}/remboursements` `{ "montant", "methodePaiement", "reference"? }` : remboursement **partiel ou total** (≤ `resteDu`), statut `EN_ATTENTE`.
- **Endpoints gestionnaire** :
  - `GET /v1/tontines/{id}/prets?statut=&page=&size=` ;
  - `GET /v1/me/gestion/prets?statut=DEMANDE` et `GET /v1/me/gestion/remboursements?statut=EN_ATTENTE` : files de toutes ses tontines (« À valider », compteur B05) ;
  - `PUT /v1/tontines/{id}/prets/{pretId}/accorder` `{ "montantAccorde"?, "dateLimiteRemboursement"? }` : peut réduire le montant et fixer la date (≤ limite de la règle) ; refusé si le disponible ne suffit pas (`PRET_FONDS_INSUFFISANTS`) ;
  - `PUT /v1/tontines/{id}/prets/{pretId}/refuser` `{ "motif"? }` ;
  - `PUT /v1/tontines/{id}/prets/{pretId}/remettre` `{ "methodePaiement", "reference"?, "dateRemise"? }` : argent remis → `EN_COURS` ;
  - `PUT /v1/tontines/{id}/prets/{pretId}/remboursements/{rembId}/valider` et `…/refuser` `{ "motif" }` ;
  - `POST /v1/tontines/{id}/prets/{pretId}/remboursements/encaisser` `{ "montant", "methodePaiement", "reference"?, "datePaiement"? }` : reçu en main propre, directement validé.
- **Répartition d'un remboursement validé** : au prorata entre capital et frais (capital = montant × accordé / dû ; frais = le reste). Le capital retourne à la **caisse commune** ; les frais vont à la caisse choisie (`caisseFrais`). Mouvements B29.
- **Distribution finale** (clôture du dernier sous-cycle) — compléter `distributionParMembre` :
  ```json
  { "montantCotise", "montantCommission", "partFraisPret", "resteDuPret", "montantNet" }
  ```
  - `partFraisPret` : si `caisseFrais` = `COMMUNE`, les frais encaissés sont répartis entre **tous** les membres au prorata de leur `montantCotise` ;
  - `montantNet` = cotisé − commission + part des frais − reste dû du prêt ;
  - si `montantNet` < 0 : `montantNet` = 0, le prêt passe `DEFAUT` avec `resteDu` = la différence ; sinon il passe `DEDUIT` ;
  - **avant clôture**, la prévisualisation renvoie `pretsEnCours: [{ membre, resteDu }]` pour que le gestionnaire confirme en connaissance de cause (la clôture n'est pas bloquée).
- **Confidentialité** :
  - la liste et le détail d'un prêt ne sont accessibles qu'au **gestionnaire** et à **l'emprunteur** (et au super-admin) ; tout autre membre reçoit 403 ;
  - les autres membres voient seulement, dans la caisse (B29), `montantPrete` (total en cours) et `disponible`, **sans nom** ;
  - dans `distributionParMembre`, un membre ne voit que **sa** ligne détaillée (le gestionnaire voit tout).
- **Rappels et retards** (traitement planifié, canaux B31) :
  - `PRET_RAPPEL_ECHEANCE` à J−3 et J−1 avant `dateLimiteRemboursement` → emprunteur ;
  - `PRET_EN_RETARD` le lendemain de la date limite → emprunteur et gestionnaire ;
  - rappel au gestionnaire 7 jours avant `dateEcheance` s'il reste des prêts en cours.
- **Résumés et fil** :
  - B04 : `pret: { resteDu, dateLimiteRemboursement, enRetard }` par tontine ;
  - B05 : `pretsADecider`, `remboursementsAValider`, `montantPrete` ;
  - B09 : types `PRET_DEMANDE`, `PRET_ACCORDE`, `PRET_REFUSE`, `PRET_REMIS`, `REMBOURSEMENT_DECLARE`, `REMBOURSEMENT_VALIDE`, `PRET_SOLDE`, `PRET_DEDUIT` (chacun visible seulement du gestionnaire et de l'emprunteur).
- **Notifications** : mêmes types que ci-dessus ; `PRET_DEMANDE` et `REMBOURSEMENT_DECLARE` → gestionnaire ; les autres → emprunteur.
- **Export** : `GET /v1/tontines/{id}/prets/export?format=csv` (gestionnaire).
- **Codes d'erreur** : `PRET_NON_DISPONIBLE`, `PRET_NON_ELIGIBLE` (+ `motifs`), `PRET_DEJA_EN_COURS`, `PRET_MONTANT_TROP_ELEVE` (+ `montantMax`), `PRET_DATE_TROP_TARDIVE` (+ `dateLimiteMax`), `PRET_FONDS_INSUFFISANTS`, `PRET_STATUT_INVALIDE`, `REMBOURSEMENT_SUPERIEUR_AU_RESTE_DU`.
- **Critères d'acceptation** :
  - cagnotte de 500 000 F, part max 50 % → au plus 250 000 F prêtés en même temps ;
  - membre ayant cotisé 30 000 F, plafond ×1 → `montantMax` = 30 000 F ;
  - prêt de 20 000 F à 10 % → 22 000 F à rembourser ; remboursements de 11 000 F + 11 000 F → `REMBOURSE`, 2 000 F de frais dans la caisse choisie ;
  - prêt non remboursé à la distribution : reste dû 8 000 F, part nette 50 000 F → part versée 42 000 F, prêt `DEDUIT` ;
  - un autre membre qui appelle `GET …/prets/{pretId}` → 403.

### B29 — Caisses de la tontine et mouvements
- **Écrans** : Fiche Tontine (rubrique « Caisse » : solde et mouvements), Réglages (choix des caisses), Distribution finale.
- **Existant** : aucun suivi des entrées et sorties hors cotisations et jackpots.
- **Proposition** :
  - Chaque tontine a une caisse **`COMMUNE`** (toujours), et selon les choix du gestionnaire une caisse **`AMENDES`** (B27) et une caisse **`FRAIS_PRET`** (B28).
  - **Mouvement de caisse** (écrit **dans la même transaction** que l'opération qui le provoque, jamais modifié ensuite ; une correction = un mouvement inverse) :
    ```json
    { "id", "tontineId", "caisse": "COMMUNE", "sens": "ENTREE", "type": "COTISATION", "montant": 5000,
      "date", "membreId", "referenceType": "COTISATION", "referenceId", "libelle", "creePar" }
    ```
    Types :
    | Type | Sens | Caisse |
    |---|---|---|
    | `COTISATION` | entrée | commune |
    | `JACKPOT` / `DISTRIBUTION` | sortie | commune |
    | `COMMISSION_GESTIONNAIRE` | sortie | commune |
    | `PRET_REMIS` | sortie | commune |
    | `REMBOURSEMENT_CAPITAL` | entrée | commune |
    | `FRAIS_PRET` | entrée | commune ou frais de prêt |
    | `AMENDE` | entrée (quand payée) | commune ou amendes |
    | `DEDUCTION_JACKPOT` | (écriture interne : amende payée par déduction) | commune ou amendes |
    | `SORTIE_MANUELLE` | sortie | amendes ou frais de prêt |
    | `REDISTRIBUTION` | sortie | amendes ou frais de prêt |
    | `AJUSTEMENT` | entrée ou sortie | toutes (super-admin) |
  - `GET /v1/tontines/{id}/caisse` (tous les membres) →
    ```json
    { "commune":  { "solde", "totalEntrees", "totalSorties", "montantPrete", "disponible" },
      "amendes":  { "solde", "totalEntrees", "totalSorties" },
      "fraisPret":{ "solde", "totalEntrees", "totalSorties" } }
    ```
    (`amendes` et `fraisPret` absents si non utilisées.) `disponible` = solde commune − prêts accordés non encore remis.
  - `GET /v1/tontines/{id}/caisse/mouvements?caisse=&type=&dateDebut=&dateFin=&page=&size=` (tous les membres) : **anonymisé** pour les membres qui ne sont ni gestionnaire ni concernés : pour `PRET_*`, `REMBOURSEMENT_*` et `AMENDE`, `membreId` = null et `libelle` générique (« Prêt accordé », « Amende encaissée »).
  - `POST /v1/tontines/{id}/caisse/sorties` (gestionnaire) `{ "caisse": "AMENDES", "montant", "motif" }` : utilisation d'une caisse dédiée (ex. achat pour l'événement) ; refusé sur la caisse commune (`CAISSE_SORTIE_INTERDITE`) ; refusé si le solde ne suffit pas (`CAISSE_SOLDE_INSUFFISANT`) ; notification `CAISSE_SORTIE` à **tous** les membres (transparence).
  - `POST /v1/tontines/{id}/caisse/{caisse}/redistribuer` (gestionnaire, caisse dédiée) : répartit le solde entre les membres actifs au prorata de leurs cotisations validées → un mouvement `REDISTRIBUTION` par membre ; possible à tout moment, proposé à la clôture de la tontine.
  - **Choix des caisses** : `caisse` dans `reglesAmende` et `caisseFrais` dans `reglesPret`. Changer de caisse s'applique aux nouvelles amendes et aux nouveaux prêts ; le solde déjà dans une caisse dédiée y reste.
  - **Migration** : générer les mouvements des tontines existantes à partir des cotisations validées, des jackpots, des distributions et des commissions, pour que les soldes soient justes dès la mise en production.
  - **Contrôle de cohérence** : solde commune = cotisations validées − jackpots/distributions − commissions − prêts remis + capital remboursé (+ frais et amendes si caisse commune) ; un test automatique doit le vérifier.
- **Codes d'erreur** : `CAISSE_INCONNUE`, `CAISSE_SORTIE_INTERDITE`, `CAISSE_SOLDE_INSUFFISANT`.
- **✅ Lot 1 livré (2026-12-23), caisse COMMUNE seule** (branche `feature/b29-caisse-commune`, V054). Les caisses `AMENDES` et `FRAIS_PRET`, les sorties manuelles et la redistribution sont **gelées** (lots suivants, avec B27 et B28) ; pas de colonne `caisse`.
  - **Journal** (`mouvements_caisse`, module `caisse/`, `JournalCaisse`) : écrit dans la transaction de l'opération, jamais modifié ; une correction = mouvement inverse (`inverseDe`). Francs entiers.
    | Type | Sens | Quand |
    |---|---|---|
    | `COTISATION` | entrée | cotisation passée VALIDE (validation, saisie admin) ; correction du montant d'une VALIDE : inverse + nouvelle entrée ; refus ou annulation après validation : inverse (aucun chemin ne le permet aujourd'hui) |
    | `SOLDE_DEPART` | entrée | gel de la reprise (B41), un par solde, daté du versement ou du début du cahier |
    | `AVANCE_GESTIONNAIRE` | entrée | remise d'un tour avec avance (B33) |
    | `REMBOURSEMENT_AVANCE` | sortie | régularisation qui rembourse l'avance |
    | `JACKPOT` | sortie | montant brut reçu par chaque gagnant (remise, désignation, complément) ; frais Wave hors caisse |
    | `COMMISSION_GESTIONNAIRE` | sortie | tour remis ; écart de commission à la régularisation ; distribution finale |
    | `RETRAIT` | sortie | retrait d'épargne remis ; inverse (entrée) s'il est annulé |
    | `DISTRIBUTION` | sortie | une ligne par membre à la distribution finale (part nette > 0) |
    | `AJUSTEMENT` | entrée ou sortie | super-admin seulement, motif obligatoire, audité |
  - **Lecture** : `GET /v1/tontines/{id}/caisse` → `{commune:{solde,totalEntrees,totalSorties}, repriseEnCours, visibilite}` (`repriseEnCours` : reprise ouverte, soldes de départ pas encore entrés) ; `GET …/caisse/mouvements` (paginé, `?type=` répétable, `?du=&au=`) ; `GET …/caisse/mouvements/export?format=csv` ; `POST …/caisse/ajustements` `{sens, montant, motif}`.
  - **Visibilité** (`visibiliteCaisse` MEMBRES | GESTIONNAIRE : création, `TontineResponse`, réglages) : nouvelle tontine MEMBRES, tontines existantes GESTIONNAIRE ; hors BROUILLON seul GESTIONNAIRE → MEMBRES est permis (400 `VISIBILITE_CAISSE_NON_MODIFIABLE`), même sur une tontine terminée ; ouverture notifiée en in-app (`CAISSE_OUVERTE`). Membre (ACTIF, SUSPENDU, SORTI, comme `GET /tontines/{id}`) sans le droit : 403 `CAISSE_NON_VISIBLE` ; membre retiré : rien ; gestionnaire et super-admin : toujours.
  - **Décisions du 2026-12-22** : (1) avance et remboursement = deux types dédiés, jamais de solde négatif ni d'ajustement pour ce cas ; (2) soldes de départ au gel seulement ; (3) visibilité MEMBRES = règle de `GET /tontines/{id}` ; (4) anciens tours (avant S02/B33) reconstitués avec les montants enregistrés, rien n'est recalculé, aucun ajustement automatique, écarts listés.
  - **Reconstitution** (V054, section entre les marqueurs `RECONSTITUTION B29`, relançable : `NOT EXISTS`) : dates d'origine, `reconstitue = true`. Limite : seule l'avance **encore due** d'un tour est connue (une avance déjà remboursée n'apparaît ni en entrée ni en sortie ; solde inchangé).
  - **Contrôle** : `Docs/diagnostic/controle-b29.sql` (lecture seule) : mouvements reconstitués par type, solde du journal comparé au solde recalculé pour chaque tontine (écart attendu 0 ; reprise ouverte comparée hors cotisations REPRISE), écarts par tour des rotatives, doublons. Essai sur la base locale (transaction annulée) : 32 mouvements, 13 tontines, 0 écart, seconde passe sans effet.

### B30 — Commission du gestionnaire dans la création
- **Écran** : Créer une tontine (étape Récapitulatif, déjà faite côté front).
- **Existant** : la commission se crée après coup par `POST /v1/tontines/{id}/commissions`. Le front enchaîne les deux appels ; si le second échoue, la tontine est créée sans commission (message à l'utilisateur).
- **Proposition** : `CreateTontineRequest` accepte `"commissions": [{ "type", "valeur", "description"? }]` (0 ou plusieurs ; mêmes règles que `POST …/commissions`), enregistrées **dans la même transaction**. Absent ou vide = aucune commission (0).
- **Codes d'erreur** : ceux de la création de commission (valeur ≤ 0, pourcentage > 100…).
- **✅ Livré (2026-11-13)** : tout est vérifié avant d'enregistrer la tontine ; si une commission est refusée, rien n'est créé.
  - valeur ≤ 0 → 400 `VALIDATION_ERROR` ;
  - type en double dans la liste → 409 `COMMISSION_ALREADY_EXISTS` (même code pour `POST …/commissions` si le type existe déjà) ;
  - `POURCENTAGE_JACKPOT` > 100 → 400 `COMMISSION_PERCENTAGE_TOO_HIGH` (nouveau plafond, appliqué aussi à `POST` et `PUT …/commissions`).
  - La réponse de création reste un `TontineResponse` ; les commissions se relisent par `GET /v1/tontines/{id}/commissions`.

### B31 — Canaux de notification
- **Écrans** : toutes les alertes ; Paramètres (préférences de canaux).
- **Existant** : notifications in-app ; rappels WhatsApp mentionnés dans la documentation ; push prévu en P2 (B19).
- **Proposition** :
  - **Canaux** : `IN_APP`, `PUSH` (Web Push, abonnements de B19), `WHATSAPP` (API WhatsApp Business), `SMS`.
  - **SMS réservé** aux annonces de **réception d'argent** : `JACKPOT_DISTRIBUE` (le membre reçoit le jackpot) et `DISTRIBUTION_FINALE` (part versée). *À confirmer avec le porteur du projet : SMS en plus des autres canaux pour ces deux types.*
  - **Canaux par défaut par type** :
    | Types | In-app | Push | WhatsApp | SMS |
    |---|---|---|---|---|
    | `RAPPEL_COTISATION`, `PAIEMENT_EN_RETARD` | ✓ | ✓ | ✓ | — |
    | `AMENDE_INFLIGEE`, `AMENDE_ANNULEE`, `AMENDE_PAYEE`, `AMENDE_PAIEMENT_REFUSE` | ✓ | ✓ | ✓ | — |
    | `AMENDE_DETECTEE`, `AMENDE_PAIEMENT_DECLARE` (gestionnaire) | ✓ | ✓ | — | — |
    | `PRET_*`, `REMBOURSEMENT_*` | ✓ | ✓ | ✓ | — |
    | `CAISSE_SORTIE`, `REGLES_MODIFIEES` | ✓ | ✓ | ✓ | — |
    | `JACKPOT_DISTRIBUE`, `DISTRIBUTION_FINALE` | ✓ | ✓ | ✓ | ✓ |
    | autres types existants | ✓ | ✓ | — | — |
  - **Préférences** : `GET/PUT /v1/me/preferences/notifications` → `{ "whatsapp": true, "push": true }` (l'utilisateur peut couper WhatsApp ou push ; in-app toujours actif ; SMS de jackpot non désactivable).
  - **WhatsApp** :
    - modèles de messages à faire **approuver par Meta** à l'avance : un par type ci-dessus, en français, avec montant, tontine, tour et lien vers l'app ;
    - pas d'envoi entre **21h00 et 8h00** (reporté à 8h00), sauf annonces de jackpot ;
    - regroupement : au plus **un message WhatsApp par tontine et par jour** pour un même membre (les rappels du jour sont fusionnés).
  - Chaque notification garde le lien précis vers l'écran concerné (B19), ex. `/tontine/{id}?amende={amendeId}`, `/tontine/{id}?pret={pretId}`.
  - Journal d'envoi par canal (envoyé / échec / motif) consultable par le super-admin.

### B32 — Rythme du jackpot distinct du rythme de cotisation (tontines rotatives)
- **Écrans** : Créer une tontine, Modifier, Réglages, Fiche Tontine, Tours, Payer, Encaisser, À valider, Invitation, Accueil (bandeaux), Mes jackpots.
- **Existant** : 1 cycle = 1 tour = 1 jackpot = une seule cotisation par membre (`POST /tontines/{id}/cotisations` : une 2ᵉ déclaration sur le même cycle → 409 `COTISATION_ALREADY_EXISTS`). Impossible de cotiser chaque semaine et de verser le jackpot chaque mois.
- **Contournement front** : aucun (échéances, retards et rappels sont gérés par le backend).
- **Dépendance** : B26 (rythme, `jourEcheance`, `echeanceAt`). Non bloquante : B32 fonctionne aussi avec les rythmes actuels.
- **Décision produit (2026-11-13)** : le rythme du jackpot s'exprime en **nombre de cotisations par tour**, pas en durée calendaire. Le jackpot reste fixe (ex. 5 000 F × 10 membres × 4 = 200 000 F), sans le problème des mois à 4 ou 5 semaines.
- **Cas à couvrir** (une rotative combine librement rythme de cotisation, nombre de cotisations par tour, déclenchement de la remise et mode de désignation) :
  | Cas | Cotisation | Jackpot | Paramétrage |
  |---|---|---|---|
  | Classique | chaque mois, avant le 30 | à chaque cotisation, une fois que tous ont payé | rythme 1 `MOIS` + `jourEcheance: "30"`, `cotisationsParTour: 1`, `declenchementJackpot: TOUS_PAYES` |
  | Hebdo / mensuel | chaque semaine, le dimanche | toutes les 4 cotisations (≈ 1 mois) | rythme 1 `SEMAINE` + `jourEcheance: "DIMANCHE"`, `cotisationsParTour: 4`, `declenchementJackpot: FIN_DU_TOUR` |
  | Journalière | chaque jour (marchés) | toutes les 10 cotisations | rythme 1 `JOUR`, `cotisationsParTour: 10` |
  | Manuel | selon le gestionnaire | à la date choisie par le gestionnaire | `modeCycle: MANUEL`, date de fin proposée ou choisie (voir plus bas) |

  Dans tous les cas, les gagnants sont désignés selon `ordreBeneficiaire` (ordre, tirage, choix, hybride) et les priorités de jackpot déjà livrées.
- **Nouveaux champs** (`CreateTontineRequest`, `UpdateTontineRequest`, `TontineResponse`, `InvitationApercuResponse`, `TontineCotisant`, `TontineStats`) :
  ```json
  "cotisationsParTour": 4,                 // entier ≥ 1, défaut 1 (= fonctionnement actuel)
  "declenchementJackpot": "FIN_DU_TOUR"    // FIN_DU_TOUR | TOUS_PAYES, défaut FIN_DU_TOUR
  ```
  - réservés aux ROTATIVE ; pour une EVENEMENTIELLE, `cotisationsParTour` = 1 (sinon `COTISATIONS_PAR_TOUR_INVALIDE`) ;
  - **pas de borne** (décision 2026-11-13) : ni maximum sur `cotisationsParTour`, ni limite de durée d'un tour (N × rythme) ; le front affiche la durée résultante via la simulation B26 ;
  - modifiables seulement en `BROUILLON` (`COTISATIONS_PAR_TOUR_NON_MODIFIABLE`).
- **Jackpot visé** (ajout 2026-11-13) : au lieu de `cotisationsParTour`, le gestionnaire peut saisir `jackpotVise` (montant **brut**, avant commission). L'app en déduit N = `jackpotVise` ÷ (`montant` × membres ÷ `nombreGagnants`) :
  - ex. 10 membres × 5 000 F/semaine = 50 000 F par semaine → 500 000 F visés = **10 cotisations par tour** (≈ 10 semaines) ; avec 20 % de commission, le bénéficiaire reçoit 400 000 F ;
  - division inexacte : l'app propose le N le plus proche et affiche le jackpot réel (la simulation B26 renvoie `cotisationsParTour` et `jackpotParTour`) ;
  - seul `cotisationsParTour` est enregistré ; si les deux sont envoyés, `cotisationsParTour` prime.
- **`declenchementJackpot`** :
  - `FIN_DU_TOUR` : remise possible (mode automatique : faite) à l'échéance de la dernière cotisation du tour, même si des membres n'ont pas payé (ils passent `EN_RETARD`, comme aujourd'hui) ;
  - `TOUS_PAYES` : remise possible dès que tous les membres actifs ont une cotisation validée sur toutes les échéances du tour (même avant la dernière échéance) ; mode automatique : clôture déclenchée à la dernière validation ; sinon le tour reste ouvert après l'échéance et le gestionnaire est notifié (`COTISATIONS_MANQUANTES`, B26) ; il peut toujours clôturer lui-même.
- **Modèle : un tour contient N échéances de cotisation**
  - nouvelle entité **échéance** rattachée à un tour : `id`, `cycleId`, `numero` (1 à N), `dateDebut`, `echeanceAt`, `statut` (`A_VENIR` | `EN_COURS` | `ECHUE`) ;
  - génération : chaque échéance commence le lendemain de la précédente et suit la règle de B26 (intervalle, `jourEcheance`, `heureEcheance`) ; la `dateFin` du tour = jour de sa dernière échéance ;
  - le nombre de tours ne change pas (`nombreMembres` / `nombreGagnants`) ; seule la durée d'un tour change (N × rythme).
- **Paiement : uniquement l'échéance en cours** (décision 2026-11-13)
  - un membre ne déclare que l'échéance en cours (pas d'avance sur plusieurs échéances) ; une échéance passée non payée reste déclarable (régularisation) ; une échéance future → `ECHEANCE_NON_OUVERTE` ;
  - une cotisation par membre **et par échéance** : le 409 `COTISATION_ALREADY_EXISTS` porte sur l'échéance ; une déclaration refusée (B18) peut être refaite ;
  - le gestionnaire qui encaisse (`/cotisations/admin`) suit la même règle, avec `echeanceId` explicite pour régulariser une échéance passée.
- **Mode manuel : date de fin flexible** (décision 2026-11-13)
  - à l'ouverture d'un tour, l'app propose une date de fin (dernière des N échéances depuis `dateDebut`) : `GET /v1/tontines/{id}/cycles/proposition?dateDebut=` → `{ "dateDebut", "dateFin", "echeances": [...] }` ;
  - `OpenCycleRequest.dateFin` devient facultatif (absent = date proposée) ;
  - date choisie : les échéances sont celles du rythme qui tombent dans [`dateDebut`, `dateFin`], la dernière est ramenée sur `dateFin` ; le nombre réel peut différer de N et le jackpot prévu suit ce nombre (`CycleResponse.nombreEcheances`) ; seule contrainte : au moins une échéance, sans limite de durée.
- **Jackpot et commission** : jackpot du tour = somme des cotisations validées de toutes ses échéances ; jackpot prévu = montant × membres actifs × nombre d'échéances (÷ `nombreGagnants`) ; `FRAIS_FIXES_PAR_CYCLE` prélevé **une fois par tour** ; `POURCENTAGE_JACKPOT` sur le jackpot du tour.
- **Retards, rappels, amendes : par échéance** : ponctualité, rappels veille / N heures avant, `COTISATIONS_MANQUANTES` calculés à chaque échéance (règles B26) ; B27 : une amende = une échéance manquée.
- **Changements d'API** :
  - `RecordCotisationRequest` / `AdminRecordCotisationRequest` : `echeanceId` (facultatif ; défaut = échéance en cours) ;
  - `CotisationResponse` : `echeanceId`, `numeroEcheance`, `echeanceAt` ;
  - `CycleResponse`, `CycleEnCours`, `CycleEnCoursInfo` : `nombreEcheances`, `echeances[]`, `echeanceEnCours`, `montantJackpotPrevu`, `tousPayes` ;
  - `CotisationDue` (`/me/summary`) : sur l'échéance en cours + `numeroEcheance`, `nombreEcheances`, `echeanceAt`, `echeancesEnRetard` ;
  - `GET /cotisations/recap/{cycleId}` : par membre `echeancesPayees` / `echeancesDues` + détail par échéance ; filtre `?echeanceId=` ;
  - `GET /membres?aPaye=` : accepte `echeanceId` en plus de `cycleId` ;
  - `/admin/my-dashboard` (collecté / attendu) et `/me/jackpots` (montant prévu) : sur le tour complet (× nombre d'échéances) ;
  - simulation B26 (`GET /tontines/simulation`) : paramètre `cotisationsParTour`, réponse avec les tours et leurs échéances.
- **Migration** : tontines existantes → `cotisationsParTour: 1`, `declenchementJackpot: FIN_DU_TOUR` ; chaque cycle existant reçoit une échéance reprenant ses dates ; les cotisations existantes y sont rattachées. Aucun changement de comportement.
- **Codes d'erreur** : `COTISATIONS_PAR_TOUR_INVALIDE`, `COTISATIONS_PAR_TOUR_NON_MODIFIABLE`, `ECHEANCE_INTROUVABLE`, `ECHEANCE_NON_OUVERTE`, `COTISATION_ALREADY_EXISTS` (désormais par échéance).
- **Critères d'acceptation** :
  - chaque semaine le dimanche, N = 4, 10 membres, 5 000 F → tour de 4 échéances, jackpot prévu 200 000 F, 10 tours ;
  - 2ᵉ déclaration sur la même semaine → 409 ; semaine suivante avant son ouverture → `ECHEANCE_NON_OUVERTE` ; régularisation de la semaine 2 en semaine 3 → acceptée, ponctualité `EN_RETARD` ;
  - chaque mois avant le 30, N = 1, `TOUS_PAYES` → dès la 10ᵉ validation, le tour peut être clôturé et le gagnant désigné ; le 30 passé avec un membre non payé → tour toujours ouvert, gestionnaire notifié ;
  - mode manuel : ouverture sans `dateFin` → date proposée ; avec une `dateFin` plus courte → moins d'échéances, jackpot prévu ajusté ;
  - commission fixe 2 000 F → prélevée une seule fois à la clôture du tour ;
  - tontine existante → fonctionne exactement comme avant.
- **✅ Livré (2026-11-15)**, en 3 lots : N cotisations par tour, jackpot visé, proposition et simulation (V041) ; cotisations par échéance (V042) ; jackpot prévu, `tousPayes`, remise `TOUS_PAYES` et tableaux de bord sur le tour complet.
  - **Écarts assumés** : `montantJackpotPrevu` est le brut du tour **tous gagnants confondus** (comparable à `montantJackpot`) ; `/me/jackpots.montantEstime` reste par gagnant ; `FIN_DU_TOUR` ne clôture pas tout seul à l'échéance (le gestionnaire remet, comme avant ; **décision 2026-11-15** : la remise automatique à l'échéance est reportée à B33, en réglage choisi par le gestionnaire, désactivé par défaut, sans effet sur les tontines existantes) ; `TOUS_PAYES` clôture automatiquement en mode AUTOMATIQUE, et notifie `JACKPOT_PRET` au gestionnaire en mode MANUEL ; dans `my-dashboard`, `membresAyantPaye` / `membresEnAttente` portent sur l'échéance courante ; `CycleEnCours` (`/me/summary`) reçoit `nombreEcheances`, `montantJackpotPrevu`, `tousPayes` (le détail des échéances reste dans `cotisationDue` et `CycleResponse`).

### B33 — Cotisation séparée de la remise : retards régularisables, options de remise, clôture de la tontine
- **Écrans** : Tours, Remise du jackpot (nouvel aperçu), Payer, Encaisser, À valider, Réglages, Fiche Tontine.
- **Principe (porteur du projet, 2026-11-13)** : le gestionnaire a la main sur les dates de cotisation, les échéances, la fermeture d'un tour et la clôture de la tontine ; l'app l'accompagne (configuration automatique, aperçus, rappels) sans décider à sa place.
- **Constat (code au 2026-11-13)** :
  1. un retardataire ne peut plus payer une fois le tour clôturé (déclaration et encaissement réservés au tour `EN_COURS`) ; une déclaration `EN_ATTENTE` à la clôture passe `EN_RETARD` et **ne peut plus être validée** ;
  2. un seul tour `EN_COURS` à la fois : tant que le gestionnaire attend un retardataire, **personne ne peut payer l'échéance suivante** ;
  3. aucune clôture de tontine : rien ne la fait passer `TERMINEE`.
- **Hors plateforme** : les litiges entre gestionnaire et membres (retards, refus de continuer après avoir reçu le jackpot, tontines événementielles ou rotatives) se règlent **en dehors de Dinthialma** et n'engagent en aucun cas la plateforme. Les montants « reste à recevoir » et « avance à rembourser » sont des **informations de suivi**, pas des obligations de Dinthialma ; l'app ne détient aucun fonds. Clause à prévoir dans les CGU (affichée côté front).

- **Décision (2026-11-15)** : remettre le jackpot automatiquement à l'échéance ou attendre que le gestionnaire appuie sur « Remettre » sont **deux options soumises à la décision du gestionnaire** (réglage de la tontine, désactivé par défaut = remise par le gestionnaire). Les tontines existantes gardent leur fonctionnement actuel : aucune clôture automatique n'apparaît sans choix explicite.

- **Décision (2026-11-15), ouverture des tours** : réglage par tontine `ouvertureTours` (`A_LA_REMISE` | `A_LA_DATE`). Les tontines existantes restent `A_LA_REMISE` (le tour suivant ne s'ouvre qu'à la clôture du précédent, fonctionnement actuel) ; une **nouvelle** tontine est `A_LA_DATE` par défaut (chaque tour s'ouvre à sa date, remis ou non), le gestionnaire peut choisir l'autre valeur.

#### 1. La cotisation ne dépend plus de la remise
- La période de cotisation d'un tour (ses échéances, B32) **s'ouvre à sa date**, que le tour précédent soit remis ou non : plusieurs tours peuvent être ouverts en même temps.
- **Remettre le jackpot** = clôturer le tour. Le gestionnaire décide quand (bouton « Remettre »), ou l'app le fait si `declenchementJackpot: TOUS_PAYES` (B32) et que le jackpot prévu est réuni.
- « Tour en cours » dans les résumés (`/me/summary`, `my-dashboard`, rappels) = tour dont la période contient aujourd'hui ; les tours précédents non remis apparaissent à part (`toursARemettre`).
- Mode manuel : le gestionnaire peut ouvrir le tour suivant sans avoir remis le précédent (`CYCLE_ALREADY_IN_PROGRESS` ne s'applique plus qu'à deux tours de même période).

#### 2. Régularisation d'un retard
- Un membre peut déclarer, et le gestionnaire encaisser, une **échéance passée**, y compris sur un tour déjà remis ; une déclaration restée en attente à la clôture peut être **validée** (`EN_RETARD` → `VALIDE`). La ponctualité reste `EN_RETARD` (S01).
- Un retard ne bloque jamais les échéances suivantes.
- La destination de l'argent dépend de l'option de remise retenue pour ce tour (voir 3).

#### 3. Options de remise du jackpot
Le gestionnaire choisit une **option par défaut** dans les réglages (`modeRemise`), et peut **en choisir une autre à chaque remise**. Exemple : 10 membres × 5 000 F × 10 semaines = jackpot prévu 500 000 F **brut**, commission 20 % ; un membre n'a pas payé 2 semaines → collecté 490 000 F, manque 10 000 F.

| `modeRemise` | À la remise | Régularisation des 10 000 F |
|---|---|---|
| `ATTENDRE` | refusée tant que le jackpot prévu n'est pas réuni (`REMISE_JACKPOT_INCOMPLETE`) ; relances aux retardataires | la remise devient possible |
| `DISPONIBLE` | commission 98 000 F (20 % de 490 000) ; bénéficiaire **392 000 F** ; reste à recevoir 8 000 F | commission 2 000 F ; complément de 8 000 F à remettre au bénéficiaire (total 400 000 F) |
| `AVANCE_COMMISSION` | le gestionnaire comble le manque sur sa commission : bénéficiaire **400 000 F** ; commission perçue 90 000 F | les 10 000 F reviennent au gestionnaire (total 100 000 F) |
| `AVANCE_GESTIONNAIRE` | manque supérieur à la commission : le gestionnaire avance la différence de sa poche (tracée) ; bénéficiaire jackpot net complet | les régularisations remboursent d'abord l'avance |
| `CAISSE` *(avec B29)* | le manque est pris dans la caisse commune | les régularisations reviennent à la caisse |

- `AVANCE_COMMISSION` n'est proposé que si la commission du tour couvre le manque ; au-delà, `AVANCE_GESTIONNAIRE`. `CAISSE` → `MODE_REMISE_INDISPONIBLE` tant que B29 n'existe pas.
- **Aperçu avant remise** : `GET /v1/tontines/{id}/cycles/{cycleId}/remise/apercu` → `jackpotPrevu`, `collecte`, `manquant`, `retardataires[]` (membre, échéances manquées, montant), `options[]` (`modeRemise`, `possible`, `montantBeneficiaire`, `commission`, `avanceGestionnaire`, `resteARecevoir`).
- **Remise** : `PUT …/cycles/{cycleId}/cloturer` accepte `modeRemise` (facultatif ; défaut = réglage de la tontine).
- **Affectation d'une régularisation sur un tour remis** : rembourse d'abord l'avance en cours du gestionnaire, puis complète le bénéficiaire (part nette), la commission correspondante revenant au gestionnaire. Notification au gestionnaire (`COMPLEMENT_A_REMETTRE`) et au bénéficiaire.

#### 4. Commission
- Toujours **perçue par le gestionnaire**, quel que soit le type de tontine (rotative, événementielle, groupée).
- Calculée sur ce qui est **réellement remis** : à la remise, puis sur chaque complément (S02 : francs entiers, aucun franc perdu). `FRAIS_FIXES_PAR_CYCLE` : une fois par tour, à la première remise.

#### 5. Clôture de la tontine
- `PUT /v1/tontines/{id}/cloturer` (créateur, SUPER_ADMIN) → `TERMINEE`. S'il reste des tours non remis, des retards ou des compléments à remettre → 409 `TONTINE_CLOTURE_A_CONFIRMER` avec la liste dans `data` ; le gestionnaire confirme avec `forcer: true`.
- Quand le dernier tour est remis, l'app **suggère** la clôture (notification `TONTINE_PRETE_A_CLOTURER`) sans la faire.
- Après clôture, l'encaissement des retards reste possible (suivi uniquement).

- **Livré (2026-11-15), lot 2 — options de remise** : V043, `modeRemise` à la création, dans `PATCH /v1/tontines/{id}/reglages` (modifiable à tout moment, effet aux prochaines remises) et dans le corps facultatif de `PUT …/cloturer` ; aperçu `GET …/cycles/{cycleId}/remise/apercu` (`options[]` porte aussi `montantNet` et `montantARecuperer`) ; `CycleResponse` : `modeRemise`, `resteARecevoir`, `montantAvance` ; régularisation sur un tour remis : `montantJackpot`, `montantCommission`, `montantNet` et le `montantRecu` des gagnants sont recalculés, notifications `COMPLEMENT_A_REMETTRE` (gestionnaire) et `JACKPOT_DISTRIBUE` (bénéficiaires). **Écarts assumés** : `ATTENDRE` → 409, option inapplicable → 400 ; `AVANCE_COMMISSION` est refusée (pas basculée d'office) quand la commission ne couvre pas le manque ; un remboursement d'avance seul ne notifie personne ; `CAISSE` attend B29.

- **Livré (2026-11-16), lot 4 — clôture de la tontine** : `PUT /v1/tontines/{id}/cloturer` (créateur, SUPER_ADMIN ; corps facultatif `forcer`), tontine `ACTIVE` ou `SUSPENDUE` → `TERMINEE` ; `BROUILLON` ou déjà `TERMINEE` → 400 `TONTINE_NON_CLOTURABLE`. Points en suspens → 409 `TONTINE_CLOTURE_A_CONFIRMER`, `data` : `toursNonRemis[]` (`cycleId`, `numeroCycle`, `statut` EN_COURS | EN_ATTENTE, `dateDebut`, `dateFin`), `toursSansGagnant[]` (tours remis dont les gagnants restent à désigner), `retards[]` (`membreId`, `firstName`, `lastName`, `echeancesManquees`, `montant`), `complements[]` (`cycleId`, `numeroCycle`, `resteARecevoir`, `montantAvance`), `cotisationsAValider` (nombre). Notification `TONTINE_PRETE_A_CLOTURER` au gestionnaire quand le dernier tour est remis (rotative : plus aucun tour en cours ou à venir, plus personne en attente d'un tour à ouvrir ou d'une désignation ; événementielle : distribution finale faite). **Décisions du porteur (2026-11-16)** : après une clôture forcée, un tour déjà commencé **se remet encore** et les retards s'encaissent (compléments compris), mais **plus aucun tour ne s'ouvre** ; une événementielle clôturée avant son terme reçoit sa **distribution finale immédiatement** sur les cotisations validées (sous-cycles à venir retirés) ; les **membres actifs sont prévenus** (`TONTINE_CLOTUREE`) ; les demandes d'adhésion en attente sont **refusées** et les priorités de jackpot actives **annulées** d'office, sans notification individuelle. **Écarts assumés** : un « retard » = échéance passée sans cotisation **validée** (une déclaration non encore validée compte donc à la fois dans `retards` et dans `cotisationsAValider`) ; seuls les membres ACTIFS sont comptés, hors échéances antérieures à leur adhésion ; `complements` signale ce qui reste dû au titre d'un tour (`resteARecevoir`) ou l'avance du gestionnaire non remboursée, l'app ne sachant pas si un complément déjà notifié a été remis en main propre ; les rappels quotidiens ignorent les tours d'une tontine terminée.

- **Livré (2026-11-27), lot 3 — tours ouverts à leur date et remise automatique** : V047. **Décision du porteur (2026-11-27)** : ce sont des préférences du gestionnaire, choisies à la création (`ouvertureTours`, `remiseAutomatique` dans `POST /v1/tontines`) et **modifiables à tout moment** dans `PATCH /v1/tontines/{id}/reglages` (tontine non terminée), dans les deux sens, avec effet sur les prochains tours et les prochaines remises.
  - `ouvertureTours` : tontines existantes `A_LA_REMISE` (inchangé) ; nouvelles `A_LA_DATE` par défaut. En `A_LA_DATE`, un traitement planifié (toutes les 5 min, heure de Dakar) ouvre chaque tour à sa `dateDebut`, remis ou non le précédent ; la remise d'un tour ouvre toujours aussi le suivant (paiement d'avance et remise anticipée `TOUS_PAYES` conservés). Rotative : plusieurs tours `EN_COURS` à la fois, `CYCLE_OUVERT` aux membres actifs. Passage à `A_LA_DATE` en cours : les tours dont la date est atteinte s'ouvrent au passage suivant ; retour à `A_LA_REMISE` : les tours déjà ouverts le restent.
  - **Événementielle** `A_LA_DATE` : à la date du sous-cycle suivant, l'app l'ouvre et clôture le précédent (aucun argent remis, aucune notification ; sous-cycles sautés clôturés aussi) ; il n'y a jamais plus d'un sous-cycle en cours. La **distribution finale reste toujours manuelle** (irréversible).
  - **Mode manuel** `A_LA_DATE` : `POST /cycles` possible sans avoir remis le tour en cours, à condition que `dateDebut` suive sa fin (sinon `CYCLE_ALREADY_IN_PROGRESS`) ; en `A_LA_REMISE`, règle historique (un seul tour en cours).
  - **Résumés** : le « tour en cours » est le plus récent des tours `EN_COURS` (`/me/summary`, `my-dashboard`, QR) ; `my-dashboard` liste les précédents non remis dans `toursARemettre[]` (`cycleId`, `numeroCycle`, `dateFin`) ; côté membre, leurs échéances impayées passent dans `echeancesARegulariser`.
  - `remiseAutomatique` (rotative, défaut `false`) : à l'échéance du tour (`echeanceAt`), l'app le remet avec l'option par défaut de la tontine (`modeRemise`) ; gagnants comme à une remise manuelle (MANUEL / HYBRIDE : `GAGNANTS_A_DESIGNER`). **Décision (2026-11-27)** : si l'option est inapplicable (ATTENDRE avec un manque, AVANCE_COMMISSION que la commission ne couvre pas), **rien n'est remis**, le gestionnaire est prévenu **une fois** (`REMISE_AUTO_IMPOSSIBLE`) et l'app retente à chaque cotisation validée ou saisie (donc ATTENDRE remet dès que le jackpot est réuni), plus une fois par heure pour les autres changements (réglage, membres, commission) ; le tour n'est pas recalculé toutes les 5 minutes. Événementielle → 400 `REMISE_AUTOMATIQUE_NON_DISPONIBLE`.
  - **Concurrence** : la tontine est verrouillée (`SELECT … FOR UPDATE`) pendant une remise (manuelle, automatique, `TOUS_PAYES`) et l'ouverture des tours : une seule à la fois, y compris entre instances.
  - **Écarts assumés** : l'audit des actions automatiques est au nom du gestionnaire (son réglage) ; le rappel quotidien de 8h et les rappels d'échéance portent sur chaque tour ouvert ; `totalCollecteToursEnCours` / `totalAttenduToursEnCours` cumulent tous les tours `EN_COURS`.
  - Tests : `ToursPlanifiesServiceImplTest`, `CycleServiceImplTest.OuvertureALaDate` / `RemiseAutomatique`, `TontineServiceImplTest.ReglagesOuvertureEtRemise`, IT `OuvertureToursIT`.

- **Migration** : `modeRemise: DISPONIBLE` pour les tontines existantes (= fonctionnement actuel : remise de ce qui est validé) ; seule différence, les retards deviennent régularisables.
- **Codes d'erreur** : `REMISE_JACKPOT_INCOMPLETE`, `MODE_REMISE_INDISPONIBLE`, `TONTINE_CLOTURE_A_CONFIRMER`, `TONTINE_NON_CLOTURABLE`.
- **Critères d'acceptation** :
  - 10 membres × 5 000 F/semaine, jackpot visé 500 000 F → 10 cotisations par tour ; commission 20 % → bénéficiaire 400 000 F si tout est payé ;
  - un membre manque 2 semaines : `ATTENDRE` → remise refusée ; `DISPONIBLE` → 392 000 F puis complément de 8 000 F à la régularisation ; `AVANCE_COMMISSION` → 400 000 F, commission 90 000 F puis 100 000 F après régularisation ;
  - le gestionnaire n'a pas remis le tour 1 : les membres paient quand même la 1ʳᵉ échéance du tour 2 ;
  - déclaration en attente à la clôture → validable ensuite ;
  - clôture de la tontine avec un retard en cours → 409 `TONTINE_CLOTURE_A_CONFIRMER`, puis `forcer: true` → `TERMINEE`.

### B34 — Tontine groupée (achat groupé d'un produit)
- **Écrans** : Créer une tontine (type « Groupée »), Fiche Tontine, Membres, Payer, Encaisser, À valider, Mon espace.
- **Besoin** : un vendeur (le gestionnaire) réunit des membres qui cotisent selon un rythme (journalier, hebdomadaire, quinzaine, mensuel ou libre, B26) ; **à la fin de la durée prévue, chaque membre reçoit le produit**. Ex. un lot de vêtements à 50 000 F par personne, 10 membres, 5 000 F par semaine → 10 semaines.
- **Périmètre (2026-11-13)** : collectif + cotisations récurrentes + argent qui circule en cotisations (mobile money) → dans le périmètre. **Hors périmètre** : suivi de créances grossiste → détaillant (relation à deux, crédit commercial), catalogue, stock, livraison. La version « un produit par tour » existe déjà : c'est la ROTATIVE.
- **Décisions (porteur du projet, 2026-11-13)** :
  - **un produit unique**, identique pour tous les membres (même prix, même cotisation) ;
  - **remise à la fin** de la durée prévue ; le gestionnaire peut aussi remettre plus tôt à un membre qui a tout payé ;
  - la **remise se fait hors de l'app** : l'app l'enregistre mais ne la bloque jamais ; remettre à un membre qui n'a pas tout payé est la décision du gestionnaire (l'app affiche le reste dû) ;
  - le **vendeur est le gestionnaire** de la tontine ; **aucune commission** (sa marge est dans le prix).
- **Création** (`tontineType: GROUPEE`) :
  ```json
  "produit": { "nom": "Lot de 3 boubous", "description": "Bazin, tailles au choix", "prix": 50000 },
  "montant": 5000                       // ou "nombreEcheances": 10
  ```
  - rythme et échéances : B26 ; un seul tour de N échéances (modèle B32), N = `prix` ÷ `montant` (arrondi au-dessus, dernière échéance = reste) ou `montant` déduit de `nombreEcheances` (`Montants.repartir` : somme exacte) ; la simulation B26 renvoie N, le montant de chaque échéance et la date de fin ;
  - `ordreBeneficiaire`, `nombreGagnants`, commissions : non applicables (commission → 400 `COMMISSION_NON_APPLICABLE`, y compris `commissions` à la création B30) ;
  - `produit` obligatoire pour ce type (`PRODUIT_OBLIGATOIRE`) ; prix en francs entiers (S02).
- **Paiements et retards** : règles B32/B33 (échéance en cours, régularisation d'une échéance passée, ponctualité S01, rappels B26) ; « tout payé » = toutes les échéances validées.
- **Remise du produit** (suivi uniquement) :
  - `PUT /v1/tontines/{id}/membres/{membreId}/remise-produit` (créateur, SUPER_ADMIN) : `{ "dateRemise"?, "note"? }` → enregistre la remise (auteur, date) ; réponse avec `resteDu` ; aucune vérification bloquante ;
  - `DELETE` du même chemin : annule une remise saisie par erreur (motif, tracé) ;
  - `PUT /v1/tontines/{id}/remise-produit/confirmer` (le membre) : confirme avoir reçu le produit (trace utile en cas de désaccord, qui reste hors plateforme) ;
  - notifications : `PRODUIT_REMIS` au membre ; `PRODUIT_A_REMETTRE` au gestionnaire quand un membre a tout payé et à la fin de la durée prévue.
- **Lecture** :
  - `TontineResponse` et aperçu d'invitation : `produit` (nom, description, prix), `nombreEcheances`, date de fin ;
  - `GET /membres` : par membre `montantPaye`, `resteDu`, `toutPaye`, `produitRemis` (date), `remiseConfirmee` ; filtre `?produitRemis=true|false` ;
  - `my-dashboard` : `produitsARemettre` (tout payé, non remis), `produitsRemis`, `resteDuTotal` ;
  - `/me/summary` : mon reste dû, mes échéances, produit remis ou non.
- **Fin** : quand tous les produits sont remis, l'app suggère la clôture (B33, `TONTINE_PRETE_A_CLOTURER`).
- **Migration** : colonnes `tontines.produit_nom`, `produit_description`, `produit_prix` ; `tontine_membres.produit_remis_le`, `produit_remis_par`, `produit_remise_note`, `produit_remise_confirmee_le` ; valeur `GROUPEE` de `TontineType`. Aucun effet sur les tontines existantes.
- **Dépendances** : B26 (rythme), B32 (échéances d'un tour), B33 (régularisation, clôture). À faire après B33.
- **Codes d'erreur** : `PRODUIT_OBLIGATOIRE`, `COMMISSION_NON_APPLICABLE`.
- **Critères d'acceptation** :
  - produit à 50 000 F, 5 000 F par semaine le dimanche, 10 membres → 10 échéances, fin au 10ᵉ dimanche, collecte prévue 500 000 F ;
  - produit à 50 000 F, 3 échéances → 16 667 + 16 667 + 16 666 F ;
  - membre ayant tout payé → `PRODUIT_A_REMETTRE` au gestionnaire ; remise saisie → `PRODUIT_REMIS` au membre, qui peut confirmer ;
  - remise à un membre avec 10 000 F de reste dû → acceptée, `resteDu` = 10 000 F affiché ;
  - commission sur une tontine groupée → 400 `COMMISSION_NON_APPLICABLE`.

### B35 — Plusieurs parts par membre (rotatives et groupées)
- **Écrans** : Créer une tontine, Réglages, Membres (ajout, parts), Invitation / demande d'adhésion, Payer, Encaisser, Fiche Tontine, Mes jackpots.
- **Besoin (porteur du projet, 2026-11-13)** : dans une rotative, un membre peut prendre **plusieurs parts**. Ex. jackpot de 1 000 000 F à la fin du mois, part de 100 000 F → 10 parts ; 8 membres à 1 part + 1 membre à 2 parts (200 000 F par mois) = 9 personnes, 10 parts. C'est fréquent.
- **Paramètres demandés à la création** : `partsMaxParMembre` (nombre de parts maximum pour un adhérent) et `membresMinimum` (nombre de personnes requis pour démarrer).
- **Changement de modèle** : l'unité de la rotative devient la **part**, plus la personne.
  - nombre de tours = parts ÷ `nombreGagnants` (aujourd'hui : membres ÷ gagnants) ; jackpot = `montant` (par part) × parts ;
  - cotisation due par un membre = `montant` × ses parts, à chaque échéance (une seule cotisation par membre et par échéance) ;
  - un membre à 2 parts occupe **2 places** dans l'ordre de passage et peut recevoir **2 jackpots** ; `aRecuJackpot` devient « parts servies / parts détenues » ;
  - champs proposés : `tontines.nombre_parts` (parts attendues, remplace `nombreMembres` comme base du calcul des tours), `parts_max_par_membre`, `membres_minimum` ; `tontine_membres.nombre_parts` (défaut 1) ; une ligne par part servie (tour, montant) ;
  - **activation** : refusée tant que les parts attribuées ≠ `nombreParts` ou que les personnes < `membresMinimum` (codes à définir) ;
  - **migration** : chaque membre existant = 1 part, `nombreParts` = `nombreMembres` → aucun changement de comportement.
- **Impacts** : désignation des gagnants (ordre, tirage, choix, hybride), priorités de jackpot (par part), clôture et remise (B33), jackpot visé (B32 : calcul sur les parts), demandes d'adhésion (B17 : nombre de parts souhaité, places restantes en parts), récapitulatifs, `/me/summary`, `/me/jackpots`, tableaux de bord, ponctualité (par membre), amendes (B27).
- **Périmètre** : collectif + cotisations récurrentes + plus de cotisations qui circulent → dans le périmètre.
- **Décisions (porteur du projet, 2026-11-13)** :
  1. **un seul jackpot à la fois** : un membre à plusieurs parts ne reçoit jamais deux jackpots au même tour ; ses parts sont servies à des tours différents (y compris quand `nombreGagnants` > 1 : un membre ne peut pas être deux fois gagnant d'un même tour ; tirage, choix et priorités le respectent) ;
  2. **pas de demi-part** dans l'app : quand deux personnes se partagent une part, une seule est inscrite et en porte la responsabilité (le partage se règle hors de l'app) ;
  3. **parts figées à l'activation** (modifiables en BROUILLON seulement) ;
  4. **paiement partiel = cotisation en retard** : l'app ne sait pas quelle part est payée ; la cotisation due est `montant` × parts, une déclaration d'un autre montant est refusée (`AMOUNT_MISMATCH`, comme le montant fixe actuel) et la cotisation reste due.
- **Retrait d'un membre en cours de rotative** (règle générale, avec ou sans parts) :
  - **n'a pas encore reçu de jackpot** : le gestionnaire choisit le remboursement de ses cotisations validées : **à la fin de la tontine** ou **sans attendre** ; l'app enregistre le montant dû, le mode choisi, puis la date de remboursement déclarée par le gestionnaire (suivi uniquement : le remboursement se fait hors de l'app) ;
  - **a déjà reçu un jackpot** : **litige, géré hors de l'app** (l'app passe le membre SORTI et affiche ses échéances restantes, sans autre action) ;
  - endpoint : `DELETE /membres/{membreId}` (ou `PATCH …/statut` SORTI) accepte `remboursement: FIN_DE_TONTINE | IMMEDIAT` quand le membre n'a reçu aucun jackpot ; `PUT /membres/{membreId}/remboursement` enregistre le remboursement effectué ; notifications au membre.
- **Décisions complémentaires (2026-11-13)** :
  - **retrait réservé au gestionnaire** : une tontine en cours ne propose **jamais** au membre de se retirer lui-même (sécurité) ; seul le gestionnaire (ou le SUPER_ADMIN) passe un membre SORTI. *Déjà le cas dans le code : à conserver.*
  - **plusieurs gagnants par tour** : le gestionnaire fixe `nombreGagnants` dans les réglages de création (existe déjà, défaut 1, modifiable en BROUILLON) ; l'app impose des limites cohérentes (voir point 8) ; avec les parts : nombre de tours = parts ÷ gagnants, et un membre n'est jamais deux fois gagnant d'un même tour ;
  - **parts en tontine groupée** (B34) : **oui, si le gestionnaire l'a configuré** (`partsMaxParMembre` > 1) : un membre à 2 parts achète 2 produits, cotise 2 × le montant et reçoit 2 produits → B35 passe **avant** B34 ;
  - **parts non servies d'un membre sorti** : **au choix du gestionnaire**, au moment du retrait : (a) un nouveau membre les reprend, (b) le gestionnaire les reprend, (c) le nombre de tours diminue (jackpots suivants recalculés) ; l'app montre l'effet de chaque choix avant validation ;
  - **reprise par un nouveau membre** (et plus largement **adhésion à une rotative en cours**) : par défaut, le nouveau membre **paie les cotisations des échéances déjà passées** pour suivre le flux (rattrapage, régularisation B33) ; le gestionnaire peut choisir de ne pas l'exiger ;
  - **révisé le 2026-11-28 (porteur du projet), pratique habituelle** : un remplaçant **ne paie pas** les cotisations passées du membre sorti, il cotise simplement jusqu'à la fin ; quand il reçoit le jackpot, le gestionnaire **prélève sur ce jackpot la somme déjà cotisée par le membre sorti** et la lui rend, le reste revenant au remplaçant (ex. reprise au tour 6 : le remplaçant verse 5 × 50 000 = 250 000 F, reçoit 500 000 F, rend 250 000 F au membre sorti et garde 250 000 F) ; personne d'autre n'est touché. À reprendre avec B35 (commission éventuelle sur ce remboursement à préciser) ;
  - **remboursement** = cotisations **validées par le gestionnaire** ; si le gestionnaire a configuré une **pénalité d'abandon** (nouveau type de commission `PENALITE_ABANDON`, en **montant fixe ou en pourcentage** des cotisations remboursées, au choix du gestionnaire), elle est déduite et lui revient ;
  - **limites du nombre de gagnants** : `1 ≤ nombreGagnants ≤ parts ÷ 2` (au moins 2 tours) ; si les parts ne se divisent pas exactement (ex. 10 parts, 3 gagnants), le **dernier tour a moins de gagnants** (comportement actuel conservé), affiché par la simulation.
- **Codes d'erreur** (à nommer à l'implémentation) : parts au-delà de `partsMaxParMembre`, activation sans toutes les parts ou sous `membresMinimum`, `nombreGagnants` hors limites.
- **Dépendances** : B32/B33 (échéances, régularisation, remise) ; **avant B34**.

---

## 7. Épargne déjà commencée, retraits, et correctifs (2026-11-21)

> Origine : un gestionnaire démarre vers le 24-25/11/2026 une **épargne journalière de 2 000 F** (type `EVENEMENTIELLE`, chacun récupère sa mise, sans commission), déjà tenue 21 jours sur un cahier, avec des membres sans smartphone (`PRE_ENROLLED`, espèces saisies par le gestionnaire) qui peuvent demander leur argent avant la fin.
> Diagnostic : `Docs/diagnostic/2026-11-reprise-et-retraits.md` (commit `76ea873`). Correctifs : `Docs/diagnostic/2026-11-correctifs-b43-b46.md` (branche `fix/b43-b46-distribution-cloture`). Contrôle de la production : `Docs/diagnostic/controle-b43.sql` (lecture seule).

### 7.1 Correctifs P0 (faits le 2026-11-21, décisions validées par le porteur du projet)

#### B43 — Distribution finale de toutes les cotisations validées
- **Bug** : la distribution finale d'une événementielle ne retenait que les membres `ACTIF` ; les cotisations `VALIDE` des membres SORTI, SUSPENDU ou retirés n'étaient attribuées à personne, et le jackpot du dernier sous-cycle ne correspondait plus au total encaissé.
- **Règle** : toute cotisation `VALIDE` revient à son membre, quel que soit son statut ou sa suppression logique ; commissions au prorata, `montantJackpot`, `montantCommission`, `montantNet` sur le total réellement encaissé ; même règle pour la clôture anticipée (`PUT /tontines/{id}/cloturer` + `forcer`).
- **Décision 1** : les membres non actifs qui reçoivent une part sont **notifiés** comme les autres (in-app `DISTRIBUTION_FINALE` + WhatsApp `JACKPOT`), y compris un membre retiré : ils doivent savoir qu'une somme leur revient.
- **Production** : lancer `controle-b43.sql` pour repérer les tontines déjà distribuées avec un écart (tontine, membre, statut, montant non distribué).

#### B44 — Aucune nouvelle cotisation pour un membre non actif
- **Règle** : déclaration du membre et saisie du gestionnaire refusées pour un membre `SORTI` ou `SUSPENDU` → 400 `MEMBRE_INACTIF` (régularisation d'un tour remis comprise).
- **Décision 2** : une cotisation **déjà enregistrée** (EN_ATTENTE, EN_RETARD) d'un membre suspendu ou sorti entre-temps reste **validable, refusable et corrigeable** : l'argent a été remis avant.
- **Décision 3** : un retard d'un membre **SORTI** ne se régularise pas tel quel : le gestionnaire le réactive, encaisse, puis le repasse SORTI.

#### B45 — Garde-fou de date à la clôture d'un tour
- **Règle** (heure de Dakar) :
  - tour dont la `dateDebut` n'est pas atteinte → 400 `TOUR_NON_COMMENCE` ;
  - **exception rotative** : si tous les membres actifs ont déjà payé toutes les échéances du tour, la remise reste permise (remise anticipée ; `TOUS_PAYES` en AUTOMATIQUE comme en MANUEL) ;
  - rotative commencée : clôture toujours possible avant son échéance (remise anticipée, options de remise B33) ;
  - **dernier sous-cycle d'une événementielle** : refusé avant sa `dateFin` (date de l'événement) → 400 `CLOTURE_FINALE_PREMATUREE` ; la fin anticipée volontaire passe par « Clôturer la tontine » (confirmation `forcer`).
- **Décision 5** : blocage du dernier sous-cycle jusqu'à sa **`dateFin`** (et non son `dateDebut`), pour qu'une événementielle hebdomadaire ou mensuelle ne distribue pas jusqu'à un mois trop tôt.
- **Front** : désactiver « Clôturer le tour » avant `dateDebut` (sauf rotative `tousPayes`) ; sur `CLOTURE_FINALE_PREMATUREE`, proposer « Clôturer la tontine ».

#### B46 — Date de début passée
- **Règle** : `dateDebut` antérieure à aujourd'hui (heure de Dakar) → 400 `DATE_DEBUT_PASSEE` à la **création**, à la **modification** (BROUILLON) et à l'**activation** quand elle génère les tours (événementielle, rotative AUTOMATIQUE). Rotative MANUEL et réactivation d'une tontine suspendue : non concernées.
- **Décision 4** : à l'activation tardive, **refus** (le gestionnaire corrige la date puis réactive), pas de décalage automatique : le calendrier annoncé aux membres ne change jamais à leur insu.
- **Front** : à la création, le code d'une date passée devient `DATE_DEBUT_PASSEE` (au lieu de `VALIDATION_ERROR`) ; à l'activation, ouvrir la modification de la date.
- Une vraie reprise de tontine commencée relève de B41.

### 7.2 Suites décidées ou à décider

#### B47 — Pas de paiement sur un sous-cycle événementiel pas encore commencé (décision 6, fait le 2026-11-21)
- **Constat** : quand le gestionnaire clôture le jour J, le sous-cycle J+1 passe EN_COURS immédiatement et accepte déjà un paiement (la 1ʳᵉ échéance d'un tour est toujours ouverte). B45 n'interdit que sa *clôture* avant son jour.
- **Règle** : déclaration et saisie refusées sur un **sous-cycle événementiel** dont la `dateDebut` n'est pas atteinte → 400 `ECHEANCE_NON_OUVERTE` (code existant : « on ne paie pas d'avance »), contrôle dans `CotisationServiceImpl#verifierTourPayable` (heure de Dakar).
- **Rotatives exclues** : le paiement d'avance d'un tour pas commencé y reste permis, car c'est lui qui rend possible la remise anticipée `TOUS_PAYES` décidée en B45 (confirmé le 2026-11-21).
- **Tests** : `CotisationServiceImplTest.SousCycleNonCommence` (événementielle refusée, jour même accepté, rotative d'avance acceptée), IT `ClotureTontineIT#paiementJourNonCommence`.

#### B48 — Récapitulatifs cohérents avec la distribution (fait le 2026-11-21)
- **Constat** : depuis B43, un membre SORTI qui a cotisé reçoit sa part, mais `GET /cotisations/recap-total` et `GET /cotisations/recap/{cycleId}` excluent toujours les membres `SORTI` : leurs totaux ne correspondent plus à la distribution.
- **Décision** : paramètre **`?inclureSortis=true`** (défaut `false` : comportement actuel inchangé tant que le front ne l'envoie pas) :
  - `recap-total` avec `inclureSortis=true` : ajoute les membres SORTI **qui ont au moins une cotisation VALIDE** (la ligne porte déjà `statutMembre`, le front les grise) ;
  - récap par tour avec `inclureSortis=true` : ajoute un membre SORTI s'il a une cotisation **sur ce tour** (EN_ATTENTE, VALIDE ou EN_RETARD ; une cotisation REFUSE ne compte pas) ;
  - membres retirés (`DELETE`, `deletedAt`) : toujours exclus des récaps ; ils n'apparaissent que dans la distribution (où ils reçoivent leur part).
- **Réalisation** : `CotisationService#getTontineRecapTotal` / `#getCycleRecap` (surcharges avec `inclureSortis`, les signatures historiques délèguent avec `false`), `TontineMembreSpecifications#horsSortisSaufCotisants`. Tests : `CotisationServiceImplTest.RecapsAvecSortis`, IT `CotisationParcoursIT#recapsInclureSortis`.

#### B51 — Répartition finale relisible (FR23) — fait le 2026-11-23, à mettre en production
- **Constat (front, FR23)** : la répartition finale n'était renvoyée qu'une fois, dans la réponse de la clôture du dernier sous-cycle, et jamais après une clôture forcée de la tontine.
- **Livré** :
  - `GET /v1/tontines/{id}/distribution` : lignes de `distributions_evenementielles` (membre, `statutMembre`, `montantCotise`, `montantCommission`, `montantRetire`, `montantNet`), totaux (`totalCotise`, `totalCommission`, `totalRetire`, `totalNet`), `nombreMembres`, `dateDistribution`, `cycleId`. Gestionnaire et SUPER_ADMIN : toutes les lignes ; membre : sa ligne et les totaux ; tiers : 403 ; rotative : 400 ; pas encore distribuée : 404 `DISTRIBUTION_NON_FAITE`.
  - `distributionParMembre` aussi dans `GET …/cycles/{id}` pour le sous-cycle qui a fait la distribution (le membre n'y voit que sa part), et dans la réponse de `PUT /tontines/{id}/cloturer` quand elle déclenche la distribution (champ absent sinon).
- **Réalisation** : `DistributionService(Impl)`, `DistributionMapper`, `CycleServiceImpl#distributionRelue`, `CycleService#distribuerMaintenant` renvoie désormais la répartition. Tests : `DistributionServiceImplTest`, `CycleServiceImplTest.RepartitionRelisible`, `ClotureTontineServiceImplTest.RepartitionDansLaReponse`, IT `DistributionFinaleIT`.

### 7.3 Conceptions (à planifier, détail dans le diagnostic du 2026-11-21)

#### B41 — Reprise d'une tontine déjà commencée
- **Option recommandée** : **solde d'ouverture par membre** (une ligne par membre, copiée du cahier), puis en option un import détaillé membre × jour (CSV).
- **Modèle** : `tontines.date_debut_reelle` (date du cahier, affichée) ; `cotisations.origine` (`DECLARATION`, `SAISIE`, `REPRISE`) ; un **tour de reprise** n° 0, TERMINE, sans échéance, qui porte les soldes (`VALIDE`, origine `REPRISE`) : ils entrent dans la distribution et les totaux sans déclencher rappels, ponctualité (`Ponctualite.REPRISE`), retards ni amendes.
- **Règles** : gestionnaire ou SUPER_ADMIN ; avant la première distribution ; `dateDebutReelle` ≥ `dateDebut` − 366 j ; reprise **figée** (au premier tour clôturé ou à la demande) puis non modifiable (`REPRISE_FIGEE`) ; **aucune notification rétroactive** ; tout est audité.
- **Endpoints** : `PUT` / `GET /v1/tontines/{id}/reprise`, `POST /v1/tontines/{id}/reprise/figer`, puis `POST /v1/tontines/{id}/reprise/import` (lot 3).
- **Lots** : 0 (contrôle de `dateDebut` au PUT) **couvert par B46** · 1 soldes d'ouverture (3 à 4 j) · 2 affichage et activité (1 j) · 3 import détaillé (3 j).
- **Lot 1 — fait le 2026-11-27, à mettre en production** (V048). **Décisions du porteur (2026-11-27)** : gel **manuel** (`POST /reprise/figer`) ou **automatique au premier retrait ou à la distribution finale** (pas à la clôture d'un sous-cycle, qu'une épargne journalière fait chaque jour) ; au gel, chaque membre reçoit son solde de départ **in-app et WhatsApp** (`SOLDE_DEPART`, famille WhatsApp `JACKPOT`, active par défaut, car `COTISATION` est désactivée) ; **aucune limite** dans le passé pour la date du cahier (seulement antérieure à `dateDebut`) ; **rotatives refusées** (`REPRISE_NON_AUTORISEE`).
  - `PUT /v1/tontines/{id}/reprise` `{dateDebutReelle, soldes:[{membreId, montant, note}]}` remplace l'ensemble (soldes créés, modifiés ou retirés, chacun audité) ; `GET` (gestionnaire : tout ; membre : son solde et le total ; `statut` AUCUNE | OUVERTE | FIGEE) ; `POST …/reprise/figer` (sans effet si déjà figée).
  - Tour de reprise n° 0 (TERMINE, sans échéance, du cahier à la veille de `dateDebut`) : saisissable dès le BROUILLON, il n'empêche pas la génération des tours à l'activation ; aucun paiement dessus (`TOUR_DE_REPRISE`) ; exclu des tours générés / payés de `/me/summary`.
  - `cotisations.origine` (`DECLARATION` | `SAISIE` | `REPRISE`, reprise en base selon `enregistre_par`) dans `CotisationResponse` ; `Ponctualite.REPRISE` ; `TontineResponse.dateDebutReelle` et `repriseFigee` ; retraits datés depuis le début du cahier.
  - Codes : `REPRISE_NON_AUTORISEE`, `REPRISE_FIGEE`, `REPRISE_DATE_INVALIDE`, `TOUR_DE_REPRISE`.
  - Reporté au lot 2 : type `REPRISE` dans `/me/activite` (en attendant, un solde de départ y apparaît comme une cotisation validée à la date de saisie), colonne `Origine` dans l'export CSV, `soldeReprise` dans `/me/summary`.
- **Lot 2 — fait le 2026-11-27, à mettre en production** (aucune migration) : `/me/activite` présente un solde de départ comme `REPRISE` (libellé « Solde de départ (cahier) <tontine> »), **daté du début du cahier** (et non du jour de saisie), donc en bas du fil ; filtre `?type=REPRISE` ; export CSV des cotisations : colonne `Origine` en fin de ligne (« Déclarée par le membre », « Saisie par le gestionnaire », « Reprise du cahier » ; colonnes précédentes inchangées) ; `/me/summary` : `soldeReprise` par tontine (déjà inclus dans `totalCotiseValide`, absent sans reprise) et `dateDebutReelle`. Tests : `CotisationServiceImplTest` (export), `MeServiceImplTest` (résumé), IT `RepriseIT` et `CotisationParcoursIT`.
  - Tests : `RepriseServiceImplTest`, compléments `CotisationServiceImplTest`, `RetraitEpargneServiceImplTest`, `CycleServiceImplTest`, `TontineServiceImplTest`, IT `RepriseIT`.
- **Lot 3 — fait le 2026-12-19** (branche `feature/b41-lot3-import-cahier`, aucune migration). **Décisions du porteur (2026-12-19)** : **tout ou rien** avec un mode **simulation** ; ligne dont le numéro n'est pas membre de la tontine **rejetée** (pas de création de membre à l'import) ; **même membre et même jour deux fois : rejeté** ; correction par **annulation puis réimport**.
  - `POST /v1/tontines/{id}/reprise/import` (multipart, champ `fichier`, `?simulation=true`) : CSV `telephone;date;montant;note` (note facultative ; `;`, `,` ou tabulation ; UTF-8 ou Windows-1252, BOM accepté ; en-têtes synonymes `tel`, `jour`, `somme`, `commentaire`…) ; dates `JJ/MM/AAAA` ou `AAAA-MM-JJ` ; montants en francs entiers (`1 000`, `2500 F` acceptés) ; numéro complet ou 9 chiffres locaux ; 1 Mo et 10 000 lignes au plus (413 `FICHIER_TROP_VOLUMINEUX`).
  - Réponse `RepriseImportResponse` : `simulation`, `importe`, `nombreLignes`, `lignesAcceptees`, `lignesRejetees`, `total`, `nombreMembres`, `premiereDate`, `derniereDate`, `lignes[]` (`numero` = ligne du fichier, en-tête = 1 ; membre reconnu ; `acceptee`, `motif` : `CHAMP_MANQUANT`, `TELEPHONE_INVALIDE`, `MEMBRE_INCONNU`, `MEMBRE_AMBIGU`, `DATE_INVALIDE`, `DATE_NON_ANTERIEURE`, `DATE_FUTURE`, `MONTANT_INVALIDE`, `NOTE_TROP_LONGUE`, `DOUBLON` ; `message` lisible). Une ligne rejetée : 400 `REPRISE_IMPORT_REJETE`, le même rapport dans `data`, rien d'écrit.
  - Chaque versement : cotisation VALIDE `REPRISE` sur le tour n° 0, datée de son jour ; `dateDebutReelle` = plus ancien versement ; audit résumé ; aucune notification.
  - Soldes (lot 1) et import s'excluent : 409 `REPRISE_DEJA_SAISIE` (`data.mode` = `SOLDES` | `IMPORT`), dans les deux sens. `DELETE …/reprise/import` retire l'import (audité) tant que la reprise n'est pas figée.
  - `GET …/reprise` : `mode`, `nombreLignes` ; un solde par membre (total, `nombreLignes`, `premiereDate`, `derniereDate`) — le front n'a rien à changer pour l'affichage existant. Gel : un `SOLDE_DEPART` par membre avec son total (le montant s'affiche désormais sans décimales).
  - `/me/activite` : chaque versement importé à sa date (`REPRISE`).
  - Codes ajoutés : `REPRISE_FICHIER_INVALIDE`, `REPRISE_IMPORT_REJETE`, `REPRISE_DEJA_SAISIE`, `FICHIER_TROP_VOLUMINEUX`. Exemple : `Docs/exemples/reprise-cahier-exemple.csv`.
  - Tests : `CahierCsvTest` (lecture et contrôle, 30), `RepriseServiceImplTest` (+7), IT `RepriseIT.importDuCahier`.

#### B42 — Retraits anticipés (épargne événementielle)
- **Modèle** : table `retraits_epargne` (membre, `PARTIEL` | `TOTAL`, montant, frais, statut `DEMANDE` → `ACCEPTE` → `REMIS` ou `REFUSE` / `ANNULE`, origine `MEMBRE` | `GESTIONNAIRE`, méthode + référence, auteurs, dates) ; réglage `regle_retrait` (`INTERDIT` pour l'existant, `LIBRE`, `APRES_JOURS`, `AVEC_FRAIS`) ; `tontine_membres.solde_le` pour un membre soldé (pas de nouveau statut).
- **Solde** = cotisations validées − retraits remis (montant + frais) ; distribution finale sur le solde ; membre soldé : plus de rappels ni de cotisation due.
- **Endpoints** : `POST /v1/tontines/{id}/retraits` (demande du membre), `POST …/retraits/admin` (saisie directe, `REMIS`), `PUT …/{rid}/accepter|remettre|refuser`, `DELETE …/{rid}`, `GET …/retraits`, `GET …/membres/{mid}/solde` ; notifications `RETRAIT_DEMANDE`, `RETRAIT_ACCEPTE`, `RETRAIT_REMIS`, `RETRAIT_REFUSE`.
- **Lien B29** : un retrait est un mouvement sortant de la caisse commune ; la table est conçue pour être journalisée par B29 sans migration destructive.
- **Lots** : 0 (distribution de tous les membres) **couvert par B43** · 1 retraits saisis par le gestionnaire + solde + distribution (3 à 4 j) · 2 demande du membre et notifications (2 j) · 3 règles, exports, activité, tableaux de bord (2 à 3 j).
- **Lot 2 — fait le 2026-11-28, à mettre en production** (V049). **Décisions du porteur (2026-11-28)** : l'acceptation est **facultative** (le gestionnaire peut remettre directement une demande, ou d'abord l'accepter puis la remettre) ; chaque étape est notifiée **in-app et WhatsApp** (famille `JACKPOT`).
  - `POST /v1/tontines/{id}/retraits` (membre, pour lui-même) → `DEMANDE`, origine `MEMBRE` : mêmes règles que la saisie (épargne ouverte, règle `LIBRE`, membre non soldé, partiel ≤ solde, total = tout le solde) ; une seule demande en cours par membre (409 `RETRAIT_DEJA_EN_COURS`, index unique partiel) ; `RETRAIT_DEMANDE` au gestionnaire.
  - `PUT …/retraits/{rid}/accepter` (`DEMANDE` → `ACCEPTE`, `RETRAIT_ACCEPTE`), `PUT …/remettre` (`DEMANDE` ou `ACCEPTE` → `REMIS` avec `methodePaiement`, référence, `dateRemise` : contrôles de la saisie au moment de la remise, un total porte sur tout le solde à cette date, reprise B41 figée, `RETRAIT_REMIS`), `PUT …/refuser` (`motif` obligatoire, `RETRAIT_REFUSE`) ; sinon `RETRAIT_NOT_PENDING`.
  - `DELETE …/retraits/{rid}` : le membre retire sa demande en cours (motif facultatif) ; le gestionnaire peut aussi l'annuler ; un retrait remis reste annulable par le gestionnaire seul, motif obligatoire (`VALIDATION_ERROR`).
  - Distribution finale (normale ou clôture forcée) : les demandes encore en cours sont annulées d'office (« Distribution finale faite »), sans notification.
  - `/me/summary` : `retraitEnCours` (`retraitId`, `statut`, `nature`, `montant`, `demandeLe`) ; `my-dashboard` : `retraitsEnAttente` par tontine.
  - **Écart assumé** : la demande ne réserve pas le montant ; le solde est revérifié à la remise. Pas de notification quand le membre retire sa demande.
  - Tests : `RetraitEpargneServiceImplTest.DemandeDuMembre`, compléments `CycleServiceImplTest`, `MeServiceImplTest`, `AdminDashboardServiceImplTest`, IT `RetraitsEpargneIT#demandeDuMembre`.
- **Lot 1 — fait le 2026-11-23, à mettre en production** (détail : `Docs/diagnostic/2026-11-b51-b42-lot1.md`) :
  - V044 : table `retraits_epargne`, `tontine_membres.solde_le`, `distributions_evenementielles.montant_retire` (reprise 0), `tontines.regle_retrait` (reprise `INTERDIT` ; une nouvelle événementielle est `LIBRE`, une rotative `INTERDIT`) ; modifiable dans `PATCH /tontines/{id}/reglages` (événementielle seulement).
  - `POST /v1/tontines/{id}/retraits/admin` (créé `REMIS`, `dateRemise` passée permise pour reporter le cahier), `GET …/retraits?membreId=&statut=` (le membre ne voit que les siens), `DELETE …/retraits/{rid}` `{motif}` (→ `ANNULE`, avant la distribution), `GET …/retraits/export` (CSV), `GET …/membres/{mid}/solde`.
  - Retrait total → membre **soldé** (`soldeLe`) : plus de cotisation (`MEMBRE_SOLDE`), ni rappel (8h et B26), ni `COTISATIONS_MANQUANTES` ; il reste dans les listes et récaps.
  - Distribution finale : `net = cotisé − commission − retiré`, commission au prorata de ce qui est réellement distribué ; ligne à 0 conservée pour un membre soldé (sans notification). Clôture forcée : même calcul.
  - `RETRAIT_REMIS` (in-app + WhatsApp famille `JACKPOT`), sauf si `dateRemise` date de plus de 24 h. `/me/summary` et `recap-total` : `totalRetire`, `solde`, `soldeLe` (événementielle). `MembreResponse.soldeLe`.
  - Retrait total refusé tant que le membre a des cotisations EN_ATTENTE ou EN_RETARD (`RETRAIT_COTISATIONS_EN_ATTENTE`, décision du 2026-11-23) : un membre soldé ne retrouve jamais un solde positif. Un retrait partiel ne s'annule pas tant que le membre est soldé. Export du récap total : reporté au lot 3.
  - Codes : `RETRAIT_INTERDIT`, `RETRAIT_SOLDE_INSUFFISANT` (`data.solde`), `MEMBRE_SOLDE`, `RETRAIT_NON_ANNULABLE`, `RETRAIT_NON_DISPONIBLE`, `RETRAIT_COTISATIONS_EN_ATTENTE` (`data.cotisationsEnAttente`).

### 7.4 Règles d'abandon déclarées à la création (B56, décidé le 2026-11-28)

#### B56 — Abandon de cotisation et retrait : règles convenues avec les participants

- **Constat (porteur du projet, 2026-11-28)** : dans la réalité, le gestionnaire annonce à la création, en accord avec les participants, ce qui se passe quand un membre arrête de cotiser ou retire son argent. L'app doit enregistrer ces règles dès la création et les appliquer.
- **Règles métier** :

| | Événementielle | Rotative, membre sans jackpot reçu |
|---|---|---|
| Remboursé à la **clôture définitive** (date où chacun reçoit son dû) | ✅ | ✅ |
| Remboursé **tout de suite** (sans impact sur les autres) | ✅ (retrait B42) | ❌ ignoré par l'app (trop complexe quand des jackpots sont déjà versés) |
| **Commission de retrait** (fixe ou %) | ✅ | ✅ |
| Commission versée **au gestionnaire** ou **à la tontine** (partagée entre les membres à la fin, comme les amendes) | ✅ | ✅ |

  Rotative, membre qui a **déjà reçu son jackpot** : litige géré hors de l'app (décision du 2026-11-13, inchangée).

- **Décisions (2026-11-28)** :
  1. règles déclarées **à la création** (`CreateTontineRequest`), modifiables **en BROUILLON seulement** (convenues avant le démarrage, figées à l'activation, comme le rythme) ; affichées dans `TontineResponse` et l'aperçu d'invitation (B16) ;
  2. **le gestionnaire choisit à la création** à qui revient la commission de retrait : **à lui-même** ou **à la tontine** ; dans ce second cas, elle est partagée **à parts égales** entre les membres restés jusqu'à la clôture (`Montants.repartir`, franc de reste aux premiers) ;
  3. rotative : le montant dû au membre sorti sans jackpot (**cotisations validées − commission**) est **suivi** : affiché au gestionnaire et au membre, listé dans les points en suspens de la clôture de la tontine (B33 lot 4), membre prévenu ; le gestionnaire le **marque remboursé** (moyen, référence, date) une fois l'argent remis hors de l'app. **Qui rembourse (règle générale confirmée le 2026-11-28)** : pas de circuit à part, un **tour de remboursement** en fin de tontine. Après le départ d'un membre non servi, les jackpots suivants baissent (moins de cotisants, déjà le calcul du jackpot prévu) ; au tour de remboursement, **chaque membre paie la différence entre le jackpot reçu et ce qu'il a cotisé sur les tours normaux** (ceux qui ont reçu un jackpot plus gros que leurs versements), et **chaque membre sorti reçoit ce qu'il a versé** (moins la commission éventuelle). Chacun retombe à zéro.
     - *Exemple 1* : 10 membres × 50 000 F, X part après 5 jackpots. Tours 1–5 : 500 000 F (10 cotisants) ; tours 6–9 : 450 000 F (9 cotisants) ; tour 10 = remboursement : seuls les gagnants 1–5 cotisent 50 000 F chacun → 250 000 F à X. Bilan : gagnants 1–5 versent 500 000 / reçoivent 500 000 ; gagnants 6–9 : 450 000 / 450 000 ; X : 250 000 / 250 000.
     - *Exemple 2* : X part après le tour 5, Y après le tour 7 ; 8 tours normaux, 400 000 F versés par chaque membre resté. Au remboursement : gagnants 1–5 (500 000 reçus) paient 100 000 chacun, gagnants 6–7 (450 000) paient 50 000 chacun, gagnant 8 (400 000) rien → 600 000 F = X (250 000) + Y (350 000).
     - *Conséquences dans l'app* : nombre de tours = membres servis + 1 tour de remboursement (les tours générés sans bénéficiaire sont retirés, le dernier devient le tour de remboursement) ; sur ce tour, le **montant dû varie par membre** (certains ne paient rien) : changement du modèle de cotisation (aujourd'hui un montant unique par tour) ; commission : déduite du remboursement du membre sorti, versée au gestionnaire ou partagée à parts égales entre les membres restés, selon le choix fait à la création ;
  4. **commission seulement si le gestionnaire en a configuré une** (sinon aucun frais, comportement actuel) ; en événementielle, elle s'applique alors à **tout retrait avant la fin** : retrait anticipé partiel ou total (B42) et abandon remboursé à la distribution finale.

- **Modèle proposé** (à confirmer à l'implémentation) :
  - `tontines.remboursement_abandon` (`A_LA_CLOTURE` | `IMMEDIAT`, rotative : `A_LA_CLOTURE` seul) ; en événementielle, il remplace dans les faits `regle_retrait` (`IMMEDIAT` ⇔ `LIBRE`, `A_LA_CLOTURE` ⇔ `INTERDIT`) : un seul réglage exposé au front ;
  - `tontines.commission_abandon_type` (`AUCUNE` | `FIXE` | `POURCENTAGE`), `commission_abandon_valeur`, `commission_abandon_destination` (`GESTIONNAIRE` | `TONTINE`) ; reprise : `AUCUNE` pour les tontines existantes (comportement inchangé) ;
  - commission d'un retrait : colonne `retraits_epargne.frais` (déjà prévue en V044, à 0 aujourd'hui) ; `Montants.pourcentage` pour un pourcentage ; solde = cotisé − (montant + frais), déjà la formule de B42 ;
  - rotative : passage SORTI d'un membre sans jackpot → un remboursement dû (réutilise `retraits_epargne` : `TOTAL`, statut `ACCEPTE`, origine `GESTIONNAIRE`) ; le tour de remboursement porte un montant dû par membre (jackpot reçu − cotisé) ; une fois ce tour remis, `PUT …/retraits/{id}/remettre` marque le membre sorti remboursé ;
  - commission destinée à la tontine : ajoutée à la distribution finale (événementielle : une part égale par membre resté, colonne dédiée dans `distributions_evenementielles`) ; en rotative, répartie à la clôture définitive et notifiée (suivi, sans caisse avant B29).

- **Écarts avec les spécifications antérieures** :
  - B35 (2026-11-13) prévoyait en rotative un remboursement `IMMEDIAT` au choix et une pénalité d'abandon (`PENALITE_ABANDON`) **toujours au gestionnaire** : **remplacé** par B56 (pas d'immédiat en rotative, destination au choix) ;
  - B42 lot 3 prévoyait une règle `AVEC_FRAIS` : **remplacée** par la commission de retrait de B56 ; il reste au lot 3 la règle `APRES_JOURS` (délai), l'activité et l'export ;
  - B42 lot 1 rendait `regleRetrait` modifiable à tout moment (`PATCH /reglages`) : **aligné le 2026-11-28** sur la décision 1 : déclarée à la création (`CreateTontineRequest.regleRetrait`, événementielle, défaut `LIBRE`, ignorée en rotative), modifiable en BROUILLON seulement (400 `REGLE_RETRAIT_NON_MODIFIABLE` ensuite, même valeur acceptée) ; les tontines déjà actives gardent leur valeur.

- **Reprise de la place d'un membre sorti** (nouveau membre ou gestionnaire) : **hors B56**, reportée à B35 (décision du 2026-11-28) ; règle habituelle notée dans B35 : le remplaçant ne rattrape pas les cotisations passées, et le membre sorti est remboursé sur le jackpot du remplaçant.
- **Dépendances** : B42 (retraits, solde), B43 (distribution de tous les membres), B33 lot 4 (points en suspens de la clôture) ; B27 / B29 pour une vraie caisse plus tard (la part « tontine » sera alors un mouvement de caisse).
- **Lot 3 — fait le 2026-12-11, à mettre en production** (V052). Même règle que le jackpot pour tout argent remis d'une épargne :
  - **Retraits** (`POST /retraits/admin`, `PUT /retraits/{id}/remettre`) : `methodePaiement` **facultatif** ; fourni, il doit être parmi `moyensRemise` (sinon 400 `MOYEN_REMISE_NON_ACCEPTE`, `data.moyensAcceptes` ; un ancien code comme `FREE_MONEY` est refusé) ; absent : moyen préféré du membre, sinon espèces, sinon le premier proposé. `RetraitEpargneResponse` : `fraisRemise` (Wave 1 % arrondi au franc supérieur, plafonné ; espèces et OM : 0) et `montantVerse` = montant − frais ; **le solde baisse du montant brut**. Notification `RETRAIT_REMIS` in-app avec la somme versée et le moyen ; export CSV : `Frais de transfert (FCFA)` et `Versé (FCFA)` en fin de ligne.
  - **Solde** (`GET /membres/{id}/solde`) : `moyenRemise` appliqué par défaut et `moyensRemise[]` (brut, frais, versé, retrait OM indicatif) pour un retrait de tout le solde.
  - **Répartition finale** : chaque part reçoit `moyenRemise` (préféré, sinon espèces…), `fraisRemise`, `montantVerse` (membre soldé : sans moyen) ; dans `CycleResponse.distributionParMembre`, `GET /distribution` (+ `totalFraisRemise`) ; notifications in-app et WhatsApp avec la somme versée.
  - `PATCH /v1/tontines/{id}/distribution/{membreId}/moyen-remise` `{moyen}` (gestionnaire) : frais recalculés sur la part nette, audité.
  - **Écarts assumés** : la demande du membre ne porte pas de moyen (son préféré s'applique à la remise) ; le WhatsApp `RETRAIT_REMIS` garde le montant brut ; aperçu d'un retrait partiel : le front calcule depuis `GET /v1/public/frais-paiement` ; `/me/jackpots` et `/me/activite` gardent le montant net ; lignes antérieures à V052 : moyen, frais et versé vides.
  - Tests : `RetraitEpargneServiceImplTest.MoyenEtFrais`, `DistributionServiceImplTest`, `CycleServiceImplTest.DistributionAvecRetraits#moyenEtFrais`, IT `MoyensPaiementIT#moyensSurEpargne` (passé le 2026-12-12).
- **Découpage proposé** : lot 1 règles à la création + commission sur les retraits événementiels + part « tontine » dans la distribution finale (2 à 3 j) · lot 2 abandon en rotative : tour de remboursement à montants par membre, tours sans bénéficiaire retirés, montant dû, points en suspens, marqué remboursé, part « tontine » (4 à 5 j, à réestimer : le montant variable par membre touche cotisations, récaps, rappels et jackpot prévu).

### 7.5 Petites suites (B54, B55)

#### B54 — Petites suites de FR29 (P2, 0,25 j, **gelée** le 2026-12-19)
- **Notification `RETRAIT_REMIS`** : ajouter le champ `montant` (montant remis, en francs) à la notification, pour que le front l'affiche sans analyser le texte.
- **`GET /cotisations/recap/{cycleId}`** : renvoyer `soldeLe` sur chaque ligne (membre soldé, B42), comme `recap-total`.

#### B55 — Jetons de la session hors ligne à la création du PIN (P2, 0,25 j, **fait** le 2026-12-19)
- **`POST /v1/auth/pin/setup`** : quand l'appareil devient de confiance (B53 : `motDePasse`, `appareilId`, `clientType` fournis), renvoyer dans la réponse les jetons de la nouvelle session hors ligne (`access_token`, `refresh_token`), pour que le front remplace ses jetons sans reconnexion.
- **Fait** : réponse `{confiance, access_token, refresh_token, expires_in, refresh_expires_in, token_type, session_state, scope}` (mêmes noms que `/login-pin`) quand `confiance` = true ; sans confiance (pas de mot de passe, SUPER_ADMIN), seule `confiance` est renvoyée, comme avant. Le `refresh_token` renvoyé est le jeton hors ligne enregistré pour l'appareil (`/v1/auth/refresh` l'accepte). Tests : `PinServiceImplTest`, `SessionAppareilIT` (inscription → `pin/setup` → `GET /v1/profile` et `/refresh` avec les jetons renvoyés).

### 7.6 Moyens de paiement et de remise (B57, décidé le 2026-12-08)

#### B57 — Moyens de paiement des cotisations et de réception du jackpot, choisis par le gestionnaire

- **Constat (porteur du projet, 2026-12-08)** : Dinthialma ne fait pas transiter l'argent. En mobile money, le membre envoie sa cotisation **directement au gestionnaire**, et le gestionnaire envoie le jackpot (ou l'argent d'un retrait) **directement au membre**. L'app tient le registre, montre à chacun les moyens convenus et les frais des opérateurs. Aujourd'hui, `CreateTontineRequest` et `TontineResponse` n'ont aucun champ de moyen de paiement ; le front n'ouvre que les espèces (Wave et Orange Money affichés « Bientôt »).

- **Décisions (2026-12-08)** :
  1. à la création, le gestionnaire définit les **moyens par lesquels il accepte les cotisations** : parmi `CASH`, `WAVE` et `ORANGE_MONEY`, au moins un, **les trois cochés par défaut** ;
  2. il définit aussi les **moyens de réception du jackpot proposés aux membres** : mêmes valeurs, au moins un, les trois par défaut ; au moment de la remise, **le membre choisit** parmi ces moyens ;
  3. **frais des cotisations à la charge du membre** :
     - Wave : Wave prélève les frais chez celui qui envoie ; aucun calcul, le front affiche « Par Wave, les frais de transfert sont à votre charge » ; le membre envoie la cotisation ;
     - Orange Money : le transfert est gratuit, mais le gestionnaire paie 0,8 % quand il retire en espèces ; le membre envoie **cotisation + 0,8 % de la cotisation, arrondi au franc supérieur** (5 000 F → 5 040 F ; 2 000 F → 2 016 F). Le gestionnaire retire 5 000 F, OM prélève les 40 F sur son solde ;
     - **le montant enregistré et validé reste la cotisation** (5 000 F) ; le supplément n'est pas une cotisation ;
  4. **frais de la remise à la charge du membre qui la reçoit** (jackpot de 50 000 F) :
     - espèces : aucun frais, 50 000 F remis en main propre ;
     - Wave : 1 % plafonné à 5 000 F, **retiré du jackpot** : 500 F de frais, 49 500 F versés ;
     - Orange Money : transfert gratuit, **rien n'est retiré** : 50 000 F versés ; le front indique que le retrait en espèces coûte 0,8 % au membre (400 F) ;
  5. **tontines existantes** : moyens de cotisation `['CASH']` (comportement actuel inchangé), moyens de réception `['CASH', 'WAVE', 'ORANGE_MONEY']` ;
  6. **taux dans un référentiel backend**, modifiables sans nouvelle version de la PWA (les tarifs des opérateurs changent ; OM annonce « à partir de 0,8 % »).

  7. **épargne événementielle (confirmé le 2026-12-08)** : les moyens de réception et leurs frais s'appliquent aussi à la **répartition finale** et aux **retraits avant la fin** (B42, B56) : une seule règle pour tout argent remis à un membre.

- **Modèle proposé** (à confirmer à l'implémentation) :
  - `tontines.moyens_paiement` et `tontines.moyens_remise` (listes de valeurs de `METHODE_PAIEMENT`, au moins une chacune) ; exposés dans `CreateTontineRequest` (facultatifs, défaut : les trois), `UpdateTontineRequest` (modifiables **en BROUILLON seulement**, convenus avant le démarrage comme B56 ; 400 `MOYENS_NON_MODIFIABLES` ensuite, même valeur acceptée), `TontineResponse` et l'aperçu d'invitation (B16) ;
  - **numéros de réception du gestionnaire** pour Wave et pour Orange Money : par défaut le téléphone de son compte, modifiables par tontine (`numeroWave`, `numeroOrangeMoney`) ; obligatoires dès que le moyen est accepté ; **visibles des seuls membres** de la tontine (jamais dans l'aperçu public d'invitation) ;
  - **contrôle des cotisations** : `RecordCotisationRequest`, `AdminRecordCotisationRequest` et `UpdateCotisationRequest` avec un `methodePaiement` absent de `moyens_paiement` → 400 `METHODE_NON_ACCEPTEE` ;
  - **frais d'une cotisation OM** : renvoyer dans la tontine (ou la cotisation attendue) le montant à envoyer par moyen (`montantAEnvoyer` : `{ WAVE: 5000, ORANGE_MONEY: 5040, CASH: 5000 }`), calculé par le backend avec `Montants` (arrondi au franc supérieur), pour que le front n'ait aucun taux en dur ;
  - **remise** (jackpot, retraits et répartition finale) : la requête de remise reçoit le moyen choisi par le membre ; un moyen absent de `moyens_remise` → 400 `MOYEN_REMISE_NON_ACCEPTE` ; la remise enregistre `montantBrut`, `frais` et `montantVerse` ; l'aperçu de remise (`GET …/cycles/{cycleId}/remise/apercu`) renvoie ces trois montants pour chaque moyen proposé ;
  - **choix du membre** : moyen de réception préféré enregistré par membre et par tontine (modifiable par le membre), proposé par défaut au gestionnaire au moment de la remise ; le numéro de réception du membre est celui de son compte ;
  - **référentiel des frais** (code-list ou table, modifiable par le super-admin) :

| Opérateur | Opération | Taux | Plafond | Payé par |
|---|---|---|---|---|
| Wave | transfert | 1 % | 5 000 F | celui qui envoie |
| Orange Money | transfert | 0 % | — | — |
| Orange Money | retrait | 0,8 % | — | celui qui retire |

    prévoir plus tard une grille par tranches sans changer l'API (le backend calcule, le front affiche) ;
  - nouveaux codes d'erreur à ajouter à la table centrale du front : `METHODE_NON_ACCEPTEE`, `MOYEN_REMISE_NON_ACCEPTE`, `MOYENS_NON_MODIFIABLES`.

- **Côté front, une fois l'API disponible** (rappel, hors périmètre backend) : écran de l'assistant « Comment les membres paient ? » (moyens de cotisation et de réception, exemples de frais calculés), tuiles dans le récapitulatif ; écran Payer limité aux moyens acceptés, avec le numéro du gestionnaire et la somme exacte pour OM ; choix du membre et montant versé à la remise ; fiche et réglages de la tontine.

- **Dépendances** : B16 (aperçu d'invitation), B33 (remise du jackpot), B42 / B56 (retraits et répartition finale).
- **Lot 1 — fait le 2026-12-09, à mettre en production** (V050). **Décisions (2026-12-08)** : les numéros de réception du gestionnaire restent **modifiables à tout moment** (`PATCH /reglages`), les membres actifs sont **prévenus** (`NUMERO_PAIEMENT_MODIFIE`, in-app) ; le référentiel des frais est une **table**, lisible par tous (`GET /v1/public/frais-paiement`) et modifiable par le SUPER_ADMIN (`PUT /v1/admin/frais-paiement/{id}`).

  - `CreateTontineRequest` / `UpdateTontineRequest` / `PATCH /reglages` : `moyensPaiement` (au moins un, ordre normalisé, défaut les trois ; figés hors BROUILLON → 400 `MOYENS_NON_MODIFIABLES`, même liste acceptée), `numeroWave`, `numeroOrangeMoney` (normalisés, 8 à 15 chiffres ; absents = téléphone du gestionnaire).

  - `TontineResponse` : `moyensPaiement`, numéros effectifs (si le moyen est accepté ; masqués hors membres et gestionnaire), `montantAEnvoyer` par moyen (cotisation, + frais de retrait OM arrondis au franc supérieur ; absent si le montant est libre) ; aperçu d'invitation : `moyensPaiement` sans numéro.

  - Déclaration, saisie et correction d'une cotisation : moyen hors liste → 400 `METHODE_NON_ACCEPTEE` (`data.moyensAcceptes`) ; le montant enregistré reste la cotisation.

  - Tontines existantes : `CASH` seul (V050), numéros vides (= téléphone du gestionnaire).

  - **Écarts assumés** : `montantAEnvoyer` n'est renvoyé que dans les réponses de `/v1/tontines` (pas encore dans `/me/summary`) ; montant libre : le front calcule à partir de `GET /v1/public/frais-paiement` ; la notification de nouveau numéro est in-app seulement.

  - Tests : `FraisPaiementServiceImplTest`, `TontineServiceImplTest.MoyensDePaiement`, `CotisationServiceImplTest.MoyensAcceptes`, IT `MoyensPaiementIT`.

- **Lot 2 — fait le 2026-12-09, à mettre en production** (V051). **Décisions (2026-12-09)** : le moyen de réception **préféré du membre** s'applique d'office à la remise, et le gestionnaire peut le **changer après** pour un gagnant ; sans choix, **espèces si proposées**, sinon le premier moyen proposé ; les frais Wave s'appliquent **aussi aux compléments** de régularisation (B33).

  - `moyensRemise` dans la création, `PUT` (BROUILLON) et `PATCH /reglages` (figés hors BROUILLON, `MOYENS_NON_MODIFIABLES`), `TontineResponse` et l'aperçu d'invitation ; tontines existantes : les trois (V051).

  - `PATCH /v1/tontines/{id}/membres/{membreId}/moyen-remise` `{moyen}` : le membre lui-même, ou le gestionnaire (membre sans application) ; hors `moyensRemise` → 400 `MOYEN_REMISE_NON_ACCEPTE` ; `MembreResponse.moyenRemisePrefere`, `/me/summary` : `moyenRemisePrefere`.

  - Remise (clôture, remise automatique, `TOUS_PAYES`, désignation MANUEL / HYBRIDE) : chaque gagnant reçoit `moyenRemise`, `fraisRemise` (Wave : 1 % arrondi au franc supérieur, plafonné à 5 000 F ; espèces et OM : 0) et `montantVerse` = `montantRecu` − frais ; la notification `JACKPOT_DISTRIBUE` donne la somme versée et le moyen.

  - `PATCH …/cycles/{cycleId}/gagnants/{membreId}/moyen-remise` (gestionnaire) : frais recalculés sur le montant reçu, compléments compris.

  - Aperçu de remise : `moyensRemise[]` (`moyen`, `montantBrut`, `frais`, `montantVerse`, `fraisRetraitMembre` : 0,8 % indicatif pour OM) sur la part d'un gagnant avec l'option par défaut.

  - **Écarts assumés** : la requête de clôture ne prend pas le moyen (les gagnants ne sont connus qu'à la clôture en ROTATION / ALEATOIRE) : préféré appliqué puis modifiable ; un changement de moyen recalcule les frais sur le total reçu en une fois ; les remises antérieures à V051 gardent `moyenRemise`, `fraisRemise` et `montantVerse` vides ; le WhatsApp d'annonce des gagnants garde le montant brut.

  - Tests : `FraisPaiementServiceImplTest`, `CycleServiceImplTest.RemiseAutomatique`, `RemiseServiceImplTest`, `MembreServiceImplTest.MoyenRemise`, `TontineServiceImplTest.MoyensDePaiement`, IT `MoyensPaiementIT#moyensDeReception`.

- **Lot 3 — fait le 2026-12-11, à mettre en production** (V052). Même règle que le jackpot pour tout argent remis d'une épargne :
  - **Retraits** (`POST /retraits/admin`, `PUT /retraits/{id}/remettre`) : `methodePaiement` **facultatif** ; fourni, il doit être parmi `moyensRemise` (sinon 400 `MOYEN_REMISE_NON_ACCEPTE`, `data.moyensAcceptes` ; un ancien code comme `FREE_MONEY` est refusé) ; absent : moyen préféré du membre, sinon espèces, sinon le premier proposé. `RetraitEpargneResponse` : `fraisRemise` (Wave 1 % arrondi au franc supérieur, plafonné ; espèces et OM : 0) et `montantVerse` = montant − frais ; **le solde baisse du montant brut**. Notification `RETRAIT_REMIS` in-app avec la somme versée et le moyen ; export CSV : `Frais de transfert (FCFA)` et `Versé (FCFA)` en fin de ligne.
  - **Solde** (`GET /membres/{id}/solde`) : `moyenRemise` appliqué par défaut et `moyensRemise[]` (brut, frais, versé, retrait OM indicatif) pour un retrait de tout le solde.
  - **Répartition finale** : chaque part reçoit `moyenRemise` (préféré, sinon espèces…), `fraisRemise`, `montantVerse` (membre soldé : sans moyen) ; dans `CycleResponse.distributionParMembre`, `GET /distribution` (+ `totalFraisRemise`) ; notifications in-app et WhatsApp avec la somme versée.
  - `PATCH /v1/tontines/{id}/distribution/{membreId}/moyen-remise` `{moyen}` (gestionnaire) : frais recalculés sur la part nette, audité.
  - **Écarts assumés** : la demande du membre ne porte pas de moyen (son préféré s'applique à la remise) ; le WhatsApp `RETRAIT_REMIS` garde le montant brut ; aperçu d'un retrait partiel : le front calcule depuis `GET /v1/public/frais-paiement` ; `/me/jackpots` et `/me/activite` gardent le montant net ; lignes antérieures à V052 : moyen, frais et versé vides.
  - Tests : `RetraitEpargneServiceImplTest.MoyenEtFrais`, `DistributionServiceImplTest`, `CycleServiceImplTest.DistributionAvecRetraits#moyenEtFrais`, IT `MoyensPaiementIT#moyensSurEpargne` (passé le 2026-12-12).
- **Découpage proposé** : lot 1 moyens de cotisation (champs, numéros du gestionnaire, contrôle, référentiel, `montantAEnvoyer`) · lot 2 moyens de réception (champs, choix du membre, frais à la remise, aperçu) · lot 3 épargne (retraits et répartition finale).

### 7.7 Retours du front pour FR39 (B58, 2026-12-12)

#### B58 — Moyens de paiement lisibles sans appel supplémentaire, aucun calcul de frais côté front

- **Constat (front, diagnostic FR39)** : l'écran Payer et « Je cotise » lisent `/me/summary`, qui n'avait pas les moyens de paiement (écart assumé du lot 1 de B57). Le front aurait dû recalculer lui-même les frais pour un montant libre, l'aperçu d'un retrait partiel et les exemples de l'assistant (tontine pas encore créée), en dupliquant la règle « arrondi au franc supérieur, plafond Wave ». De plus, des schémas OpenAPI homonymes masquaient des champs dans `api-docs.json`.

- **Fait le 2026-12-12, à mettre en production** (sans migration) :
  - **R1 — `/me/summary`** : chaque tontine (`TontineCotisant`) porte `moyensPaiement`, `moyensRemise`, `numeroWave`, `numeroOrangeMoney` et `montantAEnvoyer` (absent si le montant est libre), calculés comme dans `TontineResponse`. Payer fonctionne sans `GET /v1/tontines/{id}` et hors connexion avec le résumé en cache.
  - **R2 — `GET /v1/public/frais-paiement/simulation?montant=5000`** (public, sans effet en base) : `?moyens=` répétable, les trois par défaut (ordre CASH, WAVE, ORANGE_MONEY) ; réponse `{ montant, montantAEnvoyer: {CASH, WAVE, ORANGE_MONEY}, remise: [RemiseParMoyen] }`, même calcul que les tontines et les aperçus de remise. Montant absent, nul, négatif ou avec décimales → 400 `VALIDATION_ERROR`. Le front n'a plus aucun calcul de frais.
  - **R3 — schémas OpenAPI** : `CycleResponse.GagnantInfo` publié sous `GagnantCycleInfo` (`moyenRemise`, `fraisRemise`, `montantVerse` visibles) ; `BeneficiaireHistoriqueResponse.GagnantInfo` garde `GagnantInfo`. Autres homonymes trouvés et renommés : `DemandeRetraitRequest`, `RefusRetraitRequest`, `DemandePrioriteRequest`, `RefusPrioriteRequest`, `RefusDemandeAdhesionRequest` (**les noms des types générés changent côté front**).
  - **R4 — réponses typées** : `GET /v1/public/frais-paiement` (liste de `FraisMoyenPaiementResponse`), `PUT /v1/admin/frais-paiement/{id}`, et `data` des trois `PATCH …/moyen-remise` : membre → `MembreResponse` ; gagnant → `CycleResponse` (le tour relu) ; répartition → `DistributionFinaleResponse`.
  - **R5 — `/me/jackpots`** : chaque `JackpotRecu` (jackpot et distribution finale) porte `moyenRemise`, `fraisRemise` et `montantVerse` ; absents pour une remise antérieure à V051 / V052.
  - **R6 — correctifs** :
    - descriptions de `methodePaiement` (déclaration, saisie, correction) : CASH, WAVE, ORANGE_MONEY parmi les moyens acceptés ; la liste des types de notification de la documentation est tirée de l'énumération (plus de nombre en dur) ;
    - `data.moyensAcceptes` (liste de codes, ex. `["CASH","WAVE"]`) désormais présent sur **tous** les `MOYEN_REMISE_NON_ACCEPTE` (il manquait au choix du membre et au changement de moyen d'un gagnant), comme sur `METHODE_NON_ACCEPTEE` ;
    - liens des notifications vérifiés par les tests : `JACKPOT_DISTRIBUE` → `tontineId` + `cycleId` (+ `membreId`) ; `RETRAIT_REMIS` → `tontineId` + `membreId` ; `NUMERO_PAIEMENT_MODIFIE` → `tontineId`.

- **Écarts de B57 levés** : `montantAEnvoyer` dans `/me/summary` (lot 1) ; montant libre et retrait partiel calculés par le backend (lots 1 et 3) ; `/me/jackpots` avec le moyen et la somme versée (lot 3). Restent : `/me/activite` garde le montant net ; WhatsApp `RETRAIT_REMIS` et annonce des gagnants avec le montant brut.

- Tests : `FraisPaiementServiceImplTest` (simulation), `MeServiceImplTest` (résumé, jackpots), liens dans `CycleServiceImplTest` et `RetraitEpargneServiceImplTest` ; IT `MoyensPaiementIT#simulationDesFrais` (+ résumé, liens, jackpots), `RetraitsEpargneIT` (liens `RETRAIT_REMIS`), `OpenApiIT` (schémas publiés).

### 7.8 Fiabilité (B59, audit du 2026-12)

- **R1 — fait le 2026-12-19** : WhatsApp et SMS ne journalisent plus le texte envoyé (codes OTP) ni le numéro en clair (`PhoneUtils.masquer`, `221*******01`) ; en échec, le type d'exception seulement : son message reprenait l'URL, donc le numéro et, pour le SMS, **le mot de passe du compte LAfricaMobile**. Le mode mock (développement) affiche toujours le message.
- **R2 — fait** : délais d'expiration sur les clients OpenWA et LAfricaMobile (`ClientsHttp` : connexion 3 s, lecture 10 s) ; un fournisseur bloqué ne retient plus la transaction ni le verrou de la tontine au-delà.
- **R3 — fait** : `PATCH …/cycles/{id}/beneficiaire` prend le verrou de la tontine avant de vérifier « tour sans gagnant » : deux tirages simultanés n'en enregistrent plus qu'un (l'autre : 400 « gagnants déjà désignés »).
- **R4 — fait** : saisie, demande, acceptation, remise, refus et annulation de retrait prennent le verrou de la tontine : un double clic ne crée plus deux retraits, et des partiels simultanés ne dépassent plus le solde (`RETRAIT_SOLDE_INSUFFISANT`).
- Tests : `MessagerieServicesTest` (journaux, délai, masquage), IT `ConcurrenceIT` (4 tirages simultanés → 1 ; 5 retraits de 3 000 F sur 10 000 F → 3) — les deux échouent sans les verrous (vérifié).
- **Restent à arbitrer** : R5 (envoi WhatsApp après le commit), R6–R7 (journal des envois), R8–R12 ; R10 (numéros en clair dans les journaux de l'authentification) n'est pas couvert par R1.

### 7.9 Fiabilité, suite (B59 : R8, R9, R10, fait le 2026-12-19)

Branche `fix/b59-r8-r10-fiabilite`, sans migration ni dépendance. R7b était déjà fait (branche `fix/rappels-reservation-doublon`).
- **R8** : une requête rejouée (double clic, réseau qui renvoie) bloquée par un index unique reçoit **409** au lieu de 500 : `COTISATION_ALREADY_EXISTS`, `RETRAIT_DEJA_EN_COURS`, `DEMANDE_DEJA_EN_ATTENTE`, `PRIORITE_DEJA_ACTIVE`, `MEMBER_ALREADY_IN_TONTINE`, `COMMISSION_ALREADY_EXISTS`, `PHONE_ALREADY_USED` selon l'index, sinon `CONFLICT`. Rien ne change pour le front (mêmes codes qu'avant, au lieu d'un 500 aléatoire).
- **R9** : valider, refuser ou corriger une cotisation prend le verrou de la tontine : deux gestionnaires (ou un double clic) ne valident plus deux fois la même cotisation (le second reçoit `COTISATION_NOT_PENDING`) ; plus de notification doublée ni de régularisation calculée deux fois.
- **R10** : numéros et e-mails masqués dans tous les journaux (authentification, OTP, changement de numéro, pré-inscription, échecs d'envoi, bootstrap, gagnants, distribution) ; WhatsApp et SMS : faits avec R1.
- Tests : `ContraintesEnBaseTest`, `MasquageTest`, IT `FiabiliteCotisationIT` (5 déclarations simultanées → 1 créée et 4 × 409 ; 4 validations simultanées → 1 ; aucun numéro dans les journaux d'une inscription et d'un ajout de membre) — R8 et R9 échouent sans les correctifs (vérifié : 500, 4 validations).

### 7.10 Fiabilité, suite (B59 : R5, R6, R7, fait le 2026-12-20)

Branche `fix/b59-r5-r7-envois`, migration **V053**, aucune dépendance. Décisions du 2026-12-20 : journal minimal 90 jours, console SUPER_ADMIN, 3 essais, envoi après commit synchrone.
- **R5 — envoi après le commit** : tout WhatsApp / SMS part une fois l'opération enregistrée en base (`ApresCommit`), dans la même requête (pas de fil séparé, aucun message perdu au redémarrage). Opération annulée (erreur, conflit) : aucun message, essai noté `IGNORE`. Seul le rappel d'échéance planifié part tout de suite : sa réservation est déjà enregistrée à part, et son issue sert à R7.
- **R6 — journal des envois** : table `envois_messages`, une ligne par essai : canal (WHATSAPP / SMS), famille, type de message, destinataire (retrouvé par son numéro), statut `ENVOYE` / `ECHEC` / `IGNORE` (famille désactivée ou opération annulée) / `SIMULE` (mode mock), erreur courte (type d'exception), durée. **Jamais le texte ni le numéro.** Purge automatique au-delà de 90 jours (chaque nuit à 3h30). Console : `GET /v1/admin/envois` (SUPER_ADMIN, paginé, filtres `statut` multiple, `canal`, `famille`, `userId` ou `telephone`, `du` / `au`) ; exemple « échecs du jour » : `?statut=ECHEC&du=2026-12-20`.
- **R7 — rappels retentés** : un rappel d'échéance WhatsApp en échec est retenté au passage suivant (toutes les 5 min, tant que la fenêtre du rappel est ouverte), **3 essais** au plus par rappel, membre et canal ; les rappels déjà envoyés ne repartent jamais. L'in-app n'est pas concerné (pas d'échec possible).
- Tests : `ApresCommitTest`, `JournalEnvoisImplTest`, `EnvoiMessageServiceImplTest`, ajouts dans `MessagerieServicesTest`, `RappelsEcheanceServiceTest`, `JournalRappelsTest` (aucun test existant modifié) ; IT `EnvoisMessagesIT` (après commit / annulé, console et 403, purge, 3 essais sur OpenWA injoignable, réussite après un échec). Le test R5 échoue sans le correctif (vérifié : message parti pendant la transaction).
- **Front** : rien d'obligatoire ; la console peut afficher le journal (`GET /v1/admin/envois`).
- **Reste à décider** : renseigner `tontine_id` (il faut passer la tontine aux 18 méthodes d'envoi : signatures et tests unitaires à adapter).

### 7.11 Fiabilité, fin (B59 : R11, R12, fait le 2026-12-20)

Branche `fix/b59-r11-r12`, partie de `develop` (indépendante de `fix/b59-r5-r7-envois` ; à la fusion, seuls `CLAUDE.md` et ce document se recouvrent : garder les deux côtés, sections 7.10 puis 7.11). Sans migration ni dépendance.
- **R11 — notification sans effet sur l'opération** : une notification in-app impossible (destinataire absent, texte plus long que la colonne) faisait échouer toute l'opération qui l'envoyait (« Transaction silently rolled back »), car `notify()` partage sa transaction. Désormais : destinataire ou type absent → ignoré sans toucher à la base ; utilisateur inconnu → ignoré ; titre et corps coupés à 200 / 500 caractères (« … »). Vérifié sur la vraie base : sans le correctif, l'écriture métier de la même transaction était annulée.
- **R12 — secrets de production** (décision du 2026-12-20 : refuser de démarrer) : avec le profil `docker`, le backend ne démarre pas si `TOKEN_ENCRYPTION_KEY` est vide, égale à la clé de développement ou de moins de 32 caractères, ni si le bootstrap est activé avec `BOOTSTRAP_SUPER_ADMIN_PASSWORD` vide ou `password123`. Le message dit quoi corriger, sans afficher de valeur. Développement et tests : inchangés.
- **À faire avant de déployer** : vérifier dans le `.env` de production que `TOKEN_ENCRYPTION_KEY` est définie (32 caractères au moins, différente de la clé de développement) et que `BOOTSTRAP_ENABLED` vaut `false` (ou le mot de passe est fort). Si la clé change, les sessions enregistrées ne se déchiffrent plus : chaque appareil de confiance (B53) devra se reconnecter une fois.
- Tests : ajouts dans `NotificationServiceImplTest` (aucun test existant modifié), `GardeSecretsProductionTest` (règles + démarrage réel d'un contexte avec le profil `docker`) ; IT `NotificationTransactionIT`.
- B59 est terminé (R1 à R12).

### 7.12 Notifications : bascule sur l'API SMS d'Orange Sénégal (P0, fait le 2026-12-29)

Le numéro OpenWA est banni : plus aucun OTP ne partait (inscription, mot de passe oublié, PIN oublié,
changement de numéro). Fiabilité P0, hors gel. Référence : developer.orange.com, « SMS Senegal » (la
documentation technique est commune aux pays : « SMS Africa and Middle East », Getting started).

- **Fournisseur interchangeable** (`FournisseurSms`, `sms.fournisseur` / `SMS_FOURNISSEUR`) : `ORANGE`, `LAM`
  (code LAfricaMobile conservé), `SIMULE` (défaut hors production : contenu dans les journaux, numéro masqué,
  code OTP visible seulement avec l'option de développement `dinthialma.otp.afficher-dans-logs`, refusée en
  production). Envoi après commit (R5), journal des envois (R6), délais `ClientsHttp` (R2), jamais d'exception
  vers le métier : inchangés.
- **Adaptateur Orange** : jeton OAuth2 `POST /oauth/v3/token` (`Authorization: Basic …`, `grant_type=client_credentials`),
  gardé jusqu'à une minute avant `expires_in` (une heure), un seul renouvellement à la fois ; envoi
  `POST /smsmessaging/v1/outbound/tel%3A%2B2210000/requests`, destinataire `tel:+221…`, expéditeur `tel:+2210000`
  (numéro du pays d'après la documentation, `ORANGE_SMS_NUMERO_EXPEDITEUR`), `senderName` seulement si
  `ORANGE_SMS_NOM_EXPEDITEUR` est renseigné. Erreurs : motif court au journal (`ORANGE_401`, `ORANGE_403_ACCES_REFUSE`,
  `SOLDE_EPUISE`, `CONTRAT_EXPIRE`, `ORANGE_TROP_DE_REQUETES`, `DELAI_DEPASSE`, `ORANGE_INJOIGNABLE`,
  `JETON_ORANGE_REFUSE`…), statut `ECHEC`, aucune nouvelle tentative ; solde, contrat, identifiants ou accès →
  journal `ALERTE SMS` de niveau ERROR. Jamais le secret, le jeton, le texte ni le numéro en clair.
  - *Non documenté par Orange* : les codes d'erreur du solde épuisé et du contrat expiré ; ils sont reconnus au
    texte de la réponse (« balance », « not enough », « bundle », « expired contract »…). À vérifier au premier
    incident réel (journal `ORANGE_403` sans alerte = texte non reconnu).
- **Aiguillage par type de message** (`AiguillageMessages`, `NOTIFICATIONS_SMS`, `NOTIFICATIONS_WHATSAPP`, pris en
  compte au redémarrage du conteneur, sans nouvelle image) ; la notification dans l'application est toujours créée :

  | Type | Événement | Canal par défaut |
  |---|---|---|
  | `OTP` | inscription, mot de passe oublié, PIN oublié, changement de numéro | SMS |
  | `JACKPOT` | gagnant d'un tour (jackpot remis) | SMS |
  | `RETRAIT_ACCEPTE`, `RETRAIT_REFUSE` | demande de retrait acceptée / refusée | SMS |
  | `RAPPEL_ECHEANCE` | veille 18h00, N h avant l'échéance | SMS |
  | `RETRAIT_REMIS`, `DISTRIBUTION_FINALE`, `INVITATION_TONTINE` | modèle SMS prêt, non envoyé | AUCUN |
  | `COTISATION`, `RAPPEL_COTISATION` (8h), `RAPPEL_EVENEMENTIEL`, `JACKPOT_MANUEL_ADMIN`, `DISTRIBUTION_FINALE_ADMIN`, `RETRAIT_DEMANDE`, `SOLDE_DEPART` | pas de modèle SMS (WhatsApp possible) | AUCUN |

  WhatsApp : vide par défaut (code conservé) ; `OPENWA_CATEGORIES` reste un second filtre.
- **Textes SMS** (`TextesSms`) : « Dinthialma : » en tête, jamais « Orange », 160 caractères au plus, alphabet
  GSM-7 de base seulement (`Gsm7` : « ’ » → « ' », « … » → « ... », accents hors table retirés, émojis
  supprimés) ; nom de tontine (150 caractères) ou motif tronqué par « ... ». Valeurs les plus longues testées
  (`TextesSmsTest`).

  | Type | Texte (exemple) |
  |---|---|
  | `OTP` | Dinthialma : votre code est 123456. Valable 10 min. Ne le communiquez à personne. |
  | `JACKPOT` | Dinthialma : félicitations ! Le jackpot de la tontine Hebdo vous revient : 45 000 F. Votre gestionnaire vous le remet. |
  | `RETRAIT_ACCEPTE` | Dinthialma : votre demande de retrait de 15 000 F sur Tabaski est acceptée. Votre gestionnaire vous remettra l'argent. |
  | `RETRAIT_REFUSE` | Dinthialma : votre demande de retrait de 15 000 F sur Tabaski est refusée. Motif : Solde à vérifier |
  | `RAPPEL_ECHEANCE` (veille) | Dinthialma : votre cotisation de 5 000 F pour Hebdo est attendue demain avant 20h00. |
  | `RAPPEL_ECHEANCE` (N h avant) | Dinthialma : plus que 3 h ! Votre cotisation de 5 000 F pour Hebdo est attendue avant 20h00. |
  | `RETRAIT_REMIS` | Dinthialma : retrait de 10 000 F remis sur votre épargne Tabaski. Solde restant : 2 500 F. |
  | `DISTRIBUTION_FINALE` | Dinthialma : la tontine Tabaski est terminée. Vous recevez 98 000 F (votre mise totale : 100 000 F). |
  | `INVITATION_TONTINE` | Dinthialma : vous avez été ajouté(e) à la tontine Hebdo. Inscrivez-vous avec ce numéro sur https://www.dinthialma.com pour suivre vos cotisations. |

- **Garde-fous** (`SmsService`), journal `BLOQUE` ou `DIFFERE` avec le motif :
  - numéros sénégalais seulement (`221` + 9 chiffres), sinon `NUMERO_HORS_SENEGAL` ;
  - **22 h – 6 h** (Dakar, conditions d'Orange 4.9) : OTP envoyés (demandés par le destinataire) ; les autres
    mis en file (`sms_differes`) et envoyés à 6 h (`SmsDifferesService`, toutes les 5 min). Décision par type :
    jackpot, retraits acceptés / refusés (et les types facultatifs) restent vrais au matin → **différés** ;
    rappel d'échéance → **attend** 6 h s'il reste avant l'échéance, sinon **abandonné** (un rappel après
    l'échéance n'a plus de sens ; le gestionnaire reçoit `COTISATIONS_MANQUANTES`) ;
  - **3 SMS par numéro et par jour** (Dakar, conditions 4.9), dont 1 gardé pour un OTP : un SMS non urgent ne
    part que si le numéro en a reçu moins de 2 ce jour-là ; au-delà, `QUOTA_PAR_NUMERO`, l'application seule ;
  - **plafond quotidien global** `SMS_PLAFOND_QUOTIDIEN` (200 par défaut) : au-delà, `PLAFOND_QUOTIDIEN` et une
    alerte ERROR par jour ;
  - compteurs `sms_quotas` (V055) : réservation atomique avant l'envoi (plusieurs instances), empreinte SHA-256
    du numéro, place rendue si l'envoi échoue, purge chaque nuit.
- **Anti-pompage** (complété le 2026-12-29) : avant tout SMS d'OTP, `OtpGardeService` applique 3 envois par
  numéro et par heure (SE07), puis, **si elle est activée**, une limite **par adresse IP, tous numéros et motifs**
  (inscription, mot de passe et PIN oubliés, changement de numéro), puis 3 SMS par numéro et par jour et le plafond
  global. Au-delà : 429 `OTP_RATE_LIMITED` avec `data.retryAfterSeconds` (même code que la limite par numéro,
  message « Trop de codes demandés depuis cette connexion. Réessayez plus tard. »). L'adresse n'est jamais
  stockée : empreinte HMAC-SHA-256 (`envois_otp.ip_empreinte`, V056).
  - **Désactivée par défaut** (`OTP_LIMITE_PAR_IP=false`) tant que Traefik n'écrase pas `X-Forwarded-For` en
    production (IN42). À activer ensuite par variable d'environnement, sans nouvelle image.
  - **Adresse retenue** (`AdresseClient`) : on ne fait confiance qu'à ce que pose le proxy. La requête d'origine est
    lue, pas celle du `ForwardedHeaderFilter` de Spring (`forward-headers-strategy: framework`), dont
    `getRemoteAddr()` rend la valeur la plus à **gauche** de `X-Forwarded-For`, fournie par le client. Connexion
    TCP venant d'un proxy de confiance (`OTP_PROXIES_DE_CONFIANCE`, défaut : réseaux privés et boucle locale, soit
    le réseau Docker) → `X-Forwarded-For` lu de droite à gauche, proxies de confiance sautés ; connexion venant
    d'ailleurs → son adresse, en-têtes ignorés ; proxy sans `X-Forwarded-For` → **aucune limite par IP** (plutôt
    que regrouper tout le monde sous l'adresse du proxy). `Forwarded` et `X-Real-IP` ne sont jamais lus ; une
    valeur qui n'est pas une adresse IP littérale est écartée (pas de résolution DNS).
  - **Seuils : 30 par heure, 100 par 24 h** (`OTP_MAX_PAR_IP_HEURE`, `OTP_MAX_PAR_IP_JOUR`). Les opérateurs
    mobiles font partager une même adresse publique à de nombreux abonnés (CGNAT) : un seuil bas bloquerait des
    inscriptions légitimes le jour d'un lancement. La limite par IP ne sert qu'à freiner un robot posté sur une
    seule adresse ; la vraie protection reste la limite par numéro (3 / heure, 3 SMS / jour) et le plafond SMS
    quotidien, qui borne le coût quel que soit le nombre d'adresses. Captcha à l'inscription : non décidé.
  - Avec nginx (compose `vps`, `nginx.conf` absent du dépôt) : `proxy_set_header X-Forwarded-For
    $proxy_add_x_forwarded_for;` convient désormais (la valeur ajoutée par nginx est la plus à droite).
- **Console des envois** : `GET /v1/admin/envois/statistiques?du=&au=` (SUPER_ADMIN, défaut aujourd'hui) :
  - par canal (SMS, WHATSAPP) : total, envoyés, échecs, bloqués, différés, simulés, ignorés, puis par statut,
    famille et type de message ;
  - SMS du jour : fournisseur, plafond, SMS comptés et **restants avant le plafond**, limite par numéro, SMS en
    attente de 6 h ;
  - **solde Orange** : `etat` CONNU ou INCONNU ; SMS restants (`availableUnits` des contrats du Sénégal
    additionnés), statut ACTIVE / EXPIRED, expiration la plus proche, offre ; lu au plus toutes les 5 minutes.
    Illisible (erreur, délai, identifiants) : INCONNU avec un motif court (`ORANGE_401`…), jamais d'erreur 500 ;
    LAfricaMobile ou simulé : INCONNU, `SOLDE_NON_FOURNI`. Ni jeton, ni identifiant client, ni secret ;
  - aiguillage en vigueur (types par canal).
- **Consentement** : le backend n'enregistre aucune acceptation des conditions d'utilisation (ni champ à
  l'inscription, ni date) ; impossible de vérifier ici que les CGU affichées par le front couvrent les SMS — à
  vérifier côté front / juridique (Orange 4.4 : le client garantit le consentement préalable des destinataires).
  Membre ajouté par un gestionnaire (`PRE_ENROLLED`) : **aucun accord recueilli** aujourd'hui ; son numéro est
  saisi par le gestionnaire. Proposition : (1) enregistrer la date d'acceptation des CGU à l'inscription
  (`users.cgu_acceptees_le`) ; (2) préférence `smsNonEssentiels` dans `/v1/me/preferences` (vrai par défaut pour un
  inscrit qui a accepté les CGU, faux pour un `PRE_ENROLLED` tant qu'il ne s'est pas inscrit) ; les OTP partent
  toujours ; (3) le gestionnaire déclare, à l'ajout d'un membre, avoir son accord (case à cocher, auditée).
- **À trancher** : `RETRAIT_REMIS` et `DISTRIBUTION_FINALE` (argent remis, proches du « jackpot remis ») et
  `INVITATION_TONTINE` (sans elle, un pré-inscrit n'apprend son ajout que par le gestionnaire) sont prêts en SMS mais
  non envoyés (`NOTIFICATIONS_SMS` pour les activer) ; une demande d'OTP refusée par le quota quotidien répond
  200 sans SMS (pas de 429 : il faudrait que `OtpGardeService` compte aussi par jour) ; la limite Orange « 3 SMS par
  jour » n'est pas explicitement « par numéro » dans les conditions (lue ainsi ici).
- **Tests** : `FournisseursSmsTest` (faux serveur HTTP : jeton, renouvellement, un seul renouvellement concurrent,
  401, 403, solde, contrat, 429, nom refusé, délai, LAM, simulé, configuration, garde de production),
  `SmsServiceTest` (numéro, heures calmes, file de nuit, 3 par numéro avec OTP prioritaire, plafond, alertes,
  après commit), `MessagerieServiceTest` (aiguillage, configuration refusée), `TextesSmsTest` (textes, valeurs
  maximales, GSM-7), `RappelsEcheanceServiceTest` (rappel SMS, heures calmes) ; IT `EnvoisMessagesIT` (OTP en SMS,
  quotas en base, file de nuit). Aucun appel réel à Orange.

#### Mise en production

1. **Variables sur le VPS** (valeurs dans Bitwarden), dans le `.env` de production : `ORANGE_SMS_CLIENT_ID` et
   `ORANGE_SMS_CLIENT_SECRET` (ou `ORANGE_SMS_EN_TETE_AUTORISATION`), facultatif `ORANGE_SMS_NOM_EXPEDITEUR`
   (seulement s'il a été validé par Orange), `SMS_PLAFOND_QUOTIDIEN` si 200 ne convient pas. Ne pas définir
   `ORANGE_SMS_NUMERO_EXPEDITEUR` (défaut `2210000`).
2. **Fournisseur** : `SMS_FOURNISSEUR=ORANGE` (valeur par défaut de `docker-compose.prod.yml` /
   `docker-compose.vps.yml` ; le vérifier dans le `.env`). Au démarrage, le journal affiche
   « Fournisseur SMS : ORANGE » et l'aiguillage ; « aucun SMS ne partira » signale des identifiants absents.
3. **Solde** : `GET /v1/admin/envois/statistiques` → `sms.soldeFournisseur` (SMS restants, statut, expiration) ; ou
   sur developer.orange.com (application → SMS Senegal).
4. **Premier test réel** : demander un OTP (« mot de passe oublié » sur un compte de test) vers un numéro
   **Orange**, puis **Free** et **Expresso** ; vérifier la réception, le texte, et dans la console
   `GET /v1/admin/envois?canal=SMS` une ligne `ENVOYE` par essai. En journée (6 h – 22 h) pour tester aussi un SMS
   non urgent (retrait accepté).
5. Surveiller les journaux `ALERTE SMS` (Dozzle / Grafana) : solde épuisé, contrat expiré, identifiants refusés,
   plafond atteint.
