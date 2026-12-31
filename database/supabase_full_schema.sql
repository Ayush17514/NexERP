-- NexERP Complete PostgreSQL Schema for Supabase (V1-V10)
-- NOTE: If you let Spring Boot Flyway run automatically on startup, do NOT run this file manually.
-- If you DO run this manually in Supabase SQL Editor, set spring.flyway.baseline-on-migrate=true or disable Flyway.

CREATE EXTENSION IF NOT EXISTS pgcrypto;


-- ============================================
-- SOURCE: V1__create_platform_core.sql
-- ============================================


-- ============================================
-- NexERP: Platform Core
-- Migration: V1
-- ============================================

-- 1. TENANTS
CREATE TABLE tenants (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(150) NOT NULL,
    slug VARCHAR(100) NOT NULL UNIQUE,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'SUSPENDED', 'CLOSED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_tenants_id_id UNIQUE (id)
);


-- 2. USERS
CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100),
    email VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'INACTIVE', 'LOCKED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_users_tenant
        FOREIGN KEY (tenant_id) REFERENCES tenants(id),

    CONSTRAINT uq_users_tenant_id
        UNIQUE (tenant_id, id)
);

CREATE UNIQUE INDEX uq_users_tenant_email
    ON users (tenant_id, LOWER(email));


-- 3. ROLES
CREATE TABLE roles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(255),
    is_system BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_roles_tenant
        FOREIGN KEY (tenant_id) REFERENCES tenants(id),

    CONSTRAINT uq_roles_tenant_id
        UNIQUE (tenant_id, id)
);

CREATE UNIQUE INDEX uq_roles_tenant_name
    ON roles (tenant_id, LOWER(name));


-- 4. PERMISSIONS
CREATE TABLE permissions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code VARCHAR(100) NOT NULL UNIQUE,
    module VARCHAR(50) NOT NULL,
    description VARCHAR(255),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);


-- 5. USER_ROLES
CREATE TABLE user_roles (
    tenant_id UUID NOT NULL,
    user_id UUID NOT NULL,
    role_id UUID NOT NULL,
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (tenant_id, user_id, role_id),

    CONSTRAINT fk_user_roles_user
        FOREIGN KEY (tenant_id, user_id)
        REFERENCES users (tenant_id, id),

    CONSTRAINT fk_user_roles_role
        FOREIGN KEY (tenant_id, role_id)
        REFERENCES roles (tenant_id, id)
);

CREATE INDEX idx_user_roles_role
    ON user_roles (tenant_id, role_id);


-- 6. ROLE_PERMISSIONS
CREATE TABLE role_permissions (
    tenant_id UUID NOT NULL,
    role_id UUID NOT NULL,
    permission_id UUID NOT NULL,
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (tenant_id, role_id, permission_id),

    CONSTRAINT fk_role_permissions_role
        FOREIGN KEY (tenant_id, role_id)
        REFERENCES roles (tenant_id, id),

    CONSTRAINT fk_role_permissions_permission
        FOREIGN KEY (permission_id)
        REFERENCES permissions (id)
);

CREATE INDEX idx_role_permissions_permission
    ON role_permissions (permission_id);


-- ============================================
-- INITIAL PERMISSION CATALOG
-- ============================================

INSERT INTO permissions (code, module, description)
VALUES
    ('users.view', 'users', 'View organization users'),
    ('users.create', 'users', 'Create organization users'),
    ('users.update', 'users', 'Update organization users'),
    ('users.delete', 'users', 'Deactivate or remove users'),

    ('roles.view', 'roles', 'View roles'),
    ('roles.create', 'roles', 'Create custom roles'),
    ('roles.update', 'roles', 'Update custom roles'),
    ('roles.delete', 'roles', 'Delete custom roles'),
    ('roles.assign', 'roles', 'Assign roles to users'),

    ('inventory.view', 'inventory', 'View inventory'),
    ('inventory.create', 'inventory', 'Create inventory records'),
    ('inventory.update', 'inventory', 'Update inventory records'),
    ('inventory.delete', 'inventory', 'Delete inventory records'),

    ('warehouses.view', 'warehouses', 'View warehouses'),
    ('warehouses.create', 'warehouses', 'Create warehouses'),
    ('warehouses.update', 'warehouses', 'Update warehouses'),
    ('warehouses.delete', 'warehouses', 'Delete warehouses'),

    ('sales.view', 'sales', 'View sales orders'),
    ('sales.create', 'sales', 'Create sales orders'),
    ('sales.update', 'sales', 'Update sales orders'),
    ('sales.cancel', 'sales', 'Cancel sales orders'),
    ('sales.approve', 'sales', 'Approve sales orders'),

    ('invoices.view', 'invoices', 'View invoices'),
    ('invoices.create', 'invoices', 'Create invoices'),
    ('invoices.void', 'invoices', 'Void invoices')
