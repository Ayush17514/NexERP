# Entity Relationships

```mermaid
erDiagram
    tenants ||--o{ users : has
    tenants ||--o{ roles : defines
    users ||--o{ user_roles : assigned
    roles ||--o{ user_roles : contains
    roles ||--o{ role_permissions : grants
    permissions ||--o{ role_permissions : referenced_by

    tenants ||--o{ tenant_modules : enables
    erp_modules ||--o{ tenant_modules : catalog_item
    tenants ||--|| tenant_subscriptions : billed_via
    tenants ||--o{ billing_invoices : owes_or_paid
    tenants ||--o{ payment_transactions : records
    billing_invoices ||--o{ payment_transactions : settled_by

    tenants ||--o{ products : owns
    product_categories ||--o{ products : groups
    tenants ||--o{ warehouses : operates
    products ||--o{ stock_balances : stocked_as
    warehouses ||--o{ stock_balances : holds
    products ||--o{ stock_movements : moves

    tenants ||--o{ customers : serves
    customers ||--o{ sales_orders : places
    sales_orders ||--o{ sales_order_items : contains
    sales_orders ||--o{ invoices : billed_as
    invoices ||--o{ payments : paid_by

    tenants ||--o{ suppliers : buys_from
    suppliers ||--o{ purchase_orders : receives
    purchase_orders ||--o{ purchase_order_items : contains

    tenants ||--o{ gl_accounts : maintains
    tenants ||--o{ journal_entries : posts
    journal_entries ||--o{ journal_lines : balances
    gl_accounts ||--o{ journal_lines : references

    tenants ||--o{ crm_leads : tracks
    tenants ||--o{ hr_employees : employs
    hr_employees ||--o{ hr_leave_requests : requests
    tenants ||--o{ api_keys : issues
    tenants ||--o{ webhooks : registers
    tenants ||--o{ workflow_rules : configures
```

## Key Relational Integrity Patterns
- `ON DELETE RESTRICT` on `payment_transactions` foreign keys (`tenant_id`, `invoice_id`) prevents orphaned financial ledger rows.
- All monetary columns use fixed-precision `NUMERIC(19, 2)` or `NUMERIC(10, 2)` (zero floating-point money).
- `billing_invoices` uses a **partial unique index** (`WHERE status = 'OPEN'`) so PostgreSQL enforces at most one pending monthly bill per tenant.
