# Legal & Customer-Facing Documentation Audit

## Scope
Cross-check of `/terms`, `/privacy`, `/refund` (`frontend/src/pages/LegalPage.tsx`), and landing footer (`LandingPage.tsx`) against the actual NexERP codebase and current Indian law as of December 28, 2026.

## Supported vs. Partial vs. Unsupported Claims

| Claim Area | Current Status | Codebase Reality |
|---|---|---|
| Tenant isolation (`tenant_id`), BCrypt, HS256 JWT, SHA-256 API keys | **Supported** | Verified in `SecurityConfig`, `JwtService`, `ApiKeyAuthenticationFilter` |
| Server-side Cashfree & Razorpay verification, ACID pending bills | **Supported** | Verified in `BillingService`, `BillingController`, `V12` |
| Hosting in Vercel / Render / Supabase (EU-West-1) | **Supported** | Verified in `vercel.json`, Render log, JDBC URL |
| Outbound HMAC webhook signing | **Partially Supported** | Currently uses `secretPrefix` in `WebhookDispatcherService.java` (P1 fix) |
| Transactional email delivery (Resend) | **Partially Supported** | Live only when `NEXERP_RESEND_API_KEY` is configured; `/verify-email` route absent in `App.tsx` |
| Self-serve data export / deletion | **Not Implemented (Disclosed)** | Accurately disclosed as manual email request |
| ISO 27001 / SOC 2 / SLA / automated backups | **Not Claimed (Disclosed)** | Explicitly disclaimed in Privacy §7 & Terms §12 |

## Items Requiring Business-Owner & Legal Counsel Confirmation
1. Legal entity name, type, CIN/LLPIN/GSTIN, and registered office address.
2. Named Grievance Officer (name, designation, address, email).
3. Exclusive jurisdiction city/court in India.
4. GST tax treatment (inclusive vs. exclusive pricing and GST invoice compliance).
5. Retention durations for audit logs, tax records, and canceled workspaces.
6. Final legal review under the **DPDP Act, 2023 & DPDP Rules, 2025** (Phase 3 commences May 13, 2027), **IT Act, 2000 & SPDI Rules, 2011** (transitional enforcement until May 13, 2027), **Indian Contract Act, 1872**, and **Consumer Protection Act, 2019** (self-employment exception).
