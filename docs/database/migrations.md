# Migrations & Data Integrity

## Migration Sequence (`backend/src/main/resources/db/migration/`)

| Version | File | Summary |
|---|---|---|
| `V1` | `V1__create_platform_core.sql` | `tenants`, `users`, `roles`, `permissions`, `user_roles`, `role_permissions` |
| `V2` | `V2__create_audit_logs.sql` | `audit_logs` |
| `V3` | `V3__create_inventory_core.sql` | Categories, products, warehouses, stock balances/movements/transfers |
| `V4` | `V4__create_sales_and_invoicing.sql` | Customers, sales orders/items, invoices, payments |
| `V5` | `V5__erp_enhancements_procurement_tax_sequences.sql` | Refresh tokens, document sequences, suppliers, purchase orders/items |
| `V6` | `V6__create_module_subscriptions.sql` | `erp_modules`, `tenant_modules` |
| `V7` | `V7__standardize_idempotency_and_currency.sql` | `idempotency_keys` and currency alignment |
| `V8` | `V8__create_accounting_and_returns.sql` | `ACCOUNTING` module, `gl_accounts`, `journal_entries`, `journal_lines`, `credit_notes` |
| `V9` | `V9__saas_billing_and_auth_tokens.sql` | `tenant_subscriptions`, `billing_invoices`, `auth_action_tokens` |
| `V10` | `V10__crm_hr_and_automation.sql` | `CRM` & `HR` modules, `crm_leads`, `hr_employees`, `hr_leave_requests`, `api_keys`, `webhooks`, `workflow_rules` |
| `V11` | `V11__add_cashfree_provider.sql` | Expands `CHECK (provider IN (...))` to include `'CASHFREE'` |
| `V12` | `V12__billing_integrity_and_monthly_bills.sql` | `due_date`, `period_start`, `period_end`, state/range `CHECK` constraints, `uq_billing_one_open_bill_per_tenant`, `payment_transactions` ledger |

## Key Integrity Constraints (`V12`)
1. `chk_billing_invoices_period_range`: `period_end IS NULL OR period_start IS NULL OR period_end >= period_start`
2. `chk_billing_invoices_paid_requires_timestamp`: `status <> 'PAID' OR paid_at IS NOT NULL`
3. `chk_billing_invoices_paid_requires_ref`: `status <> 'PAID' OR provider = 'SIMULATED' OR external_reference IS NOT NULL`
4. `uq_billing_one_open_bill_per_tenant`: `UNIQUE (tenant_id) WHERE status = 'OPEN'`
5. `uq_payment_tx_provider_order`: `UNIQUE (provider, external_order_id)` on `payment_transactions`

> **Production Warning:** Because `SPRING_FLYWAY_ENABLED=false` in `prod`, any new migration (`V11`, `V12`, etc.) **must** be executed manually in the Supabase SQL Editor before deploying backend code that depends on the new columns/constraints.
