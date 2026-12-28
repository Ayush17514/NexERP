# Database Overview & Schema Reference

## Database Engine & Provisioning
- **Engine:** PostgreSQL 17 (local Docker `postgres:17-alpine`; production Supabase PostgreSQL `17.12`).
- **Connection Pooling:** HikariCP (`maximum-pool-size: 5`, `minimum-idle: 1`, `connection-timeout: 30000` in `application-prod.yml`).
- **Schema Management:**
  - `dev` profile: Flyway enabled (`spring.flyway.enabled: true`), executes `V1`–`V12` automatically.
  - `prod` profile: Flyway disabled (`SPRING_FLYWAY_ENABLED: false`); schema applied manually via `database/supabase_full_schema.sql` (and individual migrations `V11`, `V12` for existing databases).
  - JPA `ddl-auto: validate` in both profiles — Hibernate never auto-alters schema.

## Complete Table Inventory (37 Tables Across V1–V12)

| Migration | Table | Scope | Purpose |
|---|---|---|---|
| `V1` | `tenants` | Global | Organizations (name, slug, currency, status) |
| `V1` | `users` | Tenant | User accounts (unique email per tenant, BCrypt password hash) |
| `V1` | `roles` | Tenant | Built-in and custom RBAC roles |
| `V1` | `permissions` | Global | Canonical permission registry |
| `V1` | `user_roles` | Tenant | User-to-role join table |
| `V1` | `role_permissions` | Tenant | Role-to-permission join table |
| `V2` | `audit_logs` | Tenant | Security & business event audit trail |
| `V3` | `product_categories` | Tenant | Product categorization |
| `V3` | `products` | Tenant | SKU catalog (`uq_products_tenant_sku`) |
| `V3` | `warehouses` | Tenant | Physical storage hubs (`uq_warehouses_tenant_code`) |
| `V3` | `stock_balances` | Tenant | On-hand / reserved quantities per product & warehouse |
| `V3` | `stock_movements` | Tenant | Append-only stock ledger |
| `V3` | `stock_transfers` | Tenant | Inter-warehouse transfer records |
| `V4` | `customers` | Tenant | Customer master records |
| `V4` | `sales_orders` | Tenant | Order headers (`uq_sales_orders_tenant_number`) |
| `V4` | `sales_order_items` | Tenant | Order line items |
| `V4` | `invoices` | Tenant | Customer AR invoices (`uq_invoices_tenant_number`) |
| `V4` | `payments` | Tenant | Payments recorded against customer invoices |
| `V5` | `refresh_tokens` | Tenant | Active refresh tokens for JWT renewal |
| `V5` | `document_sequences` | Tenant | Atomic sequential numbering (`SAAS`, `SO`, `INV`, `PO`, etc.) |
| `V5` | `suppliers` | Tenant | Vendor master records |
| `V5` | `purchase_orders` | Tenant | PO headers |
| `V5` | `purchase_order_items` | Tenant | PO line items |
| `V6` | `erp_modules` | Global | Modular app catalog & USD base prices |
| `V6` | `tenant_modules` | Tenant | Active/disabled module state & price snapshot |
| `V7` | `idempotency_keys` | Tenant | Request idempotency tracking |
| `V8` | `gl_accounts` | Tenant | Chart of Accounts |
| `V8` | `journal_entries` | Tenant | Double-entry journal headers |
| `V8` | `journal_lines` | Tenant | Balanced debit/credit lines |
| `V8` | `credit_notes` | Tenant | Sales returns & credit notes |
| `V9` | `tenant_subscriptions` | Tenant | SaaS subscription status, cycle, provider (`SIMULATED`/`STRIPE`/`RAZORPAY`/`CASHFREE`) |
| `V9` | `billing_invoices` | Tenant | SaaS platform bills (`OPEN` pending / `PAID` / `VOID`) + `V12` period/due dates |
| `V9` | `auth_action_tokens` | Tenant | SHA-256 hashed single-use reset/verify tokens |
| `V10` | `crm_leads` | Tenant | CRM leads & pipeline stages |
| `V10` | `hr_employees` | Tenant | Employee directory |
| `V10` | `hr_leave_requests` | Tenant | Leave requests & approvals |
| `V10` | `api_keys` | Tenant | SHA-256 hashed `nxk_*` API keys (`uq_api_keys_hash`) |
| `V10` | `webhooks` | Tenant | Outbound webhook endpoint registry |
| `V10` | `workflow_rules` | Tenant | Event-driven automation rules |
| `V12` | `payment_transactions` | Tenant | Append-only gateway ledger (`UNIQUE (provider, external_order_id)`) |

*(Note: Total count above is **40 tables** including join/line-item tables — cross-check directly with the `CREATE TABLE` list in migrations `V1`–`V12`.)*

---

## Related Documentation
- [Entity Relationships](entity-relationships.md)
- [Migrations & Data Integrity](migrations.md)
- [Database Deployment](../deployment/production-deployment.md)
