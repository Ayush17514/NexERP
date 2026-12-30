-- =====================================================================
-- NexERP Schema Migration V15 — Encrypted Outbound Webhook Secrets
-- Replaces public secretPrefix HMAC signing with AES-256-GCM encrypted
-- signing secrets (decrypted only during outbound dispatch).
-- =====================================================================

ALTER TABLE webhooks
    ADD COLUMN IF NOT EXISTS secret_encrypted TEXT;
