-- ============================================
-- NexERP: ERP Enhancements (Categories 1-3)
-- Migration: V5
-- - Document sequences (gapless per-tenant IDs)
-- - Tenant currency, tax & discount columns
-- - Account lockout & refresh tokens
-- - Procurement (suppliers, POs, PO items)
-- ============================================

-- 1. TENANTS: default currency
ALTER TABLE tenants
    ADD COLUMN IF NOT EXISTS currency VARCHAR(3) NOT NULL DEFAULT 'USD';

-- 2. USERS: account lockout tracking
ALTER TABLE users
    ADD COLUMN IF NOT EXISTS failed_login_attempts INT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS locked_at TIMESTAMPTZ;

-- 3. REFRESH TOKENS (hashed tokens, rotation & revocation)
CREATE TABLE refresh_tokens (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    user_id UUID NOT NULL,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_refresh_tokens_user
        FOREIGN KEY (tenant_id, user_id)
        REFERENCES users (tenant_id, id)
);

CREATE INDEX idx_refresh_tokens_tenant_user
    ON refresh_tokens (tenant_id, user_id);

-- 4. DOCUMENT SEQUENCES (gapless per-tenant numbering)
CREATE TABLE document_sequences (
    tenant_id UUID NOT NULL,
    doc_type VARCHAR(30) NOT NULL,
    year INT NOT NULL,
    next_number BIGINT NOT NULL DEFAULT 1,
    PRIMARY KEY (tenant_id, doc_type, year),

    CONSTRAINT fk_document_sequences_tenant
        FOREIGN KEY (tenant_id) REFERENCES tenants(id)
);

-- 5. TAX & DISCOUNT on SALES ORDERS, ITEMS, and INVOICES
ALTER TABLE sales_orders
    ADD COLUMN IF NOT EXISTS subtotal_amount NUMERIC(19, 4) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS discount_amount NUMERIC(19, 4) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS tax_rate NUMERIC(5, 2) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS tax_amount NUMERIC(19, 4) NOT NULL DEFAULT 0;

UPDATE sales_orders SET subtotal_amount = total_amount WHERE subtotal_amount = 0 AND total_amount > 0;

ALTER TABLE sales_order_items
    ADD COLUMN IF NOT EXISTS discount_amount NUMERIC(19, 4) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS tax_rate NUMERIC(5, 2) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS tax_amount NUMERIC(19, 4) NOT NULL DEFAULT 0;

ALTER TABLE invoices
    ADD COLUMN IF NOT EXISTS subtotal_amount NUMERIC(19, 4) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS discount_amount NUMERIC(19, 4) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS tax_rate NUMERIC(5, 2) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS tax_amount NUMERIC(19, 4) NOT NULL DEFAULT 0;

UPDATE invoices SET subtotal_amount = total_amount WHERE subtotal_amount = 0 AND total_amount > 0;

-- 6. SUPPLIERS (Procurement)
CREATE TABLE suppliers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(150) NOT NULL,
    email VARCHAR(255),
    phone VARCHAR(50),
    address VARCHAR(255),
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'INACTIVE')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_suppliers_tenant
        FOREIGN KEY (tenant_id) REFERENCES tenants(id),

    CONSTRAINT uq_suppliers_tenant_id
        UNIQUE (tenant_id, id)
);

CREATE UNIQUE INDEX uq_suppliers_tenant_code
    ON suppliers (tenant_id, LOWER(code));

-- 7. PURCHASE ORDERS
CREATE TABLE purchase_orders (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    po_number VARCHAR(50) NOT NULL,
    supplier_id UUID NOT NULL,
    warehouse_id UUID NOT NULL,
    status VARCHAR(25) NOT NULL DEFAULT 'DRAFT'
        CHECK (status IN ('DRAFT', 'APPROVED', 'RECEIVED', 'CANCELLED')),
    total_amount NUMERIC(19, 4) NOT NULL DEFAULT 0
        CHECK (total_amount >= 0),
    notes VARCHAR(500),
    created_by_user_id UUID,
    approved_by_user_id UUID,
    received_by_user_id UUID,
    approved_at TIMESTAMPTZ,
    received_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_purchase_orders_tenant
        FOREIGN KEY (tenant_id) REFERENCES tenants(id),

    CONSTRAINT fk_purchase_orders_supplier
        FOREIGN KEY (tenant_id, supplier_id)
        REFERENCES suppliers (tenant_id, id),

    CONSTRAINT fk_purchase_orders_warehouse
        FOREIGN KEY (tenant_id, warehouse_id)
        REFERENCES warehouses (tenant_id, id),

    CONSTRAINT fk_purchase_orders_created_by
        FOREIGN KEY (tenant_id, created_by_user_id)
        REFERENCES users (tenant_id, id),

    CONSTRAINT fk_purchase_orders_approved_by
        FOREIGN KEY (tenant_id, approved_by_user_id)
        REFERENCES users (tenant_id, id),

    CONSTRAINT fk_purchase_orders_received_by
        FOREIGN KEY (tenant_id, received_by_user_id)
        REFERENCES users (tenant_id, id),

    CONSTRAINT uq_purchase_orders_tenant_id
        UNIQUE (tenant_id, id)
);

CREATE UNIQUE INDEX uq_purchase_orders_tenant_number
    ON purchase_orders (tenant_id, LOWER(po_number));

-- 8. PURCHASE ORDER ITEMS
CREATE TABLE purchase_order_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    purchase_order_id UUID NOT NULL,
    product_id UUID NOT NULL,
    quantity NUMERIC(19, 4) NOT NULL
        CHECK (quantity > 0),
    unit_cost NUMERIC(19, 4) NOT NULL
        CHECK (unit_cost >= 0),
    line_total NUMERIC(19, 4) NOT NULL
        CHECK (line_total >= 0),

    CONSTRAINT fk_purchase_order_items_order
        FOREIGN KEY (tenant_id, purchase_order_id)
        REFERENCES purchase_orders (tenant_id, id),

    CONSTRAINT fk_purchase_order_items_product
        FOREIGN KEY (tenant_id, product_id)
        REFERENCES products (tenant_id, id)
);

-- 9. PROCUREMENT PERMISSIONS
INSERT INTO permissions (code, module, description)
VALUES
    ('procurement.view', 'procurement', 'View suppliers and purchase orders'),
    ('procurement.create', 'procurement', 'Create suppliers and purchase orders'),
    ('procurement.update', 'procurement', 'Update suppliers and purchase orders'),
    ('procurement.approve', 'procurement', 'Approve purchase orders'),
    ('procurement.receive', 'procurement', 'Receive purchase orders into inventory'),
    ('procurement.cancel', 'procurement', 'Cancel purchase orders')
ON CONFLICT (code) DO NOTHING;

-- Backfill procurement permissions for existing OWNER and ADMIN roles
INSERT INTO role_permissions (tenant_id, role_id, permission_id)
SELECT r.tenant_id, r.id, p.id
FROM roles r
JOIN permissions p ON p.module = 'procurement'
WHERE r.is_system = TRUE
  AND UPPER(r.name) IN ('OWNER', 'ADMIN')
ON CONFLICT DO NOTHING;