ON CONFLICT (code) DO NOTHING;


-- ============================================
-- SOURCE: V2__create_audit_logs.sql
-- ============================================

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


-- ============================================
-- SOURCE: V3__create_inventory_core.sql
-- ============================================

-- ============================================
-- NexERP: Inventory Management
-- Migration: V3
-- ============================================

-- 1. PRODUCT CATEGORIES
CREATE TABLE product_categories (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    name VARCHAR(120) NOT NULL,
    description VARCHAR(255),
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'INACTIVE')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_product_categories_tenant
        FOREIGN KEY (tenant_id) REFERENCES tenants(id),

    CONSTRAINT uq_product_categories_tenant_id
        UNIQUE (tenant_id, id)
);

CREATE UNIQUE INDEX uq_product_categories_tenant_name
    ON product_categories (tenant_id, LOWER(name));


-- 2. PRODUCTS
CREATE TABLE products (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    category_id UUID,
    sku VARCHAR(64) NOT NULL,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    unit_of_measure VARCHAR(32) NOT NULL DEFAULT 'UNIT',
    unit_price NUMERIC(19, 4) NOT NULL DEFAULT 0
        CHECK (unit_price >= 0),
    reorder_level NUMERIC(19, 4) NOT NULL DEFAULT 0
        CHECK (reorder_level >= 0),
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'INACTIVE')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_products_tenant
        FOREIGN KEY (tenant_id) REFERENCES tenants(id),

    CONSTRAINT fk_products_category
        FOREIGN KEY (tenant_id, category_id)
        REFERENCES product_categories (tenant_id, id),

    CONSTRAINT uq_products_tenant_id
        UNIQUE (tenant_id, id)
);

CREATE UNIQUE INDEX uq_products_tenant_sku
    ON products (tenant_id, LOWER(sku));

CREATE INDEX idx_products_tenant_category
    ON products (tenant_id, category_id);


-- 3. WAREHOUSES
CREATE TABLE warehouses (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(150) NOT NULL,
    location VARCHAR(255),
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'INACTIVE')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_warehouses_tenant
        FOREIGN KEY (tenant_id) REFERENCES tenants(id),

    CONSTRAINT uq_warehouses_tenant_id
        UNIQUE (tenant_id, id)
);

CREATE UNIQUE INDEX uq_warehouses_tenant_code
    ON warehouses (tenant_id, LOWER(code));


-- 4. STOCK BALANCES
CREATE TABLE stock_balances (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    warehouse_id UUID NOT NULL,
    product_id UUID NOT NULL,
    quantity NUMERIC(19, 4) NOT NULL DEFAULT 0
        CHECK (quantity >= 0),
    reserved_quantity NUMERIC(19, 4) NOT NULL DEFAULT 0
        CHECK (reserved_quantity >= 0),
    version BIGINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_stock_balances_tenant
        FOREIGN KEY (tenant_id) REFERENCES tenants(id),

    CONSTRAINT fk_stock_balances_warehouse
        FOREIGN KEY (tenant_id, warehouse_id)
        REFERENCES warehouses (tenant_id, id),

    CONSTRAINT fk_stock_balances_product
        FOREIGN KEY (tenant_id, product_id)
        REFERENCES products (tenant_id, id),

    CONSTRAINT uq_stock_balances_tenant_warehouse_product
        UNIQUE (tenant_id, warehouse_id, product_id)
);

