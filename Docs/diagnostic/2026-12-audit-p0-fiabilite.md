# Audit P0 de fiabilité — backend (B59)

> 19/12/2026 — lecture du code de `develop` (après B58), sans modification.
> Objet : parcours critiques avant le gel de janvier. Les correctifs proposés ne sont **pas** implémentés :
> ils attendent l'arbitrage du porteur du projet.
> Risque : **élevé** = argent ou donnée sensible en jeu, probable en usage normal · **moyen** = erreur
> visible ou incohérence rattrapable · **faible** = cas rare, sans perte.

---

## Synthèse

| # | Constat | Parcours | Risque | Correctif proposé | Estim. |
|---|---|---|---|---|---|
| R1 | Chaque WhatsApp et SMS **envoyé** est journalisé en INFO avec le **numéro et le texte complet**, donc les **codes OTP** en clair dans les logs de production | WhatsApp, SMS, logs | **élevé** | ne journaliser ni le texte ni le numéro en clair (numéro masqué, famille + type seulement) | 0,25 j |
| R2 | Le client HTTP OpenWA (`RestClient.create()`) n'a **aucun délai d'expiration**, et l'envoi se fait **dans la transaction métier**, parfois sous le verrou de la tontine | WhatsApp, jackpot, remise | **élevé** | délais (connexion 3 s, lecture 10 s) pour OpenWA et LAfricaMobile | 0,25 j |
| R3 | Désignation des gagnants (`PATCH …/beneficiaire`) **sans verrou** : un double clic sur « tirage » peut enregistrer **deux tirages différents** (deux fois plus de gagnants) | jackpot | **élevé** | verrou de la tontine + revérification « tour sans gagnant » après le verrou | 0,25 j |
| R4 | Retraits (saisie, remise, annulation) **sans verrou** : deux saisies simultanées ou un double clic enregistrent deux retraits ; deux partiels concurrents peuvent dépasser le solde | retraits | **élevé** | verrou de la tontine (ou du membre) au début de `enregistrer`, `remettreDemande`, `annuler` | 0,5 j |
| R5 | Les WhatsApp partent **avant le commit** : si la transaction échoue ensuite, le membre a reçu un message (« jackpot remis », « retrait remis ») qui ne correspond à rien en base | WhatsApp, jackpot, retraits | moyen | envoi après commit (`TransactionSynchronization.afterCommit` dans `WhatsappService`) — règle aussi R2 côté verrou | 1 j |
| R6 | **Aucun journal des envois** : un échec OpenWA n'est visible que dans les logs ; impossible de savoir qui n'a pas reçu un OTP ou une annonce de jackpot | WhatsApp | moyen | journal minimal (voir § Journal proposé) | 1 j |
| R7 | Rappels d'échéance : la ligne `rappels_envoyes` est réservée **avant** l'envoi et l'échec OpenWA est avalé : un rappel échoué est compté comme envoyé et n'est jamais retenté | rappels | moyen | marquer l'échec (avec R6) et laisser le passage suivant retenter | 0,25 j (avec R6) |
| R7b | **Bug constaté dans les logs du build** : `JournalRappels.reserver` attrape le doublon, mais l'erreur du repository a déjà marqué sa transaction « rollback-only » ; au commit, Spring lève `UnexpectedRollbackException` au lieu de renvoyer `false`. `RappelsEcheanceService.traiter` l'attrape pour **toute l'échéance**. Comme chaque échéance est relue toutes les 5 min, tout passage après le premier s'arrête au premier membre déjà rappelé : (1) le WhatsApp **différé des heures calmes** (21h–8h) ne part jamais ; (2) un membre devenu « sans déclaration » après le premier passage (paiement refusé) n'est pas rappelé, sauf s'il passe en tête de liste ; (3) la garantie entre plusieurs instances repose sur ce même mécanisme. Aujourd'hui en production, la famille WhatsApp `RAPPEL` est désactivée : seul (2) se produit | rappels | moyen | réserver par `INSERT … ON CONFLICT DO NOTHING` (requête native, renvoie 0 ou 1) au lieu d'attraper l'exception ; test d'intégration : un membre déjà rappelé, un autre non, et un WhatsApp différé envoyé au passage de 8h | 0,25 j |
| R8 | Double déclaration simultanée (double clic, réseau qui rejoue) : l'index unique protège la base, mais la seconde requête reçoit **500** au lieu de **409** (`DataIntegrityViolationException` non traitée) | cotisation | moyen | traduire l'exception en 409 (`CONFLICT`, ou code métier quand l'index est connu) | 0,25 j |
| R9 | Validation / refus d'une même cotisation par deux gestionnaires en même temps : pas de verrou ; deux validations passent, notifications doublées, régularisation (compléments) possiblement calculée deux fois | cotisation, remise | moyen | relecture verrouillée de la cotisation (`FOR UPDATE`) dans valider / refuser / corriger | 0,25 j |
| R10 | Numéros de téléphone en clair dans de nombreux logs INFO / WARN (OTP envoyés / vérifiés, pré-inscription, changement de numéro, échecs d'envoi, bootstrap) | logs (SE22) | moyen | masquer partout (`PhoneUtils.masquer` : `22177***4567`) | 0,5 j |
| R11 | `notify()` attrape les erreurs, mais une erreur levée **par le repository** marque la transaction appelante « rollback-only » : l'opération métier échoue quand même au commit | notifications | faible | vérifier l'utilisateur sans exception (lecture simple) avant l'enregistrement ; test d'intégration | 0,25 j |
| R12 | Valeurs par défaut sensibles dans `application.yml` : `TOKEN_ENCRYPTION_KEY` et `BOOTSTRAP_SUPER_ADMIN_PASSWORD` (`password123`). `docker-compose.prod.yml` transmet `TOKEN_ENCRYPTION_KEY` sans valeur de repli et désactive le bootstrap par défaut : sain si le `.env` de production définit la clé | sécurité | faible (à vérifier) | **vérifier** le `.env` de production ; en option, refuser de démarrer avec une clé vide ou égale à la valeur de développement | 0,25 j |

**Ordre conseillé si tout est retenu** : R1, R2, R3, R4 (≈ 1,25 j, P0), puis R7b, R8, R9, R10 (≈ 1,25 j), puis R5 + R6 + R7 (≈ 2 j, à arbitrer).

---

## 1. Cotisation (déclaration, saisie, validation, refus)

**Tests existants** : `CotisationServiceImplTest` (45), `CotisationParcoursIT` (9), `CotisationParEcheanceIT`,
`RegularisationIT`, `RemiseTousPayesIT`, validation groupée dans `MeServiceImplTest`.

**Ce qui tient**
- Unicité d'une cotisation active par membre et par échéance : contrôle applicatif + index unique partiel
  `uq_cot_echeance_membre_actif` (V042). Un rejeu après coupure réseau ne crée pas de doublon.
- Membres SORTI / SUSPENDU refusés (`MEMBRE_INACTIF`, B44), échéance future refusée (`ECHEANCE_NON_OUVERTE`).
- Validation groupée : une transaction par cotisation, échecs isolés, toujours 200.
- Montants en francs entiers (`Montants`).

**Cas limites**
- R8 : double envoi simultané → 500 au lieu de 409 (pas de données fausses).
- R9 : deux validations concurrentes de la même cotisation → deux passages dans `remettreSiTousPayes` /
  `regulariser`. La remise prend le verrou de la tontine, mais la régularisation d'un tour remis
  (compléments) est **à vérifier** par un test de concurrence.
- Pas de clé d'idempotence côté API : un rejeu est refusé par l'unicité (bien), mais le front reçoit une
  erreur pour une opération réussie : il doit relire l'état sur 409.

**Trous de tests** : aucun test de concurrence ; pas de test du rejeu (même requête deux fois).

## 2. Jackpot et remise (rotative)

**Tests existants** : `CycleServiceImplTest` (79), `RemiseServiceImplTest` (11), `CalculRemiseTest` (9),
`OptionsRemiseIT`, `RemiseTousPayesIT`, `OuvertureToursIT`, `PrioriteJackpotIT`, `ClotureTontineIT`.

**Ce qui tient**
- `closeCycle`, l'ouverture des tours et la remise automatique prennent `TontineRepository.verrouiller`
  (`SELECT … FOR UPDATE`) : pas de double remise d'un même tour.
- Partages exacts entre gagnants (`Montants.repartir`) ; index unique (cycle, membre) sur `cycle_gagnants`.

**Cas limites**
- R3 : `selectionnerBeneficiaire` ne prend pas le verrou. Deux tirages concurrents tirent des membres
  différents : l'index (cycle, membre) ne les bloque pas. Résultat : 2 × `nombreGagnants` gagnants,
  `aRecuJackpot` posé sur tous, annonces WhatsApp doublées.
- R2 / R5 : l'annonce des gagnants (`annoncerGagnants`, WhatsApp) part dans la transaction de la remise,
  sous le verrou. OpenWA lent ou bloqué = verrou et connexion SQL tenus sans limite ; les autres remises de
  la tontine attendent, et le pool de connexions peut s'épuiser.

**Trous de tests** : pas de test de double désignation ; pas de test « OpenWA ne répond pas ».

## 3. Commissions

**Tests existants** : `CommissionServiceImplTest` (11), calculs dans `CycleServiceImplTest`,
`DistributionServiceImplTest`, `SoldeEpargneTest`, `CalculRemiseTest`.

**Ce qui tient** : une commission par type, pourcentage ≤ 100, calcul à la remise en francs entiers,
prorata exact à la distribution finale, frais d'adhésion exclus.

**Cas limites** : modification d'une commission entre l'aperçu et la remise : la remise recalcule (bien),
mais l'aperçu affiché au gestionnaire peut différer de ce qui est remis — **risque faible**, à signaler au
front (rafraîchir l'aperçu avant de confirmer).

**Trous de tests** : pas de test d'intégration de bout en bout « commission + avance gestionnaire +
régularisation » sur plusieurs tours (couvert seulement en unitaire).

## 4. Retraits et répartition finale (événementielle)

**Tests existants** : `RetraitEpargneServiceImplTest` (38), `RetraitsEpargneIT` (6), `DistributionFinaleIT`,
`DistributionServiceImplTest`, `SoldeEpargneTest`, `RepriseIT`.

**Ce qui tient**
- Une seule demande en cours par membre (index unique partiel `uq_retrait_en_cours_membre`, V049).
- Une seule répartition par tontine et par membre (`uq_distrib_evt_tontine_membre`, V034).
- Solde, retrait total, membre soldé, gel de la reprise au premier retrait.

**Cas limites**
- R4 : `enregistrer` (saisie du gestionnaire) n'a ni verrou ni unicité : un double clic enregistre deux
  retraits REMIS ; deux retraits partiels concurrents passent chacun le contrôle de solde. Même question
  pour `remettreDemande` et `annuler`.
- Distribution finale : passe par `closeCycle` (verrouillé) — bien.

**Trous de tests** : pas de test de concurrence sur le solde.

## 5. Clôture de la tontine

**Tests existants** : `ClotureTontineServiceImplTest` (15), `ClotureTontineIT` (11).

**Ce qui tient** : confirmation explicite (`forcer`) sur les points en suspens, irréversible, distribution
immédiate d'une événementielle arrêtée avant terme.

**Cas limites** : `cloturer` ne prend pas le verrou de la tontine : une remise automatique (planificateur)
peut tourner en même temps. **Risque faible** (la remise d'un tour commencé reste permise après clôture),
**à vérifier** pour l'événementielle (distribution immédiate pendant une remise automatique : impossible,
la remise automatique ne concerne que les rotatives).

## 6. Notifications WhatsApp (OpenWA)

**Tests existants** : `MessagerieServicesTest` (9, faux serveur HTTP local), `NotificationServiceImplTest` (7),
`RappelsEcheanceServiceTest` (14), `RappelsEcheanceIT` (3).

**Confirmé**
- **Un échec d'envoi n'interrompt pas l'opération** : `WhatsappService.send` attrape toute exception et
  journalise `log.error` ; plusieurs appelants ajoutent leur propre `try/catch`.
- **Aucun journal des envois n'existe** : ni table, ni compteur. Seule trace : la ligne de log
  (`WhatsApp envoyé à …` / `Échec envoi WhatsApp à …`). Exception partielle : `rappels_envoyes` (B26)
  réserve un rappel, mais avant l'envoi et sans son résultat (R7).
- Familles filtrées par `OPENWA_CATEGORIES` : un message d'une famille inactive est ignoré avec une
  trace DEBUG, invisible en production.
- Envoi **synchrone**, sans délai d'expiration (R2), dans la transaction (R5).
- `openwa.mock=true` couperait tous les envois sans erreur : `docker-compose.prod.yml` met `OPENWA_MOCK`
  à `false` par défaut ✅ (reste à vérifier que le `.env` de production ne le surcharge pas).

### Journal proposé (non implémenté — à arbitrer)

Table `envois_messages` (migration V053 ou suivante), une ligne par tentative :

| Colonne | Contenu |
|---|---|
| `id`, `created_at` | |
| `canal` | `WHATSAPP` \| `SMS` |
| `famille` | `OTP`, `INVITATION`, `JACKPOT`, `COTISATION`, `RAPPEL` |
| `type` | nature du message (ex. `OTP_INSCRIPTION`, `ANNONCE_GAGNANTS`, `RETRAIT_REMIS`) |
| `user_id`, `tontine_id` | liens (pas le numéro) |
| `statut` | `ENVOYE` \| `ECHEC` \| `IGNORE` (famille inactive) \| `SIMULE` (mock) |
| `erreur` | code HTTP ou classe d'exception, 200 caractères max, **sans** le corps de la réponse |
| `duree_ms` | temps de l'appel |

Jamais le texte du message ni le numéro en clair. Écriture dans une transaction séparée
(`REQUIRES_NEW`), après l'appel, non bloquante. Purge au-delà de 90 jours. Usage : console SUPER_ADMIN
plus tard (« envois en échec des dernières 24 h »), relance manuelle d'un OTP, preuve qu'un message est
parti. Estimation : 1 j avec tests (R6 + R7).

## 7. Journaux applicatifs (lien SE22)

Niveau en production (profil `docker`) : `com.africa.dinthialma_backend: INFO`.

| Donnée | Constat | Où |
|---|---|---|
| **OTP** | **en clair en INFO** à chaque envoi WhatsApp réussi (le texte du message contient le code) — R1 | `WhatsappService.send` (« WhatsApp envoyé à {} – message : {} ») ; idem `SmsService` |
| Texte des messages | montants, noms, motifs de refus en INFO | mêmes lignes |
| Téléphone | en clair en INFO / WARN — R10 | `RegistrationServiceImpl`, `PasswordResetServiceImpl`, `PinServiceImpl` (OTP reset), `UserProfileServiceImpl` (ancien → nouveau numéro), `MembreServiceImpl` (pré-inscription), `RetraitEpargneServiceImpl` (échec WA), `BootstrapService`, `WhatsappService` / `SmsService` (échecs) |
| PIN | jamais journalisé (haché Argon2id) ✅ | |
| Jetons | jamais journalisés en clair ✅ (refresh tokens chiffrés AES en base) | `KeycloakAuthServiceImpl`, `UserSessionServiceImpl` |
| Mot de passe | jamais journalisé ✅ | |
| OTP en local | `dinthialma.otp.afficher-dans-logs` (commit `d9692e5`) : désactivé par défaut, activé seulement dans `application-local.yml` ✅ — ce commit n'est pas encore dans `develop` | branche `feature/log-otp-local` |

Les lignes DEBUG contenant des numéros ne sortent pas en production (niveau INFO), mais sortent en local.

---

## Ce que cet audit n'a pas couvert

- Comportement réel de l'instance OpenWA de production (quotas, déconnexion du téléphone relais) : à
  observer côté exploitation.
- Sauvegardes et restauration de la base.
- Supervision : `docker/prometheus` et `docker/grafana` existent ; aucune métrique d'envoi WhatsApp n'y
  remonte aujourd'hui (le journal R6 pourrait en fournir une).
- Charge : aucun test de montée en charge (une tontine de plus de 30 membres avec B49 sera le premier cas).
