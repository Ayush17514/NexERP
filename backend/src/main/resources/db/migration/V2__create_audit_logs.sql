-- ============================================
-- NexERP: Platform Core - Audit Logs
-- Migration: V2
-- ============================================

CREATE TABLE audit_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    actor_user_id UUID,
    action VARCHAR(100) NOT NULL,
    resource_type VARCHAR(100) NOT NULL,
    resource_id VARCHAR(100),
    details TEXT,
    ip_address VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_audit_logs_tenant
        FOREIGN KEY (tenant_id) REFERENCES tenants(id),

    CONSTRAINT fk_audit_logs_actor_user
        FOREIGN KEY (tenant_id, actor_user_id)
        REFERENCES users (tenant_id, id)
);

CREATE INDEX idx_audit_logs_tenant_created_at
    ON audit_logs (tenant_id, created_at DESC);

CREATE INDEX idx_audit_logs_tenant_actor
    ON audit_logs (tenant_id, actor_user_id);

CREATE INDEX idx_audit_logs_tenant_resource
    ON audit_logs (tenant_id, resource_type, resource_id);

-- Add audit log viewing permission
INSERT INTO permissions (code, module, description)
VALUES
    ('audit.view', 'audit', 'View organization audit logs')
ON CONFLICT (code) DO NOTHING;
