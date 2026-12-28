# Production Readiness Assessment

> **Overall Status: NOT YET PRODUCTION-READY FOR UNRESTRICTED COMMERCIAL LAUNCH**
> NexERP has strong core architecture, multi-tenant module gating, ACID billing settlement, and clean builds, but several **P0/P1** security, operational, testing, and legal items remain open.

## Evidence-Based Scorecard

| Area | Status | Summary / Evidence |
|---|---|---|
| **Architecture** | **PASS** | Clean modular monolith, stateless API, strict proxy topology |
| **Authentication** | **PASS** | BCrypt, HS256 JWT (`>=32` bytes), refresh tokens, SHA-256 action tokens |
| **Authorization & RBAC** | **PASS** | `@PreAuthorize` on controllers, `ModuleAccessInterceptor`, fail-closed defaults |
| **Multi-Tenancy** | **PARTIAL** | App-layer `tenant_id` scoping + `ThreadLocal` cleanup; **no Postgres RLS** |
| **Database Integrity** | **PASS** | `V1`–`V12` constraints, `NUMERIC(19,2)`, partial unique open-bill index, ledger table *(confirm `V11`/`V12` applied in prod Supabase)* |
| **Billing & Payments** | **PARTIAL** | Cashfree, Razorpay & ACID settlement implemented; live prod KYC & real smoke payment pending; Razorpay `verify-payment` trusts client `billingCycle` |
| **Webhooks & API Keys** | **PARTIAL** | SHA-256 API keys & SSRF guard strong; outbound webhook signs with `secretPrefix` |
| **Frontend Reliability** | **PASS** | Clean `tsc -b && vite build`, `ErrorBoundary`, responsive Swiss design; missing `/verify-email` route |
| **Testing** | **PARTIAL** | 22 unit/security test classes pass; 2 DB integration tests require live Postgres; **0 frontend/E2E tests** |
| **Logging & Monitoring** | **FAIL** | Stdout logs only; no alerting, uptime monitor, or error tracking (Sentry) |
| **Backups & Recovery** | **NOT VERIFIED** | Depends on Supabase plan tier; no repo-verified restore drill |
| **Legal & Privacy** | **PARTIAL** | `/terms`, `/privacy`, `/refund` audited & accurate to code; requires Indian lawyer review + entity details + Grievance Officer |

## Prioritized Action Plan

### P0 — Critical (Do Immediately)
1. **Rotate previously shared credentials:** Supabase DB password, Cashfree test secret, Razorpay test secret.
2. **Apply `V11` and `V12` SQL** in production Supabase and verify live checkout end-to-end.

### P1 — Required Before Commercial Launch
1. Fix `WebhookDispatcherService.dispatch()` to sign with the full secret instead of `secretPrefix`.
2. Update Razorpay `verify-payment` to derive `billingCycle` from stored `payment_transactions` / Razorpay order `notes` rather than the request body.
3. Add legal entity details, registered address, named Grievance Officer, jurisdiction city, and GST invoicing rules after review by a qualified Indian lawyer.
4. Configure uptime monitoring, error tracking (Sentry), and verify Supabase automated backups/PITR.
5. Add automated cross-tenant & RBAC integration tests using Testcontainers.
6. Confirm live Resend email delivery and add `/verify-email` route in `App.tsx`.

### P2 — Important Engineering Improvements
1. Add OpenAPI / Swagger documentation (`springdoc-openapi`).
2. Add frontend Vitest/Playwright smoke tests (auth, onboarding, module toggle, billing).
3. Replace fixed `85.00` FX rate with configurable env/admin table or live FX source.
4. Migrate JWT storage from `localStorage` to `HttpOnly; Secure; SameSite=Lax` cookies.
5. Consider moving Supabase database region closer to Indian users (`ap-south-1` Mumbai) if latency/residency matters.

### P3 — Future Enhancements
1. Automated recurring auto-debit / dunning retries.
2. Self-serve CSV bulk import (products, stock, customers) and workspace data export/erasure.
3. TOTP MFA for `OWNER` / `ADMIN` accounts.
4. PostgreSQL Row-Level Security (RLS) as defense-in-depth beneath application scoping.
