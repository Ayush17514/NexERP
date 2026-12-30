# NexERP — Comprehensive Application Loophole, Abuse, Exploitation & Risk Audit

> **Audit Mode:** Strictly READ-ONLY static source-code & configuration investigation. No application source files were modified, no production data was touched, no live financial transactions were executed, and no credentials or secrets are disclosed in this document.
>
> **Audit Date:** December 28, 2026  
> **Scope:** Full-stack monorepo (`backend/` Spring Boot 4 / Java 21 / PostgreSQL + `frontend/` React 19 / TypeScript / Vite + `database/` + deployment configs `application-*.yml`, `vercel.json`, `Dockerfile`, `docker-compose.yml`).

---

## 1. Executive Summary

NexERP has a **strong architectural baseline** in several critical areas: composite tenant-scoped database foreign keys, live per-request RBAC/entitlement loading in `JwtAuthenticationFilter`, pinned `HS256` JWT validation with constant-time HMAC checks, `BigDecimal`/`NUMERIC(19,2)` monetary storage, `Redirect.NEVER` on outbound HTTP clients, and no `dangerouslySetInnerHTML`/`eval()` usage in React.

However, this independent adversarial audit **confirmed 34 concrete loopholes, vulnerabilities, policy contradictions, and operational risks** across financial integrity, access control, authentication, privacy, ethics, and infrastructure. **Several are launch-blocking (`Critical`):**

- **6 Critical** — immediate free-access/revenue loss, vertical privilege escalation to `OWNER`, and API key fail-open to full `ADMIN`
- **13 High** — double-charge/stale-order billing flaws, signature-only Razorpay verification, silently rolled-back brute-force lockouts, public bundling of internal audit docs, forged webhook signatures, unlimited credit notes, concurrent invoice overpayment, plaintext reset-token logging, and missing Vercel security headers
- **11 Medium** — `AUDIT` module suppressible, hardcoded FX rates, un-voided bills on cancel, HR leave self-approval, SSRF DNS rebinding/CIDR gaps, unrate-limited slug enumeration, missing GST disclosure, and `http://` webhooks contradicting policy
- **4 Low / Informational** — log-injection header hygiene, `docker-compose.yml` mismatches, floating Docker tags, and stale `"Cashfree"` copy

> **Bottom Line:** NexERP is **NOT yet ready for unrestricted public paid launch** until the **P0** and **P1** items in Section 16 are closed. The single biggest surprise of this audit is that a newly registered tenant **never receives a `tenant_subscriptions` row**, and every entitlement gate calls `.orElse(true)` — granting **permanent, lifetime free access to every paid ERP module** for any user who never visits `/app/modules`.

---

## 2. Overall Application Risk Assessment

| Domain | Risk Rating | Primary Driver |
| --- | :---: | --- |
| **Financial & Revenue Integrity** | **CRITICAL** | Missing subscription row `.orElse(true)` (`.FIN-01`), post-payment module free-ride (`FIN-02`), stale/multi-order settlement (`FIN-03`), signature-only Razorpay verify (`FIN-05`) |
| **RBAC & Privilege Escalation** | **CRITICAL** | `ADMIN` can self-promote to `OWNER` (`RBAC-02`), grant arbitrary permissions (`RBAC-01`), mint `ADMIN`-equivalent API keys via typo/scope (`RBAC-03`) |
| **Authentication & Session Security** | **HIGH** | Rolled-back lockout & failed login logs (`SEC-01`), `localStorage` tokens (`SEC-05`), no refresh reuse detection / reset session revoke (`SEC-03`), plaintext reset token logging (`SEC-02`) |
| **Information Disclosure & Privacy** | **HIGH** | Internal security/legal audit docs eagerly bundled into public JS (`PRIV-01`), discarded registration PII contradicting Privacy Policy (`PRIV-02`), no registration consent checkbox (`PRIV-03`) |
| **Ethical & Consumer Protection** | **HIGH** | `CANCELLED` revokes paid access immediately while UI shows future end date (`ETH-01`), undisclosed fixed FX rates (`FIN-09`), missing GST disclosure (`ETH-02`) |
| **Infrastructure & Operations** | **HIGH** | Unbounded rate-limit map + missing proxy IP strategy (`SEC-04`), `dev` default profile (`SEC-06`), missing Vercel headers (`SEC-07`), Hikari pool of 5 (`OPS-01`) |
| **Core Multi-Tenant Isolation** | **LOW** | Strong existing protections (`tenant_id` scoping + composite FKs verified across inspected repositories) |

```mermaid
flowchart LR
  Attacker["Malicious User / Insider / Fraudster"] --> FE["Vercel SPA (No CSP/HSTS, localStorage JWT)"]
  Attacker --> API["Render API (Spring Boot 4, Free Tier, Hikari=5)"]
  API --> Auth["Auth/RateLimit (No proxy IP, Lockout rollback)"]
  API --> RBAC["RBAC / API Keys (Self-assign OWNER, Scope fail-open)"]
  API --> Billing["Billing / Modules (.orElse(true), Free-ride, Multi-order)"]
  API --> WH["Webhooks (secretPrefix HMAC, DNS rebinding)"]
  Billing --> RZP["Razorpay (Sig-only check, No capture API call)"]
  API --> DB["Supabase Postgres 17 (Strong tenant_id FKs)"]
```

---

## 3. Complete Loophole Register

| ID | Category | Severity | Evidence | Title |
| --- | --- | :---: | :---: | --- |
| **FIN-01** | Revenue / Business logic | Critical | Confirmed | Trial-less permanent free access bypass (`tenant_subscriptions` missing → `.orElse(true)`) |
| **FIN-02** | Revenue / Business logic | Critical | Confirmed | Post-payment module enable/disable free-ride loophole |
| **FIN-03** | Financial / Revenue | Critical | Confirmed | Stale order price lock-in & duplicate settlement across multiple Razorpay orders |
| **RBAC-01** | Permissions / Security | Critical | Confirmed | Vertical privilege escalation via `RoleService.createRole` / `assignPermissions` |
| **RBAC-02** | Permissions / Security | Critical | Confirmed | Self-promotion to `OWNER`, last-owner lockout & owner email takeover via `UserService` |
| **RBAC-03** | Permissions / Security | Critical | Confirmed | API key `scope` fails open to full `ADMIN` permissions (and `ROLE_ADMIN`) |
| **FIN-04** | Financial / Security | High | Confirmed | Billing webhook replay, non-Razorpay signature format & unverified period extension |
| **FIN-05** | Financial / Security | High | Confirmed | Razorpay verification checks signature only (never verifies captured status/amount via API) |
| **FIN-06** | Revenue / Business logic | High | Confirmed | Unlimited repeat free trials (no email verification, CAPTCHA, or trial history) |
| **FIN-07** | Financial / Business logic | High | Confirmed | Unlimited cumulative credit notes against a single invoice |
| **FIN-08** | Financial / Business logic | High | Confirmed | Concurrent payment overpayment race condition in `InvoiceService.recordPayment` |
| **SEC-01** | Security / Administrative | High | Confirmed | Failed login audit logs & account lockout silently rolled back by `@Transactional` |
| **SEC-02** | Security / Operational | High | Confirmed | Plaintext password reset & verification tokens logged when `NEXERP_RESEND_API_KEY` is unset |
| **SEC-03** | Security | High | Confirmed | No refresh token reuse detection, no session revocation on password reset & single-use TOCTOU |
| **SEC-04** | Security / Infrastructure | High | Confirmed | Unbounded `RateLimitFilter` map (OOM), missing proxy IP resolution & unthrottled auth endpoints |
| **SEC-05** | Security | High | Confirmed | JWT access & refresh tokens stored in `localStorage` (XSS theft surface) |
| **SEC-06** | Security / Infrastructure | High | Confirmed | Default profile in `application.yaml` is `dev` (seeds demo accounts & skips startup validator) |
| **SEC-07** | Security / Legal | High | Confirmed | Privacy Policy claims CSP/HSTS/X-Frame-Options, but `frontend/vercel.json` sets zero headers |
| **SEC-08** | Security / Administrative | High | Confirmed | Webhook HMAC computed with public `secretPrefix` & predictable rule UUID |
| **PRIV-01** | Privacy / Security | High | Confirmed | Internal "hidden" security & legal audit reports eagerly bundled into public JS bundle |
| **PRIV-02** | Privacy / Legal / Ethical | High | Confirmed | `RegisterPage` collects & validates `industry`/`gstin`/`phone`/`city`, then silently discards them |
| **PRIV-03** | Legal / Ethical | High | Confirmed | No consent checkbox or policy links during registration / payment |
| **ETH-01** | Ethical / Legal | High | Confirmed | Immediate access revocation on cancel while UI states `Access ends <future date>` |
| **FIN-09** | Financial / Ethical | Medium | Confirmed | Hardcoded FX rates (`INR=85`) undisclosed at checkout & mixed USD/INR invoice storage |
| **FIN-10** | Financial / Business logic | Medium | Confirmed | Non-locking `cancel()` leaves `OPEN` bills & `INITIATED` orders able to reactivate subscription |
| **FIN-11** | Financial / Business logic | Medium | Confirmed | Missing `@Valid` on PO items, unbounded `taxRate` (`999.99%`), and unfloored `$0.00` unit price |
| **FIN-12** | Business logic / Operational | Medium | Confirmed | Non-locking `StockBalance` updates & `DocumentSequenceService` first-row race condition |
| **RBAC-04** | Administrative / Ethical | Medium | Confirmed | `AUDIT` is a paid non-core module — OWNER/ADMIN can hide audit logs via API |
| **RBAC-05** | Administrative | Medium | Confirmed | Missing audit logging on `toggleWebhook` and `toggleRule` |
| **RBAC-06** | Permissions / Business logic | Medium | Confirmed | HR leave self-approval allowed (`HrEmployee` has no `user_id` link or self-check) |
| **SEC-09** | Security | Medium | Confirmed | Webhook SSRF guard gaps (DNS rebinding TOCTOU, single-IP check, CIDR gaps) + `http://` allowed |
| **SEC-10** | Security / Operational | Medium | Confirmed | Unauthenticated, unrate-limited tenant slug enumeration (`GET /api/v1/tenants/check-slug`) |
| **OPS-01** | Operational / Infrastructure | Medium | Confirmed | HikariCP `maximum-pool-size: 5` + Flyway disabled by default in prod |
| **ETH-02** | Ethical / Legal | Medium | Confirmed | Missing GST/tax disclosure at checkout & incomplete legal entity / Grievance Officer details |
| **SEC-11** | Security | Medium | Confirmed | Login enumeration, BCrypt timing side-channel, permanent lockout DoS & `InvoicesPage` `document.write` |
| **OPS-02** | Operational / Security | Low | Confirmed | Unbounded workflow/webhook fan-out, dead `conditionExpr`, `CorrelationIdFilter` CRLF, `docker-compose.yml` & Dockerfile gaps, stale `"Cashfree"` copy |

