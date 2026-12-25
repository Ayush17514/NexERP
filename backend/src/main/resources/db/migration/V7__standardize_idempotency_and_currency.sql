-- ============================================
-- NexERP: Standardization (P1)
-- Migration: V7
-- - Tenant-scoped idempotency_keys table for safe retries
-- ============================================

CREATE TABLE idempotency_keys (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    key_value VARCHAR(128) NOT NULL,
    endpoint VARCHAR(150) NOT NULL,
    response_status INT NOT NULL,
    resource_id VARCHAR(100),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_idempotency_keys_tenant
        FOREIGN KEY (tenant_id) REFERENCES tenants(id),

    CONSTRAINT uq_idempotency_tenant_key
        UNIQUE (tenant_id, key_value)
);

CREATE INDEX idx_idempotency_keys_created
    ON idempotency_keys (created_at);
