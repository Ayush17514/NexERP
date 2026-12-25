-- ============================================
-- NexERP: CRM, HR & Automation (P4)
-- Migration: V10
-- - CRM & HR monetizable modules + permissions
-- - crm_leads
-- - hr_employees & hr_leave_requests
-- - api_keys, webhooks, workflow_rules
-- ============================================

-- 1. Register CRM and HR modules
INSERT INTO erp_modules (code, name, description, monthly_price, is_core, requires_module, sort_order)
VALUES
    ('CRM', 'CRM & Pipeline', 'Lead tracking, opportunity stages, and sales pipeline forecasting', 19.00, FALSE, NULL, 9),
    ('HR', 'HR & Attendance', 'Employee directory, departments, and leave request approvals', 22.00, FALSE, NULL, 10)
ON CONFLICT (code) DO NOTHING;

-- 2. Backfill permissions
INSERT INTO permissions (code, module, description)
VALUES
    ('crm.view', 'crm', 'View CRM leads and pipeline'),
    ('crm.manage', 'crm', 'Create and update CRM leads and stages'),
    ('hr.view', 'hr', 'View employee directory and leave requests'),
    ('hr.manage', 'hr', 'Create employees and approve or reject leave requests'),
    ('automation.view', 'automation', 'View workflow rules, webhooks, and API keys'),
    ('automation.manage', 'automation', 'Create, toggle, and revoke workflow rules, webhooks, and API keys')
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permissions (tenant_id, role_id, permission_id)
SELECT r.tenant_id, r.id, p.id
FROM roles r
JOIN permissions p ON p.module IN ('crm', 'hr', 'automation')
WHERE r.is_system = TRUE
  AND UPPER(r.name) IN ('OWNER', 'ADMIN')
ON CONFLICT DO NOTHING;

-- Enable CRM & HR for existing tenants
INSERT INTO tenant_modules (tenant_id, module_code, status, monthly_price_snapshot)
SELECT t.id, m.code, 'ACTIVE', m.monthly_price
FROM tenants t
JOIN erp_modules m ON m.code IN ('CRM', 'HR')
ON CONFLICT (tenant_id, module_code) DO NOTHING;

-- 3. CRM LEADS
CREATE TABLE crm_leads (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    lead_number VARCHAR(50) NOT NULL,
    title VARCHAR(160) NOT NULL,
    contact_name VARCHAR(120) NOT NULL,
    company_name VARCHAR(120),
    email VARCHAR(255),
    phone VARCHAR(50),
    stage VARCHAR(25) NOT NULL DEFAULT 'NEW'
        CHECK (stage IN ('NEW', 'CONTACTED', 'QUALIFIED', 'PROPOSAL', 'WON', 'LOST')),
    estimated_value NUMERIC(19, 2) NOT NULL DEFAULT 0.00 CHECK (estimated_value >= 0),
    source VARCHAR(60),
    notes TEXT,
    owner_user_id UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_crm_leads_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id),
    CONSTRAINT fk_crm_leads_owner FOREIGN KEY (tenant_id, owner_user_id) REFERENCES users (tenant_id, id)
);

CREATE UNIQUE INDEX uq_crm_leads_tenant_number ON crm_leads (tenant_id, LOWER(lead_number));
CREATE INDEX idx_crm_leads_tenant_stage ON crm_leads (tenant_id, stage);

-- 4. HR EMPLOYEES
CREATE TABLE hr_employees (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    employee_code VARCHAR(40) NOT NULL,
    full_name VARCHAR(140) NOT NULL,
    email VARCHAR(255),
    department VARCHAR(100) NOT NULL,
    designation VARCHAR(100) NOT NULL,
    hire_date DATE NOT NULL DEFAULT CURRENT_DATE,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'ON_LEAVE', 'EXITED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_hr_employees_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id),
    CONSTRAINT uq_hr_employees_tenant_id UNIQUE (tenant_id, id)
);

CREATE UNIQUE INDEX uq_hr_employees_tenant_code ON hr_employees (tenant_id, LOWER(employee_code));

-- 5. HR LEAVE REQUESTS
CREATE TABLE hr_leave_requests (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    employee_id UUID NOT NULL,
    leave_type VARCHAR(30) NOT NULL
        CHECK (leave_type IN ('ANNUAL', 'SICK', 'CASUAL', 'UNPAID')),
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    reason VARCHAR(255) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    reviewed_by_user_id UUID,
    reviewed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_hr_leaves_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id),
    CONSTRAINT fk_hr_leaves_employee FOREIGN KEY (tenant_id, employee_id) REFERENCES hr_employees (tenant_id, id),
    CONSTRAINT fk_hr_leaves_reviewer FOREIGN KEY (tenant_id, reviewed_by_user_id) REFERENCES users (tenant_id, id),
    CONSTRAINT chk_hr_leaves_dates CHECK (end_date >= start_date)
);

CREATE INDEX idx_hr_leaves_tenant_status ON hr_leave_requests (tenant_id, status);

-- 6. SCOPED API KEYS (SHA-256 hashed)
CREATE TABLE api_keys (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    name VARCHAR(100) NOT NULL,
    key_prefix VARCHAR(24) NOT NULL,
    key_hash VARCHAR(64) NOT NULL,
    scope VARCHAR(60) NOT NULL DEFAULT 'READ',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by_user_id UUID,
    last_used_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_api_keys_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id),
    CONSTRAINT fk_api_keys_user FOREIGN KEY (tenant_id, created_by_user_id) REFERENCES users (tenant_id, id)
);

CREATE UNIQUE INDEX uq_api_keys_hash ON api_keys (key_hash);

-- 7. OUTBOUND WEBHOOKS
CREATE TABLE webhooks (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    name VARCHAR(100) NOT NULL,
    target_url VARCHAR(500) NOT NULL,
    event_type VARCHAR(80) NOT NULL,
    secret_prefix VARCHAR(20) NOT NULL,
    secret_hash VARCHAR(64) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by_user_id UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_webhooks_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id),
    CONSTRAINT fk_webhooks_user FOREIGN KEY (tenant_id, created_by_user_id) REFERENCES users (tenant_id, id)
);

-- 8. WORKFLOW AUTOMATION RULES
CREATE TABLE workflow_rules (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    name VARCHAR(120) NOT NULL,
    trigger_event VARCHAR(80) NOT NULL,
    condition_expr VARCHAR(255),
    action_type VARCHAR(60) NOT NULL,
    action_target VARCHAR(255) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by_user_id UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_workflow_rules_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id),
    CONSTRAINT fk_workflow_rules_user FOREIGN KEY (tenant_id, created_by_user_id) REFERENCES users (tenant_id, id)
);