---

## 4. Detailed Findings

*(All Critical & High findings plus key Medium/Low findings follow the required 10-point structure.)*

---

### FIN-01 — Trial-Less Permanent Free Access Bypass (`tenant_subscriptions` Missing → `.orElse(true)`)

**Category:** Revenue / Business logic  
**Severity:** Critical  
**Evidence status:** Confirmed  
**Exploitability:** Easy (trivial — just never open `/app/modules`)  
**Attacker profile:** Any newly registered customer or competitor  
**Affected components:** `TenantRegistrationService`, `JwtAuthenticationFilter`, `ApiKeyAuthenticationFilter`, `ModuleSubscriptionService`, `BillingService`

**1. Description**  
Registration never creates a `tenant_subscriptions` row, and all three backend entitlement checks fail **open** (`.orElse(true)`) when that row is missing.

**2. Expected behaviour**  
Every tenant should receive a `tenant_subscriptions` row (`TRIALING`, `trial_ends_at = now + 14 days`) atomically at registration, and all entitlement gates must fail **closed** (`.orElse(false)`) when missing.

**3. Actual behaviour**  
`BillingService.getDetails` lazily creates the 14-day trial only the first time `/api/v1/billing/subscription` is called. Until then, paid modules stay unlocked forever with no expiration clock ticking.

**4. Technical evidence**  
- `backend/src/main/java/com/nexerp/platform/tenant/service/TenantRegistrationService.java` (`register`, lines 76–164 — no subscription creation)
- `backend/src/main/java/com/nexerp/platform/security/JwtAuthenticationFilter.java` (lines 104–106 — `.orElse(true)`)
- `backend/src/main/java/com/nexerp/platform/security/ApiKeyAuthenticationFilter.java` (lines 81–83 — `.orElse(true)`)
- `backend/src/main/java/com/nexerp/platform/module/service/ModuleSubscriptionService.java` (`toggleModule`, lines 146–148 — `.orElse(true)`)
- `backend/src/main/java/com/nexerp/platform/billing/service/BillingService.java` (`getDetails`, lines 86–92 — lazy creation)

**5. Exploitation scenario**  
Register via `POST /api/v1/tenants/register` with all paid modules in `selectedModules`. Use `/app/inventory`, `/app/accounting`, `/app/crm`, `/app/hr`, etc. forever without ever calling `/api/v1/billing/subscription`. Even months later, the day the tenant finally visits `/app/modules`, it gets a brand-new 14-day free trial.

**6. Impact**  
**100% revenue leakage** for any tenant that skips the billing page. Application-wide financial exposure.

**7. Existing protections**  
Once a `tenant_subscriptions` row exists, `TenantSubscription.isEntitled(now)` enforces live entitlement checks properly.

**8. Recommended solution**  
1. Create the `tenant_subscriptions` row inside `TenantRegistrationService.register()` within the same `@Transactional` boundary.  
2. Change `.orElse(true)` → `.orElse(false)` in `JwtAuthenticationFilter`, `ApiKeyAuthenticationFilter`, and `ModuleSubscriptionService.toggleModule`.  
3. Run a one-time SQL backfill in Supabase inserting `TRIALING` rows for any existing tenant lacking one.

**9. Verification**  
Register a new org via API, assert a row exists in `tenant_subscriptions`, then delete it in an isolated test DB and assert paid-module API requests return `403`.

**10. Related weaknesses**  
Combines with **FIN-02** (post-payment free-ride), **FIN-06** (unlimited trials), and **OPS-01** (Flyway disabled).

---

### FIN-02 — Post-Payment Module Enable/Disable Free-Ride Loophole

**Category:** Revenue / Business logic  
**Severity:** Critical  
**Evidence status:** Confirmed  
**Exploitability:** Easy (3 clicks in `/app/modules`)  
**Attacker profile:** Paying customer exploiting subscription rules  
**Affected components:** `ModuleSubscriptionService`, `BillingService`, `ModulesPage.tsx`

**1. Description**  
While a tenant is `ACTIVE` for the current period, enabling additional paid modules does not trigger proration or payment — it checks only whether *the subscription* is active, not whether *that specific module* was paid for.

**2. Expected behaviour**  
Enabling a paid module while on an active paid plan should require **Pay-Before-Enable** (prorated Razorpay checkout for remaining days of the current period) or record immutable usage-based metering billed regardless of later disabling.

**3. Actual behaviour**  
`toggleModule` activates any paid module (plus its prerequisites) immediately while `sub.isEntitled(now)` is `true`, and `ensureOrSyncPendingBill` refuses to create an `OPEN` bill because `isPaidThroughCurrentPeriod(sub, now)` is `true`.

**4. Technical evidence**  
- `backend/src/main/java/com/nexerp/platform/module/service/ModuleSubscriptionService.java` (`toggleModule`, lines 143–166)
- `backend/src/main/java/com/nexerp/platform/billing/service/BillingService.java` (`getDetails`, lines 94–97; `ensureOrSyncPendingBill`, lines 375–382)

**5. Exploitation scenario**  
Pay for the cheapest paid module (`AUDIT`, `$12/mo` or `$115.20/yr` annual with 20% discount). Immediately enable `INVENTORY` (`$19`), `WAREHOUSES` (`$15`), `PROCUREMENT` (`$24`), `SALES` (`$24`), `INVOICING` (`$19`), and `ACCOUNTING` (`$29`) — gaining `$130/mo` of value free for the entire paid period. Disable them right before renewal and repeat.

**6. Impact**  
Up to **90%+ revenue loss per paying customer**; unfair to honest customers.

**7. Existing protections**  
Prerequisites are auto-enabled; disabling a parent module is blocked while dependents remain active.

**8. Recommended solution**  
Implement **Pay-Before-Enable**: track `paid_modules` / per-module entitlement periods on `tenant_modules` (or an add-on invoice table). When `sub.status == ACTIVE && currentPeriodEnd > now`, activating a new paid module creates a prorated Razorpay order and enables the module **only** after server-verified payment.

**9. Verification**  
Pay for `AUDIT`, call `PUT /api/v1/modules/ACCOUNTING {"enabled":true}`, and confirm HTTP `402`/`409` or a required Razorpay upgrade checkout instead of immediate activation.

**10. Related weaknesses**  
Combines with **FIN-03** (stale order bait-and-switch) and **RBAC-04** (`AUDIT` module toggle).

---

### FIN-03 — Stale Order Price Lock-In & Duplicate Settlement Across Multiple Razorpay Orders

**Category:** Financial / Revenue  
**Severity:** Critical  
**Evidence status:** Confirmed  
**Exploitability:** Moderate (requires timing or two tabs)  
**Attacker profile:** Malicious customer or unlucky double-clicking user  
**Affected components:** `BillingService`, `BillingController`

**1. Description**  
Two defects affect the same `OPEN` invoice:
1. A tenant can generate a Razorpay order for 1 cheap module, enable expensive modules *before* paying, and settle the old cheap order to unlock the full suite for a full month/year.
2. Calling `POST /api/v1/billing/razorpay/create-order` twice leaves two valid Razorpay orders (`order_A`, `order_B`) linked to the same `OPEN` invoice. `settleVerifiedRazorpayOrder` never checks `bill.getStatus() == BillingInvoice.Status.PAID`, so paying both orders settles both and double-charges the customer.

**2. Expected behaviour**  
Order creation must supersede/cancel previous `INITIATED` orders for the same invoice, snapshot the exact paid module codes onto the order/invoice, and settlement must reject any invoice already `PAID` (triggering refund alerting if the gateway captured funds).

**3. Actual behaviour**  
`prepareRazorpayOrder` mutates the single `OPEN` bill via `open.updateOpenBill(...)` without invalidating prior `INITIATED` orders, and `settleVerifiedRazorpayOrder` only checks `tx.getStatus() == PAID || invoiceRepository.existsByExternalReference(paymentId)`.

**4. Technical evidence**  
- `backend/src/main/java/com/nexerp/platform/billing/service/BillingService.java` (`prepareRazorpayOrder`, lines 108–178; `settleVerifiedRazorpayOrder`, lines 214–265)

**5. Exploitation scenario**  
- *Underpayment:* Create annual order for 1 module → enable all modules → pay old order → `sub.status = ACTIVE` for 1 year with all modules unlocked.  
- *Double charge:* Open checkout in two tabs → pay both → `bill.markPaid` overwrites `externalReference` with the second `paymentId`, silently hiding the first payment reference from the invoice row.

**6. Impact**  
Direct revenue loss (bait-and-switch) AND direct customer overcharging / chargeback & reputational damage (double settlement).

**7. Existing protections**  
Pessimistic locking (`subscription -> payment_tx -> invoice`), `UNIQUE (provider, external_order_id)`, and `409 Conflict` if `create-order` is called *after* `sub` is already `ACTIVE`.

