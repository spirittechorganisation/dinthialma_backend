-- ===================================================================
-- V054 – Caisse commune de la tontine (B29, lot 1)
--
-- `mouvements_caisse` : un mouvement par entrée ou sortie d'argent,
--   écrit dans la transaction de l'opération qui le provoque, jamais
--   modifié ensuite (une correction = un mouvement inverse, `inverse_de`).
--   sens   : ENTREE | SORTIE ; montant toujours positif (francs entiers)
--   type   : COTISATION | SOLDE_DEPART | AVANCE_GESTIONNAIRE | JACKPOT |
--            COMMISSION_GESTIONNAIRE | REMBOURSEMENT_AVANCE | RETRAIT |
--            DISTRIBUTION | AJUSTEMENT
--   reference_type : COTISATION | CYCLE | GAGNANT | RETRAIT |
--            DISTRIBUTION | AJUSTEMENT ; reference_id sans FK
--   reconstitue : recréé ici à partir de l'historique (true) ou écrit
--            en direct par l'application (false)
--   Caisses AMENDES et FRAIS_PRET (B27, B28) : gelées, pas de colonne.
--
-- `tontines.visibilite_caisse` : MEMBRES | GESTIONNAIRE. Reprise :
--   GESTIONNAIRE pour toutes les tontines existantes (une nouvelle
--   tontine reçoit MEMBRES par défaut, côté application).
--
-- Reconstitution (après le marqueur ci-dessous) : recrée les mouvements
--   des tontines existantes à partir des cotisations VALIDE, des soldes
--   de départ figés, des tours remis (commission, avance), des gagnants,
--   des distributions et des retraits, en gardant leurs dates. Idempotente :
--   chaque INSERT ne crée que les mouvements absents (NOT EXISTS), une
--   relance ne crée aucun doublon. Montants enregistrés repris tels quels,
--   rien n'est recalculé ; les écarts éventuels sont listés par
--   Docs/diagnostic/controle-b29.sql.
-- Pas de DEFAULT ni de CHECK : valeurs fournies par l'application.
-- ===================================================================

CREATE TABLE IF NOT EXISTS dinthialma.mouvements_caisse
(
    id             UUID          NOT NULL,
    tontine_id     UUID          NOT NULL,
    sens           VARCHAR(10)   NOT NULL,
    type           VARCHAR(30)   NOT NULL,
    montant        NUMERIC(12, 2) NOT NULL,
    date_mouvement TIMESTAMP     NOT NULL,
    membre_id      UUID,
    reference_type VARCHAR(20)   NOT NULL,
    reference_id   UUID,
    libelle        VARCHAR(300)  NOT NULL,
    cree_par       UUID,
    inverse_de     UUID,
    reconstitue    BOOLEAN       NOT NULL,
    created_at     TIMESTAMP     NOT NULL,
    updated_at     TIMESTAMP     NOT NULL,

    CONSTRAINT pk_mouvements_caisse PRIMARY KEY (id),
    CONSTRAINT fk_mvt_caisse_tontine FOREIGN KEY (tontine_id) REFERENCES dinthialma.tontines (id),
    CONSTRAINT fk_mvt_caisse_membre FOREIGN KEY (membre_id) REFERENCES dinthialma.tontine_membres (id),
    CONSTRAINT fk_mvt_caisse_cree_par FOREIGN KEY (cree_par) REFERENCES dinthialma.users (id)
);

CREATE INDEX IF NOT EXISTS idx_mvt_caisse_tontine_date
    ON dinthialma.mouvements_caisse (tontine_id, date_mouvement DESC);
CREATE INDEX IF NOT EXISTS idx_mvt_caisse_reference
    ON dinthialma.mouvements_caisse (reference_type, reference_id);
CREATE INDEX IF NOT EXISTS idx_mvt_caisse_inverse_de
    ON dinthialma.mouvements_caisse (inverse_de);

