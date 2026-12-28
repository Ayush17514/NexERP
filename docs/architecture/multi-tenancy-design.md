# Multi-Tenancy Design

## Strategy
NexERP uses **shared-database, shared-schema multi-tenancy** with logical tenant isolation via a non-null `tenant_id` foreign key on tenant-owned tables.

## Enforcement Flow

```mermaid
flowchart TD
    Auth["JWT (tid claim) or API Key (apiKey.getTenant())"]
    TC["TenantContext (ThreadLocal)"]
    Check["Verify Tenant.Status == ACTIVE"]
    Sub["Check TenantSubscription.isEntitled(now)"]
    Mods["Load active tenant_modules (or PLATFORM only)"]
    Repo["Tenant-scoped JPA Repository Queries"]
    Clear["finally { TenantContext.clear(); }"]

    Auth --> Check --> Sub --> Mods --> TC --> Repo --> Clear
```

## Key Guarantees & Controls
- **ThreadLocal Cleanup:** Both `JwtAuthenticationFilter` and `ApiKeyAuthenticationFilter` clear `TenantContext` in `finally` blocks to prevent tenant leakage across pooled Tomcat worker threads.
- **Unique Constraints Per Tenant:** Business identifiers (emails, role names, SKUs, warehouse codes, customer codes, supplier codes, order/invoice numbers, GL codes, lead numbers, employee codes) are uniquely indexed per `(tenant_id, LOWER(...))`.
- **Single Open Bill Per Tenant:** Partial unique index `uq_billing_one_open_bill_per_tenant` guarantees at most one pending monthly bill per tenant.
- **Cross-Tenant Payment Protection:** Cashfree `order_tags.nexerp_tenant_id` is checked against the authenticated `user.tenantId()` during order verification.

## Residual Limitations
- NexERP does **not** currently use PostgreSQL Row-Level Security (RLS) policies — isolation depends on disciplined application-layer `tenant_id` scoping in services and repositories.
- Automated cross-tenant integration tests require a live PostgreSQL instance (`PlatformPersistenceTest`), which cannot run offline without matching local DB credentials.

---

## Related Documentation
- [Security Overview & Threat Model](../security/security-overview.md)
- [Schema Reference](../database/schema-reference.md)
