-- ===================================================================
-- V050 – Moyens de paiement des cotisations (B57, lot 1)
--
-- Dinthialma ne fait pas transiter l'argent : le membre envoie sa
-- cotisation directement au gestionnaire, par un moyen que celui-ci
-- accepte (CASH, WAVE, ORANGE_MONEY), sur son numéro de réception.
--
-- `tontines.moyens_paiement` : moyens acceptés, texte « CASH,WAVE ».
--   Reprise : CASH pour les tontines existantes (comportement actuel :
--   le front n'ouvre que les espèces). Une nouvelle tontine accepte les
--   trois moyens par défaut (valeur Java).
-- `tontines.numero_wave`, `numero_orange_money` : numéros de réception
--   du gestionnaire ; vides = téléphone de son compte.
-- `frais_moyens_paiement` : référentiel des frais des opérateurs,
--   modifiable par le SUPER_ADMIN (taux en %, plafond en F).
-- Pas de DEFAULT ni de CHECK : valeurs fournies par l'application.
-- ===================================================================

ALTER TABLE dinthialma.tontines ADD COLUMN IF NOT EXISTS moyens_paiement VARCHAR(100);
UPDATE dinthialma.tontines SET moyens_paiement = 'CASH' WHERE moyens_paiement IS NULL;
ALTER TABLE dinthialma.tontines ALTER COLUMN moyens_paiement SET NOT NULL;

ALTER TABLE dinthialma.tontines ADD COLUMN IF NOT EXISTS numero_wave VARCHAR(20);
ALTER TABLE dinthialma.tontines ADD COLUMN IF NOT EXISTS numero_orange_money VARCHAR(20);

CREATE TABLE IF NOT EXISTS dinthialma.frais_moyens_paiement
(
    id         UUID          NOT NULL,
    moyen      VARCHAR(20)   NOT NULL,
    operation  VARCHAR(20)   NOT NULL,
    taux       NUMERIC(5,2)  NOT NULL,
    plafond    NUMERIC(12,2),
    paye_par   VARCHAR(20)   NOT NULL,
    created_at TIMESTAMP     NOT NULL,
    updated_at TIMESTAMP     NOT NULL,
    deleted_at TIMESTAMP,

    CONSTRAINT pk_frais_moyens_paiement PRIMARY KEY (id)
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_frais_moyen_operation
    ON dinthialma.frais_moyens_paiement (moyen, operation)
    WHERE deleted_at IS NULL;

-- Tarifs connus au 2026-12-08 : Wave transfert 1 % plafonné à 5 000 F (payé par celui qui
-- envoie) ; Orange Money transfert gratuit, retrait 0,8 % (payé par celui qui retire).
INSERT INTO dinthialma.frais_moyens_paiement (id, moyen, operation, taux, plafond, paye_par, created_at, updated_at)
SELECT '52c859aa-bb37-4ca6-9929-59a81da58cb6', 'WAVE', 'TRANSFERT', 1.00, 5000, 'CELUI_QUI_ENVOIE', NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM dinthialma.frais_moyens_paiement WHERE moyen = 'WAVE' AND operation = 'TRANSFERT');

INSERT INTO dinthialma.frais_moyens_paiement (id, moyen, operation, taux, plafond, paye_par, created_at, updated_at)
SELECT '7200b33c-a61c-43c3-90ed-80214c27c905', 'ORANGE_MONEY', 'TRANSFERT', 0.00, NULL, 'PERSONNE', NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM dinthialma.frais_moyens_paiement WHERE moyen = 'ORANGE_MONEY' AND operation = 'TRANSFERT');

INSERT INTO dinthialma.frais_moyens_paiement (id, moyen, operation, taux, plafond, paye_par, created_at, updated_at)
SELECT 'c818a74a-e155-4e88-bbe8-0d49f1cbe28a', 'ORANGE_MONEY', 'RETRAIT', 0.80, NULL, 'CELUI_QUI_RETIRE', NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM dinthialma.frais_moyens_paiement WHERE moyen = 'ORANGE_MONEY' AND operation = 'RETRAIT');
