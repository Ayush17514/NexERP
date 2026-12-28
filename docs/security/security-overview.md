# Security Overview & Threat Model

## Verified Security Controls (Implemented)
- **Password Storage:** `BCryptPasswordEncoder` (`SecurityConfig.java`).
- **Authentication:** Stateless HS256 JWT (`>=32`-byte secret enforced at startup) with constant-time signature comparison (`MessageDigest.isEqual`).
- **API Key Storage:** SHA-256 hashed (`api_keys.key_hash`); plaintext displayed once.
- **Security Headers:** CSP (`default-src 'self'; frame-ancestors 'none'`), HSTS (`31536000`, `includeSubDomains`), `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: STRICT_ORIGIN_WHEN_CROSS_ORIGIN`, `Permissions-Policy`.
- **Module Entitlement Enforcement:** `ModuleAccessInterceptor.normalizePath()` + live `TenantSubscription.isEntitled(now)` check in auth filters.
- **Payment Integrity:** Server-side Cashfree `GET /pg/orders/{id}` verification with `order_tags.nexerp_tenant_id` check; constant-time Razorpay `HMAC-SHA256(order_id + "|" + payment_id, secret)` verification; DB-enforced idempotency `UNIQUE (provider, external_order_id)` + pessimistic row locks.
- **SSRF Guard:** `WebhookDispatcherService.isSafePublicUrl()` blocks localhost, `.local`, private, loopback, link-local, and multicast addresses.
- **Rate Limiting:** `RateLimitFilter` present in `platform/security/`.

## Threat Model Matrix

| Risk | Affected Component | Existing Mitigation | Remaining Gap | Recommended Action |
|---|---|---|---|---|
| **Cross-tenant data access** | All JPA repositories | `TenantContext` + `tenant_id` scoping + `finally { clear() }` | No PostgreSQL RLS policies; `PlatformPersistenceTest` needs live DB | Add Testcontainers cross-tenant suite + evaluate RLS (**P1**) |
| **Privilege escalation / module bypass** | `ModuleAccessInterceptor`, `@PreAuthorize` | Path normalization + live subscription check + fail-closed `provisionModules` | Verify every new controller carries `@PreAuthorize` | Automated endpoint-security audit test (**P1**) |
| **Credential compromise** | `.env`, Render, Supabase | Secrets excluded by `.gitignore` | Prior test DB password / Cashfree / Razorpay test secrets pasted in chat | **Rotate all previously shared keys** (**P0**) |
| **Outbound webhook spoofing** | `WebhookDispatcherService.java` | HMAC-SHA256 header | **Uses `endpoint.getSecretPrefix()` as HMAC key** | Store encrypted/full signing secret and sign with full key (**P1**) |
| **Payment tampering / double credit** | `BillingController`, `BillingService` | `SELECT ... FOR UPDATE`, `UNIQUE (provider, external_order_id)`, HMAC / gateway API verify | Razorpay `verify-payment` reads `billingCycle` from request body | Store `billingCycle` in `payment_transactions` or fetch Razorpay order `notes` (**P1**) |
| **JWT theft via XSS** | Browser storage | CSP header, React escaping | Tokens in `localStorage` | Consider `HttpOnly; Secure; SameSite=Lax` cookies (**P2**) |
| **Webhook SSRF DNS rebinding** | `WebhookDispatcherService` | `InetAddress.getByName` check | TOCTOU between check and `sendAsync` | Validate resolved IP at connection time / restrict to HTTPS only (**P2**) |
| **Missing email verification UI** | `EmailService` | Single-use SHA-256 token backend | `/verify-email` route missing in `App.tsx` | Add `VerifyEmailPage.tsx` route (**P2**) |
| **No MFA / 2FA** | Auth | BCrypt + JWT | Single-factor login only | Add TOTP MFA for `OWNER`/`ADMIN` (**P3**) |

---

## Related Documentation
- [Multi-Tenancy Design](../architecture/multi-tenancy-design.md)
- [Production Readiness Assessment](../quality/production-readiness-assessment.md)
