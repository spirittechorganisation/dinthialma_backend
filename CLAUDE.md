# CLAUDE.md – dinthialma-backend

## Vue d'ensemble

**dinthialma-backend** est le backend de la plateforme Dinthialma : application de gestion de tontines et d'épargne collective permettant à des groupes de gérer leurs cotisations, bénéficiaires et historiques de manière numérique et transparente.

- **Stack** : Spring Boot 3.4.5 · Java 21 · PostgreSQL · Keycloak
- **Port** : `8081` (local) · Context path : `/api`
- **Realm Keycloak** : `dinthialma`
- **Swagger UI** : `http://localhost:8081/api/swagger-ui.html`
- **Schéma DB** : `dinthialma`

---

## Matrice des rôles

| Rôle | Realm Keycloak | Qui est-ce ? |
|------|----------------|--------------|
| `SUPER_ADMIN` | `DINTHIALMA_SUPER_ADMIN` | Équipe Dinthialma – accès total plateforme |
| `ADMIN` | `DINTHIALMA_ADMIN` | Créateur/gestionnaire d'une tontine |
| `MEMBER` | `DINTHIALMA_MEMBER` | Cotisant membre d'une tontine |
| `USER` | `DINTHIALMA_USER` | Tout compte inscrit (rôle de base) |

> **Règle** : les rôles se cumulent (ex. ADMIN + USER, MEMBER + USER).  
> La logique d'accès par tontine est applicative : être ADMIN ne suffit pas, il faut être le **créateur de la tontine** concernée.

### Statut de compte (`AccountStatus`)

| Statut | Keycloak | Peut se connecter | Déclenché par |
|--------|----------|-------------------|---------------|
| `ACTIVE` | ✅ compte existant | ✅ | Inscription normale ou activation PRE_ENROLLED |
| `PRE_ENROLLED` | ❌ pas de compte | ❌ (403 avec message explicite) | Admin tontine via `POST /membres` avec numéro inconnu |

> Un compte **PRE_ENROLLED** est créé automatiquement quand un gestionnaire ajoute un membre par numéro de téléphone et que ce numéro n'est pas encore inscrit sur la plateforme. Il est visible dans la tontine immédiatement. Quand la personne s'inscrit avec ce numéro, le compte est **activé** (rôles USER + MEMBER attribués, keycloakId renseigné) sans perte des memberships existants.

---

## Matrice d'accès par fonctionnalité

### 🔐 Auth (`/v1/auth`)