CREATE INDEX idx_stock_balances_tenant_product
    ON stock_balances (tenant_id, product_id);


-- 5. STOCK MOVEMENTS
CREATE TABLE stock_movements (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    warehouse_id UUID NOT NULL,
    product_id UUID NOT NULL,
    movement_type VARCHAR(30) NOT NULL
        CHECK (movement_type IN (
            'INBOUND',
            'OUTBOUND',
            'ADJUSTMENT_IN',
            'ADJUSTMENT_OUT',
            'TRANSFER_IN',
            'TRANSFER_OUT'
        )),
    quantity NUMERIC(19, 4) NOT NULL
        CHECK (quantity > 0),
    balance_after NUMERIC(19, 4) NOT NULL
        CHECK (balance_after >= 0),
    reference_type VARCHAR(50),
    reference_id VARCHAR(100),
    notes VARCHAR(500),
    performed_by_user_id UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_stock_movements_tenant
        FOREIGN KEY (tenant_id) REFERENCES tenants(id),

    CONSTRAINT fk_stock_movements_warehouse
        FOREIGN KEY (tenant_id, warehouse_id)
        REFERENCES warehouses (tenant_id, id),

    CONSTRAINT fk_stock_movements_product
        FOREIGN KEY (tenant_id, product_id)
        REFERENCES products (tenant_id, id),

    CONSTRAINT fk_stock_movements_user
        FOREIGN KEY (tenant_id, performed_by_user_id)
        REFERENCES users (tenant_id, id)
);

CREATE INDEX idx_stock_movements_tenant_created
    ON stock_movements (tenant_id, created_at DESC);

CREATE INDEX idx_stock_movements_tenant_warehouse_product
    ON stock_movements (tenant_id, warehouse_id, product_id);


-- 6. STOCK TRANSFERS
CREATE TABLE stock_transfers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    source_warehouse_id UUID NOT NULL,
    destination_warehouse_id UUID NOT NULL,
    product_id UUID NOT NULL,
    quantity NUMERIC(19, 4) NOT NULL
        CHECK (quantity > 0),
    status VARCHAR(20) NOT NULL DEFAULT 'COMPLETED'
        CHECK (status IN ('COMPLETED', 'CANCELLED')),
    notes VARCHAR(500),
    performed_by_user_id UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_stock_transfers_tenant
        FOREIGN KEY (tenant_id) REFERENCES tenants(id),

    CONSTRAINT fk_stock_transfers_source_warehouse
        FOREIGN KEY (tenant_id, source_warehouse_id)
        REFERENCES warehouses (tenant_id, id),

    CONSTRAINT fk_stock_transfers_destination_warehouse
        FOREIGN KEY (tenant_id, destination_warehouse_id)
        REFERENCES warehouses (tenant_id, id),

    CONSTRAINT fk_stock_transfers_product
        FOREIGN KEY (tenant_id, product_id)
        REFERENCES products (tenant_id, id),

    CONSTRAINT fk_stock_transfers_user
        FOREIGN KEY (tenant_id, performed_by_user_id)
        REFERENCES users (tenant_id, id),

    CONSTRAINT chk_stock_transfers_distinct_warehouses
        CHECK (source_warehouse_id <> destination_warehouse_id)
);

CREATE INDEX idx_stock_transfers_tenant_created
    ON stock_transfers (tenant_id, created_at DESC);


-- ============================================
-- SOURCE: V4__create_sales_and_invoicing.sql
-- ============================================

-- ============================================
-- NexERP: Sales and Invoicing
-- Migration: V4
-- ============================================

-- 1. CUSTOMERS
CREATE TABLE customers (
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

    CONSTRAINT fk_customers_tenant
        FOREIGN KEY (tenant_id) REFERENCES tenants(id),

    CONSTRAINT uq_customers_tenant_id
        UNIQUE (tenant_id, id)
);

CREATE UNIQUE INDEX uq_customers_tenant_code
    ON customers (tenant_id, LOWER(code));


