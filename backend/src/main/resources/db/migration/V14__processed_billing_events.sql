-- =====================================================================
-- NexERP Schema Migration V14 — Phase 2 Webhook Deduplication Ledger
-- Prevents replay / duplicate processing of Razorpay billing webhooks.
-- =====================================================================

CREATE TABLE IF NOT EXISTS processed_billing_events (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    provider    VARCHAR(20) NOT NULL,
    event_id    VARCHAR(120) NOT NULL,
    event_type  VARCHAR(80) NOT NULL,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_processed_billing_event UNIQUE (provider, event_id)
);

CREATE INDEX IF NOT EXISTS idx_processed_billing_events_processed_at
    ON processed_billing_events(processed_at DESC);