ALTER TABLE dinthialma.tontines ADD COLUMN IF NOT EXISTS visibilite_caisse VARCHAR(20);

UPDATE dinthialma.tontines
SET visibilite_caisse = 'GESTIONNAIRE'
WHERE visibilite_caisse IS NULL;

ALTER TABLE dinthialma.tontines ALTER COLUMN visibilite_caisse SET NOT NULL;

-- >>> RECONSTITUTION B29 (idempotente, relançable telle quelle)

-- 1. COTISATION (entrée) : cotisations VALIDE hors reprise, à leur date de validation
INSERT INTO dinthialma.mouvements_caisse
    (id, tontine_id, sens, type, montant, date_mouvement, membre_id, reference_type,
     reference_id, libelle, cree_par, inverse_de, reconstitue, created_at, updated_at)
SELECT gen_random_uuid(), c.tontine_id, 'ENTREE', 'COTISATION', c.montant,
       COALESCE(c.date_validation::timestamp, c.updated_at::timestamp, c.created_at::timestamp),
       c.membre_id, 'COTISATION', c.id, 'Cotisation validée · tour ' || cy.numero_cycle,
       NULL, NULL, TRUE, LOCALTIMESTAMP, LOCALTIMESTAMP
FROM dinthialma.cotisations c
         JOIN dinthialma.cycles_tontine cy ON cy.id = c.cycle_id
WHERE c.statut = 'VALIDE'
  AND c.deleted_at IS NULL
  AND COALESCE(c.origine, '') <> 'REPRISE'
  AND c.montant > 0
  AND NOT EXISTS (SELECT 1
                  FROM dinthialma.mouvements_caisse m
                  WHERE m.reference_type = 'COTISATION'
                    AND m.reference_id = c.id
                    AND m.type = 'COTISATION');

-- 2. SOLDE_DEPART (entrée) : cotisations REPRISE des reprises figées (B41),
--    datées du versement (import) ou du début du cahier (soldes)
INSERT INTO dinthialma.mouvements_caisse
    (id, tontine_id, sens, type, montant, date_mouvement, membre_id, reference_type,
     reference_id, libelle, cree_par, inverse_de, reconstitue, created_at, updated_at)
SELECT gen_random_uuid(), c.tontine_id, 'ENTREE', 'SOLDE_DEPART', c.montant,
       COALESCE(c.date_paiement::timestamp, t.date_debut_reelle::timestamp, t.reprise_figee_le),
       c.membre_id, 'COTISATION', c.id, 'Solde de départ (cahier)',
       NULL, NULL, TRUE, LOCALTIMESTAMP, LOCALTIMESTAMP
FROM dinthialma.cotisations c
         JOIN dinthialma.tontines t ON t.id = c.tontine_id
WHERE c.statut = 'VALIDE'
  AND c.deleted_at IS NULL
  AND c.origine = 'REPRISE'
  AND t.reprise_figee_le IS NOT NULL
  AND c.montant > 0
  AND NOT EXISTS (SELECT 1
                  FROM dinthialma.mouvements_caisse m
                  WHERE m.reference_type = 'COTISATION'
                    AND m.reference_id = c.id
                    AND m.type = 'SOLDE_DEPART');

