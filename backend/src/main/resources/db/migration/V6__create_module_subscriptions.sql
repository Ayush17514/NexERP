-- ============================================
-- NexERP: Modular App Catalog & Subscriptions
-- Migration: V6
-- ============================================

-- 1. GLOBAL ERP MODULE CATALOG
CREATE TABLE erp_modules (
    code VARCHAR(40) PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(255) NOT NULL,
    monthly_price NUMERIC(10, 2) NOT NULL DEFAULT 0
        CHECK (monthly_price >= 0),
    is_core BOOLEAN NOT NULL DEFAULT FALSE,
    requires_module VARCHAR(40),
    sort_order INT NOT NULL DEFAULT 0,

    CONSTRAINT fk_erp_modules_requires
        FOREIGN KEY (requires_module) REFERENCES erp_modules(code)
);

-- Seed available NexERP modules (AWS-style pay-per-module pricing)
INSERT INTO erp_modules (code, name, description, monthly_price, is_core, requires_module, sort_order)
VALUES
    ('PLATFORM',    'Platform Core',       'Multi-tenant workspace, auth, users, and role-based access control', 0.00,  TRUE,  NULL,        1),
    ('INVENTORY',   'Inventory',           'Products, categories, stock balances, movements, and low-stock alerts', 19.00, FALSE, NULL,        2),
    ('WAREHOUSES',  'Multi-Warehouse',     'Multiple hubs, location tracking, and inter-warehouse stock transfers', 15.00, FALSE, 'INVENTORY', 3),
    ('PROCUREMENT', 'Procurement & GRN',   'Suppliers, purchase orders, approvals, and goods receipt into stock', 24.00, FALSE, 'INVENTORY', 4),
    ('SALES',       'Sales & Orders',      'Customers, sales orders, manager approvals, and stock reservation', 24.00, FALSE, 'INVENTORY', 5),
    ('INVOICING',   'Invoicing & Billing', 'Sequential invoices, tax/discounts, partial payments, PDF export', 19.00, FALSE, 'SALES',     6),
    ('AUDIT',       'Audit & Compliance',  'Immutable per-tenant audit trail with IP and action filtering', 12.00, FALSE, NULL,        7)
ON CONFLICT (code) DO NOTHING;

-- 2. TENANT MODULE SUBSCRIPTIONS
CREATE TABLE tenant_modules (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    module_code VARCHAR(40) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'DISABLED')),
    monthly_price_snapshot NUMERIC(10, 2) NOT NULL DEFAULT 0,
    enabled_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    disabled_at TIMESTAMPTZ,

    CONSTRAINT fk_tenant_modules_tenant
        FOREIGN KEY (tenant_id) REFERENCES tenants(id),

    CONSTRAINT fk_tenant_modules_module
        FOREIGN KEY (module_code) REFERENCES erp_modules(code),

    CONSTRAINT uq_tenant_modules_tenant_code
        UNIQUE (tenant_id, module_code)
);

CREATE INDEX idx_tenant_modules_tenant
    ON tenant_modules (tenant_id, status);

-- Backfill all existing tenants with all currently built modules so existing access continues uninterrupted
INSERT INTO tenant_modules (tenant_id, module_code, status, monthly_price_snapshot)
SELECT t.id, m.code, 'ACTIVE', m.monthly_price
FROM tenants t
CROSS JOIN erp_modules m
ON CONFLICT (tenant_id, module_code) DO NOTHING;
