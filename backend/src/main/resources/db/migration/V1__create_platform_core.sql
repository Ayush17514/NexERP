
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
