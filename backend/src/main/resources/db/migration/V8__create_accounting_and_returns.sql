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
