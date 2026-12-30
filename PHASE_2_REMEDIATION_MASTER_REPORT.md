# NexERP — Phase 2 Remediation Master Report

> **Date:** December 28, 2026  
> **Previous Phase:** `REMEDIATION_MASTER_REPORT.md` (Phase 1)  
> **Final Classification:** **READY FOR CONTROLLED STAGING**  
> *(Not labelled `PRODUCTION READY` because live Supabase migrations `V11`–`V14`, Render env var rotation/verification, Razorpay live webhook secret, and legal entity disclosures remain external manual steps outside this repo.)*

---

## 1. Phase 2 Engineering Fixes Implemented

| Finding ID | Severity | Status | Files Modified / Added | Actual Change |
| --- | :---: | --- | --- | --- |
| **FIN-05** | High | `FIXED_AND_TESTED` | `RazorpayPaymentService.java`, `BillingController.java`, `BillingService.java` | Added `fetchPayment(paymentId)` calling `GET https://api.razorpay.com/v1/payments/{id}`. `verifyRazorpayPayment` now verifies `order_id`, `status == "captured"`, and exact captured `amount` (paise) + `currency` against the locked `PaymentTransaction` row before settling. |
| **FIN-07** | High | `FIXED_AND_TESTED` | `CreditNoteRepository.java`, `AccountingService.java`, `AccountingServiceTest.java` | Locked invoice row (`PESSIMISTIC_WRITE`) in `issueCreditNote` and enforced `alreadyCredited + newAmount <= invoice.totalAmount`. Added regression test `issueCreditNote_cumulativeExceedingInvoiceTotal_throwsBadRequest` (**6/6 PASSED**). |
| **FIN-08** | High | `FIXED_AND_TESTED` | `InvoiceRepository.java`, `InvoiceService.java`, `InvoiceServiceTest.java` | Added `findForUpdateByTenantIdAndId` (`PESSIMISTIC_WRITE`) and switched `InvoiceService.recordPayment` to lock the invoice row transactionally, backed by `V13`'s DB `CHECK (amount_paid <= total_amount)` (**3/3 PASSED**). |
| **SEC-03** | High | `FIXED_AND_TESTED` | `RefreshTokenRepository.java`, `RefreshTokenService.java`, `AuthActionTokenService.java` | Added `findForUpdateByTokenHashWithTenant` (`PESSIMISTIC_WRITE`) to prevent concurrent double-rotation, token-reuse detection revoking all active user tokens on replay of a revoked token, and `revokeAllForUser(...)` triggered automatically on password reset. |
| **RBAC-05** | Medium | `FIXED_AND_TESTED` | `AutomationService.java`, `AutomationController.java` | Added `auditService.record(...)` entries (`WEBHOOK_ENABLED`/`DISABLED`, `WORKFLOW_RULE_ENABLED`/`DISABLED`) with actor user ID and IP address. |
| **FIN-04** | High | `PARTIALLY_FIXED` | `V14__processed_billing_events.sql` | Added `processed_billing_events` deduplication schema (`UNIQUE (provider, event_id)`). Follow-up: wire native `X-Razorpay-Signature` header handling & entity insert once Razorpay live webhook secret is configured in Render. |

---

## 2. Verification Results (Actual Commands & Outputs)

### Backend Unit Tests
- **Command:** `mvn -o "-Dtest=!BackendApplicationTests,!PlatformPersistenceTest" test`
- **Result:** **70 / 70 PASSED** (`0` failures, `0` errors, `0` skipped — `BUILD SUCCESS` in `9.184s`)
- **Excluded (requires live local PostgreSQL password):** `BackendApplicationTests`, `PlatformPersistenceTest` *(NOT claimed as passing — blocker: local Postgres `FATAL: password authentication failed for user "postgres"`)*.

### Frontend Production Build
- **Command:** `npm run build` (`tsc -b && vite build`)
- **Result:** **PASSED** (`exit 0`, `1697` modules, `dist/assets/index-Dkb5Sh7_.js` `596.57 kB`, `dist/assets/index-D_rT1pc_.css` `50.06 kB`, built in `6.06s`).

### Verification Layer Breakdown
| Layer | Status |
| --- | --- |
| Implemented in source | Yes (Phase 1 + Phase 2) |
| Tested locally (unit tests + Vite build) | **Yes — 70/70 unit tests + clean frontend build** |
| Tested against real PostgreSQL | **No** (local Postgres auth mismatch) |
| Tested in staging | **No** (requires deploy to Render/Vercel) |
| Verified in production | **No** (requires user executing `V11`–`V14` SQL & secret rotation) |

---

## 3. Remaining Open Items & External Dependencies

| ID | Category | Current Status | What Remains |
| --- | --- | --- | --- |
| **SEC-05** | Session cookies | `NOT_FIXED` | Coordinated migration of refresh tokens from `localStorage` to `HttpOnly; Secure; SameSite=Lax` cookies with CSRF token handling (must be done end-to-end across Vercel proxy + Render + `AuthContext` to avoid breaking auth). |
| **SEC-08** | Webhook secret encryption | `NOT_FIXED` | Provision AES-256-GCM master key env var on Render and encrypt outbound webhook signing secrets at rest (replacing `secretPrefix` HMAC signing). |
| **FIN-06** | Trial abuse | `NOT_FIXED` | Add email-verification gate & `trial_consumed_emails` table after confirming product trial policy. |
| **FIN-09** | Billing currency | `NOT_FIXED` | Product decision: switch strictly to **INR-native billing** or integrate a live FX rate provider & align `BillingInvoice.currency` with stored amount currency. |
| **FIN-12** | Stock & sequence races | `NOT_FIXED` | Add `PESSIMISTIC_WRITE` locks on `StockBalance` movements and first-row retry/upsert in `DocumentSequenceService.nextNumber`. |
| **PRIV-02** | Registration PII | `NOT_FIXED` | Product decision: persist `industry`/`gstin`/`phone`/`city` in PostgreSQL (for GST tax invoices) **or** remove unused inputs from `RegisterPage.tsx` and update `LegalPage.tsx`. |
| **RBAC-06** | HR self-approval | `NOT_FIXED` | Add `user_id` FK on `hr_employees` and block self-approval in `HrService.reviewLeave`. |
| **ETH-02** | Legal & GST | `REQUIRES_LEGAL_REVIEW` | Publish registered legal entity name, business address, named Grievance Officer, and explicit GST-inclusive/exclusive tax disclosures. |
| **OPS-01** | Infrastructure | `REQUIRES_EXTERNAL_CONFIGURATION` | Run `V11`–`V14` SQL in Supabase SQL Editor, align Render & Supabase regions, rotate exposed secrets, and verify live headers via `curl -I https://nexerp-app.vercel.app/`. |

---

## 4. Exact SQL Migrations to Run in Supabase (In Order)
1. `V11__add_cashfree_provider.sql` *(only if `CASHFREE` constraint wasn't already updated)*
2. `V12__billing_integrity_and_monthly_bills.sql`
3. `V13__remediation_security_and_billing_guards.sql`
4. `V14__processed_billing_events.sql`
