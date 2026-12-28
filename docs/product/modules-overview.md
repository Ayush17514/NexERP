# Modules Overview

## Purpose
Documents the NexERP modular catalog seeded across migrations `V6`, `V8`, and `V10`, including pricing, dependencies, and entitlement enforcement.

## Module Catalog

Seeded in PostgreSQL table `erp_modules` (`monthly_price` stored in **USD** as `NUMERIC(10, 2)`):

| Code | Name | Default USD/mo | Core | Requires | Backend Prefix(es) |
|---|---|---:|:---:|---|---|
| `PLATFORM` | Platform Core | `$0.00` | Yes | — | `/api/v1/auth`, `/api/v1/tenants`, `/api/v1/users`, `/api/v1/roles`, `/api/v1/permissions`, `/api/v1/modules`, `/api/v1/billing`, `/api/v1/automation` |
| `INVENTORY` | Inventory | `$19.00` | No | — | `/api/v1/inventory` |
| `WAREHOUSES` | Multi-Warehouse | `$15.00` | No | `INVENTORY` | `/api/v1/warehouses` |
| `PROCUREMENT` | Procurement & GRN | `$24.00` | No | `INVENTORY` | `/api/v1/procurement` |
| `SALES` | Sales & Orders | `$24.00` | No | `INVENTORY` | `/api/v1/sales` |
| `INVOICING` | Invoicing & Billing | `$19.00` | No | `SALES` | `/api/v1/invoices` |
| `AUDIT` | Audit & Compliance | *(from V6)* | No | — | `/api/v1/audit-logs` |
| `ACCOUNTING` | Accounting & GL | `$29.00` | No | — | `/api/v1/accounting` |
| `CRM` | CRM & Pipeline | `$19.00` | No | — | `/api/v1/crm` |
| `HR` | HR & Attendance | `$22.00` | No | — | `/api/v1/hr` |

> **Pricing Currency Note:** Frontend (`frontend/src/utils/currency.ts`) and `BillingController.java` convert USD catalog prices using fixed rates: `USD: 1`, `INR: 85`, `EUR: 0.92`, `GBP: 0.79`. Annual billing applies a **20% discount** (`× 12 × 0.80`). Verify live catalog values directly in Supabase if any temporary test override (e.g., `$0.02` for ₹1.70 testing) was applied.

## Module Interaction Diagram

```mermaid
flowchart TD
    PLATFORM["PLATFORM Core (Free, Always On)"]
    INV["INVENTORY"]
    WH["WAREHOUSES"]
    PROC["PROCUREMENT"]
    SALES["SALES"]
    INVO["INVOICING"]
    ACCT["ACCOUNTING & GL"]
    CRM["CRM"]
    HR["HR"]

    PLATFORM --> INV
    PLATFORM --> ACCT
    PLATFORM --> CRM
    PLATFORM --> HR
    INV --> WH
    INV --> PROC
    INV --> SALES
    SALES --> INVO
    INVO -.->|auto-post journals| ACCT
```

## Activation & Entitlement Rules
1. **Fail-Closed Default:** `ModuleSubscriptionService.provisionModules(tenant, null)` enables `PLATFORM` only.
2. **Dependency Enforcement:** Enabling a dependent module (e.g., `INVOICING`) requires its prerequisite (`SALES`, which requires `INVENTORY`). Disabling a prerequisite cascades or blocks dependent modules.
3. **Live Subscription Check:** On every authenticated request, `JwtAuthenticationFilter` and `ApiKeyAuthenticationFilter` check `TenantSubscription.isEntitled(now)`. Unentitled, expired-trial, past-due, or canceled workspaces are restricted to `["PLATFORM"]` regardless of cached frontend state.
4. **URL Normalization:** `ModuleAccessInterceptor.normalizePath()` strips matrix parameters and duplicate slashes and normalizes casing before prefix matching.

---

## Related Documentation
- [Multi-Tenancy Design](../architecture/multi-tenancy-design.md)
- [Authentication & Authorization](../architecture/authentication-and-authorization.md)
- [Development Workflow](../development/development-workflow.md)
