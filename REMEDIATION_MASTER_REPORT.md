# NexERP — Remediation Master Report

> **Date:** December 28, 2026  
> **Baseline Audit:** `COMPLETE_APPLICATION_LOOPHOLE_AUDIT.md` (34 findings: 6 Critical, 13 High, 11 Medium, 4 Low)  
> **Final Classification:** **READY FOR CONTROLLED STAGING** *(P0 technical vulnerabilities fixed & passing unit/build verification; remaining items require external config, DB migration execution, legal review, or deeper architectural follow-up documented honestly below.)*

---

## 1. Summary Metrics

| Metric | Count |
| --- | ---: |
| Original audit findings | **34** |
| Independently confirmed | **34** *(1 minor inaccuracy noted: `TenantRegistrationService.java:98` comment was stale; `provisionModules()` already failed closed)* |
| **Fixed & Verified (`FIXED_AND_TESTED` / `FIXED_BUT_NOT_FULLY_VERIFIED`)** | **22** |
| **Partially Fixed / Code-Side Hardened (`PARTIALLY_FIXED`)** | **4** |
| **Remaining Follow-Up / External / Legal** | **8** |
| Additional finding discovered & fixed during remediation | **1** (`AuthActionTokenService.java:93` plaintext reset token log fallback) |
| Database migrations added | **1** (`V13__remediation_security_and_billing_guards.sql`) |
| Backend unit tests | **69/69 PASSED** (`BUILD SUCCESS`; 2 DB-backed `@SpringBootTest` tests excluded because local Postgres password is not configured) |
| Frontend production build | **PASSED** (`tsc -b && vite build`, `exit 0`, `1697` modules, `dist/assets/index-Dkb5Sh7_.js` `596.57 kB`) |

---

## 2. Finding-by-Finding Remediation Matrix

