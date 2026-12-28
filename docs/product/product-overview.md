# Product Overview

## Purpose & Scope
This document defines what **NexERP** is, the business problems it solves, its intended users, its modular boundaries, and how Platform Core differs from paid business modules.

---

## What NexERP Is
NexERP is a **multi-tenant, modular cloud ERP** web application built for small and medium enterprises (SMEs). Rather than requiring organizations to purchase a monolithic suite, each organization provisions an isolated workspace with **Platform Core** (included free) and activates only the business modules it needs.

### Live Deployment Topology (Current)
- **Web App / Marketing Site:** Vercel (`https://nexerp-app.vercel.app/`)
- **REST API Backend:** Render (`https://nexerp.onrender.com`)
- **Database:** Supabase PostgreSQL 17 (pooled SSL connection)

---

## Business Problems Addressed
1. **Fragmented SME Tools:** Combines inventory, multi-warehouse transfers, procurement, sales orders, invoicing, double-entry accounting, CRM pipeline, and HR/leave management on one shared database.
2. **High Upfront ERP Cost:** Allows companies to start with 1–2 modules and add more as operations mature.
3. **Weak Access & Audit Controls:** Provides tenant-scoped RBAC, immutable audit log recording, and server-side module entitlement gating.
4. **Manual Billing Drift:** Tracks active modules directly against a single pending monthly bill settled via verified payment gateway responses.

---

## Intended Users & Organizations
- **SME Owners / Founders:** Register workspaces, select modules, manage billing, invite staff, and configure roles.
- **Operations & Warehouse Managers:** Manage SKUs, stock balances, inter-warehouse transfers, low-stock alerts, and goods receipt (GRN).
- **Sales & Finance Staff:** Manage customers, sales orders, sequential invoices, payments, credit notes, Chart of Accounts, journals, Trial Balance, and Profit & Loss reports.
- **HR & People Teams:** Maintain employee directory and process leave requests.
- **Technical Integrators / Admins:** Manage tenant-scoped API keys (`nxk_*`), outbound webhooks, and workflow rules.

---

## Platform Core vs. Modular Business Apps

| Layer | Included By Default | Toggleable | Server-Side Gate |
|---|---|---|---|
| **Platform Core (`PLATFORM`)** | Yes (`$0.00/mo`) | No (locked core) | Always permitted for authenticated tenant users |
| **Paid Modules** (`INVENTORY`, `WAREHOUSES`, `PROCUREMENT`, `SALES`, `INVOICING`, `ACCOUNTING`, `CRM`, `HR`) | Only if selected during `/register` or enabled in `/app/modules` | Yes (`OWNER`/`ADMIN`) | Enforced by `ModuleAccessInterceptor` + `JwtAuthenticationFilter` + `ApiKeyAuthenticationFilter` |

---

## Product Boundaries & Out-of-Scope Capabilities
The following are **not implemented** in the current repository:
- Automated recurring card auto-debit / dunning retries.
- Self-serve CSV/Excel bulk imports or full-workspace GDPR/DPDP export/deletion UI.
- Native mobile apps (iOS/Android) or offline POS terminals.
- Automated statutory GST e-invoicing / e-way bill government portal filing.
- Multi-currency live FX feeds (fixed conversion map is currently configured in code).

---

## Related Documentation
- [Feature Catalog](feature-catalog.md)
- [Modules Overview](modules-overview.md)
- [User Roles & Permissions](user-roles-and-permissions.md)
- [User Workflows](user-workflows.md)