-- 3. AVANCE_GESTIONNAIRE (entrée) : avance encore due sur les tours remis (B33).
--    Seul le reste dû est connu : la part déjà remboursée n'apparaît pas
--    (ni l'avance ni son remboursement).
INSERT INTO dinthialma.mouvements_caisse
    (id, tontine_id, sens, type, montant, date_mouvement, membre_id, reference_type,
     reference_id, libelle, cree_par, inverse_de, reconstitue, created_at, updated_at)
SELECT gen_random_uuid(), cy.tontine_id, 'ENTREE', 'AVANCE_GESTIONNAIRE', cy.montant_avance,
       COALESCE(cy.date_remise::timestamp, cy.updated_at::timestamp),
       NULL, 'CYCLE', cy.id, 'Avance du gestionnaire · tour ' || cy.numero_cycle,
       NULL, NULL, TRUE, LOCALTIMESTAMP, LOCALTIMESTAMP
FROM dinthialma.cycles_tontine cy
WHERE cy.statut = 'TERMINE'
  AND cy.deleted_at IS NULL
  AND cy.montant_avance > 0
  AND NOT EXISTS (SELECT 1
                  FROM dinthialma.mouvements_caisse m
                  WHERE m.reference_type = 'CYCLE'
                    AND m.reference_id = cy.id
                    AND m.type = 'AVANCE_GESTIONNAIRE');

-- 4. COMMISSION_GESTIONNAIRE (sortie) : commission enregistrée sur chaque tour
--    remis (rotative) ou sur le dernier sous-cycle (distribution finale)
INSERT INTO dinthialma.mouvements_caisse
    (id, tontine_id, sens, type, montant, date_mouvement, membre_id, reference_type,
     reference_id, libelle, cree_par, inverse_de, reconstitue, created_at, updated_at)
SELECT gen_random_uuid(), cy.tontine_id, 'SORTIE', 'COMMISSION_GESTIONNAIRE', cy.montant_commission,
       COALESCE(cy.date_remise::timestamp, cy.updated_at::timestamp),
       NULL, 'CYCLE', cy.id,
       CASE WHEN t.tontine_type = 'EVENEMENTIELLE'
                THEN 'Commission du gestionnaire · distribution finale'
            ELSE 'Commission du gestionnaire · tour ' || cy.numero_cycle END,
       NULL, NULL, TRUE, LOCALTIMESTAMP, LOCALTIMESTAMP
FROM dinthialma.cycles_tontine cy
         JOIN dinthialma.tontines t ON t.id = cy.tontine_id
WHERE cy.statut = 'TERMINE'
  AND cy.deleted_at IS NULL
  AND cy.montant_commission > 0
  AND NOT EXISTS (SELECT 1
                  FROM dinthialma.mouvements_caisse m
                  WHERE m.reference_type = 'CYCLE'
                    AND m.reference_id = cy.id
                    AND m.type = 'COMMISSION_GESTIONNAIRE');

-- 5. JACKPOT (sortie) : montant brut reçu par chaque gagnant (compléments compris)
INSERT INTO dinthialma.mouvements_caisse
    (id, tontine_id, sens, type, montant, date_mouvement, membre_id, reference_type,
     reference_id, libelle, cree_par, inverse_de, reconstitue, created_at, updated_at)
SELECT gen_random_uuid(), cy.tontine_id, 'SORTIE', 'JACKPOT', g.montant_recu,
       g.created_at, g.membre_id, 'GAGNANT', g.id, 'Jackpot remis · tour ' || cy.numero_cycle,
       NULL, NULL, TRUE, LOCALTIMESTAMP, LOCALTIMESTAMP
FROM dinthialma.cycle_gagnants g
         JOIN dinthialma.cycles_tontine cy ON cy.id = g.cycle_id
WHERE g.deleted_at IS NULL
  AND g.montant_recu > 0
  AND NOT EXISTS (SELECT 1
                  FROM dinthialma.mouvements_caisse m
                  WHERE m.reference_type = 'GAGNANT'
                    AND m.reference_id = g.id
                    AND m.type = 'JACKPOT');

-- 6. DISTRIBUTION (sortie) : part nette de chaque membre à la répartition finale
INSERT INTO dinthialma.mouvements_caisse
    (id, tontine_id, sens, type, montant, date_mouvement, membre_id, reference_type,
     reference_id, libelle, cree_par, inverse_de, reconstitue, created_at, updated_at)
SELECT gen_random_uuid(), d.tontine_id, 'SORTIE', 'DISTRIBUTION', d.montant_net,
       d.created_at, d.membre_id, 'DISTRIBUTION', d.id, 'Part de la distribution finale',
       NULL, NULL, TRUE, LOCALTIMESTAMP, LOCALTIMESTAMP
FROM dinthialma.distributions_evenementielles d
WHERE d.deleted_at IS NULL
  AND d.montant_net > 0
  AND NOT EXISTS (SELECT 1
                  FROM dinthialma.mouvements_caisse m
                  WHERE m.reference_type = 'DISTRIBUTION'
                    AND m.reference_id = d.id
                    AND m.type = 'DISTRIBUTION');

-- 7. RETRAIT (sortie) : retraits remis, y compris ceux annulés ensuite
--    (date_remise renseignée = l'argent est sorti)
INSERT INTO dinthialma.mouvements_caisse
    (id, tontine_id, sens, type, montant, date_mouvement, membre_id, reference_type,
     reference_id, libelle, cree_par, inverse_de, reconstitue, created_at, updated_at)
SELECT gen_random_uuid(), r.tontine_id, 'SORTIE', 'RETRAIT', r.montant,
       r.date_remise, r.membre_id, 'RETRAIT', r.id,
       CASE WHEN r.nature = 'TOTAL' THEN 'Retrait d''épargne (total)'
            ELSE 'Retrait d''épargne (partiel)' END,
       NULL, NULL, TRUE, LOCALTIMESTAMP, LOCALTIMESTAMP
FROM dinthialma.retraits_epargne r
WHERE r.deleted_at IS NULL
  AND r.statut IN ('REMIS', 'ANNULE')
  AND r.date_remise IS NOT NULL
  AND r.montant > 0
  AND NOT EXISTS (SELECT 1
                  FROM dinthialma.mouvements_caisse m
                  WHERE m.reference_type = 'RETRAIT'
                    AND m.reference_id = r.id
                    AND m.type = 'RETRAIT'
                    AND m.sens = 'SORTIE');

-- 8. RETRAIT annulé après remise (entrée, mouvement inverse de la sortie)
INSERT INTO dinthialma.mouvements_caisse
    (id, tontine_id, sens, type, montant, date_mouvement, membre_id, reference_type,
     reference_id, libelle, cree_par, inverse_de, reconstitue, created_at, updated_at)
SELECT gen_random_uuid(), r.tontine_id, 'ENTREE', 'RETRAIT', s.montant,
       COALESCE(r.date_annulation, r.updated_at), r.membre_id, 'RETRAIT', r.id,
       LEFT('Retrait annulé' || COALESCE(' : ' || r.motif_annulation, ''), 300),
       NULL, s.id, TRUE, LOCALTIMESTAMP, LOCALTIMESTAMP
FROM dinthialma.retraits_epargne r
         JOIN dinthialma.mouvements_caisse s
              ON s.reference_type = 'RETRAIT' AND s.reference_id = r.id
                  AND s.type = 'RETRAIT' AND s.sens = 'SORTIE'
WHERE r.deleted_at IS NULL
  AND r.statut = 'ANNULE'
  AND r.date_remise IS NOT NULL
  AND NOT EXISTS (SELECT 1
                  FROM dinthialma.mouvements_caisse m
                  WHERE m.reference_type = 'RETRAIT'
                    AND m.reference_id = r.id
                    AND m.type = 'RETRAIT'
                    AND m.sens = 'ENTREE');

-- 9. Lien retrait → mouvement de sortie (colonne réservée par V044)
UPDATE dinthialma.retraits_epargne r
SET mouvement_id = s.id
FROM dinthialma.mouvements_caisse s
WHERE s.reference_type = 'RETRAIT'
  AND s.reference_id = r.id
  AND s.type = 'RETRAIT'
  AND s.sens = 'SORTIE'
  AND r.mouvement_id IS NULL;

-- <<< FIN RECONSTITUTION B29
