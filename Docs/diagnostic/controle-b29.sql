-- ===================================================================
-- Contrôle B29 (lot 1) : caisse commune reconstituée par V054
--
-- Lecture seule. À lancer après la migration V054 (production : une fois
-- la migration passée, avant d'ouvrir la caisse au front).
--
-- 1. Mouvements créés par la reconstitution, par type (le rapport)
-- 2. Par tontine : solde du journal comparé au solde attendu, recalculé
--    depuis les tables d'origine avec les règles en vigueur
--      cotisations VALIDE (hors reprise)
--    + soldes de départ (reprise FIGÉE seulement ; reprise ouverte : exclus,
--      décision 2 du 2026-12-22)
--    + avances du gestionnaire restantes (tours remis)
--    − commissions des tours remis / de la distribution finale
--    − jackpots reçus par les gagnants
--    − retraits d'épargne remis (non annulés)
--    − parts nettes de la distribution finale
--    + ajustements du super-admin
--    Écart attendu : 0 pour toutes les tontines.
--    Événementielle non distribuée : le solde attendu est aussi la somme des
--    soldes d'épargne des membres (SoldeEpargne : cotisé validé − retiré).
-- 3. Rotatives : écarts par tour (décision 4 : montants enregistrés repris
--    tels quels, rien n'est recalculé ni ajusté automatiquement)
-- 4. Contrôle d'idempotence : aucun mouvement reconstitué en double
-- ===================================================================

-- ─── 1. Mouvements reconstitués, par type ───────────────────────────
SELECT type,
       sens,
       COUNT(*)     AS nombre,
       SUM(montant) AS total
FROM dinthialma.mouvements_caisse
WHERE reconstitue = TRUE
GROUP BY type, sens
ORDER BY type, sens;

-- ─── 2. Solde du journal comparé au solde attendu, par tontine ─────
WITH cot AS (SELECT c.tontine_id,
                    COALESCE(SUM(c.montant) FILTER (WHERE COALESCE(c.origine, '') <> 'REPRISE'), 0) AS cotise,
                    COALESCE(SUM(c.montant) FILTER (WHERE c.origine = 'REPRISE'), 0)              AS reprise
             FROM dinthialma.cotisations c
             WHERE c.statut = 'VALIDE'
               AND c.deleted_at IS NULL
             GROUP BY c.tontine_id),
     tours AS (SELECT cy.tontine_id,
                      COALESCE(SUM(cy.montant_avance), 0)     AS avance,
                      COALESCE(SUM(cy.montant_commission), 0) AS commission
               FROM dinthialma.cycles_tontine cy
               WHERE cy.statut = 'TERMINE'
                 AND cy.deleted_at IS NULL
               GROUP BY cy.tontine_id),
     jackpots AS (SELECT cy.tontine_id, SUM(g.montant_recu) AS recu
                  FROM dinthialma.cycle_gagnants g
                           JOIN dinthialma.cycles_tontine cy ON cy.id = g.cycle_id
                  WHERE g.deleted_at IS NULL
                  GROUP BY cy.tontine_id),
     retraits AS (SELECT r.tontine_id, SUM(r.montant) AS retire
                  FROM dinthialma.retraits_epargne r
                  WHERE r.deleted_at IS NULL
                    AND r.statut = 'REMIS'
                  GROUP BY r.tontine_id),
     distrib AS (SELECT d.tontine_id, SUM(d.montant_net) AS net
                 FROM dinthialma.distributions_evenementielles d
                 WHERE d.deleted_at IS NULL
                 GROUP BY d.tontine_id),
     journal AS (SELECT m.tontine_id,
                        SUM(CASE WHEN m.sens = 'ENTREE' THEN m.montant ELSE -m.montant END) AS solde,
                        COALESCE(SUM(CASE WHEN m.sens = 'ENTREE' THEN m.montant ELSE -m.montant END)
                                 FILTER (WHERE m.type = 'AJUSTEMENT'), 0)                     AS ajustements,
                        COUNT(*)                                                             AS mouvements
                 FROM dinthialma.mouvements_caisse m
                 GROUP BY m.tontine_id),
     controle AS (SELECT t.id                                                       AS tontine_id,
                         t.nom,
                         t.tontine_type,
                         t.statut,
                         CASE
                             WHEN t.date_debut_reelle IS NULL THEN 'SANS_REPRISE'
                             WHEN t.reprise_figee_le IS NULL THEN 'REPRISE_OUVERTE'
                             ELSE 'REPRISE_FIGEE' END                               AS reprise,
                         COALESCE(j.mouvements, 0)                                  AS mouvements,
                         COALESCE(j.solde, 0)                                       AS solde_journal,
                         COALESCE(c.cotise, 0)
                             + CASE WHEN t.reprise_figee_le IS NOT NULL THEN COALESCE(c.reprise, 0) ELSE 0 END
                             + COALESCE(tr.avance, 0)
                             - COALESCE(tr.commission, 0)
                             - COALESCE(jp.recu, 0)
                             - COALESCE(r.retire, 0)
                             - COALESCE(d.net, 0)
                             + COALESCE(j.ajustements, 0)                           AS solde_attendu,
                         CASE
                             WHEN t.tontine_type = 'EVENEMENTIELLE' AND d.tontine_id IS NULL
                                 THEN COALESCE(c.cotise, 0)
                                 + CASE WHEN t.reprise_figee_le IS NOT NULL THEN COALESCE(c.reprise, 0) ELSE 0 END
                                 - COALESCE(r.retire, 0) END                        AS soldes_epargne_membres
                  FROM dinthialma.tontines t
                           LEFT JOIN cot c ON c.tontine_id = t.id
                           LEFT JOIN tours tr ON tr.tontine_id = t.id
                           LEFT JOIN jackpots jp ON jp.tontine_id = t.id
                           LEFT JOIN retraits r ON r.tontine_id = t.id
                           LEFT JOIN distrib d ON d.tontine_id = t.id
                           LEFT JOIN journal j ON j.tontine_id = t.id
                  WHERE t.deleted_at IS NULL)
SELECT tontine_id,
       nom,
       tontine_type,
       statut,
       reprise,
       mouvements,
       solde_journal,
       solde_attendu,
       solde_journal - solde_attendu AS ecart,
       soldes_epargne_membres
FROM controle
ORDER BY ABS(solde_journal - solde_attendu) DESC, nom;

-- Résumé : nombre de tontines contrôlées et en écart (attendu : 0 en écart)
WITH journal AS (SELECT tontine_id,
                        SUM(CASE WHEN sens = 'ENTREE' THEN montant ELSE -montant END) AS solde
                 FROM dinthialma.mouvements_caisse
                 GROUP BY tontine_id)
SELECT COUNT(*)                                                             AS tontines,
       COUNT(*) FILTER (WHERE t.date_debut_reelle IS NOT NULL
           AND t.reprise_figee_le IS NULL)                                  AS reprises_ouvertes,
       COUNT(*) FILTER (WHERE COALESCE(j.solde, 0) < 0)                     AS soldes_negatifs
FROM dinthialma.tontines t
         LEFT JOIN journal j ON j.tontine_id = t.id
WHERE t.deleted_at IS NULL;

-- ─── 3. Rotatives : écarts par tour remis ──────────────────────────
--   ecart_collecte  = cotisations VALIDE du tour − montant_jackpot enregistré
--   ecart_tour      = montant_jackpot + avance − net − commission (doit valoir 0)
--   ecart_gagnants  = net − somme reçue par les gagnants (tour avec gagnants)
--   effet_caisse    = ce que le tour laisse dans la caisse (somme des trois)
--   Un tour sans gagnant désigné garde son net en caisse jusqu'à la
--   désignation : il est signalé, ce n'est pas une anomalie.
WITH collecte AS (SELECT c.cycle_id, SUM(c.montant) AS valide
                  FROM dinthialma.cotisations c
                  WHERE c.statut = 'VALIDE'
                    AND c.deleted_at IS NULL
                  GROUP BY c.cycle_id),
     gagnants AS (SELECT g.cycle_id, COUNT(*) AS nombre, SUM(g.montant_recu) AS recu
                  FROM dinthialma.cycle_gagnants g
                  WHERE g.deleted_at IS NULL
                  GROUP BY g.cycle_id),
     ecarts AS (SELECT t.id                                                            AS tontine_id,
                       t.nom,
                       cy.numero_cycle                                                 AS tour,
                       cy.date_remise,
                       cy.mode_remise,
                       COALESCE(co.valide, 0) - COALESCE(cy.montant_jackpot, 0)       AS ecart_collecte,
                       COALESCE(cy.montant_jackpot, 0) + COALESCE(cy.montant_avance, 0)
                           - COALESCE(cy.montant_net, 0)
                           - COALESCE(cy.montant_commission, 0)                       AS ecart_tour,
                       CASE
                           WHEN g.cycle_id IS NULL THEN 0
                           ELSE COALESCE(cy.montant_net, 0) - COALESCE(g.recu, 0) END AS ecart_gagnants,
                       g.cycle_id IS NULL                                              AS sans_gagnant,
                       COALESCE(cy.montant_net, 0)                                     AS net
                FROM dinthialma.cycles_tontine cy
                         JOIN dinthialma.tontines t ON t.id = cy.tontine_id
                         LEFT JOIN collecte co ON co.cycle_id = cy.id
                         LEFT JOIN gagnants g ON g.cycle_id = cy.id
                WHERE t.tontine_type = 'ROTATIVE'
                  AND t.deleted_at IS NULL
                  AND cy.statut = 'TERMINE'
                  AND cy.deleted_at IS NULL)
SELECT tontine_id,
       nom,
       tour,
       date_remise,
       mode_remise,
       ecart_collecte,
       ecart_tour,
       ecart_gagnants,
       ecart_collecte + ecart_tour + ecart_gagnants
           + CASE WHEN sans_gagnant THEN net ELSE 0 END AS effet_caisse,
       sans_gagnant
FROM ecarts
WHERE ecart_collecte <> 0
   OR ecart_tour <> 0
   OR ecart_gagnants <> 0
   OR sans_gagnant
ORDER BY nom, tour;

-- ─── 4. Idempotence : mouvement reconstitué en double (attendu : aucune ligne)
SELECT reference_type, reference_id, type, sens, COUNT(*) AS nombre
FROM dinthialma.mouvements_caisse
WHERE reconstitue = TRUE
GROUP BY reference_type, reference_id, type, sens
HAVING COUNT(*) > 1;
