-- ============================================
-- NexERP: Real SaaS Monetization & Auth Tokens (P3)
-- Migration: V9
-- - tenant_subscriptions (Stripe/Razorpay ready)
-- - billing_invoices (SaaS subscription invoice history)
-- - auth_action_tokens (SHA-256 hashed single-use reset/verify tokens)
-- - users.email_verified flag
-- ============================================

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS email_verified BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE tenant_subscriptions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    billing_cycle VARCHAR(20) NOT NULL DEFAULT 'MONTHLY'
        CHECK (billing_cycle IN ('MONTHLY', 'ANNUAL')),
    provider VARCHAR(20) NOT NULL DEFAULT 'SIMULATED'
        CHECK (provider IN ('SIMULATED', 'STRIPE', 'RAZORPAY')),
    status VARCHAR(20) NOT NULL DEFAULT 'TRIALING'
        CHECK (status IN ('TRIALING', 'ACTIVE', 'PAST_DUE', 'CANCELED')),
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    monthly_total NUMERIC(19, 2) NOT NULL DEFAULT 0.00 CHECK (monthly_total >= 0),
    external_customer_id VARCHAR(120),
    external_subscription_id VARCHAR(120),
    trial_ends_at TIMESTAMPTZ,
    current_period_end TIMESTAMPTZ,
    canceled_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_tenant_subscriptions_tenant
        FOREIGN KEY (tenant_id) REFERENCES tenants(id),

    CONSTRAINT uq_tenant_subscriptions_tenant
        UNIQUE (tenant_id)
);

-- Seed 14-day trial subscription rows for existing tenants
INSERT INTO tenant_subscriptions (tenant_id, billing_cycle, provider, status, currency, monthly_total, trial_ends_at, current_period_end)
SELECT
    t.id,
    'MONTHLY',
    'SIMULATED',
    'TRIALING',
    t.currency,
    COALESCE((
        SELECT SUM(tm.monthly_price_snapshot)
        FROM tenant_modules tm
        WHERE tm.tenant_id = t.id AND tm.status = 'ACTIVE'
    ), 0.00),
    CURRENT_TIMESTAMP + INTERVAL '14 days',
    CURRENT_TIMESTAMP + INTERVAL '14 days'
FROM tenants t
ON CONFLICT (tenant_id) DO NOTHING;

CREATE TABLE billing_invoices (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    invoice_number VARCHAR(50) NOT NULL,
    description VARCHAR(255) NOT NULL,
    billing_cycle VARCHAR(20) NOT NULL
        CHECK (billing_cycle IN ('MONTHLY', 'ANNUAL')),
    provider VARCHAR(20) NOT NULL
        CHECK (provider IN ('SIMULATED', 'STRIPE', 'RAZORPAY')),
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    amount NUMERIC(19, 2) NOT NULL CHECK (amount >= 0),
    status VARCHAR(20) NOT NULL DEFAULT 'PAID'
        CHECK (status IN ('OPEN', 'PAID', 'VOID')),
    external_reference VARCHAR(120),
    issued_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    paid_at TIMESTAMPTZ,

    CONSTRAINT fk_billing_invoices_tenant
        FOREIGN KEY (tenant_id) REFERENCES tenants(id)
);

CREATE UNIQUE INDEX uq_billing_invoices_tenant_number
    ON billing_invoices (tenant_id, LOWER(invoice_number));

CREATE TABLE auth_action_tokens (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    user_id UUID NOT NULL,
    token_type VARCHAR(30) NOT NULL
        CHECK (token_type IN ('EMAIL_VERIFY', 'PASSWORD_RESET')),
    token_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_auth_action_tokens_tenant
        FOREIGN KEY (tenant_id) REFERENCES tenants(id),

    CONSTRAINT fk_auth_action_tokens_user
        FOREIGN KEY (tenant_id, user_id)
        REFERENCES users (tenant_id, id)
);

CREATE UNIQUE INDEX uq_auth_action_tokens_hash
    ON auth_action_tokens (token_hash);

CREATE INDEX idx_auth_action_tokens_user_type
    ON auth_action_tokens (tenant_id, user_id, token_type);