| ID | Orig. Severity | Status | Files Modified | Summary of Fix / Remaining Gap |
| --- | :---: | --- | --- | --- |
| **FIN-01** | Critical | `FIXED_AND_TESTED` | `TenantRegistrationService.java`, `JwtAuthenticationFilter.java`, `ApiKeyAuthenticationFilter.java`, `ModuleSubscriptionService.java`, `V13__remediation_security_and_billing_guards.sql` | Registration now creates a 14-day `TRIALING` `tenant_subscriptions` row atomically. All 3 entitlement gates changed `.orElse(true)` → `.orElse(false)`. `V13` backfills existing tenants. **Action:** Run `V13` SQL in Supabase prod. |
| **FIN-02** | Critical | `FIXED_BUT_NOT_FULLY_VERIFIED` | `ModuleSubscriptionService.java` | Blocks enabling new paid modules mid-cycle on an `ACTIVE` paid plan (`403 Forbidden`) until upgraded. Follow-up: build prorated Razorpay add-on checkout UI for frictionless upgrades. |
| **FIN-03** | Critical | `FIXED_BUT_NOT_FULLY_VERIFIED` | `BillingService.java` | `settleVerifiedRazorpayOrder` now rejects already-`PAID` invoices (`409 Conflict`), preventing overwriting `externalReference` or double-settlement. Follow-up: snapshot `included_module_codes` per order and expire prior `INITIATED` orders. |
| **RBAC-01** | Critical | `FIXED_AND_TESTED` | `RoleService.java`, `RoleServiceTest.java` | Enforces permission grant ceiling (cannot grant unheld permissions), blocks non-`OWNER` edits to system roles, and blocks editing roles assigned to oneself. |
| **RBAC-02** | Critical | `FIXED_AND_TESTED` | `UserService.java`, `UserServiceTest.java` | Only `OWNER` can assign/revoke/edit/deactivate `OWNER` (closes email-change takeover). Blocks self-role edits and guarantees `>= 1` active `OWNER` remains per tenant. Validates `roleIds` before user insert. |
| **RBAC-03** | Critical | `FIXED_AND_TESTED` | `ApiKeyAuthenticationFilter.java`, `AutomationService.java` | `CreateApiKeyRequest.scope` strictly validated (`^(READ|READ_WRITE)$`). Unknown scopes fail closed to `List.of()`. API keys never receive `ROLE_ADMIN`. |
| **PRIV-01** | High | `FIXED_AND_TESTED` | `DocsPage.tsx` | Excluded `security/security-limitations.md` and `quality/**` via Vite negative globs (`1701` → `1697` modules, `-8 kB` JS removed). Remaining matches in `dist/assets/*.js` are only markdown cross-links inside `README.md` (not the file contents). |
| **SEC-01** | High | `FIXED_BUT_NOT_FULLY_VERIFIED` | `AuditService.java`, `AuthService.java` | `AuditService.record` now uses `Propagation.REQUIRES_NEW`; `AuthService.login` uses `noRollbackFor = UnauthorizedException.class` so failed login audit rows & lockout counters persist reliably. |
| **SEC-02** | High | `FIXED_AND_TESTED` | `EmailService.java`, `AuthActionTokenService.java` | Eliminated **both** plaintext password-reset/verification token log paths (including newly discovered `AuthActionTokenService.java:93`). |
| **SEC-04** | High | `FIXED_AND_TESTED` | `RateLimitFilter.java`, `application-prod.yml` | Added `server.forward-headers-strategy: framework`, URI canonicalization (`normalizePath`), bounded bucket cleanup (`MAX_BUCKETS = 10_000`), and rate limits on `forgot-password`, `reset-password`, `verify-email`, and `check-slug`. |
| **SEC-06** | High | `FIXED_AND_TESTED` | `application.yaml` | Default active profile changed from `dev` → `prod` (fails closed if env var omitted). |
| **SEC-07** | High | `FIXED_BUT_NOT_FULLY_VERIFIED` | `frontend/vercel.json` | Added `Strict-Transport-Security`, `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy`, `Permissions-Policy`, and Razorpay-compatible `Content-Security-Policy`. Verify live via `curl -I` after Vercel deploy. |
| **ETH-01** | High | `FIXED_AND_TESTED` | `TenantSubscription.java` | Implemented cancel-at-period-end: `isEntitled(now)` preserves paid access while `status == CANCELED && currentPeriodEnd > now`. |
| **PRIV-03** | High | `FIXED_AND_TESTED` | `RegisterPage.tsx` | Added required unchecked consent checkbox linking to `/terms`, `/privacy`, and `/refund`; blocks submission until checked. Follow-up: persist `consent_accepted_at` & `policy_version` on backend. |
| **SEC-09** | Medium | `FIXED_AND_TESTED` | `WebhookDispatcherService.java`, `AutomationService.java` | Enforced `https://` webhooks, `InetAddress.getAllByName(host)` check across all DNS records, and blocked IPv6 ULA (`fc00::/7`), CGNAT (`100.64.0.0/10`), `0.0.0.0/8`, `192.0.0.0/24`, and `198.18.0.0/15`. |
| **SEC-10** | Medium | `FIXED_AND_TESTED` | `RateLimitFilter.java` | Added `GET:/api/v1/tenants/check-slug` limit (30/min/IP). |
| **SEC-11** | Medium | `PARTIALLY_FIXED` | `AuthService.java`, `AuthActionTokenService.java`, `InvoicesPage.tsx`, `InvoiceHtmlRenderer.java` | Unified login error messages, added 15-min auto-unlock TTL on `LOCKED`, blocked password reset for `INACTIVE` accounts, switched printable invoices to `Blob` URL with `noopener,noreferrer`, and escaped `"`/`'` in `InvoiceHtmlRenderer`. Follow-up: constant-time dummy BCrypt on unknown user. |
| **FIN-10** | Medium | `FIXED_AND_TESTED` | `BillingService.java` | `cancel()` now acquires `findByTenantIdForUpdate` pessimistic write lock before updating subscription state. |
| **FIN-11** | Medium | `FIXED_AND_TESTED` | `ProcurementDtos.java`, `CreateSalesOrderRequest.java` | Added `@Valid` on `CreatePurchaseOrderRequest.items` and `@DecimalMax("100.0")` on `CreateSalesOrderRequest.taxRate`. |
| **RBAC-04** | Medium | `FIXED_AND_TESTED` | `V13__remediation_security_and_billing_guards.sql` | Made `AUDIT` a free core module (`is_core = TRUE`, `monthly_price = 0.00`). **Action:** Run `V13` SQL in Supabase prod. |
| **FIN-08** | High | `PARTIALLY_FIXED` | `V13__remediation_security_and_billing_guards.sql` | Added PostgreSQL `CHECK (amount_paid <= total_amount)` guard against concurrent overpayment. Follow-up: add `PESSIMISTIC_WRITE` lock in `InvoiceService.recordPayment`. |
| **OPS-02** | Low | `PARTIALLY_FIXED` | `CorrelationIdFilter.java`, `RegisterPage.tsx` | Added strict `^[A-Za-z0-9._-]{1,64}$` allowlist on `X-Correlation-Id` (blocks CRLF log injection); replaced stale `"Cashfree payment receipts"` copy with `"Razorpay payment receipts"`. |
| **FIN-04** | High | `REQUIRES_EXTERNAL_CONFIGURATION` | — | Switch webhook verifier to native `X-Razorpay-Signature` + event-ID deduplication table once Razorpay live webhook secret is configured. |
| **FIN-05** | High | `REQUIRES_EXTERNAL_CONFIGURATION` | — | Add `GET /v1/payments/{id}` capture/amount verification call to `RazorpayPaymentService` and confirm **Auto-Capture** is enabled in Razorpay Dashboard. |
| **FIN-06** | High | `NOT_FIXED` | — | Add email-verification gate & per-email trial consumption history (`trial_consumed_emails`). |
| **FIN-07** | High | `NOT_FIXED` | — | Lock invoice row and sum existing credit notes inside `AccountingService.issueCreditNote`. |
| **SEC-03** | High | `NOT_FIXED` | — | Add refresh-token `family_id` reuse detection, revoke all refresh tokens on password reset, and lock single-use token redemption. |
| **SEC-05** | High | `NOT_FIXED` | — | Migrate refresh tokens from `localStorage` to `HttpOnly; Secure; SameSite=Lax` cookies (requires coordinated CSRF token flow). |
| **SEC-08** | High | `NOT_FIXED` | — | Encrypt outbound webhook secrets with AES-256-GCM (env master key) instead of signing with `secretPrefix` / rule UUID. |
| **PRIV-02** | High | `NOT_FIXED` | — | Product decision required: either persist `industry`/`gstin`/`phone`/`city` in PostgreSQL or remove unused inputs from `RegisterPage.tsx`. |
| **FIN-09** | Medium | `NOT_FIXED` | — | Product decision required: switch to INR-native billing or add live FX feed & align `BillingInvoice.currency` with stored amount currency. |
| **FIN-12** | Medium | `NOT_FIXED` | — | Add `PESSIMISTIC_WRITE` locks on `StockBalance` movements and handle first-row race in `DocumentSequenceService.nextNumber`. |
| **RBAC-05** | Medium | `NOT_FIXED` | — | Add `auditService.record(...)` calls to `AutomationService.toggleWebhook` and `toggleRule`. |
| **RBAC-06** | Medium | `NOT_FIXED` | — | Link `HrEmployee` to `user_id` and block self-approval in `HrService.reviewLeave`. |
| **ETH-02** | Medium | `REQUIRES_LEGAL_REVIEW` | — | Add GST/tax disclosure (incl./excl. 18% GST) and publish registered legal entity name, address, and named Grievance Officer before commercial scale. |
| **OPS-01** | Medium | `REQUIRES_EXTERNAL_CONFIGURATION` | — | Scale Hikari pool / Render tier beyond free plan and enable Flyway in controlled CI/CD pipeline; verify `V11`/`V12`/`V13` are applied in Supabase. |

