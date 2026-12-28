# Known Limitations & Technical Debt

1. **`WebhookDispatcherService.java:45`:** Signs outbound webhook payloads with `endpoint.getSecretPrefix()` instead of the full secret.
2. **`BillingController.verifyRazorpayPayment()`:** Derives `billingCycle` from the client request body rather than the server-side `payment_transactions` record or Razorpay order `notes`.
3. **Missing `/verify-email` Frontend Route:** `EmailService.sendEmailVerification()` links to `/verify-email?token=...`, which currently falls through to the landing redirect in `App.tsx`.
4. **Fixed Exchange Rates:** `currency.ts` and `BillingController.java` duplicate hardcoded rates (`USD: 1, INR: 85, EUR: 0.92, GBP: 0.79`).
5. **No OpenAPI / Swagger Spec:** API consumers have no machine-readable `/v3/api-docs` schema yet.
6. **No Frontend Automated Tests:** Zero Vitest/Playwright tests configured in `frontend/package.json`.
7. **SpringBootTest DB Coupling:** `BackendApplicationTests` and `PlatformPersistenceTest` depend on a manually configured local Postgres password instead of Testcontainers.
8. **No PostgreSQL RLS:** Tenant isolation relies strictly on application-layer scoping.
9. **No Self-Serve Export/Import:** No CSV product/customer import or automated workspace GDPR/DPDP export/deletion UI.
10. **Duplicated FX conversion helper in `BillingController`:** Should be extracted into a shared pricing/currency service.
