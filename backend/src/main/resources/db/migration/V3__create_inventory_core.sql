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
