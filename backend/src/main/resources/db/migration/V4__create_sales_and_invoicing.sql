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