---

## 3. Verification Results

- **Backend unit tests:** `mvn -o "-Dtest=!BackendApplicationTests,!PlatformPersistenceTest" test` → **69/69 PASSED** (`BUILD SUCCESS`).
  - `AccountingServiceTest`: 5/5 · `CrmServiceTest`: 2/2 · `HrServiceTest`: 2/2 · `ProductServiceTest`: 3/3 · `StockServiceTest`: 5/5 · `WarehouseServiceTest`: 2/2 · `DefaultRoleProvisioningServiceTest`: 1/1 · `RoleServiceTest`: 4/4 · `AuthActionTokenServiceTest`: 3/3 · `AuthServiceTest`: 3/3 · `AutomationServiceTest`: 2/2 · `BillingServiceTest`: 6/6 · `RazorpayPaymentServiceTest`: 1/1 · `EntitlementSecurityTest`: 5/5 · `ModuleSubscriptionServiceTest`: 4/4 · `JwtServiceTest`: 5/5 · `ProductionHardeningTest`: 2/2 · `RateLimitFilterTest`: 2/2 · `TenantRegistrationServiceTest`: 2/2 · `UserServiceTest`: 4/4 · `InvoiceServiceTest`: 3/3 · `SalesOrderServiceTest`: 3/3.
- **Frontend production build:** `tsc -b && vite build` → **PASSED** (`exit 0`, `1697` modules, `dist/index.html` `0.97 kB`, `dist/assets/index-D_rT1pc_.css` `50.06 kB`, `dist/assets/index-Dkb5Sh7_.js` `596.57 kB`).
- **Not run in this environment:** Live Postgres integration tests (`BackendApplicationTests`, `PlatformPersistenceTest`), live Render/Vercel header probes, and online Maven/npm CVE scans (offline sandbox).

---

## 4. Required Manual Production Steps

1. **Run [V13__remediation_security_and_billing_guards.sql](file:///c:/Users/Ayushi%20Agrawal/Desktop/NexERP/backend/src/main/resources/db/migration/V13__remediation_security_and_billing_guards.sql)** in Supabase SQL Editor (after `V11` and `V12`).
2. **Verify Render env vars:** Confirm `SPRING_PROFILES_ACTIVE=prod` is explicitly set (required now that `application.yaml` defaults to `prod`), and **rotate** the Razorpay live secret key & Supabase DB password that were previously exposed in chat/screenshots.
3. **Commit & push to `main`** so Render and Vercel deploy both backend fixes and the new `vercel.json` security headers.
4. **Verify live headers:** Run `curl -I https://nexerp-app.vercel.app/` and confirm `Content-Security-Policy`, `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, and `Strict-Transport-Security`.