| Endpoint | Méthode | Public | USER | MEMBER | ADMIN | SUPER_ADMIN | Notes |
|----------|---------|--------|------|--------|-------|-------------|-------|
| `/login` | POST | ✅ | ✅ | ✅ | ✅ | ✅ | username(phone/email) + password + clientType ; `appareilId` (B53) : appareil identifié + PIN configuré + pas SUPER_ADMIN → jeton hors ligne, session de confiance |
| `/logout` | POST | ✅ | ✅ | ✅ | ✅ | ✅ | révoque session Keycloak |
| `/refresh` | POST | ✅ | ✅ | ✅ | ✅ | ✅ | refresh_token (normal ou hors ligne) → nouveaux tokens ; la session de l'appareil reçoit le nouveau (rotation, B53) |
| `/register/send-otp` | POST | ✅ | – | – | – | – | envoie OTP (SMS Orange, voir « Aiguillage des messages ») ; 3 envois / numéro / heure tous motifs (`OTP_RATE_LIMITED`), 5 essais par code (`OTP_TOO_MANY_ATTEMPTS`) – SE07 ; par adresse IP, tous numéros et motifs : **désactivée par défaut** (`OTP_LIMITE_PAR_IP`, en attente d'IN42), 30 / heure, 100 / 24 h (`OTP_RATE_LIMITED`, `data.retryAfterSeconds`) ; garde-fous SMS ensuite (3 SMS / numéro / jour, plafond quotidien) |
| `/register/verify-otp` | POST | ✅ | – | – | – | – | vérifie OTP |
| `/register/complete` | POST | ✅ | – | – | – | – | finalise inscription ; avec `clientType` (+`deviceInfo`) : connexion automatique, jetons à plat dans la réponse comme `/login` |
| `/forgot-password/send-otp` | POST | ✅ | – | – | – | – | anti-énumération |
| `/forgot-password/verify-otp` | POST | ✅ | – | – | – | – | |
| `/forgot-password/reset` | POST | ✅ | – | – | – | – | |
| `/pin/setup` | POST | ❌ | ✅ | ✅ | ✅ | ✅ | 🔒 JWT requis ; `motDePasse` + `appareilId` + `clientType` facultatifs (B53) → appareil de confiance, réponse `{confiance}` ; B55 : si `confiance`, jetons de la session hors ligne à plat comme `/login-pin` (le front les garde, pas de reconnexion par PIN) |
| `/login-pin` | POST | ✅ | ✅ | ✅ | ✅ | ✅ | session de **cet** appareil (`appareilId`, B53), aucun repli ; refus Keycloak ou pas de session → `PIN_SESSION_EXPIRED` ; 5 échecs → `PIN_LOCKED` 15 min ; 10 cumulés → `PIN_DISABLED` (SE07) |
| `/pin/reset/send-otp` | POST | ✅ | – | – | – | – | |
| `/pin/reset/verify-otp` | POST | ✅ | – | – | – | – | |
| `/pin/reset` | POST | ✅ | – | – | – | – | |

### 🔍 Utilisateurs (`/v1/users`)

| Endpoint | Méthode | Public | USER | MEMBER | ADMIN | SUPER_ADMIN | Notes |
|----------|---------|--------|------|--------|-------|-------------|-------|
| `/search?phone=xxx` | GET | ❌ | ✅ | ✅ | ✅ | ✅ | 🔒 couvre ACTIVE + PRE_ENROLLED, exclut soft-deleted ; 404 si inconnu |

### 👤 Profil utilisateur (`/v1/profile`)

| Endpoint | Méthode | USER | MEMBER | ADMIN | SUPER_ADMIN | Notes |
|----------|---------|------|--------|-------|-------------|-------|
| `/` | GET | ✅ | ✅ | ✅ | ✅ | 🔒 voir son propre profil |
| `/` | PUT | ✅ | ✅ | ✅ | ✅ | 🔒 firstName, lastName, email |
| `/phone/request-change` | POST | ✅ | ✅ | ✅ | ✅ | 🔒 OTP envoyé au nouveau numéro |
| `/phone/verify` | POST | ✅ | ✅ | ✅ | ✅ | 🔒 vérifie OTP + change partout |

### 🏦 Tontines (`/v1/tontines`)

| Endpoint | Méthode | USER | MEMBER | ADMIN | SUPER_ADMIN | Notes |
|----------|---------|------|--------|-------|-------------|-------|
| `/` | POST | ✅ | ✅ | ✅ | ✅ | 🔒 tout auth peut créer → devient ADMIN ; `dateDebut` passée (heure de Dakar) → 400 `DATE_DEBUT_PASSEE` (B46) ; `commissions` optionnelles enregistrées dans la même transaction (B30 : une refusée = rien créé) ; rythme `rythmeIntervalle`/`rythmeUnite`/`jourEcheance`/`heureEcheance`/`rappels` ou `frequence` (B26) ; `cotisationsParTour` ou `jackpotVise` (brut) + `declenchementJackpot` (B32, ROTATIVE ; BROUILLON seulement) ; `modeRemise` (B33, défaut `DISPONIBLE`) ; `moyensPaiement` et `moyensRemise` (B57, CASH / WAVE / ORANGE_MONEY, les trois par défaut) + `numeroWave` / `numeroOrangeMoney` (défaut : téléphone du gestionnaire) ; `visibiliteCaisse` (B29, défaut `MEMBRES`) ; réponse : `montantAEnvoyer` par moyen (OM + 0,8 % arrondi au franc supérieur, absent si montant libre), numéros visibles des seuls membres et du gestionnaire |
| `/simulation` | GET | ✅ | ✅ | ✅ | ✅ | 🔒 calendrier simulé (B26), sans effet en base : `nombreTours`, `premiereEcheance`, `derniereEcheance`, `echeances` (400 max) ; mêmes paramètres que la création ; B32 : `cotisationsParTour` ou `jackpotVise` + `montant` → `cotisationsParTour`, `jackpotParTour`, `tours[]` avec leurs échéances |
| `/` | GET | ✅ | ✅ | ✅ | ✅ | 🔒 SUPER_ADMIN voit tout ; autres voient les leurs ; `?role=GERE\|COTISE` ; chaque tontine porte `monRole`, `monMembreId`, `monStatutMembre` |
| `/{id}` | GET | ❌ | ✅¹ | ✅² | ✅ | 🔒 ¹membre de la tontine ²créateur |
| `/{id}` | PUT | ❌ | ❌ | ✅² | ✅ | 🔒 BROUILLON seulement ; `dateDebut` passée → `DATE_DEBUT_PASSEE` (B46) |
| `/{id}` | DELETE | ❌ | ❌ | ✅² | ✅ | 🔒 soft delete, BROUILLON seulement |
| `/{id}/activer` | PUT | ❌ | ❌ | ✅² | ✅ | 🔒 BROUILLON/SUSPENDUE → ACTIVE ; activation qui génère les tours (événementielle, rotative AUTOMATIQUE) avec une `dateDebut` passée → `DATE_DEBUT_PASSEE`, sans décalage automatique (B46) ; réactivation d'une SUSPENDUE et rotative MANUEL non concernées |
| `/{id}/suspendre` | PUT | ❌ | ❌ | ✅² | ✅ | 🔒 ACTIVE → SUSPENDUE |
| `/{id}/cloturer` | PUT | ❌ | ❌ | ✅² | ✅ | 🔒 ACTIVE/SUSPENDUE → TERMINEE (B33), irréversible ; points en suspens (tours non remis, gagnants à désigner, retards, compléments, paiements à valider) → 409 `TONTINE_CLOTURE_A_CONFIRMER` avec le détail dans `data`, puis corps `forcer: true` ; BROUILLON ou déjà TERMINEE → 400 `TONTINE_NON_CLOTURABLE` ; membres actifs notifiés (`TONTINE_CLOTUREE`) |
| `/{id}/ordre-beneficiaire` | PATCH | ❌ | ❌ | ✅² | ✅ | 🔒 ROTATIVE BROUILLON/ACTIVE/SUSPENDUE ; effet à la prochaine clôture ; vers ROTATION/ALEATOIRE refusé si un tour attend ses gagnants (409 `DESIGNATION_EN_ATTENTE`) ; membres actifs notifiés (`ORDRE_BENEFICIAIRE_MODIFIE`) |
| `/{id}/reglages` | PATCH | ❌ | ❌ | ✅² | ✅ | 🔒 réglages modifiables à tout moment, tontine non TERMINEE : `regleRetrait` (B42, événementielle seulement, sinon `RETRAIT_NON_DISPONIBLE` ; déclarée à la création, modifiable en BROUILLON seulement depuis B56, sinon `REGLE_RETRAIT_NON_MODIFIABLE`) ; `modeRemise` (rotative seulement) (option de remise par défaut, effet aux prochaines remises ; `CAISSE` → 400 `MODE_REMISE_INDISPONIBLE`) ; `ouvertureTours` `A_LA_DATE`/`A_LA_REMISE` (B33 lot 3) ; `remiseAutomatique` (rotative seulement, sinon `REMISE_AUTOMATIQUE_NON_DISPONIBLE`) ; `moyensPaiement` et `moyensRemise` (B57, BROUILLON seulement, sinon `MOYENS_NON_MODIFIABLES`, même liste acceptée) ; `numeroWave` / `numeroOrangeMoney` à tout moment, membres actifs prévenus en cours (`NUMERO_PAIEMENT_MODIFIE`) ; `visibiliteCaisse` (B29) : libre en BROUILLON, ensuite GESTIONNAIRE → MEMBRES seulement (`VISIBILITE_CAISSE_NON_MODIFIABLE`), même tontine TERMINEE, membres prévenus (`CAISSE_OUVERTE`) ; audité |
| `/{id}/distribution` | GET | ❌ | ✅¹ | ✅² | ✅ | 🔒 répartition finale ÉVÉNEMENTIELLE relue (B51) : lignes (`montantCotise`, `montantCommission`, `montantRetire`, `montantNet`, `statutMembre` ; B57 : `moyenRemise`, `fraisRemise`, `montantVerse`) + totaux (`totalFraisRemise`) + `dateDistribution` ; ¹membre : sa ligne seulement ; rotative → 400 ; pas encore distribuée → 404 `DISTRIBUTION_NON_FAITE` |
| `/{id}/distribution/{membreId}/moyen-remise` | PATCH | ❌ | ❌ | ✅² | ✅ | 🔒 change le moyen de réception d'un membre après la distribution (B57 lot 3) : frais recalculés sur sa part nette ; `MOYEN_REMISE_NON_ACCEPTE` ; audité |
| `/{id}/echeance` | PATCH | ❌ | ❌ | ✅² | ✅ | 🔒 jour / heure d'échéance et rappels (B26), tontine non TERMINEE ; tours pas encore commencés replanifiés, tour en cours inchangé ; membres actifs notifiés (`REGLES_MODIFIEES`) |

### 👥 Membres (`/v1/tontines/{tontineId}/membres`)

| Endpoint | Méthode | USER | MEMBER | ADMIN | SUPER_ADMIN | Notes |
|----------|---------|------|--------|-------|-------------|-------|
| `/` | GET | ❌ | ✅¹ | ✅² | ✅ | 🔒 filtres `?statut=`, `?q=` (nom, téléphone), `?cycleId=&aPaye=true\|false` (cotisation active ou non sur le cycle ; cycle hors tontine → 404) ; `?echeanceId=&aPaye=` (B32, prioritaire, hors tontine → `ECHEANCE_INTROUVABLE`) |
| `/` | POST | ❌ | ❌ | ✅² | ✅ | 🔒 ajout par **phone** (+ firstName/lastName si numéro inconnu) **ou** par **qrToken** `m_…` (QR scanné, compte existant, numéro jamais exposé) ; exactement un des deux (`MEMBER_IDENTIFIER_REQUIRED`) |
| `/{membreId}` | DELETE | ❌ | ❌ | ✅² | ✅ | 🔒 soft delete, statut → SORTI |
| `/{membreId}/statut` | PATCH | ❌ | ❌ | ✅² | ✅ | 🔒 ACTIF / SUSPENDU / SORTI |
| `/{membreId}/moyen-remise` | PATCH | ❌ | ✅¹ (le sien) | ✅² | ✅ | 🔒 moyen de réception préféré (B57) parmi `moyensRemise`, sinon `MOYEN_REMISE_NON_ACCEPTE` ; sans choix : espèces si proposées, sinon le premier proposé ; audité |

### 💰 Cotisations (`/v1/tontines/{tontineId}/cotisations`)

| Endpoint | Méthode | USER | MEMBER | ADMIN | SUPER_ADMIN | Notes |
|----------|---------|------|--------|-------|-------------|-------|
| `/` | GET | ❌ | ✅¹ | ✅² | ✅ | 🔒 ¹MEMBER voit les siennes seulement ; filtres `?cycleId=`, `?membreId=` (admin uniquement, ignoré pour MEMBER), `?statut=` (multi) et `?q=` (nom, téléphone, référence) — filtre tontine toujours appliqué |
| `/{id}` | GET | ❌ | ✅¹ | ✅² | ✅ | 🔒 |
| `/` | POST | ❌ | ✅¹ | ❌ | ✅ | 🔒 le cotisant enregistre son paiement ; B32 : `echeanceId` facultatif (défaut = échéance courante), une cotisation active par membre **et par échéance** (409), échéance future → `ECHEANCE_NON_OUVERTE` (B47 : aussi sous-cycle **événementiel** dont la `dateDebut` n'est pas atteinte ; rotative : paiement d'avance permis), inconnue → 404 `ECHEANCE_INTROUVABLE`, échéance passée = régularisation ; B33 : accepté aussi sur un tour TERMINE (sans `echeanceId` = première échéance impayée du membre), tour EN_ATTENTE → `NO_CYCLE_IN_PROGRESS`, événementielle après distribution finale → `REGULARISATION_IMPOSSIBLE` ; membre SORTI ou SUSPENDU → 400 `MEMBRE_INACTIF` (B44) |
| `/admin` | POST | ❌ | ❌ | ✅² | ✅ | 🔒 saisie admin pour n'importe quel membre (y compris PRE_ENROLLED), créée directement VALIDE ; `datePaiement` optionnelle (≤ maintenant, ≥ début du tour) pour la ponctualité ; `echeanceId`, tour TERMINE, `ECHEANCE_NON_OUVERTE` et `MEMBRE_INACTIF` comme la déclaration (B32, B33, B44, B47) |
| `/{id}` | PATCH | ❌ | ❌ | ✅² | ✅ | 🔒 correction (champs non-null) : EN_ATTENTE, EN_RETARD (B33), ou VALIDE sur un cycle EN_COURS ; refusé si REFUSE ou VALIDE sur un cycle TERMINE |
| `/{id}/valider` | PUT | ❌ | ❌ | ✅² | ✅ | 🔒 EN_ATTENTE ou EN_RETARD (B33) → VALIDE ; B32 : en `TOUS_PAYES`, la validation qui complète le tour le clôture (AUTOMATIQUE) ou notifie `JACKPOT_PRET` (MANUEL) — idem `/admin` |
| `/{id}/refuser` | PUT | ❌ | ❌ | ✅² | ✅ | 🔒 EN_ATTENTE ou EN_RETARD (B33) → REFUSE, `motif` obligatoire ; notifie le membre (`COTISATION_REFUSEE`) ; le membre peut redéclarer sur le même cycle |
| `/recap/{cycleId}` | GET | ❌ | ❌ | ✅² | ✅ | 🔒 statut de cotisation par membre pour un cycle (pageable, SORTI exclus sauf `?inclureSortis=true` : SORTI ayant une cotisation EN_ATTENTE / VALIDE / EN_RETARD sur ce tour, B48 ; retirés toujours exclus) ; B32 : champs sur l'échéance de référence (`?echeanceId=`, défaut courante) + `nombreEcheances`, `echeancesDues`, `echeancesPayees`, `echeances[]` |
| `/recap-total` | GET | ❌ | ❌ | ✅² | ✅ | 🔒 total VALIDÉ cumulé par membre, tous cycles (pageable, SORTI exclus sauf `?inclureSortis=true` : SORTI ayant au moins une cotisation VALIDE, B48 ; retirés toujours exclus) |

### 🔄 Cycles (`/v1/tontines/{tontineId}/cycles`)

| Endpoint | Méthode | USER | MEMBER | ADMIN | SUPER_ADMIN | Notes |
|----------|---------|------|--------|-------|-------------|-------|
| `/` | GET | ❌ | ✅¹ | ✅² | ✅ | 🔒 |
| `/{cycleId}` | GET | ❌ | ✅¹ | ✅² | ✅ | 🔒 B32 : `montantJackpotPrevu` (brut du tour complet ; tour remis depuis B33 : celui retenu à la remise), `tousPayes` (tour EN_COURS) ; B33 : `modeRemise`, `resteARecevoir`, `montantAvance` (tour remis) |
| `/beneficiaires` | GET | ❌ | ✅¹ | ✅² | ✅ | 🔒 historique des cycles TERMINE avec gagnants (pageable, tri numeroCycle ASC) |
| `/proposition` | GET | ❌ | ❌ | ✅² | ✅ | 🔒 ROTATIVE MANUEL : tour proposé selon le rythme et `cotisationsParTour` (`?dateDebut=`, défaut aujourd'hui) : `dateFin`, `nombreEcheances`, `echeances` ; sans effet en base (B32) |
| `/` | POST | ❌ | ❌ | ✅² | ✅ | 🔒 mode MANUEL uniquement ; un autre tour EN_COURS → `CYCLE_ALREADY_IN_PROGRESS` en `A_LA_REMISE`, en `A_LA_DATE` seulement si `dateDebut` ≤ fin du dernier tour EN_COURS (B33 lot 3) ; `dateFin` facultative (absente = les N échéances du rythme ; choisie = échéances jusqu'à cette date, la dernière ramenée dessus ; reliquat de moins d'une demi-période fusionné dans l'échéance précédente, B26/B32) |
| `/{cycleId}/remise/apercu` | GET | ❌ | ❌ | ✅² | ✅ | 🔒 aperçu avant remise (B33), tour EN_COURS d'une ROTATIVE, sans effet en base : `jackpotPrevu`, `collecte`, `manquant`, `retardataires[]`, `options[]` (une par `modeRemise` : `possible`, `montantNet`, `montantBeneficiaire`, `commission`, `avanceGestionnaire`, `resteARecevoir`, `montantARecuperer`) ; B57 : `moyensRemise[]` (`moyen`, `montantBrut`, `frais`, `montantVerse`, `fraisRetraitMembre`) sur la part d'un gagnant |
| `/{cycleId}/cloturer` | PUT | ❌ | ❌ | ✅² | ✅ | 🔒 EN_COURS → TERMINE, calcul jackpot + commissions ; B33 : corps facultatif `modeRemise` (défaut = réglage de la tontine) ; `ATTENDRE` avec un manque → 409 `REMISE_JACKPOT_INCOMPLETE` ; `CAISSE`, ou `AVANCE_COMMISSION` que la commission ne couvre pas → 400 `MODE_REMISE_INDISPONIBLE` ; B45 (heure de Dakar) : `dateDebut` pas atteinte → 400 `TOUR_NON_COMMENCE` (sauf rotative dont tous les membres actifs ont payé tout le tour) ; dernier sous-cycle événementiel avant sa `dateFin` → 400 `CLOTURE_FINALE_PREMATUREE` (fin anticipée : `PUT /tontines/{id}/cloturer` + `forcer`) |
| `/{cycleId}/beneficiaire` | PATCH | ❌ | ❌ | ✅² | ✅ | 🔒 ordreBeneficiaire MANUEL ou HYBRIDE + cycle TERMINE sans gagnant ; `membreIds` vide = tirage aléatoire de `nombreGagnants` (priorités accordées servies d'abord) ; refuse doublons, membres non ACTIF et membres `aRecuJackpot` |
| `/{cycleId}/gagnants/{membreId}/moyen-remise` | PATCH | ❌ | ❌ | ✅² | ✅ | 🔒 change le moyen de réception d'un gagnant après la remise (B57) : frais recalculés sur le reçu, `montantVerse` mis à jour ; gagnants : `moyenRemise`, `fraisRemise`, `montantVerse` (Wave : 1 % plafonné retiré ; compléments B33 : mêmes frais) |

### 💵 Retraits d'épargne (`/v1/tontines/{tontineId}`, B42 lots 1–2)

| Endpoint | Méthode | USER | MEMBER | ADMIN | SUPER_ADMIN | Notes |
|----------|---------|------|--------|-------|-------------|-------|
| `/retraits/admin` | POST | ❌ | ❌ | ✅² | ✅ | 🔒 retrait déjà remis → `REMIS` ; B57 lot 3 : `methodePaiement` facultatif parmi `moyensRemise` (sinon `MOYEN_REMISE_NON_ACCEPTE`), absent = préféré du membre, sinon espèces ; `fraisRemise` (Wave 1 % plafonné) et `montantVerse` = montant − frais, le solde baisse du montant ; événementielle ACTIVE/SUSPENDUE non distribuée (`RETRAIT_NON_DISPONIBLE`), règle `LIBRE` (`RETRAIT_INTERDIT`) ; `PARTIEL` ≤ solde (`RETRAIT_SOLDE_INSUFFISANT`, `data.solde`) ; `TOTAL` = tout le solde → membre soldé (`soldeLe`, `MEMBRE_SOLDE` ensuite), refusé tant que des cotisations EN_ATTENTE/EN_RETARD restent (`RETRAIT_COTISATIONS_EN_ATTENTE`) ; `dateRemise` passée permise (≥ début de la tontine) ; `RETRAIT_REMIS` sauf report de plus de 24 h |
| `/retraits` | POST | ❌ | ✅¹ | ❌ | ❌ | 🔒 demande du membre pour lui-même (lot 2) → `DEMANDE`, origine MEMBRE ; mêmes règles que la saisie ; une seule en cours (409 `RETRAIT_DEJA_EN_COURS`) ; `RETRAIT_DEMANDE` au gestionnaire (in-app + WhatsApp `JACKPOT`) |
| `/retraits/{retraitId}/accepter` | PUT | ❌ | ❌ | ✅² | ✅ | 🔒 `DEMANDE` → `ACCEPTE` (facultatif) ; `RETRAIT_ACCEPTE` au membre (in-app + WhatsApp) ; `RETRAIT_NOT_PENDING` |
| `/retraits/{retraitId}/remettre` | PUT | ❌ | ❌ | ✅² | ✅ | 🔒 `DEMANDE`/`ACCEPTE` → `REMIS` (`methodePaiement` facultatif comme la saisie, frais B57, référence, `dateRemise`) : contrôles de la saisie au moment de la remise, total = tout le solde à cette date, reprise figée ; `RETRAIT_REMIS` |
| `/retraits/{retraitId}/refuser` | PUT | ❌ | ❌ | ✅² | ✅ | 🔒 `DEMANDE`/`ACCEPTE` → `REFUSE`, `motif` obligatoire transmis au membre (`RETRAIT_REFUSE`, in-app + WhatsApp) |
| `/retraits` | GET | ❌ | ✅¹ | ✅² | ✅ | 🔒 `?membreId=&statut=` (multi) ; ¹les siens seulement ; tri `dateRemise` DESC (demandes non remises en tête) |
| `/retraits/export` | GET | ❌ | ❌ | ✅² | ✅ | 🔒 CSV de tous les retraits ; colonnes `Frais de transfert` et `Versé` en fin de ligne (B57) |
| `/retraits/{retraitId}` | DELETE | ❌ | ✅¹ (sa demande) | ✅² | ✅ | 🔒 → `ANNULE` ; demande en cours : le membre ou le gestionnaire, `{motif}` facultatif ; retrait remis : gestionnaire, `{motif}` obligatoire (`VALIDATION_ERROR`), total annulé = membre plus soldé ; `RETRAIT_NON_ANNULABLE` (déjà annulé, distribution faite, partiel d'un membre soldé) |
| `/membres/{membreId}/solde` | GET | ❌ | ✅¹ (le sien) | ✅² | ✅ | 🔒 `totalCotiseValide`, `totalRetire`, `solde`, `soldeLe` ; B57 : `moyenRemise` (par défaut), `moyensRemise[]` (brut, frais, versé pour tout le solde) |

### 📒 Reprise d'une tontine commencée (`/v1/tontines/{tontineId}/reprise`, B41 lots 1 et 3)

| Endpoint | Méthode | USER | MEMBER | ADMIN | SUPER_ADMIN | Notes |
|----------|---------|------|--------|-------|-------------|-------|
| `/` | GET | ❌ | ✅¹ (le sien + total) | ✅² | ✅ | 🔒 `statut` AUCUNE \| OUVERTE \| FIGEE, `dateDebutReelle`, `figeeLe`, `cycleId` (tour n° 0), `total`, `soldes[]` ; lot 3 : `mode` SOLDES \| IMPORT, `nombreLignes`, par membre `nombreLignes`, `premiereDate`, `derniereDate` (un import : un solde par membre, total de ses versements) |
| `/` | PUT | ❌ | ❌ | ✅² | ✅ | 🔒 `{dateDebutReelle, soldes:[{membreId, montant, note}]}` remplace l'ensemble (créé / modifié / retiré, audité, aucune notification) ; événementielle non terminée (`REPRISE_NON_AUTORISEE`), pas figée (`REPRISE_FIGEE`), cahier avant `dateDebut` sans limite (`REPRISE_DATE_INVALIDE`), francs entiers ; cahier importé → 409 `REPRISE_DEJA_SAISIE` |
| `/import` | POST | ❌ | ❌ | ✅² | ✅ | 🔒 lot 3, multipart `fichier` (CSV `telephone;date;montant;note`, 1 Mo / 10 000 lignes, sinon 413 `FICHIER_TROP_VOLUMINEUX`) ; tout ou rien : une ligne rejetée → 400 `REPRISE_IMPORT_REJETE`, rapport par ligne (`motif` `MotifRejetCahier`) dans `data` ; `?simulation=true` : rapport sans écriture ; soldes ou import déjà présents → 409 `REPRISE_DEJA_SAISIE` (`data.mode`) ; fichier inexploitable → `REPRISE_FICHIER_INVALIDE` ; aucune notification |
| `/import` | DELETE | ❌ | ❌ | ✅² | ✅ | 🔒 retire tous les versements importés (audité) tant que non figée ; sans effet sans import |
| `/figer` | POST | ❌ | ❌ | ✅² | ✅ | 🔒 plus modifiable, `SOLDE_DEPART` à chaque membre (un message par membre, son total) (in-app + WhatsApp `JACKPOT`) ; sans effet si déjà figée ; gel automatique au premier retrait et à la distribution finale |

### 🙏 Priorités de jackpot (`/v1/tontines/{tontineId}/priorites`)

| Endpoint | Méthode | USER | MEMBER | ADMIN | SUPER_ADMIN | Notes |
|----------|---------|------|--------|-------|-------------|-------|
| `/` | POST | ❌ | ✅¹ | ❌ | ❌ | 🔒 le membre demande (motif optionnel) → EN_ATTENTE, gestionnaire notifié ; `PRIORITE_NON_DISPONIBLE`, `MEMBRE_NON_ELIGIBLE_JACKPOT`, `PRIORITE_DEJA_ACTIVE` |
| `/attribuer` | POST | ❌ | ❌ | ✅² | ✅ | 🔒 `{membreId, motif}` → ACCEPTEE d'emblée (accord pris hors application) |
| `/` | GET | ❌ | ✅¹ | ✅² | ✅ | 🔒 `?statut=` ; `motif` visible du gestionnaire et du membre concerné uniquement |
| `/{prioriteId}/accepter` | PUT | ❌ | ❌ | ✅² | ✅ | 🔒 EN_ATTENTE → ACCEPTEE ; membre + autres membres actifs notifiés ; `PRIORITE_NOT_PENDING` |
| `/{prioriteId}/refuser` | PUT | ❌ | ❌ | ✅² | ✅ | 🔒 EN_ATTENTE → REFUSEE, motif optionnel ; membre notifié |
| `/{prioriteId}` | DELETE | ❌ | ✅¹ (la sienne) | ✅² | ✅ | 🔒 EN_ATTENTE/ACCEPTEE → ANNULEE |

### 🧾 Caisse commune (`/v1/tontines/{tontineId}/caisse`, B29 lot 1)

| Endpoint | Méthode | USER | MEMBER | ADMIN | SUPER_ADMIN | Notes |
|----------|---------|------|--------|-------|-------------|-------|
| `/` | GET | ❌ | ✅³ | ✅² | ✅ | 🔒 `{commune:{solde,totalEntrees,totalSorties}, repriseEnCours, visibilite}` ; `repriseEnCours` : reprise B41 ouverte, soldes de départ pas encore entrés |
| `/mouvements` | GET | ❌ | ✅³ | ✅² | ✅ | 🔒 paginé (tri `dateMouvement` DESC), `?type=` répétable, `?du=&au=` inclus (`du` > `au` → `INVALID_PARAMETER`) |
| `/mouvements/export` | GET | ❌ | ✅³ | ✅² | ✅ | 🔒 CSV (`;` + BOM, 10 000 lignes max) |
| `/ajustements` | POST | ❌ | ❌ | ❌ | ✅ | 🔒 `{sens, montant, motif}` (motif obligatoire, francs entiers), audité |

> ³ membre (ACTIF, SUSPENDU, SORTI ; pas un membre retiré) si `visibiliteCaisse = MEMBRES`, sinon 403 `CAISSE_NON_VISIBLE`.
> Mouvements (`mouvements_caisse`, `JournalCaisse`) écrits dans la transaction de l'opération, jamais modifiés
> (correction = mouvement inverse `inverseDe`) : `COTISATION` (entrée à la validation / saisie ; inverse + nouvelle
> entrée si une VALIDE est corrigée), `SOLDE_DEPART` (gel de la reprise), `AVANCE_GESTIONNAIRE` (remise avec avance),
> `REMBOURSEMENT_AVANCE` (régularisation), `JACKPOT` (brut par gagnant, compléments compris ; frais Wave hors caisse),
> `COMMISSION_GESTIONNAIRE`, `RETRAIT` (inverse à l'annulation, `retraits_epargne.mouvement_id`), `DISTRIBUTION`
> (une ligne par membre), `AJUSTEMENT`. Contrôle : `Docs/diagnostic/controle-b29.sql`.

### 💸 Commissions (`/v1/tontines/{tontineId}/commissions`)

| Endpoint | Méthode | USER | MEMBER | ADMIN | SUPER_ADMIN | Notes |
|----------|---------|------|--------|-------|-------------|-------|
| `/` | POST | ❌ | ❌ | ✅² | ✅ | 🔒 max 1 par type (`COMMISSION_ALREADY_EXISTS`) ; `POURCENTAGE_JACKPOT` ≤ 100 (`COMMISSION_PERCENTAGE_TOO_HIGH`, aussi au PUT) ; possible aussi dès `POST /v1/tontines` (B30) |
| `/` | GET | ❌ | ✅¹ | ✅² | ✅ | 🔒 |
| `/{commissionId}` | PUT | ❌ | ❌ | ✅² | ✅ | 🔒 valeur + description |
| `/{commissionId}` | DELETE | ❌ | ❌ | ✅² | ✅ | 🔒 soft delete |

> ¹ = membre de cette tontine · ² = créateur de cette tontine

### 📊 Dashboard Admin (`/v1/admin`)

| Endpoint | Méthode | ADMIN | SUPER_ADMIN | Description |
|----------|---------|-------|-------------|-------------|
| `/dashboard` | GET | ❌ | ✅ | Statistiques globales plateforme |
| `/dashboard/tontines` | GET | ❌ | ✅ | Toutes tontines + statuts (pageable, filtres `?statut=`, `?q=`) |
| `/dashboard/users` | GET | ❌ | ✅ | Tous les utilisateurs (pageable, filtres `?accountStatus=ACTIVE|PRE_ENROLLED` (ACTIVE inclut NULL), `?role=`, `?q=` prénom/nom/téléphone/email) |
| `/dashboard/users/{id}` | GET | ❌ | ✅ | Détail utilisateur |
| `/dashboard/users/{id}/disable` | POST | ❌ | ✅ | Désactiver un compte |
| `/dashboard/users/{id}/enable` | POST | ❌ | ✅ | Réactiver un compte |
| `/dashboard/users/{id}/roles` | PUT | ❌ | ✅ | Modifier les rôles |
| `/dashboard/contributions` | GET | ❌ | ✅ | Toutes cotisations (pageable, filtres cumulables `?statut=` `?tontineId=`) |
| `/envois` | GET | ❌ | ✅ | Journal des envois WhatsApp / SMS (B59, R6) : pageable (tri `createdAt` DESC), filtres `?statut=` (multi : ENVOYE \| ECHEC \| IGNORE \| SIMULE \| DIFFERE \| BLOQUE), `?canal=`, `?famille=`, `?userId=` ou `?telephone=` (inconnu = vide), `?du=&au=` inclus ; numéro masqué, jamais le texte ; 90 jours |
| `/envois/statistiques` | GET | ❌ | ✅ | Compteurs (`?du=&au=` inclus, défaut aujourd'hui ; `du` > `au` → `INVALID_PARAMETER`) : par canal SMS / WHATSAPP total, envoyés, échecs, bloqués, différés, simulés, ignorés + `parStatut`, `parFamille`, `parType` ; `sms` du jour : `fournisseur`, `plafondQuotidien`, `comptesAujourdhui`, `restantsAujourdhui`, `parNumeroParJour`, `enAttenteNuit`, `soldeFournisseur` toujours présent : `etat` CONNU \| INCONNU (illisible, ou LAM / simulé : `SOLDE_NON_FOURNI`), Orange : `unitesRestantes`, `statut`, `expiration`, `offre`, `luLe`, lu au plus toutes les 5 min ; jamais de 500 ni de jeton / identifiant ; `aiguillage` (types par canal) |
| `/my-dashboard` | GET | ✅ | ✅ | Métriques de l'admin pour ses tontines (`tontines` = `PagedModel`) + agrégats globaux : `nombreTontinesGerees`, `montantTotalValide`, `totalMembres`, `totalCotisationsEnAttente/EnRetard`, `totalDemandesEnAttente`, `totalCollecteToursEnCours`, `totalAttenduToursEnCours` ; par tontine : `gagnantsADesigner`, `demandesEnAttente`, `prioritesEnAttente`, `retraitsEnAttente` (B42 lot 2), `toursARemettre` (tours EN_COURS antérieurs au tour en cours, B33 lot 3) + `cycleEnCours` (le plus récent des tours EN_COURS ; `montantCollecte`, `montantEnAttente`, `montantAttendu` = `montantJackpotPrevu` sur le tour complet, `tousPayes`, `nombreEcheances`, `numeroEcheanceCourante`, `membresAyantPaye` / `membresEnAttente` sur l'échéance courante, `membresActifs`) (B32) |

### 🙋 Mon espace (`/v1/me`)

| Endpoint | Méthode | USER | MEMBER | ADMIN | SUPER_ADMIN | Notes |
|----------|---------|------|--------|-------|-------------|-------|
| `/summary` | GET | ✅ | ✅ | ✅ | ✅ | 🔒 résumé « Je cotise » : par tontine où je cotise (membership, totaux, tours, tour EN_COURS, `cotisationDue` A_PAYER/EN_ATTENTE/VALIDE, `echeancesARegulariser` (B33 : échéances impayées de tours remis), gestionnaire) + totaux et jackpots reçus ; `soldeReprise` (absent sans reprise) et `dateDebutReelle` (B41) ; `moyenRemisePrefere` (B57) ; `moyensPaiement`, `moyensRemise`, `numeroWave`, `numeroOrangeMoney`, `montantAEnvoyer` (absent si montant libre) comme `TontineResponse` (B58) ; `retraitEnCours` (ma demande DEMANDE / ACCEPTE, B42 lot 2) ; par tontine `totalJackpotsRecus` / `nombreJackpotsRecus` (0 si rien ; en EVENEMENTIELLE = part de la distribution finale) ; liste non paginée |
| `/gestion/cotisations` | GET | ✅ | ✅ | ✅ | ✅ | 🔒 paiements de **toutes les tontines que j'ai créées** (file « À valider »), filtres `?statut=` (multi), `?tontineId=`, `?q=` ; pageable |
| `/gestion/cotisations/valider` | POST | ✅ | ✅ | ✅ | ✅ | 🔒 validation groupée `{cotisationIds}` (1–100) ; chaque cotisation dans sa propre transaction, résultat par id avec `code` d'échec ; toujours 200 |
| `/jackpots` | GET | ✅ | ✅ | ✅ | ✅ | 🔒 reçus (`nature` JACKPOT \| DISTRIBUTION_FINALE, tri date DESC ; B58 : `moyenRemise`, `fraisRemise`, `montantVerse`, absents avant B57) + `aVenir` (ROTATION : rang, tour et date estimés ; TIRAGE / CHOIX : sans estimation) |
| `/activite` | GET | ✅ | ✅ | ✅ | ✅ | 🔒 fil cotisations + jackpots + distributions finales `DISTRIBUTION_RECUE` + soldes de départ `REPRISE` datés du début du cahier (B41) (UNION native, tri date DESC imposé), `?mode=COTISE\|GERE`, `?tontineId=`, `?type=` (répétable : `?type=A&type=B`), `?statut=` |
| `/qr` | GET | ✅ | ✅ | ✅ | ✅ | 🔒 mon QR : jeton opaque stable `m_…` + url (pas de téléphone) |
| `/qr/regenerer` | POST | ✅ | ✅ | ✅ | ✅ | 🔒 nouveau jeton, l'ancien → 404 |
| `/activite/export` | GET | ✅ | ✅ | ✅ | ✅ | 🔒 export CSV du fil (mêmes filtres), `;` + BOM UTF-8, 10 000 lignes max |
| `/password` | POST | ✅ | ✅ | ✅ | ✅ | 🔒 changer de mot de passe (ancien vérifié) ; `deconnecterAutresAppareils` ; codes `CURRENT_PASSWORD_INVALID`, `PASSWORD_UNCHANGED` |
| `/sessions` | GET | ✅ | ✅ | ✅ | ✅ | 🔒 appareils connectés (1 session par `appareilId`, B53 ; avant : par clientType), `courante` via le `sid` du JWT, `confiance`, `derniereUtilisation` |
| `/sessions/{id}` | DELETE | ✅ | ✅ | ✅ | ✅ | 🔒 déconnexion à distance (révocation Keycloak, jeton hors ligne compris + suppression) ; 404 si pas à moi |
| `/preferences` | GET / PUT | ✅ | ✅ | ✅ | ✅ | 🔒 préférences synchronisées (JSONB) : favoris (50 max), dernierMode, masquerMontant, dernierMoyenPaiement, `derniereTontineGeree` (null si l'utilisateur n'en est pas/plus gestionnaire, sans refus) |
| `/gestion/demandes` | GET | ✅ | ✅ | ✅ | ✅ | 🔒 demandes d'adhésion reçues sur mes tontines (`?statut=`, `?tontineId=`), avec téléphone |
| `/demandes` | GET | ✅ | ✅ | ✅ | ✅ | 🔒 mes demandes d'adhésion envoyées |

### ✉️ Invitations et demandes d'adhésion

| Endpoint | Méthode | Accès | Notes |
|----------|---------|-------|-------|
| `/v1/tontines/{id}/invitation` | POST | créateur, SUPER_ADMIN | code `XXXX-XXXX` + url + qrToken `t_<code>` ; `?regenerer=true` ; tontine BROUILLON/ACTIVE |
| `/v1/tontines/{id}/invitation` | DELETE | créateur, SUPER_ADMIN | révoque (lien et QR → 404) |
| `/v1/public/invitations/{code}` | GET | 🌐 public (JWT facultatif) | aperçu minimal sans données des membres ; `placesRestantes`, `ouverte` ; avec JWT valide (`JwtOptionnel`) : `dejaMembre`, `estGestionnaire`, `demandeEnAttente`, `tontineId` (si membre ou gestionnaire) — absents sinon, jamais de 401 |
| `/v1/invitations/{code}/demandes` | POST | tout auth | demande EN_ATTENTE ; `DEMANDE_DEJA_EN_ATTENTE`, `MEMBER_ALREADY_IN_TONTINE`, `TONTINE_FULL`, `TONTINE_NOT_OPEN` |
| `/v1/tontines/{id}/demandes/{demandeId}/accepter` | PUT | créateur, SUPER_ADMIN | réutilise l'ajout de membre (`ordreJackpot` optionnel) ; `DEMANDE_NOT_PENDING` |
| `/v1/tontines/{id}/demandes/{demandeId}/refuser` | PUT | créateur, SUPER_ADMIN | motif optionnel, notification `ADHESION_REFUSEE` |

### 🌐 Public / divers

| Endpoint | Méthode | Accès | Notes |
|----------|---------|-------|-------|
| `/v1/public/frais-paiement` | GET | 🌐 public | référentiel des frais des opérateurs (B57) : `moyen`, `operation` (TRANSFERT / RETRAIT), `taux` (%), `plafond`, `payePar` |
| `/v1/public/frais-paiement/simulation` | GET | 🌐 public | frais pour un montant quelconque, sans effet en base (B58) : `?montant=` (francs entiers > 0, sinon `VALIDATION_ERROR`), `?moyens=` répétable (défaut : les trois) → `montantAEnvoyer` par moyen + `remise[]` (`RemiseParMoyen`) ; même calcul que les tontines |
| `/v1/admin/frais-paiement/{id}` | PUT | SUPER_ADMIN | nouveau `taux` (0–100) et `plafond`, audités, effet immédiat sur les montants calculés (B57) |
| `/v1/public/config` | GET | 🌐 public | `supportWhatsapp`, `supportEmail`, `versionMinimaleApp` (bloquante), `versionRecommandeeApp` (bandeau) — env `SUPPORT_WHATSAPP`, `SUPPORT_EMAIL`, `APP_VERSION_MINIMALE`, `APP_VERSION_RECOMMANDEE` ; champ absent si non configuré ; versions en SemVer strict `X.Y.Z`, sinon le backend refuse de démarrer |
| `/v1/tontines/{id}/cotisations/export` | GET | créateur, SUPER_ADMIN | export CSV (`format=csv`, `cycleId`, `statut`) ; colonnes historiques inchangées, puis (B26) `Échéance du tour`, `Ponctualité`, `Payée le`, `Rythme` (libellé lisible), puis (B41) `Origine` (déclarée / saisie / reprise du cahier) en fin de ligne |
| `/v1/code-list/{id}` | DELETE | SUPER_ADMIN | suppression logique ; valeurs système refusées (`CODE_LIST_SYSTEM_VALUE`) ; recréer restaure |

> `GET /v1/qr/{token}` (tout auth) : résout un QR membre → identité sans téléphone + `dansMesTontines` (tontines gérées par l'appelant : membreId, statut, `aPayeCycleEnCours`). Préfixe `t_` réservé aux invitations (B16).

### 🔔 Notifications (`/v1/notifications`)

| Endpoint | Méthode | USER | MEMBER | ADMIN | SUPER_ADMIN | Notes |
|----------|---------|------|--------|-------|-------------|-------|
| `/` | GET | ✅ | ✅ | ✅ | ✅ | 🔒 notifications paginées (lues + non lues, tri createdAt DESC) ; liens `tontineId`, `cycleId`, `cotisationId`, `membreId`, `demandeId` (DEMANDE_ADHESION, ADHESION_REFUSEE) quand ils existent |
| `/unread-count` | GET | ✅ | ✅ | ✅ | ✅ | 🔒 compteur badge cloche |
| `/{id}/read` | PATCH | ✅ | ✅ | ✅ | ✅ | 🔒 marquer une notification lue (idempotent) |
| `/read-all` | PATCH | ✅ | ✅ | ✅ | ✅ | 🔒 tout marquer lu en une opération (bulk) |

### 📊 Dashboard Super Admin — métriques clés

```
┌─────────────────────────────────────────────────────────────┐
│  SUPER ADMIN DASHBOARD                                      │
├─────────────────┬───────────────────┬───────────────────────┤
│ Utilisateurs    │ Tontines          │ Finances              │
│ • Total         │ • Total           │ • Cotisations ce mois │
│ • Actifs        │ • Actives         │ • Jackpots remis      │
│ • Nouveaux /mois│ • En attente      │ • Commissions totales │
│ • Désactivés    │ • Clôturées       │ • Retards en cours    │
├─────────────────┴───────────────────┴───────────────────────┤
│ Activité récente (dernières 24h)                            │
│ • Nouveaux inscrits · Connexions · Cotisations enregistrées │
└─────────────────────────────────────────────────────────────┘
```

---

## Architecture des modules

```
src/main/java/com/africa/dinthialma_backend/
├── auth/           ✅ Auth, inscription OTP, Keycloak, PIN, profil
│   ├── codeList/       UserRole, ClientType, AccountStatus
│   ├── config/         KeycloakClientConfig, KeycloakProperties
│   ├── controller/     AuthController, UserProfileController
│   ├── dto/            LoginRequest/Response, RegisterCompleteRequest/Response,
│   │                   RefreshTokenRequest, UserProfileResponse, UpdateProfileRequest,
│   │                   PhoneChangeRequest, PhoneChangeVerifyRequest, …
│   ├── entity/         User, OtpVerification, UserRoleAssignment, UserSession,
│   │                   PhoneChangeRequestEntity
│   ├── repository/     UserRepository, OtpVerificationRepository,
│   │                   UserRoleAssignmentRepository, UserSessionRepository,
│   │                   PhoneChangeRequestRepository
│   └── service/
│       ├── interfaces/ KeycloakAuthService, LoginService, RegistrationService,
│       │               PasswordResetService, PinService, UserSessionService,
│       │               UserProfileService
│       └── impl/       (implémentations correspondantes)
├── tontine/        ✅ Complet (entités + repo + service + controller)
│   ├── codeList/       TontineStatut, ModeCycle, CycleStatut, CommissionType, TontineType
│   ├── controller/     TontineController, CycleController, CommissionController
│   ├── dto/            CreateTontineRequest, UpdateTontineRequest, TontineResponse,
│   │                   CycleResponse (+ MembreDistributionInfo), OpenCycleRequest,
│   │                   CreateCommissionRequest, UpdateCommissionRequest, CommissionResponse
│   ├── entity/         Tontine, CycleTontine, TontineCommission
│   ├── repository/     TontineRepository, CycleTontineRepository,
│   │                   TontineCommissionRepository
│   └── service/
│       ├── interfaces/ TontineService, CycleService, CommissionService, ClotureTontineService,
│       │               ToursPlanifiesService
│       └── impl/       TontineServiceImpl, CycleServiceImpl, CommissionServiceImpl,
│                       ClotureTontineServiceImpl, ToursPlanifiesServiceImpl (planifié, B33 lot 3)
├── member/         ✅ Complet (entités + repo + service + controller)
│   ├── codeList/       MembreStatut
│   ├── controller/     MembreController
│   ├── dto/            AddMembreRequest, MembreResponse, UpdateMembreStatutRequest
│   ├── entity/         TontineMembre
│   ├── repository/     TontineMembreRepository
│   └── service/
│       ├── interfaces/ MembreService
│       └── impl/       MembreServiceImpl
├── contribution/   ✅ Complet (entités + repo + service + controller)
│   ├── codeList/       CotisationStatut, Ponctualite, OrigineCotisation, StatutReprise
│   ├── controller/     CotisationController, RepriseController (B41)
│   ├── dto/            RecordCotisationRequest, CotisationResponse
│   ├── entity/         Cotisation
│   ├── repository/     CotisationRepository
│   └── service/
│       ├── interfaces/ CotisationService, SuiviTourService, RepriseService
│       └── impl/       CotisationServiceImpl, SuiviTourServiceImpl, RepriseServiceImpl
├── notification/   ✅ SMS (Orange, LAfricaMobile, simulé) + WhatsApp (désactivé) + notifications in-app
│   ├── codeList/       NotificationType (34 valeurs), CanalEnvoi, StatutEnvoi, TypeMessage, StatutRappel,
│   │                   CanalNotification, CodeFournisseurSms
│   ├── controller/     NotificationController, EnvoiMessageController (B59)
│   ├── dto/            NotificationResponse, EnvoiMessageResponse, FiltresEnvois, StatistiquesEnvoisResponse
│   ├── entity/         UserNotification, RappelEnvoye, EnvoiMessage (B59), QuotaSms, SmsDiffere
│   ├── repository/     NotificationRepository, RappelEnvoyeRepository, EnvoiMessageRepository,
│   │                   QuotaSmsRepository, SmsDiffereRepository
│   ├── sms/            FournisseurSms (+ Orange, Lam, Simule), ConfigurationSms, TextesSms, Gsm7
│   └── service/
│       ├── interfaces/ NotificationService, JournalEnvois, EnvoiMessageService, StatistiquesEnvoisService
│       ├── impl/       NotificationServiceImpl, JournalEnvoisImpl, EnvoiMessageServiceImpl,
│       │               StatistiquesEnvoisServiceImpl
│       └── (directs)   MessagerieService (point d'entrée du métier), AiguillageMessages, SmsService,
│                       QuotasSms, SmsDifferesService, WhatsappService, SchedulerService,
│                       RappelsEcheanceService, JournalRappels
├── me/             ✅ Vues transverses de l'utilisateur connecté (/v1/me, /v1/qr)
│   ├── codeList/       StatutCotisationDue, ModeActivite, TypeActivite
│   ├── controller/     MeController, QrController, CompteController
│   ├── dto/            MeSummaryResponse, MesJackpotsResponse, ActiviteResponse,
│   │                   ValidationGroupeeRequest/Response, MonQrResponse, QrResolutionResponse
│   ├── repository/     ActiviteRepository (requête native UNION)
│   └── service/        MeService(+Impl), QrService(+Impl)
├── epargne/        ✅ Retraits anticipés d'épargne événementielle (B42 lot 1)
│   ├── calcul/         SoldeEpargne (solde, parts finales avec retraits)
│   ├── codeList/       NatureRetrait, StatutRetrait, OrigineRetrait
│   ├── controller/     RetraitEpargneController
│   ├── dto/            RetraitRequests, RetraitEpargneResponse, SoldeEpargneResponse
│   ├── entity/         RetraitEpargne
│   ├── mapper/         RetraitEpargneMapper
│   ├── repository/     RetraitEpargneRepository, RetraitEpargneSpecifications
│   └── service/        RetraitEpargneService(+Impl)
├── paiement/       ✅ Moyens de paiement et référentiel des frais des opérateurs (B57)
│   ├── calcul/         Versement (somme versée = montant − frais, libellé des notifications)
│   ├── codeList/       MoyenPaiement, OperationFrais, PayeurFrais
│   ├── controller/     FraisPaiementController
│   ├── entity/         FraisMoyenPaiement, MoyensPaiementConverter
│   └── service/        FraisPaiementService(+Impl) — montantsAEnvoyer, utilisé par TontineService
├── caisse/         ✅ Caisse commune et journal des mouvements (B29 lot 1)
│   ├── codeList/       SensMouvement, TypeMouvement, ReferenceMouvement, VisibiliteCaisse
│   ├── controller/     CaisseController
│   ├── dto/            CaisseResponse, MouvementCaisseResponse, AjustementCaisseRequest
│   ├── entity/         MouvementCaisse
│   ├── mapper/         MouvementCaisseMapper
│   ├── repository/     MouvementCaisseRepository, MouvementCaisseSpecifications
│   └── service/        JournalCaisse(+Impl) — écrit par Cotisation, Cycle, Remise, Retrait, Reprise ;
│                       CaisseService(+Impl) — lecture, export, ajustement
├── adhesion/       ✅ Invitations par code + demandes d'adhésion (B16/B17)
│   ├── codeList/       StatutDemande
│   ├── controller/     AdhesionController
│   ├── dto/            InvitationResponse, InvitationApercuResponse,
│   │                   DemandeAdhesionResponse, DemandeRequests
│   ├── entity/         DemandeAdhesion
│   ├── repository/     DemandeAdhesionRepository
│   └── service/        AdhesionService(+Impl)
├── jackpot/        ✅ Priorités de jackpot (membre dans le besoin servi en premier)
│   ├── codeList/       StatutPriorite, OriginePriorite
│   ├── controller/     PrioriteJackpotController
│   ├── dto/            PrioriteJackpotResponse, PrioriteRequests
│   ├── entity/         PrioriteJackpot
│   ├── mapper/         PrioriteJackpotMapper
│   ├── repository/     PrioriteJackpotRepository
│   └── service/        PrioriteJackpotService(+Impl) — aussi utilisé par Cycle, Me, Scheduler
├── admin/          ✅ Complet (GlobalDashboard + gestion users + MyDashboard)
│   ├── controller/     AdminDashboardController
│   ├── dto/            GlobalDashboardResponse, AdminUserResponse,
│   │                   UpdateUserRolesRequest, MyDashboardResponse
│   └── service/
│       ├── interfaces/ AdminDashboardService
│       └── impl/       AdminDashboardServiceImpl
├── common/         ✅ BaseEntity, exceptions, CustomResponse, utils, CodeList, Audit
└── config/         ✅ SecurityConfig, OpenApiConfig, BootstrapService
```

---

## Sécurité & Rôles

### Deux filter chains Spring Security

| Ordre | Périmètre | Comportement |
|-------|-----------|--------------|
| 1 | Routes publiques (`WHITELIST`) | Aucun JWT requis |
| 2 | Toutes les autres routes | JWT Keycloak obligatoire |

Routes publiques : `/api-docs/**`, `/swagger-ui/**`, `/actuator/health`,
`/v1/auth/login`, `/v1/auth/logout`, `/v1/auth/refresh`, `/v1/auth/register/**`,
`/v1/auth/forgot-password/**`, `/v1/auth/login-pin`, `/v1/auth/pin/reset/**`,
`/v1/code-list/type/**`, `/v1/public/config`, `/v1/public/frais-paiement`, `/v1/public/frais-paiement/simulation`, `/v1/public/invitations/**`

> ⚠️ Les routes de `WHITELIST` (`SecurityConfig`) doivent porter le préfixe complet `/v1/...`
> (le context path `/api` est exclu). Une entrée sans préfixe est silencieusement inopérante.

### Vérification des droits — pattern service

La vérification d'accès se fait dans la couche service (pas le contrôleur) :

```java
// Dans un ServiceImpl :
private void assertIsCreatorOrSuperAdmin(User caller, Tontine tontine) throws CustomException {
    if (isSuperAdmin(caller)) return;
    if (!tontine.getCreePar().getId().equals(caller.getId()))
        throw new ForbiddenException(ResponseMessageConstants.TONTINE_ACCESS_DENIED);
}

private boolean isSuperAdmin(User user) {
    return roleAssignmentRepository.existsByUserIdAndRole(user.getId(), UserRole.SUPER_ADMIN);
}
```

Pour une simple exigence de rôle (sans notion de tontine), utiliser le composant
`common/security/AccessControl` : `exigerUnRole(keycloakId, UserRole...)` (403 sinon),
`utilisateur(keycloakId)` (404), `estSuperAdmin(user)`.

### Contrôleurs — aucun traitement

Un contrôleur extrait le `keycloakId`, appelle **un** service et enveloppe sa réponse dans
`CustomResponse`. Aucun `if`, `try`, accès repository, mapping ou contrôle de droits dans
un contrôleur. Exports CSV : le service renvoie un `FichierExport`, le contrôleur répond
avec `CsvExport.reponse(fichier)`.

---

## Conventions de code

- **Formatage** : Google Java Format via `fmt-maven-plugin` – `./mvnw fmt:format` (contrôle : `fmt:check`)
- **Lombok** : `@Getter @Setter @NoArgsConstructor @AllArgsConstructor @SuperBuilder` entités ; `@RequiredArgsConstructor` services/controllers
- **Entités** : toutes étendent `BaseEntity` (id UUID, createdAt, updatedAt)
- **Soft delete** : `deletedAt` (`LocalDateTime`, null = actif) – jamais de suppression physique
- **Réponses API** : toujours `CustomResponse(status, statusCode, message, data)`
- **Exceptions** : hiérarchie `CustomException` → `ApiExceptionHandler` → JSON normalisé
- **Codes d'erreur** : toute erreur porte `code` (enum `ErrorCode`), absent sur les succès.
  Pour un cas que le front doit distinguer, lever l'exception avec un code métier
  (`new ConflictException(msg, ErrorCode.COTISATION_ALREADY_EXISTS)`) ; sinon le handler
  déduit un code générique du statut (`NOT_FOUND`, `FORBIDDEN`…). Détails éventuels dans
  `data` (ex. `PIN_LOCKED` → `data.retryAfterSeconds`). On **ajoute** des valeurs à
  `ErrorCode`, on n'en renomme ni n'en supprime jamais.
- **Services** : interface dans `service/interfaces/` + impl dans `service/impl/` ; `@Transactional` sur écriture
- **Mapping** : MapStruct uniquement, un mapper par module dans `<module>/mapper/` (bean Spring
  injecté dans le service). Pas de méthode statique `from()` / `toEntity()` dans les DTOs.
  `unmappedTargetPolicy=ERROR` : tout champ de DTO non alimenté fait échouer la compilation —
  le mapper ou `@Mapping(target = "…", ignore = true)` doit être explicite. Enrichissement après
  mapping : `@Builder(toBuilder = true)` sur le DTO et méthode `default` dans le mapper.
- **Phone** : toujours stocké SANS le `+` (normalisé via `PhoneUtils.normalize()` en entrée)
- **Montants** (S02) : francs CFA entiers ; tout arrondi ou partage passe par `common/util/Montants`
  (`arrondir`, `pourcentage`, `repartir`, `repartirAuProrata` : somme des parts = total exact, le
  franc de reste aux premiers). Jamais de `divide(…, 2, …)` sur un montant. Colonnes `scale 2`
  conservées (valeurs entières). Les tours clôturés avant S02 ne sont pas recalculés.
- **Ponctualité ≠ statut** (S01) : `CotisationStatut.EN_RETARD` = « non validée à la clôture du
  tour » (sens historique, inchangé). « Payé à temps ? » = `Ponctualite.de(cotisation)`
  (`A_TEMPS` | `EN_RETARD` | `NON_DECLAREE`) : `datePaiement` sinon `createdAt`, comparée à
  l'échéance du tour (fin du jour `dateFin` en attendant B26) ; une cotisation REFUSE ne compte pas.
- **JPQL** : pas de `SELECT DISTINCT` dans les repositories — PostgreSQL gère la déduplication nativement
- **Requête en double** (B59, R8) : une contrainte d'unicité violée en base donne **409**, jamais 500
  (`ApiExceptionHandler`, `DataIntegrityViolationException`) ; code métier pour les index connus (table
  `CONTRAINTES` : `uq_cot_echeance_membre_actif` → `COTISATION_ALREADY_EXISTS`, `uq_retrait_en_cours_membre` →
  `RETRAIT_DEJA_EN_COURS`…), sinon `CONFLICT`. Tout nouvel index unique métier y est ajouté.
- **Écritures concurrentes sur une cotisation** (B59, R9) : valider, refuser et corriger prennent
  `TontineRepository.verrouiller` avant de relire la cotisation (même ordre que la remise : tontine puis cotisations).
- **Notifications in-app** (B59, R11) : `notify()` rejoint la transaction de l'appelant ; il ne doit jamais faire échouer
  l'opération métier. Destinataire ou type absent : ignoré **sans appel au repository** (une exception levée par un
  repository marque la transaction « rollback-only », même attrapée) ; titre et corps ramenés à leur colonne (200 / 500,
  « … ») pour qu'aucune erreur n'apparaisse au commit.
- **Journaux** (B59, R10) : jamais de numéro ni d'e-mail en clair, à tout niveau : `PhoneUtils.masquer(phone)`
  (`221*******01`) ou `Masquage.identifiant(identifiant)` (numéro ou e-mail : `a***@exemple.sn`).

### Pagination — pattern standard

Tous les endpoints de liste retournent `Page<T>` (Spring Data) :
- Contrôleur : `@PageableDefault(size = 20, ...)` avec le tri naturel du domaine
- Service interface : `Page<T>` en retour, `Pageable` en paramètre
- Repository : surcharge `Page<T> findBy...(... Pageable)` à côté de la version `List<T>` conservée pour usage interne

**Defaults par domaine :**

| Domaine | Sort par défaut | Direction |
|---------|----------------|-----------|
| Tontines | `createdAt` | DESC |
| Cycles | `numeroCycle` | ASC |
| Membres | `ordreJackpot` | ASC |
| Cotisations | `createdAt` | DESC |
| Récaps cotisations par membre | `ordreJackpot`, puis `createdAt` | ASC, ASC |
| Dashboard admin (`my-dashboard`, `/dashboard/tontines`, `/dashboard/contributions`) | `createdAt` | DESC |
| Commissions | `createdAt` | ASC |
| Users (admin) | `createdAt` | DESC |
| Notifications | `createdAt` | DESC |

Query params client : `?page=0&size=20&sort=createdAt,desc`

Sérialisation : `PageSerializationMode.VIA_DTO` → `{ content: [...], page: { size, number, totalElements, totalPages } }`.
Une page imbriquée dans un DTO doit être typée `PagedModel<T>` (pas `Page<T>`) pour que Springdoc documente le vrai format.

> ⚠️ **Booléens préfixés** (`aRecuJackpot`…) : le getter Lombok `isARecuJackpot()` est sérialisé `arecuJackpot`.
> Déclarer un getter explicite annoté `@JsonProperty("aRecuJackpot")` (cf. `MembreResponse`).
> Même piège pour tout champ commençant par « a » + majuscule (`aVenir`, `aPayeCycleEnCours`).

### ⛔ Imports — règle absolue : PAS de wildcard `*`

**Interdit** :
```java
import com.africa.dinthialma_backend.auth.dto.*;       // ❌
import jakarta.persistence.*;                           // ❌
import java.util.*;                                     // ❌
```

**Obligatoire** : chaque classe sur sa propre ligne :
```java
import com.africa.dinthialma_backend.auth.dto.LoginRequest;    // ✅
import jakarta.persistence.Column;                              // ✅
import java.util.List;                                          // ✅
```

**Pourquoi** : les imports `*` créent des conflits de noms silencieux (ex. `PhoneChangeRequest`
en `dto/` et en `entity/`). Java résout l'import explicite en priorité, rendant le comportement
imprévisible. Un conflit réel a déjà cassé la compilation dans ce projet.

### Pattern contrôleur type

```java
@RestController
@RequestMapping("/v1/module")
@RequiredArgsConstructor
@Tag(name = "Module", description = "...")
@SecurityRequirement(name = "bearerAuth")
public class ModuleController {

  private final ModuleService moduleService;
  private final RequestHeaderParser headerParser;

  @PostMapping
  @Operation(summary = "Créer ...", description = "🔒 Rôles : ADMIN, SUPER_ADMIN")
  public ResponseEntity<CustomResponse> create(
      @RequestBody @Valid CreateRequest request,
      HttpServletRequest httpRequest) throws CustomException {

    String keycloakId = headerParser.extractKeycloakId(httpRequest);
    ModuleResponse response = moduleService.create(keycloakId, request);
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(new CustomResponse("success", 201, MODULE_CREATE_SUCCESS, response));
  }
}
```

---

## Tests

Arborescence imposée de `src/test/java/com/africa/dinthialma_backend/` — **trois répertoires
à plat, aucun sous-répertoire** :

```
support/       commun aux deux types : Fixtures, AbstractIntegrationTest, ApiClient, TestDataFactory
integration/   tous les tests d'intégration   (*IT.java)   → ./mvnw verify (Docker requis)
service/       tous les tests unitaires       (*Test.java) → ./mvnw test
```

**`./mvnw clean install`** lance tout : unitaires, puis intégration, puis seuil JaCoCo. **Docker
obligatoire** : sans Docker démarré, le build échoue (les `*IT` ne sont jamais sautés en silence).
`-DskipITs` = unitaires seuls · `-DskipTests` = aucun test (Dockerfile).
**CI GitHub** (`ci-branches.yml`, `docker-publish.yml`) : `./mvnw verify -DskipITs` → tests unitaires
+ seuil JaCoCo à chaque push ; les tests d'intégration ne tournent qu'en local.

- **Unitaires** (`service/`, Mockito + AssertJ) : un fichier par service, dépendances simulées,
  mappers MapStruct réels (`Mappers.getMapper(...)` en `@Spy`), jeux de données `support/Fixtures`.
  Les tests étant hors du paquet du service, on ne teste que l'API publique (pas de méthode
  package-private). Les appels HTTP sortants (Keycloak, WhatsApp, SMS) sont testés contre un
  faux serveur `HttpServer` local.
- **Intégration** (`integration/`, Testcontainers PostgreSQL 17 + Keycloak 26) : hériter de
  `support/AbstractIntegrationTest` (conteneurs partagés, profil `test`, SMS/WhatsApp simulés) ;
  appels via `ApiClient`, données via `TestDataFactory`. Realm importé depuis
  `src/test/resources/keycloak/`.
- Après un déplacement de tests, lancer `./mvnw clean verify` (sinon les anciennes classes
  compilées de `target/test-classes` sont rejouées en double).
- **Couverture (JaCoCo)** : `./mvnw verify` échoue si un paquet `*.service`, `*.service.impl`
  ou `*.security` passe sous **90 % d'instructions** ou **80 % de branches** (tests unitaires).
  Rapport : `target/site/jacoco/index.html`.
- Tout nouveau service ou nouvelle règle métier arrive avec ses tests unitaires.

## Base de données

- **Schéma** : `dinthialma`
- **Migrations** : Flyway (`src/main/resources/db/migration/V*__*.sql`)
- `ddl-auto: none` — Flyway est **la seule** source de vérité

### Règles migrations

- PAS de `DEFAULT` ni `CHECK` SQL dans les migrations (géré Java/service)
- PAS de `uniqueConstraints` dans les annotations JPA (contraintes uniquement en SQL)
- UUIDs pour les colonnes de code list : fournis manuellement (pas `gen_random_uuid()`)
- Toujours utiliser `IF NOT EXISTS` pour les `CREATE TABLE` et `ADD COLUMN IF NOT EXISTS`

### Migrations actuelles

| Version | Fichier | Tables / contenu |
|---------|---------|-----------------|
| V001 | `create_schema.sql` | Schéma `dinthialma` |
| V002 | `create_users.sql` | `users` |
| V003 | `create_otp_verifications.sql` | `otp_verifications` |
| V004 | `create_la_code_list.sql` | `la_code_list` |
| V005 | `create_tontines.sql` | `tontines` |
| V006 | `create_tontine_membres.sql` | `tontine_membres` |
| V007 | `create_cycles_tontine.sql` | `cycles_tontine` |
| V008 | `create_cotisations.sql` | `cotisations` |
| V009 | `create_tontine_audit_log.sql` | `tontine_audit_log` |
| V010 | `seed_frequence_tontine.sql` | Seeds FREQUENCE_TONTINE |
| V011 | `seed_methode_paiement.sql` | Seeds METHODE_PAIEMENT |
| V012 | `seed_statut_cotisation.sql` | Seeds STATUT_COTISATION |
| V013 | `seed_ordre_beneficiaire.sql` | Seeds ORDRE_BENEFICIAIRE |
| V014 | `create_user_roles.sql` | `user_roles` |
| V015 | `create_tontine_commissions.sql` | `tontine_commissions` |
| V016 | `create_user_sessions.sql` | `user_sessions` |
| V017 | `alter_user_sessions_token_column.sql` | `refresh_token_hash` → TEXT |
| V018 | `add_pin_created_at.sql` | `users.pin_created_at` (expiration PIN 90j) |
| V019 | `create_phone_change_requests.sql` | `phone_change_requests` |
| V020 | `add_commission_to_cycles.sql` | `cycles_tontine.montant_commission`, `montant_net` |
| V021 | `add_account_status_to_users.sql` | `users.account_status`, `keycloak_id` nullable |
| V022 | `add_enregistre_par_to_cotisations.sql` | `cotisations.enregistre_par` |
| V023 | `add_jackpot_tracking_to_membres.sql` | `tontine_membres.a_recu_jackpot`, `date_jackpot` |
| V024 | `add_nombre_gagnants_and_cycle_gagnants.sql` | `tontines.nombre_gagnants`, table `cycle_gagnants` |
| V025 | `add_evenementielle_fields_to_tontines.sql` | `tontines.tontine_type`, `date_echeance`, `nom_evenement`, `montant_libre`, `montant_minimum` ; `ordre_beneficiaire` nullable |
| V026 | `create_user_notifications.sql` | `user_notifications` (id, user_id FK, type, title, body, is_read, tontine_id, timestamps, deleted_at) ; index sur (user_id, is_read) et createdAt DESC |
| V027 | `add_refus_to_cotisations.sql` | `cotisations.motif_refus`, `refuse_par`, `date_refus` ; `uq_cot_cycle_membre` remplacée par l'index unique partiel `uq_cot_cycle_membre_actif` (`WHERE deleted_at IS NULL AND statut <> 'REFUSE'`) |
| V028 | `add_liens_to_user_notifications.sql` | `user_notifications.cycle_id`, `cotisation_id`, `membre_id` (liens précis, sans FK) |
| V029 | `add_qr_token_to_users.sql` | `users.qr_token` + index unique partiel (QR membre opaque) |
| V030 | `add_deleted_at_to_la_code_list.sql` | `la_code_list.deleted_at` (suppression logique) |
| V031 | `add_preferences_to_users.sql` | `users.preferences` JSONB |
| V032 | `create_invitations_et_demandes_adhesion.sql` | `tontines.code_invitation` (unique) + table `demandes_adhesion` (1 EN_ATTENTE max par personne/tontine) |
| V033 | `add_demande_id_to_user_notifications.sql` | `user_notifications.demande_id` (lien vers la demande d'adhésion, sans FK) |
| V034 | `create_distributions_evenementielles.sql` | table `distributions_evenementielles` : part de chaque membre à la clôture finale EVENEMENTIELLE (1 active par tontine/membre) |
| V035 | `seed_ordre_beneficiaire_hybride.sql` | Seed ORDRE_BENEFICIAIRE `HYBRIDE` |
| V036 | `seed_methode_paiement_pi_spi.sql` | Seed METHODE_PAIEMENT `PI_SPI` (PI-SPI, paiement instantané BCEAO) |
| V037 | `create_priorites_jackpot.sql` | table `priorites_jackpot` (statut, origine, motif, cycle servi) ; 1 priorité active (EN_ATTENTE/ACCEPTEE) max par membership |
| V038 | `add_date_paiement_to_cotisations.sql` | `cotisations.date_paiement` (paiement remis en main propre, compte pour la ponctualité) |
| V039 | `add_rythme_et_echeances.sql` | B26 : `tontines.rythme_intervalle`, `rythme_unite`, `jour_echeance`, `heure_echeance`, `rappel_veille`, `rappel_heures_avant` (reprise depuis `frequence`) ; `cycles_tontine.echeance_at` ; table `echeances_cycle` (1 par tour existant) ; seed FREQUENCE_TONTINE `PERSONNALISEE` |

| V040 | `create_rappels_envoyes.sql` | B26 : table `rappels_envoyes` (échéance, destinataire, nature, canal) + index unique anti-doublon (multi-instances) |

| V041 | `add_rythme_jackpot.sql` | B32 : `tontines.cotisations_par_tour` (reprise 1), `declenchement_jackpot` (reprise FIN_DU_TOUR) |

| V042 | `add_echeance_to_cotisations.sql` | B32 : `cotisations.echeance_id` (reprise sur l'échéance du tour) ; `uq_cot_cycle_membre_actif` remplacé par `uq_cot_echeance_membre_actif` (échéance, membre) |

| V043 | `add_mode_remise.sql` | B33 : `tontines.mode_remise` (reprise DISPONIBLE) ; `cycles_tontine.mode_remise`, `montant_prevu`, `montant_net_prevu`, `montant_avance` (vides sur les tours remis avant V043) |

| V044 | `create_retraits_epargne.sql` | B42 : table `retraits_epargne` ; `tontine_membres.solde_le` ; `distributions_evenementielles.montant_retire` (reprise 0) ; `tontines.regle_retrait` (reprise INTERDIT) |

| V045 | `securite_pin_otp.sql` | SE07 : `users.pin_echecs_cumules`, `otp_verifications.tentatives`, `phone_change_requests.tentatives`, table `envois_otp` |
| V046 | `sessions_appareil_confiance.sql` | B53 : `user_sessions.appareil_id` (unique par utilisateur), `confiance` |
| V047 | `ouverture_tours_remise_automatique.sql` | B33 lot 3 : `tontines.ouverture_tours` (reprise A_LA_REMISE), `remise_automatique` (reprise false) ; `cycles_tontine.remise_auto_signalee_at` ; index (statut, date_debut) et (statut, echeance_at) |

| V048 | `reprise_tontine_commencee.sql` | B41 : `tontines.date_debut_reelle`, `reprise_figee_le` ; `cotisations.origine` (reprise DECLARATION si enregistrée par le membre, sinon SAISIE ; NOT NULL) |

| V049 | `demande_retrait_membre.sql` | B42 lot 2 : `retraits_epargne.accepte_par`, `date_acceptation`, `motif_refus`, `refuse_par`, `date_refus` ; index unique partiel une demande en cours (DEMANDE / ACCEPTE) par membre |

| V050 | `moyens_paiement_cotisation.sql` | B57 lot 1 : `tontines.moyens_paiement` (reprise CASH), `numero_wave`, `numero_orange_money` ; table `frais_moyens_paiement` (Wave transfert 1 % plafonné 5 000 F, OM transfert 0 %, OM retrait 0,8 %) |

| V051 | `moyens_remise_jackpot.sql` | B57 lot 2 : `tontines.moyens_remise` (reprise les trois), `tontine_membres.moyen_remise_prefere`, `cycle_gagnants.moyen_remise`, `frais_remise`, `montant_verse` |

| V052 | `moyens_remise_epargne.sql` | B57 lot 3 : `distributions_evenementielles.moyen_remise`, `frais_remise`, `montant_verse` ; `retraits_epargne.frais_remise`, `montant_verse` (vides avant V052) |

| V053 | `journal_envois_messages.sql` | B59 R6–R7 : table `envois_messages` (canal, famille, type, user_id, tontine_id, statut, erreur, duree_ms ; ni texte ni numéro ; purge 90 jours) ; `rappels_envoyes.statut`, `tentatives` (reprise ENVOYE, 1) |

| V054 | `caisse_commune.sql` | B29 lot 1 : table `mouvements_caisse` (sens, type, montant, date, membre, référence, `inverse_de`, `reconstitue`) ; `tontines.visibilite_caisse` (reprise GESTIONNAIRE) ; reconstitution idempotente de l'historique (section entre marqueurs `RECONSTITUTION B29`) |

| V055 | `sms_quotas_et_file_de_nuit.sql` | SMS Orange : table `sms_quotas` (jour, clé `GLOBAL` ou empreinte SHA-256 du numéro, nombre ; index unique, upsert atomique) ; table `sms_differes` (SMS non urgents demandés de 22 h à 6 h, envoyés à 6 h puis supprimés) |

| V056 | `otp_limite_par_ip.sql` | `envois_otp.ip_empreinte` (HMAC-SHA-256 de l'adresse IP, jamais en clair) + index (ip_empreinte, created_at) : limite des OTP par adresse |

Prochaine version disponible : **V057**

---

## Fonctionnalités & Statut

### Module Auth ✅ (complet)

| Feature | Statut |
|---------|--------|
| Login (phone/email + password) | ✅ |
| Login PIN (WEB/MOBILE) | ✅ |
| Inscription OTP 3 étapes | ✅ |
| Activation compte PRE_ENROLLED à l'inscription | ✅ |
| Blocage login si PRE_ENROLLED (message d'invite) | ✅ |
| Reset mot de passe OTP | ✅ |
| Reset PIN OTP | ✅ |
| Refresh token | ✅ |
| Setup PIN | ✅ |
| PIN expiration 90 jours | ✅ |
| Lockout PIN 5 tentatives/30min | ✅ |

### Module Profil ✅ (complet)

| Feature | Statut |
|---------|--------|
| Voir son profil | ✅ |
| Modifier profil (nom, email) | ✅ |
| Changer de numéro (OTP) | ✅ |

> **Changement de numéro** : les tontines/memberships sont liés à l'`id` UUID, pas au numéro.
> Le changement ne casse aucune relation.

### Module Tontine ✅ (complet)

| Feature | Statut | Accès |
|---------|--------|-------|
| Créer une tontine (ROTATIVE ou EVENEMENTIELLE) | ✅ | 🔒 tout auth |
| Lister tontines | ✅ | 🔒 SUPER_ADMIN : toutes ; autres : les leurs |
| Détail tontine | ✅ | 🔒 membres + créateur + SUPER_ADMIN |
| Modifier tontine (BROUILLON) | ✅ | 🔒 créateur + SUPER_ADMIN |
| Supprimer tontine (BROUILLON) | ✅ | 🔒 créateur + SUPER_ADMIN |
| Activer tontine | ✅ | 🔒 créateur + SUPER_ADMIN |
| Suspendre tontine | ✅ | 🔒 créateur + SUPER_ADMIN |
| Clôturer tontine (confirmation si points en suspens, suggestion au dernier tour remis) | ✅ | 🔒 créateur + SUPER_ADMIN |
| Génération auto cycles (ROTATIVE AUTOMATIQUE) | ✅ | AUTO à l'activation |
| Génération auto sous-cycles (EVENEMENTIELLE) | ✅ | AUTO à l'activation – dateDebut → dateEcheance selon le rythme |
| Rythme libre + jour/heure d'échéance, simulation du calendrier (B26) | ✅ | 🔒 tout auth (création / simulation) |

### Module Membre ✅ (complet)

| Feature | Statut | Accès |
|---------|--------|-------|
| Recherche utilisateur par téléphone (lookup) | ✅ | 🔒 tout auth — `GET /v1/users/search?phone=xxx` |
| Ajout membre par téléphone (+ nom si inconnu) | ✅ | 🔒 créateur + SUPER_ADMIN |
| Validation conditionnelle : firstName/lastName requis seulement si numéro inconnu | ✅ | SERVICE |
| Création automatique compte PRE_ENROLLED si numéro inconnu | ✅ | AUTO |
| Complétion du nom si PRE_ENROLLED existant avec nom vide | ✅ | AUTO |
| SMS invitation envoyé au membre pré-inscrit | ✅ | AUTO (non-bloquant) |
| Retirer cotisant | ✅ | 🔒 créateur + SUPER_ADMIN |
| Liste cotisants (avec accountStatus, `aRecuJackpot`, `dateJackpot` exposés) | ✅ | 🔒 membres + créateur + SUPER_ADMIN |
| Modifier statut (ACTIF/SUSPENDU/SORTI) | ✅ | 🔒 créateur + SUPER_ADMIN |

### Module Cotisation ✅ (complet)

| Feature | Statut | Accès |
|---------|--------|-------|
| Enregistrer cotisation | ✅ | 🔒 cotisant lui-même |
| Saisie admin directe (VALIDE, membres PRE_ENROLLED inclus) | ✅ | 🔒 créateur + SUPER_ADMIN |
| Modifier cotisation (PATCH, selon statut / cycle) | ✅ | 🔒 créateur + SUPER_ADMIN |
| Valider cotisation | ✅ | 🔒 créateur + SUPER_ADMIN |
| Refuser cotisation (motif, redéclaration possible) | ✅ | 🔒 créateur + SUPER_ADMIN |
| Liste cotisations (filtres cycle + membre) | ✅ | 🔒 MEMBER voit les siennes ; admin voit tout |
| Détail cotisation | ✅ | 🔒 propriétaire + créateur + SUPER_ADMIN |
| Récapitulatif par membre pour un cycle (paginé) | ✅ | 🔒 créateur + SUPER_ADMIN |
| Total cumulé validé par membre (paginé) | ✅ | 🔒 créateur + SUPER_ADMIN |

### Module Cycle ✅ (complet)

| Feature | Statut | Accès |
|---------|--------|-------|
| Liste cycles | ✅ | 🔒 membres + créateur + SUPER_ADMIN |
| Détail cycle | ✅ | 🔒 membres + créateur + SUPER_ADMIN |
| Ouvrir cycle (ROTATIVE MANUEL uniquement) | ✅ | 🔒 créateur + SUPER_ADMIN |
| Tours ouverts à leur date (`A_LA_DATE`, B33 lot 3) | ✅ | AUTO toutes les 5 min |
| Remise automatique à l'échéance (réglage, ROTATIVE) | ✅ | AUTO toutes les 5 min |
| Clôturer cycle (ROTATIVE) | ✅ | 🔒 créateur + SUPER_ADMIN |
| Désigner les gagnants (MANUEL / HYBRIDE : tirage ou choix) | ✅ | 🔒 créateur + SUPER_ADMIN |
| Changer l'ordre des bénéficiaires en cours de tontine | ✅ | 🔒 créateur + SUPER_ADMIN |
| Priorité de jackpot (demande du membre ou attribution directe) | ✅ | 🔒 membre / créateur + SUPER_ADMIN |
| Notification « gagnants à désigner » à la clôture (MANUEL / HYBRIDE) | ✅ | AUTO |
| Historique des bénéficiaires (paginé) | ✅ | 🔒 membres + créateur + SUPER_ADMIN |
| Clôturer sous-cycle (EVENEMENTIELLE) | ✅ | 🔒 créateur + SUPER_ADMIN – activation sous-cycle suivant |
| Clôture finale EVENEMENTIELLE | ✅ | AUTO détection dernier cycle – `distributionParMembre` calculée |
| Calcul jackpot brut = somme cotisations VALIDEES | ✅ | AUTO à la clôture |
| Déduction commissions → montantNet | ✅ | AUTO à la clôture |
| Commission proportionnelle par membre (EVENEMENTIELLE) | ✅ | AUTO à la clôture finale |
| EN_ATTENTE → EN_RETARD à la clôture | ✅ | AUTO à la clôture |
| Notification WhatsApp distribution finale | ✅ | AUTO – un message par membre + résumé admin |

### Module Commission ✅ (complet)

| Feature | Statut | Accès |
|---------|--------|-------|
| Créer une commission (max 1 par type) | ✅ | 🔒 créateur + SUPER_ADMIN |
| Lister commissions actives | ✅ | 🔒 membres + créateur + SUPER_ADMIN |
| Modifier commission (valeur + description) | ✅ | 🔒 créateur + SUPER_ADMIN |
| Supprimer commission (soft delete) | ✅ | 🔒 créateur + SUPER_ADMIN |
| Calcul automatique à la clôture du cycle | ✅ | AUTO — FRAIS_ADHESION exclus du jackpot |

### Module Dashboard Admin ✅ (complet)

| Feature | Statut | Accès |
|---------|--------|-------|
| Dashboard global (stats plateforme) | ✅ | 🔒 SUPER_ADMIN |
| Liste tous utilisateurs (pageable) | ✅ | 🔒 SUPER_ADMIN |
| Liste toutes tontines (pageable, filtre statut) | ✅ | 🔒 SUPER_ADMIN |
| Liste toutes cotisations (pageable, filtres statut + tontine) | ✅ | 🔒 SUPER_ADMIN |
| Détail utilisateur | ✅ | 🔒 SUPER_ADMIN |
| Désactiver compte | ✅ | 🔒 SUPER_ADMIN |
| Réactiver compte | ✅ | 🔒 SUPER_ADMIN |
| Modifier rôles (replace-all idempotent) | ✅ | 🔒 SUPER_ADMIN |
| Dashboard mes tontines (résumé admin, paginé) | ✅ | 🔒 ADMIN+ |
| Journal d'audit | 🔲 TODO | 🔒 SUPER_ADMIN |

### Module Notification ✅ (complet)

#### SMS / WhatsApp

| Feature | Statut |
|---------|--------|
| SMS OTP (Orange ; simulé en développement et en test) | ✅ |
| SMS invitation membre pré-inscrit | ✅ |
| Rappel cotisation ROTATIVE (scheduler 8h) | ✅ |
| Rappels EVENEMENTIELLE J-X avec compte à rebours | ✅ |
| Rappels EVENEMENTIELLE jours clés J-30/7/3/1 (tous membres) | ✅ |
| Rappels d'échéance B26 : veille 18h00 + N h avant (toutes les 5 min, une fois par échéance/membre/canal) | ✅ |
| Cotisations manquantes après l'échéance → gestionnaire (B26) | ✅ |
| Annonce jackpot ROTATIVE (à la clôture du cycle) | ✅ |
| Distribution finale EVENEMENTIELLE (WhatsApp individuel + résumé admin) | ✅ |

#### Notifications in-app (`/v1/notifications`)

| Feature | Statut | Accès |
|---------|--------|-------|
| Persistance `UserNotification` en base (table `user_notifications`) | ✅ | AUTO |
| Lister mes notifications (paginées, lues + non lues) | ✅ | 🔒 tout auth |
| Compteur notifications non lues (badge cloche) | ✅ | 🔒 tout auth |
| Marquer une notification lue (idempotent) | ✅ | 🔒 tout auth |
| Marquer tout lu (bulk `@Modifying`) | ✅ | 🔒 tout auth |
| `notify()` non-bloquant (try/catch interne, jamais de rollback) | ✅ | INFRA |

#### Mapping événements → `NotificationType` (33 valeurs)

| Événement | Type | Destinataire |
|-----------|------|--------------|
| Membre soumet une cotisation | `PAIEMENT_RECU` | Admin de la tontine |
| Membre soumet une cotisation | `COTISATION_SOUMISE` | Membre lui-même |
| Cotisation validée par admin | `COTISATION_VALIDEE` | Membre cotisant |
| Cotisation refusée par admin (avec motif) | `COTISATION_REFUSEE` | Membre cotisant |
| Demande d'adhésion reçue (code d'invitation) | `DEMANDE_ADHESION` | Gestionnaire |
| Demande d'adhésion refusée | `ADHESION_REFUSEE` | Demandeur |
| Jackpot distribué (ROTATIVE) | `JACKPOT_DISTRIBUE` | Gagnant + admin |
| Distribution finale (EVENEMENTIELLE) | `DISTRIBUTION_FINALE` | Chaque membre |
| Cycle clôturé avec retards | `PAIEMENT_EN_RETARD` | Admin |
| Scheduler 8h – cotisation non payée ou période non cotisée | `RAPPEL_COTISATION` | Membre concerné |
| Veille 18h00 / N h avant l'échéance, membre sans déclaration (B26) | `RAPPEL_COTISATION` | Membre concerné (in-app + WhatsApp hors 21h–8h) |
| Échéance passée avec des membres sans déclaration (B26) | `COTISATIONS_MANQUANTES` | Gestionnaire |
| Jackpot du membre dans 3 jours (ROTATIVE ROTATION) | `TOUR_PROCHE` | Futur bénéficiaire |
| Cycle se termine dans 2 jours | `CYCLE_BIENTOT_CLOTURE` | Admin |
| Cycle MANUEL ouvert | `CYCLE_OUVERT` | Membres actifs |
| Ajout à une tontine | `INVITATION_TONTINE` | Membre ajouté |
| Statut changé (suspendu / retiré / réactivé) | `STATUT_MEMBRE` | Membre concerné |
| Demande de priorité sur le jackpot | `PRIORITE_JACKPOT_DEMANDEE` | Gestionnaire |
| Priorité acceptée ou attribuée | `PRIORITE_JACKPOT_ACCORDEE` | Membre concerné + autres membres actifs |
| Priorité refusée, ou annulée par le gestionnaire | `PRIORITE_JACKPOT_REFUSEE` | Membre concerné |
| Ordre des bénéficiaires modifié | `ORDRE_BENEFICIAIRE_MODIFIE` | Membres actifs |
| Jour / heure d'échéance modifiés en cours (B26) | `REGLES_MODIFIEES` | Membres actifs |
| Tour clôturé en MANUEL / HYBRIDE avec des éligibles | `GAGNANTS_A_DESIGNER` | Gestionnaire |
| Tous les membres ont payé le tour (`TOUS_PAYES`, mode MANUEL, B32) | `JACKPOT_PRET` | Gestionnaire |
| Retard régularisé sur un tour remis, complément dû aux bénéficiaires (B33) | `COMPLEMENT_A_REMETTRE` | Gestionnaire (bénéficiaires : `JACKPOT_DISTRIBUE`) |
| Dernier tour remis, ou distribution finale faite : la tontine peut être clôturée (B33) | `TONTINE_PRETE_A_CLOTURER` | Gestionnaire |
| Tontine clôturée par son gestionnaire (B33) | `TONTINE_CLOTUREE` | Membres actifs (sauf celui qui clôture) |
| Retrait d'épargne remis (B42), sauf report de plus de 24 h | `RETRAIT_REMIS` | Membre concerné (in-app + WhatsApp `JACKPOT`) |
| Tour rotatif ouvert à sa date (`A_LA_DATE`, B33 lot 3) | `CYCLE_OUVERT` | Membres actifs |
| Remise automatique impossible à l'échéance (option par défaut inapplicable, B33 lot 3), une fois par tour | `REMISE_AUTO_IMPOSSIBLE` | Gestionnaire |
| Reprise figée : solde de départ repris du cahier (B41) | `SOLDE_DEPART` | Chaque membre ayant un solde (in-app + WhatsApp `JACKPOT`) |
| Demande de retrait d'un membre (B42 lot 2) | `RETRAIT_DEMANDE` | Gestionnaire (in-app + WhatsApp `JACKPOT`) |
| Demande de retrait acceptée (B42 lot 2) | `RETRAIT_ACCEPTE` | Membre (in-app + WhatsApp `JACKPOT`) |
| Demande de retrait refusée, avec le motif (B42 lot 2) | `RETRAIT_REFUSE` | Membre (in-app + WhatsApp `JACKPOT`) |
| Numéro Wave / Orange Money de réception du gestionnaire modifié en cours (B57) | `NUMERO_PAIEMENT_MODIFIE` | Membres actifs (in-app) |
| Caisse ouverte aux membres (`visibiliteCaisse` GESTIONNAIRE → MEMBRES, B29) | `CAISSE_OUVERTE` | Membres (sauf celui qui ouvre, in-app) |

---

## Infrastructure locale (Docker)

```
docker/docker-compose.yml   # PostgreSQL, Keycloak, pgAdmin, Dozzle
```

### Ports

| Service | Port hôte |
|---------|-----------|
| Backend API | `8081` |
| PostgreSQL | `5434` |
| Keycloak | `8280` |
| pgAdmin | `5051` |
| Dozzle | `8889` |

```bash
# Infrastructure seule
cd docker && docker compose up -d

# Dev IDE
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

### Prérequis Keycloak (1 seule fois)

1. Aller sur http://localhost:8280
2. Créer le realm `dinthialma`
3. Créer le client `dinthialma-client` (confidential, service accounts enabled)
4. Créer les rôles realm : `DINTHIALMA_USER`, `DINTHIALMA_MEMBER`, `DINTHIALMA_ADMIN`, `DINTHIALMA_SUPER_ADMIN`
5. Dans User Profile (realm settings) : ajouter l'attribut `phone`
6. Copier le client secret → `docker/.env` → `KEYCLOAK_CLIENT_SECRET`

---

## Variables d'environnement clés

| Variable | Défaut local | Description |
|----------|-------------|-------------|
| `KEYCLOAK_CLIENT_ID` | – | **Requis** |
| `KEYCLOAK_CLIENT_SECRET` | – | **Requis** |
| `KEYCLOAK_ADMIN_USER` | `admin` | Admin realm master (KeycloakClientConfig) |
| `KEYCLOAK_ADMIN_PASSWORD` | `admin` | Admin realm master |
| `BOOTSTRAP_ENABLED` | `true` | Créer SUPER_ADMIN au 1er démarrage ; profil `docker` : refusé si `BOOTSTRAP_SUPER_ADMIN_PASSWORD` est vide ou `password123` (B59, R12) |
| `BOOTSTRAP_SUPER_ADMIN_PHONE` | `221783703310` | Sans le `+` |
| `TOKEN_ENCRYPTION_KEY` | *(dev default)* | Clé AES-256 pour refresh tokens ; profil `docker` (production) : le backend **refuse de démarrer** si elle est vide, égale à la clé de développement ou de moins de 32 caractères (`GardeSecretsProduction`, B59, R12) ; la changer déconnecte les appareils de confiance (B53) |
| `OPENWA_CATEGORIES` | `OTP,INVITATION,JACKPOT` | Familles de messages WhatsApp réellement envoyées (second filtre, après l'aiguillage) |
| `SMS_FOURNISSEUR` | `SIMULE` (`ORANGE` dans les compose de production) | `ORANGE` \| `LAM` \| `SIMULE` (rien ne part, contenu dans les journaux) |
| `ORANGE_SMS_CLIENT_ID`, `ORANGE_SMS_CLIENT_SECRET` | – | Application Orange « SMS Senegal » ; ou `ORANGE_SMS_EN_TETE_AUTORISATION` (en-tête « Basic … » fourni par Orange, prioritaire) |
| `ORANGE_SMS_NUMERO_EXPEDITEUR` | `2210000` | Numéro d'expéditeur du Sénégal donné par la documentation Orange (`tel:+2210000`) |
| `ORANGE_SMS_NOM_EXPEDITEUR` | – | Nom d'expéditeur, envoyé seulement s'il est renseigné (validé par Orange au préalable) |
| `SMS_PLAFOND_QUOTIDIEN` | `200` | SMS par jour, tous destinataires ; au-delà rien ne part (alerte ERROR, `BLOQUE`) |
| `OTP_LIMITE_PAR_IP` | `false` | Limite des OTP par adresse IP ; à passer à `true` seulement quand le proxy écrase `X-Forwarded-For` (IN42) |
| `OTP_MAX_PAR_IP_HEURE`, `OTP_MAX_PAR_IP_JOUR` | `30`, `100` | Seuils par adresse (heure, 24 h glissantes), tous numéros et motifs ; adresse gardée en empreinte HMAC (clé `dinthialma.otp.limite-par-ip.cle-empreinte`, défaut `TOKEN_ENCRYPTION_KEY`) |
| `OTP_PROXIES_DE_CONFIANCE` | réseaux privés + boucle locale | Connexions dont on lit `X-Forwarded-For` (valeur la plus à droite) ; toute autre connexion : adresse TCP |
| `NOTIFICATIONS_SMS` | `OTP,JACKPOT,RETRAIT_ACCEPTE,RETRAIT_REFUSE,RAPPEL_ECHEANCE` | Types de message envoyés en SMS (voir « Aiguillage des messages ») |
| `NOTIFICATIONS_WHATSAPP` | *(vide)* | Types envoyés en WhatsApp (désactivé tant qu'aucun numéro officiel n'existe) |
| `SCHEDULING_POOL_SIZE` | `4` | Fils des tâches planifiées (`@Scheduled`) : une tâche lente ne retarde pas les autres |

### Aiguillage des messages et SMS Orange

Le numéro OpenWA est banni : les messages externes partent désormais en **SMS** par l'API « SMS Senegal »
d'Orange. Le métier n'appelle que **`MessagerieService`** (jamais `WhatsappService` ni `SmsService`) ; la
notification dans l'application est toujours créée par l'appelant.

- **Aiguillage** (`AiguillageMessages`) : canal `SMS` \| `WHATSAPP` \| `AUCUN` par `TypeMessage`, variables
  `NOTIFICATIONS_SMS` / `NOTIFICATIONS_WHATSAPP` (redémarrage, sans nouvelle image). Défaut : OTP (inscription,
  mot de passe, PIN, changement de numéro), `JACKPOT` (gagnant d'un tour), `RETRAIT_ACCEPTE`, `RETRAIT_REFUSE`,
  `RAPPEL_ECHEANCE` en SMS ; tout le reste dans l'application seulement ; WhatsApp vide. Démarrage refusé si un
  type est dans les deux listes ou en SMS sans modèle (`AiguillageMessages.MODELES_SMS` : les cinq ci-dessus +
  `RETRAIT_REMIS`, `DISTRIBUTION_FINALE`, `INVITATION_TONTINE`).
- **Fournisseur** (`sms.fournisseur`, `ConfigurationSms`) : `FournisseurSmsOrange` (jeton OAuth2 « client
  credentials » gardé jusqu'à une minute de son expiration, un seul renouvellement à la fois ; envoi
  `POST /smsmessaging/v1/outbound/tel%3A%2B2210000/requests` ; `senderName` seulement s'il est configuré),
  `FournisseurSmsLam` (code historique), `FournisseurSmsSimule` (journaux, numéro masqué, code OTP visible
  seulement avec `dinthialma.otp.afficher-dans-logs`). Erreurs : motif court (`ORANGE_401`, `DELAI_DEPASSE`…),
  aucune nouvelle tentative ; solde épuisé, contrat expiré, identifiants ou accès refusés → `ALERTE SMS` (ERROR).
- **Anti-pompage** (`OtpGardeService`, avant tout SMS d'OTP) : 3 par numéro et par heure ; par adresse IP
  (désactivée par défaut, `OTP_LIMITE_PAR_IP`) 30 par heure et 100 par 24 h (`envois_otp.ip_empreinte`, V056).
  Adresse : `common/security/AdresseClient`, sur la requête **d'origine** (sous le `ForwardedHeaderFilter`, dont
  `getRemoteAddr()` rend la valeur la plus à gauche de `X-Forwarded-For`, forgeable) ; connexion d'un proxy de
  confiance → valeur la plus à droite de `X-Forwarded-For` (proxies sautés), sinon adresse TCP ; proxy sans en-tête
  → aucune limite (jamais tous regroupés sous l'adresse du proxy) ; `Forwarded` et `X-Real-IP` jamais lus.
- **Console** : `GET /v1/admin/envois/statistiques` (SUPER_ADMIN) : compteurs par canal, SMS du jour et restants
  avant le plafond, file de nuit, solde Orange (`GET /sms/admin/v1/contracts?country=SEN`, gardé 5 min,
  `FournisseurSms.solde()`).
- **Garde-fous** (`SmsService`, dans cet ordre) : numéro sénégalais `221` + 9 chiffres (sinon `BLOQUE`
  `NUMERO_HORS_SENEGAL`) ; **heures calmes 22 h – 6 h** (Dakar) : OTP envoyés, autres SMS mis en file
  (`sms_differes`, `DIFFERE`) et envoyés à 6 h par `SmsDifferesService` (toutes les 5 min, `SKIP LOCKED`) ;
  **3 SMS par numéro et par jour** dont 1 gardé pour un OTP (`QUOTA_PAR_NUMERO`) ; **plafond quotidien global**
  (`PLAFOND_QUOTIDIEN`, une alerte ERROR par jour). Compteurs `sms_quotas` réservés avant l'envoi (upsert
  atomique, empreinte du numéro), rendus si l'envoi échoue, purgés chaque nuit à 3h40.
- **Rappels d'échéance** : SMS hors heures calmes (WhatsApp : 8 h – 21 h) ; en dehors, rien n'est réservé et le
  rappel part au premier passage autorisé tant que sa fenêtre est ouverte, sinon il est abandonné (après
  l'échéance il n'a plus de sens). Réservation `rappels_envoyes` sur le canal `SMS`, 3 essais en cas d'`ECHEC`
  (un `BLOQUE` n'est pas retenté).
- **Textes** (`TextesSms`, `Gsm7`) : préfixe « Dinthialma : », jamais le nom du fournisseur, 160 caractères au
  plus en GSM-7 de base (aucun émoji, ni « ’ », « … », « ê », « ç » ; « Dinthialma : votre code est 123456.
  Valable 10 min. Ne le communiquez à personne. ») ; montants « 1 250 000 F » ; nom de tontine ou motif tronqué
  (« ... ») pour ne jamais déborder. Tout nouveau type en SMS : un modèle dans `TextesSms`, testé avec les
  valeurs maximales (`TextesSmsTest`).
- **Production** (`GardeSmsProduction`, profil `docker`) : démarrage refusé si les OTP s'affichent dans les
  journaux ; `SMS_FOURNISSEUR=SIMULE` signalé en ERROR. Procédure : `Docs/BESOINS_BACKEND.md` §7.12.

### Familles de messages WhatsApp (`CategorieWhatsapp`)

Second filtre, après l'aiguillage (WhatsApp ne reçoit que les types de `NOTIFICATIONS_WHATSAPP`).
`WhatsappService` n'envoie que les familles listées dans `openwa.categories` (`OPENWA_CATEGORIES`) ; les
autres sont ignorées sans erreur. Les notifications in-app ne sont jamais filtrées.

| Famille | Messages | Par défaut |
|---------|----------|------------|
| `OTP` | inscription, mot de passe oublié, PIN oublié, changement de numéro | ✅ |
| `INVITATION` | membre pré-inscrit ajouté à une tontine | ✅ |
| `JACKPOT` | annonce des gagnants, désignation manuelle (gestionnaire), distribution finale (membres + gestionnaire) | ✅ |
| `COTISATION` | déclaration, encaissement, validation, refus (membre et gestionnaire) | ❌ |
| `RAPPEL` | rappel quotidien de 8h (rotative et événementielle), veille et N h avant l'échéance | ❌ |

Tout réactiver : `OPENWA_CATEGORIES=OTP,INVITATION,JACKPOT,COTISATION,RAPPEL`. Tout nouveau message
externe passe par une méthode de `MessagerieService` (son `TypeMessage`, son modèle WhatsApp dans
`WhatsappService`, son modèle SMS dans `TextesSms` s'il peut partir en SMS), jamais par `send(phone, message)`.

**Journaux et délais (B59, R1–R2)** : un envoi WhatsApp ou SMS ne journalise **ni le texte** (il peut porter un code
OTP) **ni le numéro en clair** (`PhoneUtils.masquer` : `221*******01`) ; en échec, le type d'exception seulement
(son message reprend l'URL : numéro, mot de passe LAfricaMobile). Clients HTTP sortants : `ClientsHttp.avecDelais()`
(connexion 3 s, lecture 10 s), jamais `RestClient.create()`. Le mode mock (`openwa.mock`, `lam.sms.mock`, développement)
affiche toujours le message complet.

**Après le commit et journal des envois (B59, R5–R7)** :
- **R5** : tout message WhatsApp / SMS part **après le commit** de la transaction en cours (`ApresCommit`, dans
  `common/util`), synchrone, dans la même requête ; sans transaction, tout de suite. Opération annulée : rien ne
  part. Exception : `sendRappelEcheance` part tout de suite et renvoie son `StatutEnvoi` (sa réservation est déjà
  validée dans sa propre transaction ; l'issue sert à R7).
- **R6** : chaque essai est écrit dans `envois_messages` (`JournalEnvois`, transaction séparée, n'échoue jamais) :
  `ENVOYE`, `ECHEC` (type d'exception ou motif du fournisseur), `IGNORE` (famille désactivée, ou opération annulée),
  `SIMULE` (mock), `DIFFERE` (SMS mis en file pour 6 h), `BLOQUE` (garde-fou SMS, motif dans `erreur`). Un type
  aiguillé vers `AUCUN` n'écrit rien. Ni
  texte ni numéro : l'utilisateur est retrouvé par son numéro. Console : `GET /v1/admin/envois` (SUPER_ADMIN).
  Purge physique des lignes de plus de 90 jours, chaque nuit à 3h30. `tontine_id` n'est pas encore renseigné.
- **R7** : un rappel d'échéance WhatsApp en échec (`rappels_envoyes.statut = ECHEC`) est rouvert par la réservation
  du passage suivant (`ON CONFLICT … DO UPDATE … WHERE statut = 'ECHEC' AND tentatives < 3`), tant que la fenêtre
  du rappel est ouverte : **3 essais** au plus. In-app : `ENVOYE` dès la réservation.
- Tout nouveau message WhatsApp passe par une méthode de `WhatsappService` qui porte sa famille **et** son
  `TypeMessage`.

---

## Roadmap des sprints

```
✦ Sprint 1 – Auth + Profil          ✅ TERMINÉ
✦ Sprint 2 – Tontine core           ✅ TERMINÉ
  → TontineService + TontineController        ✅
  → MembreService + MembreController          ✅
  → CotisationService + CotisationController  ✅
  → CycleService + CycleController            ✅

✦ Sprint 3 – Dashboard Admin        ✅ TERMINÉ
  → AdminDashboardService (GlobalDashboard + MyDashboard)  ✅
  → AdminDashboardController (9 endpoints)                 ✅
  → Gestion utilisateurs (disable/enable/roles)            ✅

✦ Sprint 4 – Notifications & Audit  ✅ TERMINÉ
  4.1 SchedulerService (rappel 8h + annonce bénéficiaire)                ✅ FAIT
  4.2 AuditService (TontineAuditLog sur 14 mutations)                    ✅ FAIT
  4.3 TontineCommission CRUD + calcul commission à la clôture            ✅ FAIT
  4.4 Pagination Page<T> sur tous les endpoints de liste                 ✅ FAIT

✦ Sprint 5 – Gestion tontine hors-ligne (contexte africain)  ✅ TERMINÉ
  5.1 Compte PRE_ENROLLED : ajout membre par téléphone sans compte app   ✅ FAIT
      → AddMembreRequest : userId → phone (+ firstName/lastName optionnels)
      → GET /v1/users/search?phone=xxx : lookup avant ajout (UserController)
      → MembreServiceImpl : validation conditionnelle + createPreEnrolledUser()
      → RegistrationServiceImpl : activation PRE_ENROLLED à l'inscription
      → LoginServiceImpl : blocage PRE_ENROLLED avec message d'invite
      → SmsService.sendTontineInvite()
      → Migration V021 : keycloak_id nullable + account_status

✦ Sprint 6 – Tontine Événementielle  ✅ TERMINÉ
  6.1 Nouveau type TontineType : ROTATIVE | EVENEMENTIELLE              ✅ FAIT
  6.2 Migration V025 : 5 champs + ordre_beneficiaire nullable            ✅ FAIT
  6.3 Tontine.java : dateEcheance, nomEvenement, montantLibre,          ✅ FAIT
      montantMinimum, tontineType
  6.4 CreateTontineRequest : validation conditionnelle par type          ✅ FAIT
  6.5 TontineServiceImpl : generateEvenementielleSubCycles()             ✅ FAIT
      → JOURNALIERE supportée dans calculateEndDate
      → Dernier sous-cycle tronqué à dateEcheance
  6.6 CotisationServiceImpl : validateMontantCotisation()               ✅ FAIT
      → montant fixe strict si montantLibre=false
      → montantMinimum enforced si montantLibre=true
  6.7 CycleServiceImpl : closeCycleEvenementielle()                     ✅ FAIT
      → sous-cycles intermédiaires : ferme + active suivant
      → dernier cycle : computeFinalDistribution() + WhatsApp individuel
  6.8 CycleResponse : MembreDistributionInfo + distributionParMembre    ✅ FAIT

✦ Sprint 7 – Notifications in-app  ✅ TERMINÉ
  7.1 WhatsApp EVENEMENTIELLE personnalisés avec J-X (SchedulerService) ✅ FAIT
      → sendEvenementielleRappelAttente / RappelPeriode / Urgent
      → processEvenementielleReminders() : jours clés J-30/7/3/1
  7.2 UserNotification entity + repository + service + controller       ✅ FAIT
      → Migration V026 : table user_notifications
      → NotificationType enum (12 valeurs, 13 depuis B18)
      → notify() non-bloquant (try/catch interne)
      → 4 endpoints : GET / · GET /unread-count · PATCH /{id}/read · PATCH /read-all
      → Bulk markAllAsRead via @Modifying @Query (non itératif)
  7.3 Câblage in-app sur tous les événements métier                     ✅ FAIT
      → CotisationServiceImpl : COTISATION_SOUMISE (membre) + PAIEMENT_RECU (admin)
      → CotisationServiceImpl : COTISATION_VALIDEE (membre)
      → CycleServiceImpl : CYCLE_OUVERT (membres) + JACKPOT_DISTRIBUE + PAIEMENT_EN_RETARD
      → CycleServiceImpl : DISTRIBUTION_FINALE (chaque membre EVENEMENTIELLE)
      → MembreServiceImpl : INVITATION_TONTINE + STATUT_MEMBRE
      → SchedulerService : RAPPEL_COTISATION sur 4 chemins (ROTATIVE + 3 EVENEMENTIELLE)
      → SchedulerService : CYCLE_BIENTOT_CLOTURE (J-2) + TOUR_PROCHE (J-3 ROTATION)

✦ Sprint 8 – Besoins front v2, lot A (cf. Docs/BESOINS_BACKEND.md)  🔄 EN REVUE
  B01 TontineResponse : monRole / monMembreId / monStatutMembre + ?role=GERE|COTISE  ✅
  B07 Cotisations : ?statut= (multi) + ?q= via CotisationSpecifications            ✅
      → correctif : cycleId d'une autre tontine ne fuit plus
  B06 GET /v1/me/gestion/cotisations (file « À valider »)                         ✅
  B05 my-dashboard : collecté / attendu du tour en cours + gagnantsADesigner       ✅
  B04 GET /v1/me/summary (résumé « Je cotise »)                                    ✅
  B08 Docs OpenAPI : schémas login / refresh / login-pin / register / notifications ✅
  B02 Codes d'erreur stables (champ `code`, enum ErrorCode)                     ✅
      → fix : /v1/auth/refresh et /v1/auth/pin/reset/** réellement publics
      → fix : 400/404/405 au lieu de 500 (JSON illisible, route inconnue…)
  B18 Refus de paiement : PUT /cotisations/{id}/refuser + V027 (index partiel)  ✅
  B03 charset=UTF-8 forcé sur toutes les réponses (données en base saines)       ✅
  B11 Recherche/filtres serveur : tontines, membres (aPaye), users, console      ✅
  B13 Connexion automatique après inscription (clientType optionnel)            ✅
  B14 Validation groupée POST /v1/me/gestion/cotisations/valider                ✅
  B19 Liens précis des notifications (V028)                                     ✅
  B10 GET /v1/me/jackpots (reçus + estimation du prochain tour)                 ✅
  B15 QR membre opaque + résolution GET /v1/qr/{token} (V029)                   ✅
  B09 GET /v1/me/activite (fil cotisations + jackpots)                          ✅
      → fix : POST /cycles (MANUEL) renvoyait 500 (@Builder.Default manquant)
  P2 :
  B21 POST /v1/me/password · B20 GET/DELETE /v1/me/sessions                    ✅
  B23 DELETE /v1/code-list/{id} (V030, SUPER_ADMIN)                             ✅
      → fix : RoleGuard renvoyait 401 au lieu de 403 sur rôle insuffisant
  B25 GET /v1/public/config · B24 exports CSV                                   ✅
  B22 GET/PUT /v1/me/preferences (V031, JSONB)                                  ✅
  B16/B17 invitation par code + demandes d'adhésion (V032)                      ✅
  ⏸ B19 notifications push : EN STAND-BY (non bloquant – in-app + WhatsApp couvrent le
    besoin ; à reprendre avec une lib Web Push + clés VAPID par environnement)

✦ Sprint 9 – Qualité (branche feature/refactor-mapstruct-tests)  🔄 EN REVUE
  9.1 Contrôleurs sans traitement (AccessControl, InscriptionService, FichierExport)   ✅
  9.2 Tests d'intégration Testcontainers (37 scénarios)                                ✅
      → fix : « mot de passe oublié » ne trouvait jamais l'utilisateur
  9.3 MapStruct pour toutes les conversions entité ↔ DTO                               ✅
  9.4 Tests unitaires de tous les services (238) + seuil JaCoCo 90 % / 80 %            ✅
      → fix : unicité de l'e-mail du profil contournée par des espaces
      → fix : ajout sans nom d'un PRE_ENROLLED au nom vide -> 500
      → fix : SMS encodé deux fois (service non encore branché)

✦ Sprint 10 – Règle du jackpot souple (branche feature/jackpot-priorite-hybride)  🔄 EN REVUE
  10.1 Complexité cognitive des services réduite (≤ 8 sur les 7 méthodes visées)     ✅
  10.2 PATCH /tontines/{id}/ordre-beneficiaire : règle modifiable en cours            ✅
  10.3 Priorités de jackpot : demande membre / attribution directe (V037)            ✅
  10.4 GAGNANTS_A_DESIGNER à la clôture MANUEL / HYBRIDE ; TOUR_PROCHE et estimation
       /v1/me/jackpots tenant compte des priorités                                   ✅

✦ Sprint 11 – Socles du lot « réalité des tontines » (branche feature/socles-ponctualite-montants)
  S01 Ponctualité distincte du statut : `ponctualite` dans CotisationResponse, recap par tour,
      cotisationDue ; `datePaiement` à l'encaissement admin (V038) ; texte PAIEMENT_EN_RETARD  ✅
  S02 Montants en francs entiers, partages exacts (Montants) : clôture, désignation,
      distribution finale                                                            ✅
      → fix : 1 000 F entre 3 gagnants donnait 333,33 × 3 = 999,99 F (centime perdu)
  B30 Commissions du gestionnaire dans `POST /v1/tontines` (`commissions`, même transaction)  ✅
      → plafond 100 % sur POURCENTAGE_JACKPOT (création, modification, création de tontine)
  B26 Rythme libre, jour et heure d'échéance (lot 1 : modèle, V039, tours + échéances,
      simulation, ouverture manuelle sans dateFin, ponctualité sur echeanceAt)        ✅
      lot 2 : échéance/rappels modifiables en cours (REGLES_MODIFIEES)                ✅
      lot 3 : rappels veille / N h avant + COTISATIONS_MANQUANTES (planifié, V040)    ✅
      → fix : notifications in-app des rappels de 8h jamais enregistrées (readOnly)
      lot 4 : export CSV des cotisations (échéance, ponctualité, rythme, en fin de ligne) ✅
  B32 Rythme du jackpot (N cotisations par tour)
      lot 1 : cotisationsParTour / jackpotVise / declenchementJackpot (V041), tours de N échéances,
              proposition MANUEL, simulation par tour, échéances dans CycleResponse            ✅
      lot 2 : cotisations par échéance (déclaration, ponctualité, récap, rappels, V042)    ✅
      lot 3 : jackpot prévu × N, remise TOUS_PAYES (clôture auto / JACKPOT_PRET), tableaux de bord,
              toursPayes et QR par échéance (SuiviTourService)                             ✅
  B33 Cotisation séparée de la remise
      lot 1 : régularisation (tour TERMINE payable, EN_RETARD validable, echeancesARegulariser)  ✅
      lot 2 : options de remise (modeRemise V043, aperçu, compléments, PATCH /reglages)    ✅
      lot 4 : clôture de la tontine (PUT /cloturer, TONTINE_PRETE_A_CLOTURER)              ✅
      lot 3 : tours ouverts à leur date (ouvertureTours), remise automatique à l'échéance (V047) ✅

✦ Correctifs et épargne déjà commencée (2026-11-21 → 23)
  B43–B48 correctifs (distribution de tous les membres, dates, récaps avec SORTI)          ✅
  B51 répartition finale relisible (GET /distribution, cycle, clôture forcée)              ✅
  B42 lot 1 retraits saisis par le gestionnaire, solde, membre soldé, distribution (V044)  ✅
  B41 lot 1 reprise : soldes de départ, tour n° 0, gel, SOLDE_DEPART (V048)               ✅
  B41 lot 2 : activité REPRISE, colonne Origine de l'export, soldeReprise dans /me/summary ✅
  B42 lot 2 : demande du membre, accepter / remettre / refuser / annuler (V049)          ✅
  B57 lot 1 : moyens de cotisation, numéros du gestionnaire, frais, montantAEnvoyer (V050) ✅
  B57 lot 2 : moyens de réception, choix du membre, frais à la remise, aperçu (V051)      ✅
  B57 lot 3 : moyens de réception et frais sur les retraits et la répartition finale (V052) ✅
  B58 (retours front FR39) : moyens dans /me/summary, simulation publique des frais, moyen et
      versé dans /me/jackpots, schémas OpenAPI dédoublonnés (GagnantCycleInfo, Demande/Refus…),
      data.moyensAcceptes sur tous les MOYEN_REMISE_NON_ACCEPTE                          ✅
  B41 lot 3 : import du cahier détaillé (CSV, tout ou rien, simulation, annulation), sans migration ✅
  B59 fiabilité : R1–R4, R7b, R8–R10 (verrous, journaux masqués, 409 sur doublon) ; R5–R7 envoi après
      commit, journal des envois + console, rappels retentés 3 fois (V053)               ✅
  B29 lot 1 : caisse commune, journal des mouvements, visibilité, reconstitution (V054) ✅
      lots AMENDES / FRAIS_PRET gelés (avec B27 / B28)
  SMS Orange (P0, numéro OpenWA banni) : fournisseur interchangeable (Orange / LAM / simulé), aiguillage
      par type, textes GSM-7, heures calmes et file de nuit, 3 SMS / numéro / jour, plafond (V055)   ✅
  B42 lot 3 (règles délai/frais, export, activité)                                    🔲
```

---

## Désignation des gagnants — règle convenue et exceptions

En Afrique, le groupe convient d'une règle (tirage, ordre, choix), mais un membre dans le besoin
peut demander à recevoir le prochain jackpot. Le backend gère les deux sans casser la règle.

| `ordreBeneficiaire` | À la clôture du tour | Ensuite |
|---|---|---|
| `ROTATION` | automatique : priorités accordées, puis ordre de passage (`ordreJackpot`, puis adhésion) | — |
| `ALEATOIRE` | automatique : priorités accordées, puis tirage au sort | — |
| `MANUEL` / `HYBRIDE` | aucun gagnant ; `GAGNANTS_A_DESIGNER` au gestionnaire | `PATCH /beneficiaire` : liste vide = tirage (priorités d'abord), liste = choix |

- `HYBRIDE` et `MANUEL` ont le même comportement ; `HYBRIDE` est le libellé à proposer au front.
- **Priorité** : une seule active par membership ; membre ACTIF sans jackpot reçu ; tontine ROTATIVE
  ACTIVE ou SUSPENDUE. Plusieurs priorités acceptées passent dans l'ordre d'acceptation, dans la
  limite de `nombreGagnants` par tour (le reste attend le tour suivant). Le membre qui gagne, de
  quelque façon que ce soit, voit ses priorités actives passer SERVIE (avec `cycleId`).
- En ROTATION, passer devant ne retire sa place à personne : `aRecuJackpot` reste la seule source
  de vérité, le membre décalé passe au tour suivant.
- **Changement d'ordre** : effet à la prochaine clôture ; refusé vers un ordre automatique tant qu'un
  tour TERMINE attend ses gagnants (sinon il ne serait plus désignable).

---

## Rythme et échéances (B26)

Une tontine (rotative ou événementielle) a un **rythme** : `rythmeIntervalle` + `rythmeUnite`
(`JOUR` 1–90, `SEMAINE` 1–26, `MOIS` 1–12), un `jourEcheance` facultatif (SEMAINE : `LUNDI`…`DIMANCHE` ;
MOIS : `1`…`31` ou `DERNIER`) et une `heureEcheance` (`HH:mm`, défaut 23:59, heure de Dakar).
Logique pure dans `tontine/calendrier/` (`Rythme`, `CalendrierTours`), partagée par l'activation,
l'ouverture manuelle et la simulation (`GET /v1/tontines/simulation`).

- **Compatibilité** : `frequence` seule reste acceptée (JOURNALIERE = 1 JOUR, HEBDOMADAIRE = 1 SEMAINE,
  BIMENSUEL = 2 SEMAINE, MENSUEL = 1 MOIS, TRIMESTRIEL = 3 MOIS) ; en lecture, `frequence` = code
  historique si le rythme y correspond, sinon `PERSONNALISEE`. Les nouveaux champs priment.
- **Échéance d'un tour** : chaque tour commence le lendemain de l'échéance du précédent.
  - sans jour : début + intervalle − 1 jour (dates historiques inchangées) ;
  - avec jour : 1ʳᵉ échéance = prochaine occurrence **strictement après** `dateDebut` (décision
    2026-11-13), puis une tous les N ; jour 29–31 absent du mois → dernier jour du mois.
- **Tour** : `cycles_tontine.echeance_at` (= `dateFin` + `heureEcheance`) et table `echeances_cycle`
  (une échéance par tour, créée en cascade avec le tour ; B32 passera à N échéances).
  `CycleResponse.echeanceAt` est sérialisé avec fuseau (`…T23:59:00Z`).
- **Ponctualité** (S01) : `Ponctualite.finEcheance` = `echeanceAt`, minute d'échéance incluse.
- **Modification** : rythme (intervalle, unité, `frequence`) en BROUILLON seulement
  (`RYTHME_NON_MODIFIABLE`) ; changement audité sous le champ `rythme` (libellé lisible).
- **Échéance en cours de tontine** (`PATCH /v1/tontines/{id}/echeance`, `EcheanceService`) : jour,
  heure et rappels modifiables tant que la tontine n'est pas TERMINEE (`ECHEANCE_NON_MODIFIABLE`).
  Le tour EN_COURS et les tours terminés ne bougent pas ; les tours EN_ATTENTE sont replanifiés à la
  suite du dernier tour commencé (événementielle : jusqu'à `dateEcheance`, tours à venir ajoutés ou
  retirés logiquement). Si l'échéance précédente ne tombe pas sur le nouveau jour, le tour suivant
  s'arrête à la prochaine occurrence (jamais rallongé). Audit `echeance` ; membres actifs notifiés
  (`REGLES_MODIFIEES`), sauf en BROUILLON ; un changement de rappels seul n'est pas notifié.
- **Rappels** : `rappels.veille` (18h00 la veille) et `rappels.heuresAvant` (0–24, défaut 3).
  `RappelsEcheanceService` (toutes les 5 min, `zone = Africa/Dakar`) lit les **échéances** (pas le « tour en cours »)
  des tours EN_COURS de tontines ACTIVE et prévient les membres actifs sans déclaration retenue (refusée = non
  déclarée). « N h avant » remplace la veille s'il n'est pas encore parti. Anti-doublon : `JournalRappels`
  réserve une ligne `rappels_envoyes` **avant** l'envoi (index unique, transaction séparée), par `INSERT … ON CONFLICT DO NOTHING` : un doublon renvoie false sans exception (une exception rendait la transaction « rollback-only » et arrêtait tout le passage de l'échéance, corrigé le 2026-12-19). WhatsApp : pas
  d'envoi de 21h00 à 8h00 ; SMS : pas d'envoi de 22h00 à 6h00 ; reporté au premier passage autorisé tant que la
  fenêtre est ouverte (sinon abandonné) ; in-app immédiat. Canal du rappel : aiguillage `RAPPEL_ECHEANCE` (SMS
  par défaut).
- **Fuseau** : la JVM est fixée sur `Africa/Dakar` (bloc statique de `DinthialmaBackendApplication`) ; `Fuseau`
  dans `common/util`.
- **Planificateurs et notifications** : une méthode qui appelle `notify()` ne doit **jamais** être
  `@Transactional(readOnly = true)` (la notification n'est pas écrite, sans erreur).
- **À l'échéance** : le statut ne change pas (EN_RETARD seulement à la clôture, S01) ; pendant 24 h, une
  notification `COTISATIONS_MANQUANTES` (une seule) liste au gestionnaire les membres sans déclaration.
- **Codes** : `RYTHME_INVALIDE`, `JOUR_ECHEANCE_INVALIDE`, `HEURE_ECHEANCE_INVALIDE`, `RYTHME_NON_MODIFIABLE`.
- **B32 — N cotisations par tour** (ROTATIVE) : `cotisationsParTour` (≥ 1, défaut 1) ou `jackpotVise`
  (brut : N = jackpot ÷ (montant × membres ÷ gagnants), arrondi au plus proche, `RythmeJackpot`) ;
  EVENEMENTIELLE = 1 (`COTISATIONS_PAR_TOUR_INVALIDE`) ; modifiable en BROUILLON seulement
  (`COTISATIONS_PAR_TOUR_NON_MODIFIABLE`). Un tour regroupe N échéances consécutives du rythme
  (`CalendrierTours.grouper`) ; sa `dateFin` / `echeanceAt` sont celles de sa dernière échéance ; le nombre
  de tours ne change pas. `CycleResponse` : `nombreEcheances`, `echeances[]` (statut calculé A_VENIR /
  EN_COURS / ECHUE, `StatutEcheance`), `echeanceEnCours`. `declenchementJackpot` : FIN_DU_TOUR | TOUS_PAYES
  (effet : lot 3 ci-dessous).
- **B32 lot 2 — paiement par échéance** (`EcheancesTour`) : la 1ʳᵉ échéance d'un tour est ouverte dès
  l'ouverture du tour (comportement d'avant B32), les suivantes à leur `dateDebut` ; l'échéance **courante**
  (payée par défaut) est la dernière ouverte. Cotisation rattachée à son échéance (`Cotisation.echeance`,
  V042) : unicité, ponctualité (`Ponctualite.de` sur l'échéance), récap, rappels / `COTISATIONS_MANQUANTES`
  et `cotisationDue` (`/me/summary` : `echeanceId`, `numeroEcheance`, `nombreEcheances`, `echeanceAt`,
  `echeancesEnRetard`) se calculent par échéance.
- **B32 lot 3 — suivi du tour** (`SuiviTourService`, `EtatTour`) : **jackpot prévu** = montant par membre ×
  membres ACTIFS × échéances du tour, brut et tous gagnants confondus (`montantJackpotPrevu` dans
  `CycleResponse`, `my-dashboard`, `/me/summary`) ; **`tousPayes`** = tour EN_COURS dont chaque membre ACTIF a
  une cotisation VALIDÉE sur chaque échéance. `my-dashboard` : `montantAttendu` et `totalAttenduToursEnCours`
  sur le tour complet, `membresAyantPaye` / `membresEnAttente` sur l'échéance courante. `/me/jackpots` :
  `montantEstime` × `cotisationsParTour`. `toursPayes` = tours dont toutes les échéances sont validées ;
  `aPayeCycleEnCours` (QR) = cotisation active sur l'échéance courante.
- **Remise `TOUS_PAYES`** (`CycleService.remettreSiTousPayes`, appelée après chaque validation et chaque saisie
  admin, dans la même transaction) : rotative ACTIVE dont le tour est complet → mode AUTOMATIQUE : clôture
  immédiate (gagnants, tour suivant) ; mode MANUEL : notification `JACKPOT_PRET`, le gestionnaire remet
  lui-même. Sans paiement complet, rien ne se clôture à l'échéance (`COTISATIONS_MANQUANTES` part, B26) ; le
  gestionnaire peut toujours clôturer. `FIN_DU_TOUR` : clôture par le gestionnaire, comme avant B32. Le rappel
  quotidien de 8h porte sur chaque cotisation EN_ATTENTE (donc déjà par échéance).

---

## Cotisation séparée de la remise (B33)

Décisions du 2026-11-15 : **le comportement des tontines existantes ne change pas** sans choix du
gestionnaire. Lots : 1 régularisation ✅ · 2 options de remise ✅ · 4 clôture de la tontine ✅ · 3 tours
ouverts à leur date (réglage `ouvertureTours` : existantes `A_LA_REMISE`, nouvelles `A_LA_DATE` par
défaut) et remise automatique à l'échéance (réglage, désactivé par défaut).

- **Lot 1 — régularisation** (toutes les tontines) : un tour TERMINE accepte encore la déclaration du
  membre et l'encaissement du gestionnaire sur une échéance ouverte impayée ; sans `echeanceId`, c'est la
  première échéance impayée du membre. Une cotisation `EN_RETARD` (non validée à la clôture) se valide,
  se refuse ou se corrige. La ponctualité reste celle de S01. Événementielle : plus aucun paiement une
  fois la distribution finale enregistrée (`REGULARISATION_IMPOSSIBLE`).
- `/me/summary` : `echeancesARegulariser` par tontine rotative (membership ACTIF, échéances postérieures à
  l'adhésion), avec `cycleId` et `echeanceId` à renvoyer pour payer.
- **Lot 2 — options de remise** (ROTATIVE ; calcul pur dans `tontine/remise/CalculRemise`, `RemiseService`) :
  `modeRemise` sur la tontine (défaut, V043 : `DISPONIBLE` = fonctionnement historique) et sur le tour
  (option retenue à la clôture, corps facultatif de `PUT /cloturer`). Le manque = jackpot prévu − collecté.
  - `ATTENDRE` : remise refusée tant qu'il manque quelque chose (409 `REMISE_JACKPOT_INCOMPLETE`) ;
  - `DISPONIBLE` : remise du net de ce qui est validé, `resteARecevoir` = net prévu − net remis ;
  - `AVANCE_COMMISSION` : les bénéficiaires reçoivent le net prévu, le gestionnaire comble le manque sur sa
    commission ; refusé si le collecté ne couvre pas le net prévu (400 `MODE_REMISE_INDISPONIBLE`) ;
  - `AVANCE_GESTIONNAIRE` : idem, et au-delà de la commission il avance de sa poche (`montantAvance`) ;
  - `CAISSE` : indisponible jusqu'à B29 (400 `MODE_REMISE_INDISPONIBLE`, aussi dans les réglages).
- **Régularisation sur un tour remis** (`RemiseService.regulariser`, appelée après chaque validation et
  chaque saisie admin, même transaction) : `montantJackpot` = nouveau collecté ; les bénéficiaires gardent
  ce qu'ils ont reçu et touchent en plus le net du collecté s'il le dépasse (complément réparti entre les
  gagnants, `Montants.repartir` ; `JACKPOT_DISTRIBUE` à chacun, `COMPLEMENT_A_REMETTRE` au gestionnaire) ;
  le reste rembourse l'avance du gestionnaire, puis sa commission. Tour sans gagnant désigné : seul le net
  du tour est mis à jour (partagé à la désignation). Montants de suivi : Dinthialma ne détient aucun fonds.
- `PATCH /v1/tontines/{id}/reglages` : `modeRemise`, `ouvertureTours` et `remiseAutomatique` modifiables à tout
  moment (accord 2026-11-15, confirmé 2026-11-27 : « le gestionnaire règle selon ses préférences »), effet aux
  prochains tours / prochaines remises.
- **Lot 3 — tours ouverts à leur date et remise automatique** (`ToursPlanifiesService`, toutes les 5 min,
  `zone = Africa/Dakar`, décisions du 2026-11-27) :
  - `ouvertureTours` (V047) : existantes `A_LA_REMISE` (tour suivant ouvert à la remise, historique) ;
    nouvelles `A_LA_DATE` par défaut : chaque tour EN_ATTENTE s'ouvre à sa `dateDebut`, remis ou non le
    précédent (la remise ouvre toujours aussi le suivant) ; plusieurs tours EN_COURS possibles en rotative,
    `CYCLE_OUVERT` aux membres actifs. Retour à `A_LA_REMISE` : les tours déjà ouverts le restent.
  - **Événementielle `A_LA_DATE`** : le sous-cycle arrivé s'ouvre et les précédents (même sautés) sont
    clôturés, sans notification ; un seul sous-cycle EN_COURS ; jamais la distribution finale (manuelle).
  - **« Tour en cours »** = le plus récent des tours EN_COURS (`/me/summary`, `my-dashboard`, QR) ; les
    précédents : `toursARemettre` (`my-dashboard`) et leurs échéances impayées dans `echeancesARegulariser`.
  - `MANUEL` + `A_LA_DATE` : `POST /cycles` sans remettre le tour en cours, `dateDebut` après sa fin.
  - `remiseAutomatique` (rotative, défaut false) : tour EN_COURS d'une tontine ACTIVE dont `echeanceAt` est
    passé → remis avec `modeRemise` de la tontine (`CycleService.remettreAEcheance`) ; option inapplicable
    (ATTENDRE incomplet, commission insuffisante) : rien n'est remis, `REMISE_AUTO_IMPOSSIBLE` au gestionnaire
    une fois par tour (`remise_auto_signalee_at`). Nouvel essai à chaque cotisation validée ou saisie
    (`CycleService.retenterRemiseAutomatique`, même transaction) et, en filet, au passage de l'heure pleine
    (réglage, membres, commission modifiés) : pas de recalcul toutes les 5 min. Audit au nom du gestionnaire.
  - **Concurrence** : `TontineRepository.verrouiller` (`SELECT … FOR UPDATE`) au début de toute remise
    (`closeCycle`, remise automatique) et de l'ouverture : une seule à la fois par tontine, entre instances.
    Aussi (B59, R3–R4) : désignation des gagnants (`selectionnerBeneficiaire`) et toute écriture de retrait
    (`RetraitEpargneServiceImpl` : saisie, demande, acceptation, remise, refus, annulation) ; verrou pris **avant**
    les contrôles (tour sans gagnant, solde), pour qu'ils lisent l'état à jour.
- **Lot 4 — clôture de la tontine** (`ClotureTontineService`, `PUT /v1/tontines/{id}/cloturer`, décisions du
  2026-11-16) : le gestionnaire clôture (ACTIVE ou SUSPENDUE → TERMINEE, irréversible) ; l'app ne clôture
  jamais seule.
  - **Suggestion** (`CycleServiceImpl.suggererCloture`, après chaque remise et chaque désignation) :
    `TONTINE_PRETE_A_CLOTURER` au gestionnaire quand aucun tour n'est en cours ni à venir et, en rotative,
    que plus personne n'attend un tour à ouvrir (mode MANUEL) ou une désignation ; événementielle : après la
    distribution finale.
  - **Points en suspens** → 409 `TONTINE_CLOTURE_A_CONFIRMER`, `data` = `ClotureEnSuspensResponse` :
    `toursNonRemis` (EN_COURS, EN_ATTENTE), `toursSansGagnant`, `retards` (membre ACTIF sans cotisation
    VALIDÉE : toutes les échéances d'un tour remis, les échéances échues d'un tour en cours ; pas celles
    d'avant l'adhésion), `complements` (`resteARecevoir` ou `montantAvance` > 0), `cotisationsAValider`
    (EN_ATTENTE + EN_RETARD). Confirmation : `forcer: true`.
  - **Effets** : demandes d'adhésion EN_ATTENTE → REFUSEE et priorités actives → ANNULEE, sans
    notification individuelle ; membres actifs notifiés (`TONTINE_CLOTUREE`). Événementielle arrêtée avant
    son terme : distribution finale immédiate (`CycleService.distribuerMaintenant` : sous-cycles EN_ATTENTE
    retirés logiquement, sous-cycle en cours clôturé).
  - **Après la clôture** (rotative) : un tour déjà commencé se remet encore (`PUT …/cycles/{id}/cloturer`)
    et les retards s'encaissent toujours, compléments compris (suivi) ; plus aucun tour ne s'ouvre (le
    suivant n'est pas activé en mode AUTOMATIQUE, `POST /cycles` exige ACTIVE) ; les rappels de 8h ignorent
    les tours d'une tontine TERMINEE.

---

## Tontine Événementielle — règles de fonctionnement

### Création (`POST /v1/tontines` avec `tontineType: EVENEMENTIELLE`)

Champs obligatoires spécifiques :

| Champ | Règle |
|---|---|
| `dateEcheance` | Obligatoire, doit être > `dateDebut` |
| `frequence` | Obligatoire (comme ROTATIVE) – structure les sous-cycles + rappels |
| `montant` | Obligatoire si `montantLibre=false` |
| `nomEvenement` | Optionnel (ex : "Tabaski 2026") |
| `montantLibre` | `false` = montant fixe imposé, `true` = libre |
| `montantMinimum` | Optionnel, plancher si `montantLibre=true` |

Champs non applicables (ignorés) : `ordreBeneficiaire`, `nombreMembres`, `modeCycle`.

### Activation → génération des sous-cycles

À l'activation, `generateEvenementielleSubCycles()` découpe la période selon le **rythme** (B26, voir
« Rythme et échéances ») : un sous-cycle par période, le dernier se termine exactement sur
`dateEcheance` (pas de dépassement).

### Cotisations

- `montantLibre=false` : montant de la cotisation doit être exactement égal à `tontine.montant`.
- `montantLibre=true` : montant libre, mais ≥ `montantMinimum` si défini.
- Contrainte `uq_cot_cycle_membre` respectée : 1 cotisation max par membre par sous-cycle.
- Un sous-cycle manqué = aucune cotisation pour cette période (aucune pénalité).

### Clôture sous-cycles intermédiaires

Flux : EN_COURS → TERMINE, EN_ATTENTE → EN_RETARD, sous-cycle suivant → EN_COURS.
Aucune distribution. `montantJackpot` = somme des VALIDE du sous-cycle. Commission = 0.

### Clôture finale (dernier sous-cycle)

Détection automatique : aucun cycle EN_ATTENTE restant.

Calcul `computeFinalDistribution()` :
1. Somme des cotisations VALIDEES par membre (tous sous-cycles confondus), **quel que soit son statut** (SORTI, SUSPENDU,
   retiré : B43) ; chacun est notifié, y compris un membre retiré
2. Commission `POURCENTAGE_JACKPOT` : prélevée proportionnellement à la mise de chaque membre
3. Commission `FRAIS_FIXES_PAR_CYCLE` : répartie proportionnellement au montant cotisé
4. Commission `FRAIS_ADHESION` : ignorée (ne touche pas le jackpot)
5. `montantNet` du dernier cycle = ce qui est remis à la distribution = cagnotte − commission − retraits (B42)
   - **Moyen de réception (B57 lot 3)** : chaque part part par le moyen préféré du membre (sinon espèces, sinon
     le premier proposé) ; `fraisRemise` (Wave 1 % plafonné) retirés, `montantVerse` = net − frais ; membre soldé :
     sans moyen. Notifications (in-app + WhatsApp) : somme versée
   - **Retraits anticipés (B42)** : `net` par membre = cotisé − commission − retiré ; la commission (pourcentage
     et frais fixes) porte sur le **distribuable** (cotisé − retiré), au prorata (`epargne/calcul/SoldeEpargne`) ;
     membre soldé : ligne à 0 conservée, sans notification
6. Part de chaque membre **enregistrée** dans `distributions_evenementielles` (V034, une seule fois par
   tontine) : reprise dans `/v1/me/summary`, `/v1/me/jackpots` (`DISTRIBUTION_FINALE`) et `/v1/me/activite`
   (`DISTRIBUTION_RECUE`). Les tontines clôturées avant V034 n'ont pas d'historique enregistré.

Réponse : `CycleResponse.distributionParMembre` (liste `MembreDistributionInfo` : montantCotise, montantCommission, montantNet).

Notifications WhatsApp : un message individuel par membre + résumé admin.

---

## Correctifs B43–B48 — règles en vigueur (2026-11-21)

Décisions du porteur du projet ; détail : `Docs/BESOINS_BACKEND.md` §7.1–7.2, `Docs/diagnostic/2026-11-correctifs-b43-b46.md`.

| Besoin | Règle | Code |
|---|---|---|
| B43 | Distribution finale (et clôture forcée) : toute cotisation VALIDE revient à son membre, quel que soit son statut ou sa suppression logique ; commissions au prorata sur le total encaissé ; les non actifs sont notifiés (in-app + WhatsApp `JACKPOT`) | — |
| B44 | Déclaration et saisie refusées pour un membre SORTI ou SUSPENDU (régularisation comprise). Une cotisation **déjà enregistrée** (EN_ATTENTE, EN_RETARD) reste validable, refusable, corrigeable. Retard d'un SORTI : le réactiver, encaisser, le repasser SORTI | `MEMBRE_INACTIF` |
| B45 | Clôture d'un tour avant sa `dateDebut` refusée, sauf rotative dont tous les membres actifs ont payé tout le tour (remise anticipée) ; rotative commencée : clôture toujours possible ; dernier sous-cycle événementiel refusé avant sa `dateFin` (fin anticipée : clôturer la tontine avec `forcer`) | `TOUR_NON_COMMENCE`, `CLOTURE_FINALE_PREMATUREE` |
| B46 | `dateDebut` passée (heure de Dakar) refusée à la création, à la modification (BROUILLON) et à l'activation qui génère les tours ; pas de décalage automatique (le gestionnaire corrige puis réactive) | `DATE_DEBUT_PASSEE` |
| B47 | Pas de paiement sur un sous-cycle **événementiel** pas encore commencé (`CotisationServiceImpl#verifierTourPayable`) ; rotatives : paiement d'avance permis (il rend possible la remise anticipée) | `ECHEANCE_NON_OUVERTE` |
| B48 | Récapitulatifs (`/recap/{cycleId}`, `/recap-total`) : `?inclureSortis=true` (défaut `false`) ajoute les SORTI qui ont cotisé (par tour : EN_ATTENTE / VALIDE / EN_RETARD ; total : au moins une VALIDE) ; `statutMembre` sur chaque ligne ; membres retirés toujours exclus | — |

---

## Reprise d'une tontine déjà commencée (B41, lot 1)

Décisions du 2026-11-27. Le gestionnaire qui tenait sa tontine sur un cahier reporte le **solde de départ** de
chaque membre (`RepriseService`, `PUT /v1/tontines/{id}/reprise`).

- **Événementielles seulement** au lot 1 (rotative → `REPRISE_NON_AUTORISEE` : il faudrait aussi reprendre les
  jackpots déjà reçus). Tontine non terminée, en BROUILLON comme en cours.
- **Tour de reprise** : `cycles_tontine` n° 0, TERMINE, sans échéance, du `dateDebutReelle` à la veille de
  `dateDebut` (suivi si `dateDebut` change en BROUILLON). Il n'empêche pas la génération des tours à
  l'activation (`existsByTontine_IdAndNumeroCycleGreaterThan…(id, 0)`) ; il n'est pas compté dans les tours
  générés / payés de `/me/summary` ; aucun paiement dessus (`TOUR_DE_REPRISE`).
- **Soldes** : cotisations VALIDE, `origine = REPRISE` (`OrigineCotisation` : DECLARATION, SAISIE, REPRISE,
  V048), `Ponctualite.REPRISE` : comptées dans le solde (B42), les récapitulatifs et la distribution finale ;
  jamais en rappel ni en retard (tour TERMINE). Date du cahier : antérieure à `dateDebut`, **sans limite**.
- **Gel** (`reprise_figee_le`) : manuel (`POST /reprise/figer`) ou automatique quand l'argent sort, au premier
  retrait (`RetraitEpargneServiceImpl`) ou à la distribution finale (`CycleServiceImpl`) ; ensuite
  `REPRISE_FIGEE`. Au gel, chaque membre reçoit son solde (`SOLDE_DEPART`, in-app + WhatsApp famille
  `JACKPOT`, active par défaut) pour pouvoir le contester. Aucune notification à la saisie.
- Retraits (B42) : `dateRemise` acceptée depuis `dateDebutReelle`.
- **Lot 2 (affichage)** : `/me/activite` type `REPRISE` (libellé « Solde de départ (cahier) … »), daté du
  début du cahier et non du jour de saisie ; export CSV des cotisations : colonne `Origine` en fin de ligne ;
  `/me/summary` : `soldeReprise` (déjà inclus dans `totalCotiseValide`, absent sans reprise) et
  `dateDebutReelle`.
- **Lot 3 (import du cahier détaillé)**, décisions du 2026-12-19 : `POST /reprise/import` (CSV, lecture pure dans
  `contribution/reprise/CahierCsv`, contrôle dans `ControleCahier`) ; une ligne = un versement (téléphone, date,
  montant, note) → cotisation VALIDE REPRISE sur le tour n° 0, `datePaiement` = le jour du versement.
  - **Tout ou rien** : une ligne rejetée et rien n'est écrit (rapport ligne par ligne) ; `?simulation=true` pour
    vérifier avant. Rejets : téléphone hors tontine (`MEMBRE_INCONNU`, pas de création de membre), 9 chiffres
    correspondant à deux membres (`MEMBRE_AMBIGU`), date ≥ `dateDebut` ou future, montant non entier, note > 500,
    **même membre et même jour deux fois** (`DOUBLON`).
  - **Pas de double comptage** : soldes (lot 1) et import s'excluent (`REPRISE_DEJA_SAISIE`, `data.mode`) ; on
    corrige en annulant l'import (`DELETE /reprise/import`) puis en réimportant ; figée : plus rien.
  - Début du cahier (`dateDebutReelle`) = plus ancien versement ; tour n° 0 : total importé ; un seul audit
    résumé (`reprise_import`).
  - Lecture : un solde par membre (somme, `nombreLignes`, première / dernière date) ; `mode` IMPORT dès qu'une
    ligne porte une date (un solde du lot 1 n'en a pas). Gel : un `SOLDE_DEPART` par membre avec son total.
  - `/me/activite` : chaque versement importé daté de son jour (`COALESCE(date_paiement, début du tour n° 0)`).
  - Exemple : `Docs/exemples/reprise-cahier-exemple.csv` (numéros fictifs).

---

## Compte PRE_ENROLLED — règles de fonctionnement

### Lookup avant ajout (`GET /v1/users/search?phone=xxx`)

Couvre **ACTIVE et PRE_ENROLLED**, exclut les soft-deleted.

| Résultat | Signification | Action frontend |
|----------|--------------|-----------------|
| 200 — ACTIVE | Utilisateur inscrit normalement | Afficher sa fiche, proposer ajout direct |
| 200 — PRE_ENROLLED | Déjà ajouté par un autre admin, profil connu | Afficher sa fiche, proposer ajout direct |
| 404 | Numéro totalement inconnu | Afficher formulaire firstName + lastName |

### Création

Un compte PRE_ENROLLED est créé dans `MembreServiceImpl.createPreEnrolledUser()` quand :
- `GET /v1/users/search?phone=xxx` retourne 404, et
- `POST /v1/tontines/{id}/membres` est appelé avec un `phone` inconnu.

`AddMembreRequest` : `phone` obligatoire ; `firstName` + `lastName` obligatoires **seulement si le numéro est inconnu** (validation conditionnelle dans le service, pas dans le DTO) ; `ordreJackpot` optionnel.

Champs initiaux : `keycloakId = null`, `firstName`/`lastName` fournis par l'admin, `active = true`, `accountStatus = PRE_ENROLLED`.

**Cas numéro PRE_ENROLLED déjà existant avec nom vide** : `enrichPreEnrolledIfNeeded()` complète le nom. Un compte ACTIVE n'est jamais modifié.

### Activation

Déclenchée dans `RegistrationServiceImpl.completeRegistration()` quand :
- L'étape 1 (`sendOtp`) accepte un numéro PRE_ENROLLED (ne lève pas de 409).
- L'étape 3 (`completeRegistration`) détecte le compte PRE_ENROLLED et appelle `activatePreEnrolledUser()`.

Résultat : `keycloakId` renseigné, `firstName/lastName` mis à jour, rôles `USER + MEMBER` attribués, `accountStatus → ACTIVE`. Les memberships tontine existants sont conservés.

### Restrictions

- Login bloqué (HTTP 403) tant que `accountStatus = PRE_ENROLLED`.
- Le rôle MEMBER n'est **pas** assigné à Keycloak lors de la création PRE_ENROLLED (pas de keycloakId). Il l'est lors de l'activation.
- `keycloak_id` est nullable en base depuis V021 (contrainte UNIQUE conservée — PostgreSQL autorise plusieurs NULL distincts).
