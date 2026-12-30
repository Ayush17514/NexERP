# Integration Architecture

## External Integrations

| Provider | Purpose | Implementation | Auth Method | Status |
|---|---|---|---|---|
| **Cashfree PG (`2023-08-01`)** | UPI/Card/NetBanking checkout & `GET /pg/orders/{id}` verification | `CashfreePaymentService.java`, `cashfree.ts` | `x-client-id` + `x-client-secret` headers | Implemented (sandbox active; prod awaits KYC & live keys) |
| **Razorpay Orders (`v1`)** | Standard Web Checkout modal & HMAC-SHA256 verification | `RazorpayPaymentService.java`, `razorpay.ts` | HTTP Basic Auth (`key_id:key_secret`) | Implemented & unit-tested (test mode) |
| **Stripe Checkout** | Optional hosted checkout redirect | `StripeCheckoutService.java` | Bearer secret key | Partially implemented (no dedicated Stripe webhook verifier) |
| **Resend Email API** | Password reset & email verification emails | `EmailService.java` | Bearer API key | Conditional (logs warning in dev when unset) |
| **Customer Webhooks** | Event-driven outbound HTTP POST notifications | `WebhookDispatcherService.java` | `X-NexERP-Signature` HMAC-SHA256 | Partially implemented (see signing key note below) |

## Security Controls on Integrations
- **SSRF Guard (`WebhookDispatcherService.isSafePublicUrl`):** Blocks `localhost`, `.local`, loopback, link-local, site-local (`RFC 1918`), any-local, and multicast addresses.
- **Webhook Ingress Verification (`BillingController.verifyWebhookSignature`):** Requires `NEXERP_BILLING_WEBHOOK_SECRET` and validates `X-NexERP-Signature` via constant-time HMAC-SHA256 compare (fails closed if secret is empty).
- **Outbound Webhook Signing (`WebhookDispatcherService.dispatch`):** Signs `<timestamp>.<payload>` using the endpoint's AES-256-GCM encrypted signing secret decrypted only at dispatch time via `NEXERP_WEBHOOK_ENCRYPTION_KEY`. Includes `X-NexERP-Timestamp` for replay protection.

---

## Related Documentation
- [API Keys & Webhooks](../api/api-key-management.md)
- [Environment Configuration](../deployment/environment-configuration.md)
