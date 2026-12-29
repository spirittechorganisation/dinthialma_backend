-- ===================================================================
-- V055 – SMS Orange : quotas quotidiens et file des SMS de nuit
--
-- `sms_quotas` : compteur de SMS par jour (heure de Dakar) et par clé,
--   réservé AVANT l'envoi par un INSERT … ON CONFLICT atomique (plusieurs
--   instances du backend) :
--     cle = 'GLOBAL'          plafond quotidien global (SMS_PLAFOND_QUOTIDIEN)
--     cle = 'N:<sha-256>'     3 SMS par numéro et par jour (conditions
--                             d'Orange) ; empreinte du numéro, jamais le
--                             numéro en clair
--   Purge chaque nuit des jours antérieurs à la veille.
--
-- `sms_differes` : SMS non urgents demandés entre 22 h et 6 h (heures
--   calmes d'Orange) ; envoyés à partir de `envoyer_apres` (6 h) puis
--   supprimés physiquement (l'issue est dans `envois_messages`). Numéro et
--   texte conservés quelques heures seulement ; jamais de code OTP (les OTP
--   ne sont jamais différés).
-- Pas de DEFAULT ni de CHECK : valeurs fournies par l'application.
-- ===================================================================

CREATE TABLE IF NOT EXISTS dinthialma.sms_quotas
(
    id         UUID        NOT NULL,
    jour       DATE        NOT NULL,
    cle        VARCHAR(80) NOT NULL,
    nombre     INTEGER     NOT NULL,
    created_at TIMESTAMP   NOT NULL,
    updated_at TIMESTAMP   NOT NULL,

    CONSTRAINT pk_sms_quotas PRIMARY KEY (id)
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_sms_quotas_jour_cle
    ON dinthialma.sms_quotas (jour, cle);

CREATE TABLE IF NOT EXISTS dinthialma.sms_differes
(
    id            UUID         NOT NULL,
    telephone     VARCHAR(20)  NOT NULL,
    type          VARCHAR(40)  NOT NULL,
    texte         VARCHAR(400) NOT NULL,
    envoyer_apres TIMESTAMP    NOT NULL,
    created_at    TIMESTAMP    NOT NULL,
    updated_at    TIMESTAMP    NOT NULL,

    CONSTRAINT pk_sms_differes PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_sms_differes_envoyer_apres
    ON dinthialma.sms_differes (envoyer_apres);
