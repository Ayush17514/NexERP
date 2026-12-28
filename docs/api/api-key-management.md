# API Keys & Webhooks

## Tenant-Scoped API Keys (`X-API-Key`)
- Created in `/app/automation` (`POST /api/v1/automation/api-keys`).
- Format: `nxk_...` (plaintext shown **once** at creation; stored as **SHA-256 hash** in `api_keys.key_hash`).
- Usage example:
  ```bash
  curl https://nexerp.onrender.com/api/v1/inventory/products \
    -H "X-API-Key: nxk_YOUR_KEY_HERE"
  ```
- Revocation: `POST /api/v1/automation/api-keys/{keyId}/revoke` immediately disables authentication for that key.
- Module entitlements and `Tenant.Status == ACTIVE` are enforced identically to JWT users.

## Outbound Webhooks
- Registered via `POST /api/v1/automation/webhooks` (supports `targetUrl`, `eventType`, `name`).
- Dispatched asynchronously by `WebhookDispatcherService` with headers:
  - `Content-Type: application/json`
  - `X-NexERP-Event: <eventType>`
  - `X-NexERP-Signature: <hex HMAC-SHA256>`
- **SSRF Protection:** Blocks `localhost`, `.local`, loopback, link-local, RFC 1918 private, any-local, and multicast IPs.
- **Known Implementation Gap:** Line 45 of `WebhookDispatcherService.java` currently signs outbound payloads using `endpoint.getSecretPrefix()` instead of the full secret. Receivers should treat this as a **P1 fix item** before relying on outbound webhook signatures for high-trust automation.

## Inbound Billing Webhooks
- `POST /api/v1/billing/webhooks/{provider}`
- Requires header `X-NexERP-Signature` matching `HMAC-SHA256(rawBody, NEXERP_BILLING_WEBHOOK_SECRET)`.
- Fails closed (`401`) if `NEXERP_BILLING_WEBHOOK_SECRET` is unset or signature mismatches.
