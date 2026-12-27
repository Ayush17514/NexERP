-- =====================================================================
-- NexERP Schema Migration V11
-- Adds CASHFREE as a supported billing provider for tenant_subscriptions
-- and billing_invoices.
-- =====================================================================

ALTER TABLE tenant_subscriptions
    DROP CONSTRAINT IF EXISTS tenant_subscriptions_provider_check;

ALTER TABLE tenant_subscriptions
    ADD CONSTRAINT tenant_subscriptions_provider_check
    CHECK (provider IN ('SIMULATED', 'STRIPE', 'RAZORPAY', 'CASHFREE'));

ALTER TABLE billing_invoices
    DROP CONSTRAINT IF EXISTS billing_invoices_provider_check;

ALTER TABLE billing_invoices
    ADD CONSTRAINT billing_invoices_provider_check
    CHECK (provider IN ('SIMULATED', 'STRIPE', 'RAZORPAY', 'CASHFREE'));
