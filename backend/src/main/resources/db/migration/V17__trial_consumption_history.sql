-- =====================================================================
-- NexERP Schema Migration V17 — One Free Trial Per Email (FIN-06)
-- Stores only a SHA-256 hash of the canonicalized email address so
-- repeat free-trial consumption is blocked atomically without retaining
-- extra plaintext PII across deleted tenants.
-- =====================================================================

CREATE TABLE IF NOT EXISTS trial_consumption_history (
    email_hash  VARCHAR(64) PRIMARY KEY,
    consumed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
