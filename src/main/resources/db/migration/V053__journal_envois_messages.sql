-- ===================================================================
-- V053 – Journal des envois WhatsApp / SMS et essais des rappels (B59, R6–R7)
--
-- `envois_messages` : une ligne par essai d'envoi, écrite après l'appel
--   au fournisseur. Jamais le texte (il peut porter un code OTP) ni le
--   numéro : l'utilisateur est retrouvé par son numéro au moment de
--   l'envoi (user_id vide si le numéro n'est pas en base).
--   canal  : WHATSAPP | SMS
--   famille : OTP | INVITATION | JACKPOT | COTISATION | RAPPEL (vide
--             pour un message libre)
--   statut : ENVOYE | ECHEC | IGNORE | SIMULE
--   erreur : type d'exception ou motif court (200 caractères au plus)
--   Purge automatique au-delà de 90 jours (suppression physique : c'est
--   un journal technique, pas une donnée métier).
--
-- `rappels_envoyes.statut` (EN_COURS | ENVOYE | ECHEC) et `tentatives` :
--   un rappel WhatsApp en échec est retenté au passage suivant, 3 essais
--   au plus. Reprise : lignes existantes ENVOYE, 1 essai.
-- Pas de DEFAULT ni de CHECK : valeurs fournies par l'application.
-- ===================================================================

CREATE TABLE IF NOT EXISTS dinthialma.envois_messages
(
    id         UUID         NOT NULL,
    canal      VARCHAR(20)  NOT NULL,
    famille    VARCHAR(20),
    type       VARCHAR(40)  NOT NULL,
    user_id    UUID,
    tontine_id UUID,
    statut     VARCHAR(20)  NOT NULL,
    erreur     VARCHAR(200),
    duree_ms   BIGINT       NOT NULL,
    created_at TIMESTAMP    NOT NULL,
    updated_at TIMESTAMP    NOT NULL,

    CONSTRAINT pk_envois_messages PRIMARY KEY (id),
    CONSTRAINT fk_envoi_user FOREIGN KEY (user_id) REFERENCES dinthialma.users (id)
);

CREATE INDEX IF NOT EXISTS idx_envois_messages_created_at
    ON dinthialma.envois_messages (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_envois_messages_statut_created_at
    ON dinthialma.envois_messages (statut, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_envois_messages_user
    ON dinthialma.envois_messages (user_id);

ALTER TABLE dinthialma.rappels_envoyes ADD COLUMN IF NOT EXISTS statut VARCHAR(20);
ALTER TABLE dinthialma.rappels_envoyes ADD COLUMN IF NOT EXISTS tentatives INTEGER;

UPDATE dinthialma.rappels_envoyes
SET statut = 'ENVOYE', tentatives = 1
WHERE statut IS NULL;

ALTER TABLE dinthialma.rappels_envoyes ALTER COLUMN statut SET NOT NULL;
ALTER TABLE dinthialma.rappels_envoyes ALTER COLUMN tentatives SET NOT NULL;