-- 2. SALES ORDERS
CREATE TABLE sales_orders (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    order_number VARCHAR(50) NOT NULL,
    customer_id UUID NOT NULL,
    warehouse_id UUID NOT NULL,
    status VARCHAR(25) NOT NULL DEFAULT 'DRAFT'
        CHECK (status IN ('DRAFT', 'PENDING_APPROVAL', 'APPROVED', 'INVOICED', 'CANCELLED')),
    total_amount NUMERIC(19, 4) NOT NULL DEFAULT 0
        CHECK (total_amount >= 0),
    notes VARCHAR(500),
    created_by_user_id UUID,
    approved_by_user_id UUID,
    approved_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_sales_orders_tenant
        FOREIGN KEY (tenant_id) REFERENCES tenants(id),

    CONSTRAINT fk_sales_orders_customer
        FOREIGN KEY (tenant_id, customer_id)
        REFERENCES customers (tenant_id, id),

    CONSTRAINT fk_sales_orders_warehouse
        FOREIGN KEY (tenant_id, warehouse_id)
        REFERENCES warehouses (tenant_id, id),

    CONSTRAINT fk_sales_orders_created_by
        FOREIGN KEY (tenant_id, created_by_user_id)
        REFERENCES users (tenant_id, id),

    CONSTRAINT fk_sales_orders_approved_by
        FOREIGN KEY (tenant_id, approved_by_user_id)
        REFERENCES users (tenant_id, id),

    CONSTRAINT uq_sales_orders_tenant_id
        UNIQUE (tenant_id, id)
);

CREATE UNIQUE INDEX uq_sales_orders_tenant_number
    ON sales_orders (tenant_id, LOWER(order_number));

CREATE INDEX idx_sales_orders_tenant_status
    ON sales_orders (tenant_id, status);


-- 3. SALES ORDER ITEMS
CREATE TABLE sales_order_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    sales_order_id UUID NOT NULL,
    product_id UUID NOT NULL,
    quantity NUMERIC(19, 4) NOT NULL
        CHECK (quantity > 0),
    unit_price NUMERIC(19, 4) NOT NULL
        CHECK (unit_price >= 0),
    line_total NUMERIC(19, 4) NOT NULL
        CHECK (line_total >= 0),

    CONSTRAINT fk_sales_order_items_order
        FOREIGN KEY (tenant_id, sales_order_id)
        REFERENCES sales_orders (tenant_id, id),

    CONSTRAINT fk_sales_order_items_product
        FOREIGN KEY (tenant_id, product_id)
        REFERENCES products (tenant_id, id)
);

CREATE INDEX idx_sales_order_items_order
    ON sales_order_items (tenant_id, sales_order_id);


-- 4. INVOICES
CREATE TABLE invoices (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    invoice_number VARCHAR(50) NOT NULL,
    sales_order_id UUID NOT NULL,
    customer_id UUID NOT NULL,
    status VARCHAR(25) NOT NULL DEFAULT 'ISSUED'
        CHECK (status IN ('ISSUED', 'PARTIALLY_PAID', 'PAID', 'VOID')),
    total_amount NUMERIC(19, 4) NOT NULL
        CHECK (total_amount >= 0),
    amount_paid NUMERIC(19, 4) NOT NULL DEFAULT 0
        CHECK (amount_paid >= 0),
    due_date DATE,
    issued_by_user_id UUID,
    issued_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_invoices_tenant
        FOREIGN KEY (tenant_id) REFERENCES tenants(id),

    CONSTRAINT fk_invoices_order
        FOREIGN KEY (tenant_id, sales_order_id)
        REFERENCES sales_orders (tenant_id, id),

    CONSTRAINT fk_invoices_customer
        FOREIGN KEY (tenant_id, customer_id)
        REFERENCES customers (tenant_id, id),

    CONSTRAINT fk_invoices_issued_by
        FOREIGN KEY (tenant_id, issued_by_user_id)
        REFERENCES users (tenant_id, id),

    CONSTRAINT uq_invoices_tenant_id
        UNIQUE (tenant_id, id),

    CONSTRAINT uq_invoices_tenant_order
        UNIQUE (tenant_id, sales_order_id)
);

CREATE UNIQUE INDEX uq_invoices_tenant_number
    ON invoices (tenant_id, LOWER(invoice_number));