**8. Recommended solution**  
1. Snapshot `included_module_codes` into `payment_transactions` (JSON/text) at order creation; verify active modules match (or enable *only* the snapshotted modules) on settlement.  
2. Check `if (bill.getStatus() == PAID)` inside `settleVerifiedRazorpayOrder` — log/flag for automatic Razorpay refund instead of overwriting `externalReference`.  
3. Mark older `INITIATED` orders `EXPIRED` when a new order is prepared.

**9. Verification**  
Create two orders on one `OPEN` bill, settle order 1, assert order 2 settlement is rejected with duplicate-payment handling rather than mutating `bill.externalReference`.

**10. Related weaknesses**  
Combines with **FIN-02** and **FIN-05**.

---

### RBAC-01 — Vertical Privilege Escalation via `RoleService.createRole` & `assignPermissions`

**Category:** Permissions / Security  
**Severity:** Critical  
**Evidence status:** Confirmed  
**Exploitability:** Easy (single API call)  
**Attacker profile:** Compromised/malicious `ADMIN` or custom role with `roles.create` / `roles.update`  
**Affected components:** `RoleService`, `RoleController`

**1. Description**  
`createRole` and `assignPermissions` never verify that the acting user actually holds the permissions they are granting, and `assignPermissions` does not prevent an actor from editing their own role or the `ADMIN` system role.

**2. Expected behaviour**  
Enforce **grant ceiling** (a user can only assign permissions they already possess), forbid editing one's own assigned roles, and restrict editing system roles (`ADMIN`, `MANAGER`, `EMPLOYEE`) to `OWNER`.

**3. Actual behaviour**  
Only the `OWNER` system role is protected from direct permission edits. Any user with `PERM_roles.create` or `PERM_roles.update` can grant any permission in the entire `permissions` table.

**4. Technical evidence**  
- `backend/src/main/java/com/nexerp/platform/access/service/RoleService.java` (`createRole`, lines 84–130; `assignPermissions`, lines 176–213)
- `backend/src/main/java/com/nexerp/platform/access/controller/RoleController.java` (lines 46–95)

**5. Exploitation scenario**  
An `ADMIN` (or custom sub-admin role) calls `PUT /api/v1/roles/{ownRoleId}/permissions` with all permissions (`hr.manage`, `accounting.post`, `audit.view`, `automation.manage`, `roles.assign`, etc.). `JwtAuthenticationFilter` loads the new permissions immediately on the very next request.

**6. Impact**  
Complete breakdown of tenant RBAC and least privilege.

**7. Existing protections**  
`OWNER` system role permissions cannot be edited directly; system roles cannot be renamed/deleted; lookups are scoped by `tenantId`.

**8. Recommended solution**  
In both `createRole` and `assignPermissions`, verify `actorPermissions.containsAll(requestedCodes)` (unless actor holds `OWNER`), reject modifying the actor's own role, and block non-`OWNER` edits to system roles.

**9. Verification**  
Give a test role only `roles.update`, attempt to add `accounting.post`, confirm `403 Forbidden`.

**10. Related weaknesses**  
Combines with **RBAC-02** (assigning `OWNER`) and **RBAC-03** (API key escalation).

---

### RBAC-02 — Self-Promotion to `OWNER`, Last-Owner Lockout & Owner Email Takeover via `UserService`

**Category:** Permissions / Security / Administrative  
**Severity:** Critical  
**Evidence status:** Confirmed  
**Exploitability:** Easy (single API call)  
**Attacker profile:** Malicious/compromised `ADMIN` or user with `users.create` / `users.update` / `roles.assign`  
**Affected components:** `UserService`, `UserController`

**1. Description**  
`UserService` lacks hierarchy protections around the `OWNER` role:
- `assignRoles` allows non-`OWNER` users to assign `OWNER` to themselves or others, or remove `OWNER` from the last owner.
- `createUser` allows creating a new user directly with the `OWNER` role using only `PERM_users.create` (bypassing `PERM_roles.assign`).
- `updateUser` and `deactivateUser` allow an `ADMIN` to change an `OWNER`'s email (instant password-reset takeover) or deactivate the last `OWNER`.

**2. Expected behaviour**  
Only an `OWNER` may assign/revoke `OWNER`, edit/deactivate another `OWNER`, or modify an `OWNER`'s email; block self-role modification; and forbid removing/deactivating the last active `OWNER` in any tenant.

**3. Actual behaviour**  
Only self-deactivation (`userId.equals(actorUserId)`) is blocked.

**4. Technical evidence**  
- `backend/src/main/java/com/nexerp/platform/user/service/UserService.java` (`createUser` lines 70–121; `updateUser` lines 125–168; `deactivateUser` lines 172–199; `assignRoles` lines 203–233)

**5. Exploitation scenario**  
An `ADMIN` calls `PUT /api/v1/users/{selfId}/roles` with the `OWNER` role ID (from `GET /api/v1/roles`), or calls `PUT /api/v1/users/{ownerId}` changing the owner's email to `attacker@example.com` and triggers password reset to take over the organization permanently.

**6. Impact**  
Full organizational account takeover and permanent lockout of legitimate business owners.

**7. Existing protections**  
Cross-tenant role IDs are blocked by `roleRepository.findAllByTenant_IdAndIdIn`.

**8. Recommended solution**  
Add a centralized `assertCanManageTargetUser(actor, target, requestedRoles)` guard protecting `OWNER` targets, blocking self-role edits, blocking `OWNER` assignment by non-`OWNER`s, and guaranteeing `>= 1` active `OWNER` remains per tenant.

**9. Verification**  
Test as `ADMIN`: assigning `OWNER` to self, creating user with `OWNER`, editing `OWNER` email, and deactivating last `OWNER` must all return `403`/`409`.

