# Backend Architecture

## Technology & Runtime
- **Java:** 21
- **Framework:** Spring Boot `4.1.3` (Hibernate ORM `7.4.15.Final`, Spring Security, Spring Data JPA, Apache Tomcat `11.0.27`, Jackson 3 `tools.jackson.databind.ObjectMapper`)
- **Database:** PostgreSQL 17 with Flyway (enabled in `dev`, disabled in `prod`)

## Request Lifecycle

```mermaid
flowchart TD
    Req["Incoming HTTP Request"]
    RL["RateLimitFilter (optional rate limiting)"]
    APIK["ApiKeyAuthenticationFilter (X-API-Key: nxk_*)"]
    JWT["JwtAuthenticationFilter (Authorization: Bearer ...)"]
    SC["SecurityConfig Authorization Rules"]
    MOD["ModuleAccessInterceptor (normalizePath + active module check)"]
    CTRL["REST Controller (@Valid DTO + @PreAuthorize)"]
    SVC["Service (@Transactional ACID Boundaries)"]
    REPO["Spring Data JPA Repository (tenant_id scoped)"]
    DB["PostgreSQL 17"]

    Req --> RL --> APIK --> JWT --> SC --> MOD --> CTRL --> SVC --> REPO --> DB
```

## Package Organization (`backend/src/main/java/com/nexerp/`)
- **`common/`:** Exceptions (`BadRequestException`, `UnauthorizedException`, `ForbiddenException`, `ResourceNotFoundException`), global exception handler, `ApiErrorResponse`, `DocumentSequenceService`, idempotency helpers.
- **`platform/`:**
  - `tenant/` — Organization registration, slug check, tenant settings.
  - `auth/` — Login, refresh tokens, logout, single-use reset/verification tokens.
  - `user/` & `access/` — Users, roles, permissions, default role provisioning.
  - `module/` — `erp_modules`, `tenant_modules`, `ModuleSubscriptionService`, `ModuleAccessInterceptor`.
  - `billing/` — `TenantSubscription`, `BillingInvoice`, `PaymentTransaction`, `BillingService`, `CashfreePaymentService`, `RazorpayPaymentService`, `StripeCheckoutService`.
  - `audit/` — `AuditService`, `AuditLogController`.
  - `automation/` — API keys, webhooks, `WebhookDispatcherService`, workflow rules.
  - `notification/` — `EmailService` (Resend HTTP API).
  - `security/` — `SecurityConfig`, `JwtService`, `JwtAuthenticationFilter`, `ApiKeyAuthenticationFilter`, `RateLimitFilter`, `SecurityStartupValidator`, `TenantContext`.
- **`inventory/`:** `catalog/` (categories, products), `warehouse/`, `stock/` (balances, movements, transfers, low-stock alerts).
- **`procurement/`:** Suppliers, purchase orders, approve, GRN receive, cancel.
- **`sales/`:** `customer/`, `order/`, `invoice/` (conversion, payments, void, printable HTML).
- **`accounting/`:** Chart of Accounts (`GlAccount`), double-entry `JournalEntry`/`JournalLine`, `CreditNote`, Trial Balance, P&L.
- **`crm/`:** Leads and pipeline stage management.
- **`hr/`:** Employees and leave request approval workflow.

## Transaction & Concurrency Management
- Standard service mutations use Spring `@Transactional`.
- Billing settlement (`BillingService.activateVerifiedCashfreePayment`, `activateVerifiedRazorpayPayment`, `checkout`) uses `@Transactional(isolation = Isolation.READ_COMMITTED)` with **consistent pessimistic write locking** (`SELECT ... FOR UPDATE`):
  1. Lock `tenant_subscriptions` row first.
  2. Lock `payment_transactions` row by `(provider, external_order_id)`.
  3. Lock `OPEN` `billing_invoices` row for the tenant.
  4. Transition states atomically and record an audit log entry.

---

## Related Documentation
- [Multi-Tenancy Design](multi-tenancy-design.md)
- [Authentication & Authorization](authentication-and-authorization.md)
- [Migrations & Data Integrity](../database/migrations.md)
