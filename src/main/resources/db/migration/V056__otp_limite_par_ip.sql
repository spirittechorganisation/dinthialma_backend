-- ===================================================================
-- V056 – Limite des envois d'OTP par adresse IP (anti-pompage de SMS)
--
-- `envois_otp.ip_empreinte` : empreinte HMAC-SHA-256 de l'adresse IP du
--   demandeur (jamais l'adresse en clair) ; vide pour les lignes
--   antérieures et hors requête HTTP. Compte les demandes d'une même
--   adresse sur l'heure et sur 24 h, tous numéros et motifs confondus.
-- ===================================================================

ALTER TABLE dinthialma.envois_otp ADD COLUMN IF NOT EXISTS ip_empreinte VARCHAR(64);

CREATE INDEX IF NOT EXISTS idx_envois_otp_ip_date
    ON dinthialma.envois_otp (ip_empreinte, created_at);