-- 5. PAYMENTS
CREATE TABLE payments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    invoice_id UUID NOT NULL,
    amount NUMERIC(19, 4) NOT NULL
        CHECK (amount > 0),
    payment_method VARCHAR(30) NOT NULL
        CHECK (payment_method IN ('CASH', 'BANK_TRANSFER', 'CARD', 'UPI', 'CHECK', 'OTHER')),
    reference_number VARCHAR(100),
    notes VARCHAR(500),
    recorded_by_user_id UUID,
    paid_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_payments_tenant
        FOREIGN KEY (tenant_id) REFERENCES tenants(id),

    CONSTRAINT fk_payments_invoice
        FOREIGN KEY (tenant_id, invoice_id)
        REFERENCES invoices (tenant_id, id),

    CONSTRAINT fk_payments_recorded_by
        FOREIGN KEY (tenant_id, recorded_by_user_id)
        REFERENCES users (tenant_id, id)
);

CREATE INDEX idx_payments_tenant_invoice
    ON payments (tenant_id, invoice_id);


-- ============================================
-- SOURCE: V5__erp_enhancements_procurement_tax_sequences.sql
-- ============================================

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


-- ============================================
-- SOURCE: V6__create_module_subscriptions.sql
-- ============================================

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


-- ============================================
-- SOURCE: V7__standardize_idempotency_and_currency.sql
-- ============================================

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


-- ============================================
-- SOURCE: V8__create_accounting_and_returns.sql
-- ============================================

-- ============================================
-- NexERP: Finance & Accounting (P2)
-- Migration: V8
-- - ACCOUNTING module & permissions
-- - Chart of Accounts (gl_accounts)
-- - Double-Entry Journal Entries & Lines
-- - Customer Credit Notes
-- ============================================

-- 1. Register ACCOUNTING module in catalog
INSERT INTO erp_modules (code, name, description, monthly_price, is_core, requires_module, sort_order)
VALUES (
    'ACCOUNTING',
    'Accounting & GL',
    'Chart of accounts, double-entry journals, trial balance, P&L, and credit notes',
    29.00,
    FALSE,
    'INVOICING',
    8
)
ON CONFLICT (code) DO NOTHING;

-- Backfill ACCOUNTING permissions
INSERT INTO permissions (code, module, description)
VALUES
    ('accounting.view', 'accounting', 'View accounts, journals, reports, and credit notes'),
    ('accounting.create', 'accounting', 'Create accounts and issue credit notes'),
    ('accounting.post', 'accounting', 'Post double-entry journal entries')
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permissions (tenant_id, role_id, permission_id)
SELECT r.tenant_id, r.id, p.id
FROM roles r
JOIN permissions p ON p.module = 'accounting'
WHERE r.is_system = TRUE
  AND UPPER(r.name) IN ('OWNER', 'ADMIN')
ON CONFLICT DO NOTHING;

-- Enable ACCOUNTING for existing tenants
INSERT INTO tenant_modules (tenant_id, module_code, status, monthly_price_snapshot)
SELECT t.id, 'ACCOUNTING', 'ACTIVE', 29.00
FROM tenants t
ON CONFLICT (tenant_id, module_code) DO NOTHING;

-- 2. CHART OF ACCOUNTS
CREATE TABLE gl_accounts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    code VARCHAR(20) NOT NULL,
    name VARCHAR(120) NOT NULL,
    account_type VARCHAR(20) NOT NULL
        CHECK (account_type IN ('ASSET', 'LIABILITY', 'EQUITY', 'REVENUE', 'EXPENSE')),
    is_system BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'INACTIVE')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_gl_accounts_tenant
        FOREIGN KEY (tenant_id) REFERENCES tenants(id),

    CONSTRAINT uq_gl_accounts_tenant_id
        UNIQUE (tenant_id, id)
);

CREATE UNIQUE INDEX uq_gl_accounts_tenant_code
    ON gl_accounts (tenant_id, LOWER(code));

