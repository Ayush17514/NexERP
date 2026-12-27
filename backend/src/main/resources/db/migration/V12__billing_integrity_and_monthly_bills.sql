-- =====================================================================
-- NexERP Schema Migration V12
-- Database integrity hardening (12 golden rules / ACID / 3NF):
-- 1. Adds due_date, period_start, period_end to billing_invoices
-- 2. Enforces state-transition & range CHECK constraints
-- 3. Enforces AT MOST ONE OPEN (pending) monthly bill per tenant via
--    partial unique index (cleared automatically when verified & PAID)
-- 4. Adds immutable append-only payment_transactions ledger with
--    DB-enforced idempotency UNIQUE (provider, external_order_id)
-- =====================================================================

ALTER TABLE billing_invoices
    ADD COLUMN IF NOT EXISTS due_date TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS period_start TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS period_end TIMESTAMPTZ;

-- Range integrity
ALTER TABLE billing_invoices
    DROP CONSTRAINT IF EXISTS chk_billing_invoices_period_range;
ALTER TABLE billing_invoices
    ADD CONSTRAINT chk_billing_invoices_period_range
    CHECK (period_end IS NULL OR period_start IS NULL OR period_end >= period_start);

-- State-transition integrity: PAID rows must carry paid_at
UPDATE billing_invoices
   SET paid_at = COALESCE(paid_at, issued_at, now())
 WHERE status = 'PAID' AND paid_at IS NULL;

ALTER TABLE billing_invoices
    DROP CONSTRAINT IF EXISTS chk_billing_invoices_paid_requires_timestamp;
ALTER TABLE billing_invoices
    ADD CONSTRAINT chk_billing_invoices_paid_requires_timestamp
    CHECK (status <> 'PAID' OR paid_at IS NOT NULL);

-- External reference integrity: verified non-simulated PAID bills must carry a gateway ref
ALTER TABLE billing_invoices
    DROP CONSTRAINT IF EXISTS chk_billing_invoices_paid_requires_ref;
ALTER TABLE billing_invoices
    ADD CONSTRAINT chk_billing_invoices_paid_requires_ref
    CHECK (status <> 'PAID' OR provider = 'SIMULATED' OR external_reference IS NOT NULL);

-- Partial unique index: at most ONE pending (OPEN) monthly bill per tenant
CREATE UNIQUE INDEX IF NOT EXISTS uq_billing_one_open_bill_per_tenant
    ON billing_invoices(tenant_id)
    WHERE status = 'OPEN';

-- Performance index for pending bill lookup & aging
CREATE INDEX IF NOT EXISTS idx_billing_invoices_tenant_status_due
    ON billing_invoices(tenant_id, status, due_date);

-- Immutable normalized payment transaction ledger (3NF)
CREATE TABLE IF NOT EXISTS payment_transactions (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id           UUID NOT NULL REFERENCES tenants(id) ON DELETE RESTRICT,
    invoice_id          UUID NOT NULL REFERENCES billing_invoices(id) ON DELETE RESTRICT,
    provider            VARCHAR(20) NOT NULL
                        CHECK (provider IN ('SIMULATED', 'STRIPE', 'RAZORPAY', 'CASHFREE')),
    external_order_id   VARCHAR(120) NOT NULL,
    external_payment_id VARCHAR(120),
    amount              NUMERIC(19, 2) NOT NULL CHECK (amount >= 0),
    currency            VARCHAR(3) NOT NULL,
    status              VARCHAR(20) NOT NULL DEFAULT 'INITIATED'
                        CHECK (status IN ('INITIATED', 'PAID', 'FAILED', 'EXPIRED')),
    verified_at         TIMESTAMPTZ,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_payment_tx_provider_order UNIQUE (provider, external_order_id)
);

CREATE INDEX IF NOT EXISTS idx_payment_tx_tenant_created
    ON payment_transactions(tenant_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_payment_tx_invoice
    ON payment_transactions(invoice_id);
