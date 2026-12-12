-- ===================================================================
-- V052 – Moyens de réception et frais sur l'épargne (B57, lot 3)
--
-- Même règle que pour le jackpot (lot 2) pour tout argent remis à un
-- membre : la répartition finale et les retraits avant la fin partent
-- par le moyen préféré du membre (sinon espèces, sinon le premier moyen
-- proposé) ; les frais Wave (1 % plafonné) sont retirés de la somme.
--
-- `distributions_evenementielles.moyen_remise`, `frais_remise`,
-- `montant_verse` ; `retraits_epargne.frais_remise`, `montant_verse`
-- (le moyen d'un retrait est déjà dans `methode_paiement`). Vides pour
-- les lignes antérieures à V052 (montant versé = montant remis).
-- `retraits_epargne.frais` reste réservé à la commission de retrait (B56).
-- Pas de DEFAULT ni de CHECK : valeurs fournies par l'application.
-- ===================================================================

ALTER TABLE dinthialma.distributions_evenementielles ADD COLUMN IF NOT EXISTS moyen_remise VARCHAR(20);
ALTER TABLE dinthialma.distributions_evenementielles ADD COLUMN IF NOT EXISTS frais_remise NUMERIC(12,2);
ALTER TABLE dinthialma.distributions_evenementielles ADD COLUMN IF NOT EXISTS montant_verse NUMERIC(12,2);

ALTER TABLE dinthialma.retraits_epargne ADD COLUMN IF NOT EXISTS frais_remise NUMERIC(12,2);
ALTER TABLE dinthialma.retraits_epargne ADD COLUMN IF NOT EXISTS montant_verse NUMERIC(12,2);