-- 3. JOURNAL ENTRIES
CREATE TABLE journal_entries (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    entry_number VARCHAR(50) NOT NULL,
    entry_date DATE NOT NULL DEFAULT CURRENT_DATE,
    description VARCHAR(255) NOT NULL,
    reference_type VARCHAR(50),
    reference_id VARCHAR(100),
    status VARCHAR(20) NOT NULL DEFAULT 'POSTED'
        CHECK (status IN ('DRAFT', 'POSTED', 'REVERSED')),
    created_by_user_id UUID,
    posted_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_journal_entries_tenant
        FOREIGN KEY (tenant_id) REFERENCES tenants(id),

    CONSTRAINT fk_journal_entries_user
        FOREIGN KEY (tenant_id, created_by_user_id)
        REFERENCES users (tenant_id, id),

    CONSTRAINT uq_journal_entries_tenant_id
        UNIQUE (tenant_id, id)
);

CREATE UNIQUE INDEX uq_journal_entries_tenant_number
    ON journal_entries (tenant_id, LOWER(entry_number));

-- 4. JOURNAL LINES (double-entry balanced lines)
CREATE TABLE journal_lines (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    journal_entry_id UUID NOT NULL,
    account_id UUID NOT NULL,
    debit NUMERIC(19, 4) NOT NULL DEFAULT 0 CHECK (debit >= 0),
    credit NUMERIC(19, 4) NOT NULL DEFAULT 0 CHECK (credit >= 0),
    memo VARCHAR(255),

    CONSTRAINT fk_journal_lines_entry
        FOREIGN KEY (tenant_id, journal_entry_id)
        REFERENCES journal_entries (tenant_id, id),

    CONSTRAINT fk_journal_lines_account
        FOREIGN KEY (tenant_id, account_id)
        REFERENCES gl_accounts (tenant_id, id),

    CONSTRAINT chk_journal_line_one_side
        CHECK ((debit > 0 AND credit = 0) OR (credit > 0 AND debit = 0))
);

CREATE INDEX idx_journal_lines_entry
    ON journal_lines (tenant_id, journal_entry_id);

CREATE INDEX idx_journal_lines_account
    ON journal_lines (tenant_id, account_id);

-- 5. CREDIT NOTES (Customer returns / invoice credits)
CREATE TABLE credit_notes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    credit_note_number VARCHAR(50) NOT NULL,
    invoice_id UUID NOT NULL,
    customer_id UUID NOT NULL,
    amount NUMERIC(19, 4) NOT NULL CHECK (amount > 0),
    reason VARCHAR(255) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ISSUED'
        CHECK (status IN ('ISSUED', 'VOID')),
    created_by_user_id UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_credit_notes_tenant
        FOREIGN KEY (tenant_id) REFERENCES tenants(id),

    CONSTRAINT fk_credit_notes_invoice
        FOREIGN KEY (tenant_id, invoice_id)
        REFERENCES invoices (tenant_id, id),

    CONSTRAINT fk_credit_notes_customer
        FOREIGN KEY (tenant_id, customer_id)
        REFERENCES customers (tenant_id, id),

    CONSTRAINT fk_credit_notes_user
        FOREIGN KEY (tenant_id, created_by_user_id)
        REFERENCES users (tenant_id, id)
);

CREATE UNIQUE INDEX uq_credit_notes_tenant_number
    ON credit_notes (tenant_id, LOWER(credit_note_number));


-- ============================================
-- SOURCE: V9__saas_billing_and_auth_tokens.sql
-- ============================================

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
        CHECK (provider IN ('SIMULATED', 'STRIPE', 'RAZORPAY', 'CASHFREE')),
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
        CHECK (provider IN ('SIMULATED', 'STRIPE', 'RAZORPAY', 'CASHFREE')),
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


-- ============================================
-- SOURCE: V10__crm_hr_and_automation.sql
-- ============================================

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


-- =====================================================================
-- Migration: V12 (Billing Integrity & Pending Monthly Bills)
-- =====================================================================
ALTER TABLE billing_invoices
    ADD COLUMN IF NOT EXISTS due_date TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS period_start TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS period_end TIMESTAMPTZ;

ALTER TABLE billing_invoices
    DROP CONSTRAINT IF EXISTS chk_billing_invoices_period_range;
