# User Workflows

## 1. Organization Registration & Payment Flow

```mermaid
sequenceDiagram
    actor Owner
    participant UI as RegisterPage (/register)
    participant API as Spring Boot API
    participant DB as PostgreSQL
    participant PG as Cashfree / Razorpay

    Owner->>UI: Fill Steps 1-3 (Business, Personal, Contact)
    UI->>API: GET /api/v1/tenants/check-slug?slug=...
    API->>DB: Check slug availability
    DB-->>API: available = true
    Owner->>UI: Select modules (Step 4) & Payment mode (Step 5)
    UI->>API: POST /api/v1/tenants/register
    API->>DB: Create tenant, owner user, roles, tenant_modules, TRIALING subscription
    API-->>UI: JWT accessToken + refreshToken
    alt Cashfree Selected (Live)
        UI->>API: POST /api/v1/billing/cashfree/create-order
        API->>DB: Ensure OPEN bill + INSERT payment_transactions (INITIATED)
        API->>PG: POST /pg/orders (order_tags: tenantId, cycle)
        PG-->>API: payment_session_id
        UI->>PG: cashfree.checkout({ paymentSessionId })
        PG-->>UI: Redirect /app/modules?cashfree_order_id=...
        UI->>API: GET /api/v1/billing/cashfree/verify-order?orderId=...
        API->>PG: GET /pg/orders/{order_id}
        PG-->>API: order_status = PAID
        API->>DB: ACID lock -> OPEN bill PAID, tx PAID, sub ACTIVE
    else 14-Day Free Trial
        UI-->>Owner: Navigate to /app (TRIALING)
    end
```

## 2. Pending Monthly Bill Settlement (Modules & Billing)
1. Owner opens `/app/modules`.
2. Backend `BillingService.getDetails()` ensures at most **one** `OPEN` pending bill exists whenever the subscription is `TRIALING`, `PAST_DUE`, or expired.
3. UI displays the **Pending Monthly Bill** card with invoice number (`SAAS-...`), due date, amount, and **`Pay bill now`** button.
4. On Razorpay or Cashfree payment:
   - Server verifies cryptographic HMAC signature (Razorpay) or queries gateway `PAID` status (Cashfree).
   - Inside a locked transaction (`SELECT ... FOR UPDATE`), the `OPEN` bill transitions to `PAID`, `payment_transactions` records `PAID`, and `tenant_subscriptions` becomes `ACTIVE`.
   - On failure/dismissal, the bill remains `OPEN` so the user can retry.

## 3. Core Operational Flows
- **Order-to-Cash:** Customer → Sales Order (`DRAFT` → `SUBMITTED` → `APPROVED` reserves stock) → Invoice (`POST /from-order/{id}`) → Payment (`POST /{id}/payments`) → Printable HTML document (`GET /{id}/document`). Auto-posts GL journals when `ACCOUNTING` is enabled.
- **Procure-to-Pay:** Supplier → Purchase Order (`POST /orders`) → Approve (`POST /{id}/approve`) → Receive GRN into stock (`POST /{id}/receive`).
- **Inventory Transfer:** Stock Balance across Warehouses → Inter-warehouse transfer (`POST /api/v1/inventory/stock/transfers`) → Low-stock alert (`GET /alerts/low-stock`).

---

## Related Documentation
- [Modules Overview](modules-overview.md)
- [Endpoint Reference](../api/endpoint-reference.md)
- [Migrations & Data Integrity](../database/migrations.md)