**10. Related weaknesses**  
Combines with **SEC-03** (password reset doesn't revoke existing sessions) and **RBAC-01**.

---

### RBAC-03 — API Key `scope` Fails Open to Full `ADMIN` Permissions (and `ROLE_ADMIN`)

**Category:** Permissions / Security  
**Severity:** Critical  
**Evidence status:** Confirmed  
**Exploitability:** Easy (trivial typo or `"ADMIN"`)  
**Attacker profile:** User with `automation.manage` or developer making a typo  
**Affected components:** `AutomationService`, `ApiKeyAuthenticationFilter`

**1. Description**  
`CreateApiKeyRequest.scope` accepts any non-blank string with no enum/allowlist validation. `ApiKeyAuthenticationFilter.permissionsForScope()` matches only exact `"READ"` and `"READ_WRITE"`, and its default `else` branch grants the **full ADMIN permission set** (including `users.view`, `roles.view`, `audit.view`, `sales.approve`, `accounting.post`, `automation.manage`). Passing `"ADMIN"` also grants Spring role `ROLE_ADMIN`.

**2. Expected behaviour**  
Strict enum allowlist (`READ`, `READ_WRITE`); fail **closed** (empty permission set / `403`) on any unknown scope; forbid minting an API key with permissions exceeding the creator's own; add optional `expiresAt`.

**3. Actual behaviour**  
Any typo like `"READ_ONLY"`, `"READONLY"`, or `"NONE"` silently grants full administrative API access forever (no expiration).

**4. Technical evidence**  
- `backend/src/main/java/com/nexerp/platform/automation/service/AutomationService.java` (lines 33, 97–108)
- `backend/src/main/java/com/nexerp/platform/security/ApiKeyAuthenticationFilter.java` (lines 86–87, 112–137)

**5. Exploitation scenario**  
An operator requests `"scope": "READ_ONLY"` (or attacker passes `"scope": "ADMIN"`). The minted key authenticates with `users.view`, `roles.view`, `audit.view`, `accounting.post`, `sales.approve`, `automation.manage`, and (for `"ADMIN"`) `ROLE_ADMIN` — allowing it to mint more keys and manage modules/tenant settings.

**6. Impact**  
Silent privilege escalation to near-full tenant control for integrations and third-party contractors.

**7. Existing protections**  
Keys use `SecureRandom`, SHA-256 hashing, active check, tenant status check, and live module entitlement check. Exact `"READ"` scope does restrict to `*.view` only.

**8. Recommended solution**  
Replace `String scope` with an `ApiKeyScope` enum (`READ`, `READ_WRITE`), change default branch in `permissionsForScope` to `Set.of()` (fail closed), verify creator holds all granted permissions, and add `expiresAt`.

**9. Verification**  
POST `{"name":"t","scope":"READ_ONLY"}` must return `400 Bad Request`; any legacy invalid scope in DB must yield zero permissions.

**10. Related weaknesses**  
Combines with **FIN-01** (API key inherits `.orElse(true)` free modules) and **RBAC-05**.

---

### FIN-04 — Billing Webhook Replay, Non-Razorpay Signature Format & Unverified Extension

**Category:** Financial / Security  
**Severity:** High  
**Evidence status:** Confirmed  
**Exploitability:** Moderate (requires webhook secret or captured legitimate webhook)  
**Attacker profile:** Network attacker / insider with webhook log access  
**Affected components:** `BillingController`, `BillingService`

**1. Description**  
`POST /api/v1/billing/webhooks/{provider}` validates custom `X-NexERP-Signature` instead of Razorpay's native `X-Razorpay-Signature`, has no timestamp/event-ID replay protection, uses non-locking lookup, and unconditionally extends `currentPeriodEnd` on `payment_succeeded`/`invoice.paid`/`subscription.charged` without updating any invoice or verifying payment amount.

**2. Expected behaviour**  
Support Razorpay's native `X-Razorpay-Signature` header & event payload, store processed `event_id`s in a unique table for idempotency, verify payment status/amount/order match, and lock the subscription row.

**3. Actual behaviour**  
Replaying a single valid `payment_succeeded` payload repeatedly extends a subscription indefinitely.

**4. Technical evidence**  
- `backend/src/main/java/com/nexerp/platform/billing/controller/BillingController.java` (lines 206–244)
- `backend/src/main/java/com/nexerp/platform/billing/service/BillingService.java` (`handleWebhook`, lines 298–330)

**5. Exploitation scenario**  
Replay one captured webhook event every month to receive infinite free subscription renewals.

**6. Impact**  
Free subscription extensions; real Razorpay webhooks rejected due to header mismatch.

**7. Existing protections**  
Fails closed (`401`) if `NEXERP_BILLING_WEBHOOK_SECRET` is blank; uses constant-time `MessageDigest.isEqual`.

**8. Recommended solution**  
Switch to Razorpay's `X-Razorpay-Signature` + `X-Razorpay-Event-Id`, persist processed event IDs with `UNIQUE` constraint, and tie renewals to verified captured payments.

**9. Verification**  
Submit the same webhook twice; second call must return `200` (no-op) without extending `currentPeriodEnd`.

**10. Related weaknesses**  
Combines with **FIN-05** and **FIN-10**.

---

### FIN-05 — Razorpay Verification Checks Signature Only (No Server-Side Capture/Amount Check)

**Category:** Financial / Security  
**Severity:** High  
**Evidence status:** Confirmed  
**Exploitability:** Moderate  
**Attacker profile:** Fraudster / payment-edge-case abuser  
**Affected components:** `RazorpayPaymentService`, `BillingController`

**1. Description**  
`verifyRazorpayPayment` verifies only `HMAC-SHA256(order_id + "|" + payment_id, keySecret)`. It never calls Razorpay's `GET /v1/payments/{id}` API to confirm the payment is actually **`captured`** (vs `authorized`, `failed`, or `refunded`) and matches the expected `amount`, `currency`, and `order_id`.

**2. Expected behaviour**  
After verifying HMAC signature, fetch payment details server-side from Razorpay API and settle **only** when `status == "captured"` (or `authorized` with auto-capture enabled and matching `amount`/`currency`/`order_id`).

**3. Actual behaviour**  
Marks invoice `PAID` and activates subscription on HMAC match alone.

**4. Technical evidence**  
- `backend/src/main/java/com/nexerp/platform/billing/service/RazorpayPaymentService.java` (`verifySignature`, lines 135–157)
- `backend/src/main/java/com/nexerp/platform/billing/controller/BillingController.java` (lines 142–188)

**5. Exploitation scenario**  
An authorized-but-uncaptured or immediately refunded payment triggers signature-valid activation while no settled funds reach the merchant account.

**6. Impact**  
Loss of collected revenue on uncaptured/refunded/disputed payments.

**7. Existing protections**  
Constant-time HMAC verification and tenant ownership check on `orderId`.

**8. Recommended solution**  
Add `fetchPayment(String paymentId)` in `RazorpayPaymentService` calling `GET https://api.razorpay.com/v1/payments/{id}` and assert `status == "captured"`, `order_id`, `amount`, and `currency` match `PaymentTransaction`.

**9. Verification**  
Mock `status = "authorized"` / wrong amount in unit test; assert settlement is rejected without activating subscription.

**10. Related weaknesses**  
Combines with **FIN-03**.

---

### FIN-06 — Unlimited Repeat Free Trials

**Category:** Revenue / Business logic  
**Severity:** High  
**Evidence status:** Confirmed  
**Exploitability:** Easy  
**Attacker profile:** Price-sensitive/abusive user  
**Affected components:** `TenantRegistrationService`, `TenantController`, `AuthService`

**1. Description**  
Registration checks only slug uniqueness. The same email address can create unlimited new organizations without email verification, CAPTCHA, or trial-eligibility checks.

**2. Expected behaviour**  
Require verified email before granting full trial access, rate-limit registrations properly by real client IP, add reserved slug blocklist, and limit free trials per email domain/address.

**3. Actual behaviour**  
Unlimited 14-day trials via trivial slug changes (`acme-1`, `acme-2`, …).

**4. Technical evidence**  
- `backend/src/main/java/com/nexerp/platform/tenant/service/TenantRegistrationService.java` (lines 76–103)
- `backend/src/main/java/com/nexerp/platform/auth/service/AuthService.java` (no `isEmailVerified()` check)

**5. Exploitation scenario**  
Register a fresh slug every 14 days using the same email address.

**6. Impact**  
Ongoing unpaid infrastructure consumption and permanent trial cycling.

**7. Existing protections**  
Slug uniqueness and strong password policy; `provisionModules` properly fails closed to `PLATFORM` when `selectedModules` is omitted (note: inline comment on line 98 is stale).

**8. Recommended solution**  
Track `trial_consumed_emails`, enforce email verification for paid trial modules, add reserved slug blocklist, and add bot protection (e.g., Turnstile).

**9. Verification**  
Attempt creating 2nd trial workspace with same verified email; verify trial is denied or requires payment.

**10. Related weaknesses**  
Combines with **FIN-01** and **SEC-04**.

---

### FIN-07 — Unlimited Cumulative Credit Notes Against a Single Invoice

**Category:** Financial / Business logic  
**Severity:** High  
**Evidence status:** Confirmed  
**Exploitability:** Easy (for any user with `accounting.post`)  
**Attacker profile:** Dishonest accountant / compromised user  
**Affected components:** `AccountingService`

**1. Description**  
`issueCreditNote` checks only that the *single* credit note's amount is `<= invoice.getTotalAmount()`, never summing previously issued credit notes against that invoice and never locking the invoice row.

**2. Expected behaviour**  
Lock the invoice (`PESSIMISTIC_WRITE`) and assert `existingCreditNotesSum + newAmount <= invoice.totalAmount`.

**3. Actual behaviour**  
Repeatedly posting credit notes each equal to `invoice.totalAmount` succeeds indefinitely and auto-posts `DR 4100 Sales Returns / CR 1200 AR` every time.

**4. Technical evidence**  
- `backend/src/main/java/com/nexerp/accounting/service/AccountingService.java` (`issueCreditNote`, lines 263–315)

**5. Exploitation scenario**  
Issue 10 full-value credit notes against one ₹1,00,000 invoice → books falsely show ₹10,00,000 in sales returns and negative accounts receivable.

**6. Impact**  
Severe financial statement distortion, tax reporting errors, and insider fraud concealment.

**7. Existing protections**  
Blocks `VOID` invoices and `amount <= 0` DB check (`V8`).

**8. Recommended solution**  
Add `sumIssuedByInvoiceId(tenantId, invoiceId)` with pessimistic lock on the invoice row and reject when cumulative total exceeds `invoice.totalAmount`.

**9. Verification**  
Issue 60% credit note twice against the same invoice; second request must fail with `400 Bad Request`.

**10. Related weaknesses**  
Combines with **FIN-08** (invoice payment race) and **RBAC-01**.

---

### FIN-08 — Concurrent Payment Overpayment Race Condition in `InvoiceService.recordPayment`

**Category:** Financial / Business logic  
**Severity:** High  
**Evidence status:** Confirmed  
**Exploitability:** Moderate (concurrent POST requests)  
**Attacker profile:** User double-clicking or attacker sending parallel requests  
**Affected components:** `InvoiceService`, `InvoiceRepository`

**1. Description**  
`recordPayment` fetches the invoice with non-locking `findByTenant_IdAndId`, checks `amount <= balanceDue`, saves the payment, and updates `amountPaid`. There is no row lock, no `@Version`, and no DB `CHECK (amount_paid <= total_amount)` in `V4`.

**2. Expected behaviour**  
Lock the invoice row with `@Lock(LockModeType.PESSIMISTIC_WRITE)` and enforce `CHECK (amount_paid <= total_amount)` in PostgreSQL.

**3. Actual behaviour**  
Two parallel requests for the full balance both pass the check, double-recording payments and posting duplicate `DR Cash / CR AR` journal entries.

**4. Technical evidence**  
- `backend/src/main/java/com/nexerp/sales/invoice/service/InvoiceService.java` (lines 214–267)
- `backend/src/main/java/com/nexerp/sales/invoice/repository/InvoiceRepository.java` (line 12)

**5. Exploitation scenario**  
Send 2 simultaneous `POST /api/v1/invoices/{id}/payments` for the full invoice amount → `amount_paid = 2 * total_amount`.

**6. Impact**  
Corrupted AR ledger, duplicate cash postings, and erroneous customer balances.

**7. Existing protections**  
Sequential overpayments and `VOID`/`PAID` invoice payments are rejected.

**8. Recommended solution**  
Use `PESSIMISTIC_WRITE` lock in `recordPayment` and add a PostgreSQL `CHECK (amount_paid <= total_amount)` constraint.

**9. Verification**  
Run a concurrent 2-thread test paying full balance simultaneously; exactly 1 must succeed and 1 must fail.

**10. Related weaknesses**  
Combines with **FIN-07** and **FIN-12**.

---

### SEC-01 — Failed Login Audit Logs & Account Lockout Silently Rolled Back by `@Transactional`

**Category:** Security / Administrative  
**Severity:** High  
**Evidence status:** Confirmed  
**Exploitability:** Easy (every failed login triggers it)  
**Attacker profile:** Brute-force attacker  
**Affected components:** `AuthService`, `AuditService`, `UnauthorizedException`

**1. Description**  
`AuthService.login` is `@Transactional` (no `noRollbackFor`), and `AuditService.record` joins the same transaction (`Propagation.REQUIRED`). When login fails and throws `UnauthorizedException` (a `RuntimeException`), Spring rolls back the entire transaction — erasing both the `AUTH_LOGIN_FAILED` / `AUTH_ACCOUNT_LOCKED` audit row **and** the incremented `failedLoginAttempts` counter / `LOCKED` status.

**2. Expected behaviour**  
Failed login counters, lockouts, and security audit logs must persist even when authentication throws `UnauthorizedException`.

**3. Actual behaviour**  
Account lockout **never fires**, and failed login attempts leave **zero trace** in `audit_logs`.

**4. Technical evidence**  
- `backend/src/main/java/com/nexerp/platform/auth/service/AuthService.java` (lines 68, 83–110)
- `backend/src/main/java/com/nexerp/platform/audit/service/AuditService.java` (line 24)
- `backend/src/main/java/com/nexerp/common/exception/UnauthorizedException.java` (line 5)

**5. Exploitation scenario**  
Attempt unlimited password guesses against any account across rotating IPs (or slowly below the rate limit); counter resets to 0 on every failed login and no audit record is saved.

**6. Impact**  
Account lockout control is completely ineffective; zero forensic visibility into credential stuffing.

**7. Existing protections**  
Per-IP rate limit (10 req/min) in `RateLimitFilter` (currently degraded behind proxy — see **SEC-04**).

**8. Recommended solution**  
Annotate `AuditService.record` with `@Transactional(propagation = Propagation.REQUIRES_NEW)` and add `noRollbackFor = UnauthorizedException.class` on `AuthService.login` (or persist lockout state in a `REQUIRES_NEW` helper).

**9. Verification**  
Submit 5 bad passwords in an integration test; verify `audit_logs` contains 5 `AUTH_LOGIN_FAILED` rows and user status becomes `LOCKED` (with auto-unlock TTL per **SEC-11**).

**10. Related weaknesses**  
Combines with **SEC-04** (rate-limit gaps) and **RBAC-04**.

---

### SEC-02 — Plaintext Password Reset & Verification Tokens Logged When `NEXERP_RESEND_API_KEY` Is Unset

**Category:** Security / Operational  
**Severity:** High  
**Evidence status:** Confirmed  
**Exploitability:** Easy (for anyone with log read access in misconfigured prod)  
**Attacker profile:** Log viewer / compromised CI/monitoring vendor  
**Affected components:** `EmailService`, `application-prod.yml`, `SecurityStartupValidator`

**1. Description**  
`NEXERP_RESEND_API_KEY` defaults to empty string in `application-prod.yml`. When unset, `EmailService.send()` logs the **entire reset/verification link containing the raw single-use token** at `WARN` level.

**2. Expected behaviour**  
Never log raw tokens or secret URLs in production. Refuse to log URLs outside `dev`/`test` profiles, and warn (or fail fast) in `SecurityStartupValidator`.

**3. Actual behaviour**  
Full reset URL is written to stdout/Render logs.

**4. Technical evidence**  
- `backend/src/main/java/com/nexerp/platform/notification/service/EmailService.java` (lines 62–66)
- `backend/src/main/resources/application-prod.yml` (lines 37–39)
- `backend/src/main/java/com/nexerp/platform/security/SecurityStartupValidator.java` (lines 27–39)

**5. Exploitation scenario**  
Trigger password reset for `owner@victim.com` when Resend isn't configured; anyone viewing Render logs copies the URL and takes over the account.

**6. Impact**  
Full account takeover of any user (including `OWNER`).

**7. Existing protections**  
Tokens are 32-byte `SecureRandom`, SHA-256 hashed in DB, 30m TTL.

**8. Recommended solution**  
Gate token logging strictly behind `@Profile("dev")` or remove it completely; log only recipient hash/domain and status in `prod`.

**9. Verification**  
Run with `prod` profile and blank Resend key; confirm logs contain no token query parameter.

**10. Related weaknesses**  
Combines with **SEC-03** and **SEC-06**.

---

### SEC-03 — No Refresh Token Reuse Detection, No Session Revocation on Password Reset & Single-Use TOCTOU

**Category:** Security  
**Severity:** High  
**Evidence status:** Confirmed  
**Exploitability:** Moderate  
**Attacker profile:** Attacker with stolen refresh token or racing requests  
**Affected components:** `RefreshTokenService`, `AuthActionTokenService`, `AuthService`

**1. Description**  
1. Reusing a revoked refresh token fails with `401` without revoking the active descendant token family.  
2. `resetPassword()` does **not** revoke active refresh tokens, does not invalidate other pending reset tokens, and does not check if the user/tenant is `INACTIVE`.  
3. Neither `rotate()` nor `resetPassword()`/`verifyEmail()` uses pessimistic locking or atomic `UPDATE ... WHERE used_at IS NULL`.

**2. Expected behaviour**  
Track token family ID (revoke entire family on reuse), revoke all refresh tokens on password reset, and lock/conditionally update single-use tokens atomically.

**3. Actual behaviour**  
Stolen refresh tokens survive password resets for up to 7 days; concurrent requests can double-rotate tokens.

**4. Technical evidence**  
- `backend/src/main/java/com/nexerp/platform/auth/service/RefreshTokenService.java` (lines 46–71)
- `backend/src/main/java/com/nexerp/platform/auth/service/AuthActionTokenService.java` (lines 99–126, 157–178)

**5. Exploitation scenario**  
Victim detects suspicious access and resets password; attacker holding an old refresh token continues minting fresh JWTs for up to 7 days.

**6. Impact**  
Persistent account compromise after remediation.

**7. Existing protections**  
`JwtAuthenticationFilter` checks live user/tenant status & roles per request. Tokens are SHA-256 hashed.

**8. Recommended solution**  
Add `revokeAllForUser(userId)` inside `resetPassword()`, add `family_id` reuse detection to `RefreshToken`, and use `PESSIMISTIC_WRITE` or conditional atomic `UPDATE` for rotation/redemption.

**9. Verification**  
Issue refresh token → reset password → attempt `/api/v1/auth/refresh` with old token → must return `401`.

**10. Related weaknesses**  
Combines with **SEC-05** (`localStorage` token theft) and **RBAC-02**.

---

### SEC-04 — Unbounded `RateLimitFilter` Map (OOM), Missing Proxy IP Resolution & Unthrottled Auth Endpoints

**Category:** Security / Infrastructure / Operational  
**Severity:** High  
**Evidence status:** Confirmed  
**Exploitability:** Easy  
**Attacker profile:** Unauthenticated remote attacker / bot  
**Affected components:** `RateLimitFilter`, `application-prod.yml`, `vercel.json`

**1. Description**  
1. `requestWindows` is an unbounded `ConcurrentHashMap` with zero eviction/TTL cleanup (memory leak → OOM).  
2. `application-prod.yml` does not set `server.forward-headers-strategy`, so behind Vercel/Render proxies `getRemoteAddr()` resolves to the proxy IP — **all users globally share one bucket** (10 logins/min, 5 registrations/min worldwide).  
3. Omits `forgot-password`, `reset-password`, `verify-email`, `check-slug`, and all API-key endpoints.  
4. Uses raw `request.getRequestURI()` without canonicalization (bypassable via `//api/v1/auth/login`).

**2. Expected behaviour**  
Bounded LRU/TTL cache (e.g., Caffeine or Redis), trusted proxy header resolution, canonicalized URI matching, and limits on all sensitive auth/public endpoints.

**3. Actual behaviour**  
One attacker sending 10 bad logins/min locks out **every user on the planet** from logging in.

**4. Technical evidence**  
- `backend/src/main/java/com/nexerp/platform/security/RateLimitFilter.java` (lines 32–99)
- `backend/src/main/resources/application-prod.yml` (no `forward-headers-strategy`)

**5. Exploitation scenario**  
Loop `POST /api/v1/auth/login` 10 times/min → global login outage across all tenants. Flood `/api/v1/auth/forgot-password` → email bombing / Resend quota burn.

**6. Impact**  
Platform-wide denial of service, JVM OOM crash, and email quota exhaustion.

**7. Existing protections**  
`getRemoteAddr()` prevents direct `X-Forwarded-For` spoofing today; synchronized bucket updates; returns `429` with `Retry-After: 60`.

**8. Recommended solution**  
Configure `server.forward-headers-strategy: framework` (with trusted proxy config), switch `requestWindows` to a bounded Caffeine cache with `expireAfterAccess(2m)` + `maximumSize(50_000)`, reuse `normalizePath()`, and cover `forgot-password`, `reset-password`, `verify-email`, and `check-slug`.

**9. Verification**  
Send `POST //api/v1/auth/login` 15 times and confirm `429`; test distinct `X-Forwarded-For` behind Render proxy get isolated buckets.

**10. Related weaknesses**  
Combines with **SEC-01**, **SEC-10**, and **OPS-01**.

---

### SEC-05 — JWT Access & Refresh Tokens Stored in `localStorage`

**Category:** Security  
**Severity:** High  
**Evidence status:** Confirmed  
**Exploitability:** Moderate (requires XSS or malicious extension/script)  
**Attacker profile:** XSS attacker / malicious browser extension / compromised 3rd-party SDK  
**Affected components:** `frontend/src/api/client.ts`, `AuthContext.tsx`

**1. Description**  
Both `nexerp_access_token` and `nexerp_refresh_token` are persisted in `localStorage`, readable by any JavaScript running on the origin (including dynamically loaded payment scripts if compromised).

**2. Expected behaviour**  
Store refresh tokens in `HttpOnly; Secure; SameSite=Lax/Strict` cookies (keeping short-lived access tokens in memory only).

**3. Actual behaviour**  
Tokens sit in plaintext inside `localStorage`.

**4. Technical evidence**  
- `frontend/src/api/client.ts` (lines 1–33)
- `frontend/src/context/AuthContext.tsx` (lines 66–77, 108–119)

**5. Exploitation scenario**  
Any future XSS (e.g., via `InvoicesPage` or compromised script) exfiltrates both tokens, granting 7-day persistent access even after closing the tab.

**6. Impact**  
Silent long-term session hijacking.

**7. Existing protections**  
No `dangerouslySetInnerHTML`/`eval` in React; Privacy Policy §6 discloses `localStorage` usage.

**8. Recommended solution**  
Move refresh tokens to `HttpOnly; Secure; SameSite=Lax` cookies (and add CSRF protection for cookie-authenticated refresh endpoints).

**9. Verification**  
Inspect browser DevTools → Application → Local Storage after login; refresh token must no longer appear.

**10. Related weaknesses**  
Combines with **SEC-03**, **SEC-07** (no frontend CSP), and **SEC-11** (`document.write`).

---

### SEC-06 — Default Profile in `application.yaml` Is `dev`

**Category:** Security / Infrastructure  
**Severity:** High  
**Evidence status:** Confirmed  
**Exploitability:** Easy (only requires omitting env var in a deploy)  
**Attacker profile:** Opportunistic attacker on misconfigured deploy  
**Affected components:** `application.yaml`, `application-dev.yml`, `DevDataSeeder`, `SecurityStartupValidator`

**1. Description**  
`application.yaml` hardcodes `spring.profiles.active: dev`. If any staging/prod container omits `SPRING_PROFILES_ACTIVE=prod`, it silently boots with the committed dev JWT secret fallback, bypasses `SecurityStartupValidator`, and seeds `acme-corp` demo accounts with well-known passwords.

**2. Expected behaviour**  
Fail-closed default (`prod` or no default profile requiring explicit `SPRING_PROFILES_ACTIVE`).

**3. Actual behaviour**  
Quietly degrades into insecure `dev` mode.

**4. Technical evidence**  
- `backend/src/main/resources/application.yaml` (lines 5–6)
- `backend/src/main/resources/application-dev.yml` (lines 17–21)
- `backend/src/main/java/com/nexerp/config/DevDataSeeder.java` (lines 53–59)
- `backend/src/main/java/com/nexerp/platform/security/SecurityStartupValidator.java` (lines 28–32)

**5. Exploitation scenario**  
Deploy container without `SPRING_PROFILES_ACTIVE` → sign in as seeded `owner@acme.local` or forge HS256 JWTs using the committed dev secret.

**6. Impact**  
Total authentication bypass on misconfigured deployments.

**7. Existing protections**  
When `prod` *is* explicitly set, `SecurityStartupValidator` enforces `>= 32` byte non-dev JWT secret.

**8. Recommended solution**  
Change `application.yaml` default to `prod` (developers opt in to `dev` locally via CLI/IDE/Docker).

**9. Verification**  
Start jar with no env vars; verify startup **fails fast** instead of booting `dev` and seeding demo users.

**10. Related weaknesses**  
Combines with **SEC-02** and **OPS-02**.

---

### SEC-07 — Privacy Policy Claims Security Headers Absent on Vercel SPA

**Category:** Security / Legal  
**Severity:** High  
**Evidence status:** Confirmed  
**Exploitability:** Easy (clickjacking / missing CSP)  
**Attacker profile:** Phishing/clickjacking attacker or regulator reviewing policy accuracy  
**Affected components:** `frontend/vercel.json`, `LegalPage.tsx`

**1. Description**  
Privacy Policy §7 claims `HSTS`, `CSP`, `X-Frame-Options`, and `X-Content-Type-Options` are implemented. Spring Security sets them on **API** responses, but `frontend/vercel.json` has **no `headers` block** — so the SPA HTML document lacks CSP, clickjacking protection, and `nosniff`.

**2. Expected behaviour**  
Configure matching security headers in `frontend/vercel.json`.

**3. Actual behaviour**  
Only `rewrites` exist in `frontend/vercel.json`.

**4. Technical evidence**  
- `frontend/vercel.json` (lines 1–12)
- `frontend/src/pages/LegalPage.tsx` (lines 229–231)

**5. Exploitation scenario**  
Embed `https://nexerp-app.vercel.app/app/modules` inside a malicious `<iframe>` for clickjacking (e.g., tricking an Owner into clicking Cancel or Enable).

**6. Impact**  
Clickjacking, reduced XSS defense, and false security representations in published Privacy Policy.

**7. Existing protections**  
Backend API sets proper headers via Spring Security.

**8. Recommended solution**  
Add a `headers` block in `frontend/vercel.json` for `/(.*)` with `Content-Security-Policy`, `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: strict-origin-when-cross-origin`, and `Strict-Transport-Security`.

**9. Verification**  
Run `curl -I https://nexerp-app.vercel.app/` and confirm all 5 headers are present.

**10. Related weaknesses**  
Combines with **SEC-05** (`localStorage` tokens).

---

### SEC-08 — Webhook HMAC Computed With Public `secretPrefix` & Predictable Rule ID

**Category:** Security / Administrative  
**Severity:** High  
**Evidence status:** Confirmed  
**Exploitability:** Easy (for anyone with `automation.view`)  
**Attacker profile:** Insider / read-only compromised user  
**Affected components:** `WebhookDispatcherService`, `WorkflowEngineService`, `AutomationService`

**1. Description**  
`WebhookDispatcherService.dispatch` signs outbound payloads using `endpoint.getSecretPrefix()` (returned in plaintext by `GET /api/v1/automation/webhooks`!) because the real secret is stored only as a one-way SHA-256 hash. Similarly, `WorkflowEngineService` signs using `"nexerp-rule-" + rule.getId()`.

**2. Expected behaviour**  
Store outbound webhook signing secrets using **authenticated symmetric encryption (AES-256-GCM)** with a server master key from env vars so the server can sign with the real secret without ever exposing it on `GET`.

**3. Actual behaviour**  
Any user with `automation.view` can read the exact HMAC key and forge valid `X-NexERP-Signature` webhooks to external systems.

**4. Technical evidence**  
- `backend/src/main/java/com/nexerp/platform/automation/service/WebhookDispatcherService.java` (line 45)
- `backend/src/main/java/com/nexerp/platform/automation/service/WorkflowEngineService.java` (line 36)
- `backend/src/main/java/com/nexerp/platform/automation/service/AutomationService.java` (lines 127–135)

**5. Exploitation scenario**  
Read `secretPrefix` from `GET /api/v1/automation/webhooks`, forge a signed `invoice.paid` webhook directly to the customer's fulfillment system to release unpaid goods.

**6. Impact**  
Downstream fraud against NexERP's customers' connected software (Shopify/ERP/warehouse fulfillment).

**7. Existing protections**  
None — signature is cryptographically valid using the leaked prefix.

**8. Recommended solution**  
Encrypt real signing secrets at rest with AES-256-GCM (env-supplied key) and never use `secretPrefix` or UUIDs for HMAC signing.

**9. Verification**  
Verify HMAC signature using `secretPrefix` fails against a real outbound webhook payload.

**10. Related weaknesses**  
Combines with **SEC-09** (SSRF) and **RBAC-05** (unlogged webhook toggles).

---

### PRIV-01 — Internal "Hidden" Security & Legal Audit Reports Eagerly Bundled Into Public JS

**Category:** Privacy / Security  
**Severity:** High  
**Evidence status:** Confirmed  
**Exploitability:** Easy (DevTools / JS bundle grep)  
**Attacker profile:** Competitor, attacker performing recon  
**Affected components:** `DocsPage.tsx`, `docs/security/security-limitations.md`, `docs/quality/*`

**1. Description**  
`DocsPage.tsx` uses `import.meta.glob(..., { eager: true })` to load **every** markdown file under `docs/`, and only filters out 4 private audit reports at runtime with `HIDDEN_FROM_PUBLIC`. Vite still bundles their full plaintext contents directly into the public production JavaScript asset.

**2. Expected behaviour**  
Internal audit/limitation reports must never be compiled into public client bundles.

**3. Actual behaviour**  
All 4 private markdown files are shipped to every visitor's browser in plaintext JS.

**4. Technical evidence**  
- `frontend/src/pages/DocsPage.tsx` (lines 13–24)
- `docs/security/security-limitations.md`, `docs/quality/production-readiness-assessment.md`, `docs/quality/legal-documentation-audit.md`, `docs/quality/known-limitations.md`

**5. Exploitation scenario**  
Fetch `https://nexerp-app.vercel.app/assets/index-*.js` and search for `"security-limitations"` — read your entire internal vulnerability inventory with zero authentication.

**6. Impact**  
Hands attackers and competitors a free blueprint of known limitations and legal audit gaps.

**7. Existing protections**  
Only hidden from the `/docs` UI menu (security by obscurity).

**8. Recommended solution**  
Use Vite negative glob exclusions (`!../../../docs/quality/**`, `!../../../docs/security/security-limitations.md`) or move internal docs into `internal-docs/` outside `docs/`.

**9. Verification**  
Rebuild `frontend` and confirm `Select-String` across `frontend/dist/assets/*.js` returns 0 matches for internal audit filenames/text.

**10. Related weaknesses**  
Amplifies exploitation of every other unpatched finding in this report.

---

### PRIV-02 — `RegisterPage` Collects & Validates `industry`, `gstin`, `phone`, `city` Then Silently Discards Them

**Category:** Privacy / Legal / Ethical  
**Severity:** High  
**Evidence status:** Confirmed  
**Exploitability:** Automatic (happens on every signup)  
**Attacker profile:** Affected customers / privacy regulator (DPDP Act)  
**Affected components:** `RegisterPage.tsx`, `TenantRegistrationRequest.java`, `LegalPage.tsx`

**1. Description**  
`RegisterPage` marks `phone` as required (10+ digits), validates `gstin`, and collects `industry` and `city` — then omits all 4 fields from the API payload (and the backend DTO doesn't even accept them), while Privacy Policy §2 explicitly claims they are collected.

**2. Expected behaviour**  
Never collect PII you do not need or store (DPDP Act data minimization), and ensure Privacy Policy matches actual code 1:1.

**3. Actual behaviour**  
Misleading 5-step form collects personal phone/tax ID and discards it silently.

**4. Technical evidence**  
- `frontend/src/pages/RegisterPage.tsx` (lines 54–67, 157–171, 214–223)
- `backend/src/main/java/com/nexerp/platform/tenant/dto/TenantRegistrationRequest.java` (lines 45–46)
- `frontend/src/pages/LegalPage.tsx` (line 180)

**5. Exploitation scenario**  
Customer enters GSTIN expecting GST-compliant tax invoices later — never stored, never printed, and privacy disclosure is factually inaccurate.

**6. Impact**  
Loss of customer trust, DPDP Act minimization/accuracy conflict, broken invoicing expectations.

**7. Existing protections**  
None (silent discard).

**8. Recommended solution**  
Either persist `industry`, `gstin`, `phone`, `city` properly in PostgreSQL & surface on invoices, **or** remove the unused fields from `RegisterPage` and Privacy Policy §2.

**9. Verification**  
Inspect network payload on `POST /api/v1/tenants/register` — every collected form field must either be saved in DB or removed from the UI.

**10. Related weaknesses**  
Combines with **ETH-02** (GST disclosure) and **PRIV-03**.

---

### PRIV-03 — No Explicit Consent Checkbox or Policy Links During Registration

**Category:** Legal / Ethical  
**Severity:** High  
**Evidence status:** Confirmed  
**Exploitability:** Automatic (every signup)  
**Attacker profile:** Regulatory/consumer-protection reviewer  
**Affected components:** `RegisterPage.tsx`, `LegalPage.tsx`

**1. Description**  
`RegisterPage` has zero links to `/terms`, `/privacy`, or `/refund` and no unchecked consent checkbox prior to account creation or payment, relying solely on unlinked browsewrap language.

**2. Expected behaviour**  
Explicit unchecked checkbox on Step 5 linking to `/terms`, `/privacy`, and `/refund`, with `consent_accepted_at` and `policy_version` persisted in PostgreSQL.

**3. Actual behaviour**  
Account creation and payment proceed with no affirmative consent record.

**4. Technical evidence**  
- `frontend/src/pages/RegisterPage.tsx` (Steps 1–5)
- `frontend/src/pages/LegalPage.tsx` (line 31)

**5. Exploitation scenario**  
Chargeback or regulatory dispute argues customer never saw or agreed to cancellation/refund terms.

**6. Impact**  
Weak contract enforceability and DPDP Act 2023 consent exposure (free, specific, informed, unambiguous).

**7. Existing protections**  
Legal pages exist and are linked from the landing page footer.

**8. Recommended solution**  
Add a required unchecked consent checkbox on Step 5 of `RegisterPage` and persist timestamp + version on `tenants`.

**9. Verification**  
Confirm submit button is blocked until checkbox is ticked and timestamp is stored in DB.

**10. Related weaknesses**  
Combines with **ETH-01** and **PRIV-02**.

---

### ETH-01 — Immediate Access Revocation on Cancel While UI Promises Future End Date

**Category:** Ethical / Legal / Business logic  
**Severity:** High  
**Evidence status:** Confirmed  
**Exploitability:** Automatic (every paying customer who cancels)  
**Attacker profile:** Legitimate paying customer  
**Affected components:** `BillingService`, `TenantSubscription`, `ModulesPage.tsx`, `LegalPage.tsx`

**1. Description**  
Clicking **Cancel plan** immediately sets `status = CANCELED`. `TenantSubscription.isEntitled()` only allows `ACTIVE` or `TRIALING`, so all paid modules lock out **instantly** with no refund — yet `ModulesPage.tsx` displays *"Plan cancelled · Access ends {future date}"*.

**2. Expected behaviour**  
Standard SaaS **cancel-at-period-end**: keep paid access active until `currentPeriodEnd` (since the customer already paid for it), and only revoke once `currentPeriodEnd <= now`.

**3. Actual behaviour**  
Customer forfeits prepaid days immediately while the UI says they still have access.

**4. Technical evidence**  
- `backend/src/main/java/com/nexerp/platform/billing/service/BillingService.java` (lines 285–286)
- `backend/src/main/java/com/nexerp/platform/billing/entity/TenantSubscription.java` (lines 82–90)
- `frontend/src/pages/ModulesPage.tsx` (lines 219–223)

**5. Exploitation scenario**  
Customer pays for an **annual** plan on Day 1, cancels auto-renewal on Day 2 — loses 364 paid days instantly with zero refund!

**6. Impact**  
Severe consumer-protection liability, chargebacks, and unethical dark-pattern appearance.

**7. Existing protections**  
Refund Policy §2 mentions immediate cancellation, though without a pre-click confirmation modal or warning.

**8. Recommended solution**  
Add `cancel_at_period_end BOOLEAN` (or allow `CANCELED` access while `currentPeriodEnd > now`), plus a clear confirmation dialog before cancelling.

**9. Verification**  
Cancel an `ACTIVE` subscription with future `currentPeriodEnd`; confirm paid modules remain accessible until expiry date and no renewal bill is generated.

**10. Related weaknesses**  
Combines with **FIN-10** (un-voided bills on cancel) and **PRIV-03**.

---

### Summary of Medium & Low Findings (FIN-09..12, RBAC-04..06, SEC-09..11, ETH-02, OPS-01..02)

- **FIN-09 (Medium — Hardcoded FX & Mixed Currency Storage):** `BillingService.exchangeRateFor` and `currency.ts` hardcode `INR=85, EUR=0.92, GBP=0.79` without checkout disclosure. Worse, `BillingInvoice` stores USD amounts alongside `currency = "INR"`, while `PaymentTransaction` stores converted INR — an 85× reconciliation mismatch in SQL/exports.
- **FIN-10 (Medium — Non-Locking Cancel):** `BillingService.cancel()` doesn't lock the subscription row and doesn't void `OPEN` bills or expire `INITIATED` orders, allowing stale orders to reactivate a cancelled plan.
- **FIN-11 (Medium — Procurement/Sales Validation):** `CreatePurchaseOrderRequest.items` lacks `@Valid` (invalid values hit DB constraint as HTTP 500 instead of 400); `CreateSalesOrderRequest.taxRate` lacks `@DecimalMax("100.0")`; `SalesOrderService.create` accepts client-supplied `$0.00` `unitPrice`.
- **FIN-12 (Medium — Stock & Sequence Concurrency):** `StockBalance` updates across sales approval, invoice deduction, manual movement, and transfers lack row locking (lost update / oversell risk). `DocumentSequenceService.nextNumber` has a first-row PK collision race for brand-new `(tenantId, docType, year)`.
- **RBAC-04 (Medium — `AUDIT` Is a Paid Non-Core Module):** Any `OWNER`/`ADMIN` can disable `AUDIT` (`PUT /api/v1/modules/AUDIT {"enabled":false}`) to blind API access to audit logs. *(Existing protection: `AuditService.record` still writes to DB and logs are immutable via API.)*
- **RBAC-05 (Medium — Unlogged Automation Toggles):** `toggleWebhook` and `toggleRule` in `AutomationService.java:139-169` write zero audit logs, allowing silent suppression of alerting/integration rules.
- **RBAC-06 (Medium — HR Leave Self-Approval):** `HrService.reviewLeave` never prevents a user with `hr.manage` from approving their own leave (`HrEmployee` has no `user_id` FK). *(Note: `HrEmployee` does not store salary/SSN/bank details.)*
- **SEC-09 (Medium — Webhook SSRF Gaps & `http://` Allowed):** `isSafePublicUrl` uses single-record `getByName` (not `getAllByName`), suffers DNS-rebinding TOCTOU before `sendAsync`, misses IPv6 ULA (`fc00::/7`), CGNAT (`100.64.0.0/10`), and `0.0.0.1/8`, and permits plain `http://` contrary to Privacy Policy §5. *(Existing protection: Java `HttpClient` defaults to `Redirect.NEVER`.)*
- **SEC-10 (Medium — Slug Enumeration):** `GET /api/v1/tenants/check-slug` is public and unrate-limited.
- **SEC-11 (Medium — Auth Enumeration, Permanent Lockout & Invoice `document.write`):** `login()` leaks distinct inactive/locked messages and skips BCrypt when user is missing (timing side-channel). `LOCKED` has no auto-unlock TTL. `InvoicesPage.tsx:91` uses `win.document.write(html)` without `noopener` (and `InvoiceHtmlRenderer.escape()` skips `"` and `'`).
- **ETH-02 (Medium — GST Disclosure & Entity Identity):** No GST/tax breakdown or tax-inclusive/exclusive note at checkout (`LandingPage`, `RegisterPage`, `ModulesPage`). `LegalPage.tsx` lacks registered legal entity name, address, and named Grievance Officer (required for commercial Indian launch).
- **OPS-01 (Medium — Hikari Pool & Flyway Drift):** `application-prod.yml` sets `maximum-pool-size: 5` (easy DoS under 5 slow concurrent calls) and defaults `flyway.enabled: false`.
- **OPS-02 (Low — Hygiene & Operational Polish):** Unbounded workflow/webhook fan-out per event; dead `conditionExpr` field; `CorrelationIdFilter` doesn't strip CRLF/control chars; `docker-compose.yml` exposes Postgres `5432` and uses mismatched prod env names; `Dockerfile` uses floating tags with no `HEALTHCHECK`/`-XX:MaxRAMPercentage`; stale `"Cashfree payment receipts"` text on `RegisterPage.tsx:446`.

---

## 5. Combined Multi-Step Attack Scenarios

1. **Zero-Cost Full ERP Forever (Zero Skill):**  
   Register via `POST /api/v1/tenants/register` with all paid modules → never visit `/app/modules` → **FIN-01** grants permanent free access to the entire ERP indefinitely. Even after visiting billing later, **FIN-02** allows paying `$12/mo` for 1 module and toggling on all others for free.
2. **Full Organization Takeover by Compromised `ADMIN`:**  
   Compromised `ADMIN` calls `PUT /api/v1/users/{ownerId}` changing owner email (**RBAC-02**) → triggers `forgot-password` → if Resend isn't configured, reads plaintext token from logs (**SEC-02**) or intercepts email → resets password → old owner sessions stay active (**SEC-03**), attacker disables `AUDIT` module (**RBAC-04**) and toggles off alert webhooks silently (**RBAC-05**).
3. **Downstream Fulfillment Fraud:**  
   Low-privilege user with `automation.view` reads `secretPrefix` from `GET /api/v1/automation/webhooks` (**SEC-08**) → forges valid HMAC-SHA256 `invoice.paid` webhook directly to customer's Shopify/warehouse integration → unpaid goods shipped.
4. **Global Login Outage (1 Script):**  
   Single unauthenticated bot sends 10 `POST /api/v1/auth/login` requests/min → behind Vercel/Render proxy (**SEC-04**), all global users share one IP bucket → legitimate logins fail with `429` for every tenant, while failed login audit logs are rolled back (**SEC-01**).
5. **Annual Plan Bait-and-Switch:**  
   Create Razorpay order for 1 cheap module (`ANNUAL`) → enable all expensive modules → pay old order (**FIN-03**) → `settleVerifiedRazorpayOrder` activates full suite for 1 year at the single-module price.

---

## 6. Verified Existing Protections (What NexERP Already Gets Right)

| Area | Verified Control |
| --- | --- |
| **Tenant Data Isolation** | Strong — repositories scope by `tenantId` with composite FKs `(tenant_id, id)` in Postgres (`V4`, `V5`, `V8`, `V9`). |
| **JWT Cryptography** | Pins `HS256`, constant-time `MessageDigest.isEqual`, enforces `>= 32`-byte key, validates `iss`/`exp` (`JwtService.java`). |
| **Live Permission Revocation** | `JwtAuthenticationFilter` loads live roles, permissions, user status, and module entitlements per request. |
| **Secrets Hygiene in Git** | `.env` and `frontend/.env.local` are gitignored and untracked; zero real secrets committed. |
| **CORS & Error Handling** | Explicit origin allowlist (no `*`); `GlobalExceptionHandler` masks stack traces and SQL errors behind generic messages + correlation ID. |
| **Frontend Injection Hygiene** | Zero `dangerouslySetInnerHTML`, `innerHTML`, `eval()`, or `new Function()` in `frontend/src/`. No open redirects. |
| **Audit Immutability via API** | `AuditLogController` is `GET`-only and `AuditLog` entity has no setters. |
| **Webhook Redirects** | Java `HttpClient` defaults to `Redirect.NEVER` (blocks `302` → `169.254.169.254` SSRF). |
| **Invoice Deletion** | No delete endpoint on `InvoiceController`; `voidInvoice` blocks invoices with `amountPaid > 0`. |

---

## 7. Missing Security & Business Controls

- **Security:** `HttpOnly` cookie sessions, frontend CSP/HSTS headers, Redis/Caffeine distributed rate limiter, encrypted-at-rest webhook secrets, refresh token family reuse detection, automated dependency vulnerability scanning (OWASP Dependency-Check / `npm audit` in CI), email verification enforcement.
- **Business:** Pay-Before-Enable prorated module add-ons, cancel-at-period-end flag, GST/HSN tax engine (CGST/SGST/IGST), live FX feed (or pure INR-native pricing), automated Razorpay refund/capture reconciliation, consent version ledger, registered legal entity & Grievance Officer disclosures.

---

## 8. Unverified Assumptions & Missing Evidence

- **Production Render env vars:** Cannot verify live whether `SPRING_PROFILES_ACTIVE=prod`, `NEXERP_RESEND_API_KEY`, `NEXERP_BILLING_WEBHOOK_SECRET`, or live Razorpay keys are currently active on Render.
- **Live Supabase schema state:** Cannot verify directly from source whether `V11` and `V12` SQL migrations were executed manually in production Supabase (since Flyway is disabled in prod).
- **Razorpay Dashboard settings:** Cannot confirm whether **Auto-Capture** is enabled (mitigates part of **FIN-05**) or whether live webhooks are configured.
- **Backups & DR:** Supabase automated backup/PITR retention and restore drills are external to this repo.
- **Dependency CVEs:** Offline environment prevented running live Maven/npm vulnerability feeds against current package lockfiles.

---

## 9. Recommended Remediation Roadmap

### P0 — Immediate Critical Risks (Fix Before Any Real Customer Payment)
1. **FIN-01:** Provision `tenant_subscriptions` at registration + change `.orElse(true)` → `.orElse(false)` across all 3 entitlement gates + backfill existing tenants.
2. **FIN-02:** Implement **Pay-Before-Enable** prorated upgrade checkout when enabling paid modules on an `ACTIVE` plan.
3. **FIN-03:** Snapshot paid module codes onto `payment_transactions`, reject already-`PAID` invoices in `settleVerifiedRazorpayOrder`, and expire prior `INITIATED` orders on new order creation.
4. **RBAC-01 & RBAC-02:** Enforce permission grant ceiling, block editing own role, protect `OWNER` from non-`OWNER` edits/email changes/assignment, and guarantee `>= 1` active `OWNER`.
5. **RBAC-03:** Convert API key `scope` to strict enum (`READ`, `READ_WRITE`), fail closed to `Set.of()`, enforce creator grant ceiling, add `expiresAt`.
6. **PRIV-01:** Exclude `docs/quality/**` and `docs/security/security-limitations.md` from Vite's `import.meta.glob` immediately.

### P1 — Must Fix Before Public Production Launch
7. **SEC-01:** `@Transactional(propagation = REQUIRES_NEW)` on `AuditService.record` + `noRollbackFor = UnauthorizedException.class` on `login()`.
8. **FIN-05:** Fetch `GET /v1/payments/{id}` from Razorpay during verification to confirm `status == "captured"`, `amount`, `currency`, and `order_id`.
9. **FIN-04:** Support native `X-Razorpay-Signature` + event-ID deduplication table.
10. **SEC-02 & SEC-06:** Remove plaintext token logging in `prod`; default `application.yaml` profile to `prod`.
11. **SEC-04:** Configure `server.forward-headers-strategy`, bounded Caffeine cache in `RateLimitFilter`, canonicalized URI matching, and rate limits on `forgot-password`/`reset-password`/`verify-email`/`check-slug`.
12. **SEC-07:** Add `headers` block (`CSP`, `HSTS`, `X-Frame-Options: DENY`, `nosniff`) to `frontend/vercel.json`.
13. **SEC-08:** Encrypt webhook signing secrets with AES-256-GCM (never sign with `secretPrefix`/UUID).
14. **ETH-01:** Implement `cancel_at_period_end` so paid customers retain access through `currentPeriodEnd`.
15. **PRIV-02 & PRIV-03:** Persist or remove `industry`/`gstin`/`phone`/`city` in `RegisterPage`; add explicit unchecked consent checkbox + persist `consent_accepted_at`.
16. **FIN-07 & FIN-08:** Lock invoice rows during `issueCreditNote` (sum prior credit notes) and `recordPayment` (plus DB `CHECK (amount_paid <= total_amount)`).

### P2 — Important Short-Term Improvements
17. **SEC-03:** Token family reuse detection + revoke all refresh tokens on password reset + atomic single-use redemption.
18. **SEC-05 & SEC-11:** Migrate refresh tokens to `HttpOnly; Secure` cookies; sandbox printable invoice HTML (`iframe` / PDF + full attribute escaping); unify login errors + constant-time dummy BCrypt + auto-unlock TTL.
19. **FIN-09 & ETH-02:** Switch to single consistent currency storage (`BillingInvoice` currency == stored amount currency), disclose FX rate + GST, and publish legal entity details / Grievance Officer.
20. **RBAC-04, RBAC-05, RBAC-06:** Make `AUDIT` a free core module (`is_core = TRUE`); audit `toggleWebhook`/`toggleRule`; link `HrEmployee` to `user_id` and block self-approval.
21. **SEC-09:** Enforce `https://` webhooks, check `getAllByName`, expand blocked CIDRs (`fc00::/7`, `100.64.0.0/10`, `0.0.0.0/8`), and pin resolved IP.
22. **FIN-10, FIN-11, FIN-12:** Lock `cancel()`, add `@Valid` on PO items, cap `taxRate <= 100`, lock `StockBalance`, handle first-row race in `DocumentSequenceService`.

### P3 — Long-Term Improvements
23. **OPS-01 & OPS-02:** Right-size Hikari pool + enable Flyway in controlled CI/CD pipeline; cap rules/webhooks per tenant; evaluate or remove dead `conditionExpr`; sanitize `CorrelationIdFilter`; pin Docker image digests + add `HEALTHCHECK` & `-XX:MaxRAMPercentage`; fix stale `"Cashfree"` copy (`RegisterPage.tsx:446`).
24. Add full GST engine (CGST/SGST/IGST/HSN), automated CI CVE scanning, and independent third-party penetration testing before enterprise sales.

---

## 10. Questions Requiring Clarification

1. **Billing model:** Should NexERP bill purely in **INR** (eliminating USD→INR FX drift completely) or maintain multi-currency with a live FX rate feed?
2. **Module upgrades:** When an `ACTIVE` customer adds a paid module mid-cycle, do you prefer **prorated charge for remaining days** or **full monthly price**?
3. **Trial policy:** Should **email verification** be mandatory before starting a 14-day free trial, and should one email address be limited to **one** free trial ever?
4. **Automation module:** Should `/api/v1/automation` remain part of free `PLATFORM` core or become a separately gated paid module?
5. **Registration PII:** Do you want `industry`, `gstin`, `phone`, and `city` **saved in PostgreSQL** (for GST invoicing & onboarding) or **removed** from `RegisterPage` for minimal friction?
6. **Legal entity:** What registered business name, address, and Grievance Officer details will be published in `LegalPage.tsx` before live commercial billing?
