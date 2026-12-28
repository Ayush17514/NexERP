# Glossary & Documentation Changelog

## Domain Glossary
- **Tenant:** An isolated customer organization registered in `tenants` and identified by `tenant_id` / `slug`.
- **Platform Core (`PLATFORM`):** Always-enabled free module covering auth, users, roles, billing, and automation.
- **Entitlement:** Live permission to access a paid module, gated by both `tenant_modules.status = 'ACTIVE'` and `TenantSubscription.isEntitled(now)`.
- **Pending Monthly Bill:** At most one `billing_invoices` row per tenant with `status = 'OPEN'`, enforced by partial unique index `uq_billing_one_open_bill_per_tenant`.
- **Payment Ledger (`payment_transactions`):** Append-only table logging every gateway order attempt with DB-enforced uniqueness `(provider, external_order_id)`.
- **GRN:** Goods Receipt Note — receiving stock from an approved Purchase Order into a warehouse.
- **SSRF:** Server-Side Request Forgery — mitigated on outbound webhooks by blocking private/loopback/link-local hosts.

## Documentation Changelog
| Date | Version | Summary |
|---|---|---|
| `2026-12-28` | `1.0.0` | Initial evidence-based NexERP technical, product, database, API, security, deployment, operations, and production-readiness documentation suite created from repository audit (`V1`–`V12`, 20 controllers, 20 frontend pages, 24 test classes). |
