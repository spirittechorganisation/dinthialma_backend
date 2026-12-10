-- ===================================================================
-- V051 – Moyens de réception du jackpot (B57, lot 2)
--
-- Le gestionnaire envoie le jackpot directement au membre, par un moyen
-- qu'il propose (CASH, WAVE, ORANGE_MONEY). Chaque membre choisit son
-- moyen préféré, appliqué à la remise ; les frais de l'opérateur sont à
-- la charge de celui qui reçoit (Wave : 1 % plafonné, retiré du jackpot).
--
-- `tontines.moyens_remise` : moyens proposés. Reprise : les trois.
-- `tontine_membres.moyen_remise_prefere` : choix du membre (vide = espèces
--   si proposées, sinon le premier moyen proposé).
-- `cycle_gagnants.moyen_remise`, `frais_remise`, `montant_verse` : moyen
--   retenu, frais retirés et somme versée ; vides pour les remises
--   antérieures à V051 (montant versé = montant reçu).
-- Pas de DEFAULT ni de CHECK : valeurs fournies par l'application.
-- ===================================================================

ALTER TABLE dinthialma.tontines ADD COLUMN IF NOT EXISTS moyens_remise VARCHAR(100);
UPDATE dinthialma.tontines SET moyens_remise = 'CASH,WAVE,ORANGE_MONEY' WHERE moyens_remise IS NULL;
ALTER TABLE dinthialma.tontines ALTER COLUMN moyens_remise SET NOT NULL;

ALTER TABLE dinthialma.tontine_membres ADD COLUMN IF NOT EXISTS moyen_remise_prefere VARCHAR(20);

ALTER TABLE dinthialma.cycle_gagnants ADD COLUMN IF NOT EXISTS moyen_remise VARCHAR(20);
ALTER TABLE dinthialma.cycle_gagnants ADD COLUMN IF NOT EXISTS frais_remise NUMERIC(12,2);
ALTER TABLE dinthialma.cycle_gagnants ADD COLUMN IF NOT EXISTS montant_verse NUMERIC(12,2);