ALTER TABLE billing_invoices
    ADD CONSTRAINT chk_billing_invoices_period_range
    CHECK (period_end IS NULL OR period_start IS NULL OR period_end >= period_start);

UPDATE billing_invoices
   SET paid_at = COALESCE(paid_at, issued_at, now())
 WHERE status = 'PAID' AND paid_at IS NULL;

ALTER TABLE billing_invoices
    DROP CONSTRAINT IF EXISTS chk_billing_invoices_paid_requires_timestamp;
ALTER TABLE billing_invoices
    ADD CONSTRAINT chk_billing_invoices_paid_requires_timestamp
    CHECK (status <> 'PAID' OR paid_at IS NOT NULL);

ALTER TABLE billing_invoices
    DROP CONSTRAINT IF EXISTS chk_billing_invoices_paid_requires_ref;
ALTER TABLE billing_invoices
    ADD CONSTRAINT chk_billing_invoices_paid_requires_ref
    CHECK (status <> 'PAID' OR provider = 'SIMULATED' OR external_reference IS NOT NULL);

CREATE UNIQUE INDEX IF NOT EXISTS uq_billing_one_open_bill_per_tenant
    ON billing_invoices(tenant_id)
    WHERE status = 'OPEN';

CREATE INDEX IF NOT EXISTS idx_billing_invoices_tenant_status_due
    ON billing_invoices(tenant_id, status, due_date);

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

-- =====================================================================
-- V13 — Security & Financial Remediation (FIN-01, RBAC-04, FIN-08)
-- =====================================================================
INSERT INTO tenant_subscriptions (
    tenant_id, billing_cycle, provider, status, currency, monthly_total, trial_ends_at, current_period_end
)
SELECT
    t.id,
    'MONTHLY',
    'RAZORPAY',
    'TRIALING',
    t.currency,
    COALESCE((
        SELECT SUM(tm.monthly_price_snapshot)
          FROM tenant_modules tm
         WHERE tm.tenant_id = t.id AND tm.status = 'ACTIVE'
    ), 0.00),
    now() + interval '14 days',
    now() + interval '14 days'
FROM tenants t
WHERE NOT EXISTS (
    SELECT 1 FROM tenant_subscriptions s WHERE s.tenant_id = t.id
);

UPDATE erp_modules
   SET is_core = TRUE,
       monthly_price = 0.00
 WHERE code = 'AUDIT';

UPDATE tenant_modules
   SET status = 'ACTIVE',
       disabled_at = NULL,
       monthly_price_snapshot = 0.00
 WHERE module_code = 'AUDIT';

ALTER TABLE invoices
    DROP CONSTRAINT IF EXISTS chk_invoices_amount_paid_lte_total;
ALTER TABLE invoices
    ADD CONSTRAINT chk_invoices_amount_paid_lte_total
    CHECK (amount_paid <= total_amount);

-- =====================================================================
-- V14 — Billing Webhook Deduplication Ledger (CRIT-05)
-- =====================================================================
CREATE TABLE IF NOT EXISTS processed_billing_events (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    provider     VARCHAR(20) NOT NULL,
    event_id     VARCHAR(120) NOT NULL,
    event_type   VARCHAR(80) NOT NULL,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_processed_billing_event UNIQUE (provider, event_id)
);

CREATE INDEX IF NOT EXISTS idx_processed_billing_events_processed_at
    ON processed_billing_events(processed_at DESC);

-- =====================================================================
-- V15 — Encrypted Outbound Webhook Secrets (CRIT-06)
-- =====================================================================
ALTER TABLE webhooks
    ADD COLUMN IF NOT EXISTS secret_encrypted TEXT;

-- =====================================================================
-- V16 — Mid-Cycle Module Upgrade Invoices
-- =====================================================================
ALTER TABLE billing_invoices
    ADD COLUMN IF NOT EXISTS upgrade_modules TEXT;

-- =====================================================================
-- V17 — One Free Trial Per Email (FIN-06)
-- =====================================================================
CREATE TABLE IF NOT EXISTS trial_consumption_history (
    email_hash  VARCHAR(64) PRIMARY KEY,
    consumed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
