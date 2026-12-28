# Security Limitations & Secrets Management

## Secrets Handling Policy
- **Never commit** `.env`, `.env.local`, `render.env`, or any file matching `*.env` (blocked by root `.gitignore`).
- **Never expose** `RAZORPAY_KEY_SECRET`, `NEXERP_CASHFREE_SECRET_KEY`, `NEXERP_JWT_SECRET`, `NEXERP_BILLING_WEBHOOK_SECRET`, `NEXERP_STRIPE_SECRET_KEY`, or `NEXERP_DB_PASSWORD` to frontend code (`VITE_*` variables are publicly embedded into client bundles).
- Only `VITE_RAZORPAY_KEY_ID` (public Key ID) is placed in `frontend/.env.local` / Vercel.

## Verified Security Limitations (Honest Disclosure)
1. **No Certifications / Audits:** NexERP does **not** currently hold ISO 27001, SOC 2, or third-party penetration-test certifications.
2. **Outbound Webhook Signing Key:** `WebhookDispatcherService.dispatch()` signs with `secretPrefix` rather than the full secret.
3. **No MFA / Brute-Force Lockout Persistence:** Rate limiting is in-memory; no persistent per-account lockout across restarts.
4. **Manual Data Export / Deletion:** No automated self-serve workspace export or erasure endpoint.
5. **No Automated Backup Verification in Repo:** Production backup and point-in-time recovery depend on the active Supabase plan tier (requires confirmation in Supabase Dashboard).
6. **Legacy Test Credentials Rotation:** Any credentials previously pasted in chat (Supabase DB password, Cashfree test secret, Razorpay test secret) must be rotated immediately in their respective dashboards.
