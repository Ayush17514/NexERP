-- =====================================================================
-- NexERP Schema Migration V16 — Mid-Cycle Module Upgrade Invoices
-- Stores the exact immutable list of paid module codes covered by a
-- mid-cycle upgrade Razorpay order so settlement activates only what
-- was actually paid for.
-- =====================================================================

ALTER TABLE billing_invoices
    ADD COLUMN IF NOT EXISTS upgrade_modules TEXT;
