# Production Deployment & Operations

## Current Production Topology
- **Frontend (Vercel):**
  - Root Directory: `frontend`
  - Build Command: `npm run build` (`tsc -b && vite build`)
  - Output Directory: `dist`
  - Config: `frontend/vercel.json` rewrites `/api/:path*` → `https://nexerp.onrender.com/api/:path*` and `/(.*)` → `/index.html`.
- **Backend (Render):**
  - Build: Multi-stage `backend/Dockerfile` (`eclipse-temurin:21-jdk-alpine` → `21-jre-alpine`, non-root user `nexerp`).
  - Active Profile: `prod` (`SPRING_PROFILES_ACTIVE=prod`, `SPRING_FLYWAY_ENABLED=false`).
  - Expected cold-start time on free tier: ~60–120 seconds.
- **Database (Supabase PostgreSQL 17):**
  - Pooled connection over port `5432` with `?sslmode=require`.
  - Schema managed manually via `database/supabase_full_schema.sql` and incremental migrations (`V11`, `V12`).

## Release Verification Checklist
1. Apply any new SQL migrations in **Supabase SQL Editor** before deploying backend changes.
2. Confirm `frontend` passes `npm run build` (`exit 0`).
3. Confirm backend unit tests pass.
4. Push to `main` → verify Render shows **`Your service is live`** and Vercel shows **`Ready`**.
5. Probe public endpoints:
   - `GET https://nexerp.onrender.com/api/v1/billing/capabilities` → verify live gateway flags.
   - `GET https://nexerp.onrender.com/api/v1/modules/catalog` → verify module catalog.
   - Open `https://nexerp-app.vercel.app/terms`, `/privacy`, `/refund`.
6. Execute one low-value smoke payment (if billing changed) and verify pending bill clears to `PAID`.

## Operations & Troubleshooting
| Symptom | Likely Cause | Resolution |
|---|---|---|
| `401 Unauthorized` on `/` | Normal (root requires auth) | Probe `/api/v1/billing/capabilities` instead |
| Render `No open ports detected` | Spring Boot still booting on free tier | Wait ~2 minutes for `Started BackendApplication` |
| Cashfree checkout blocked in prod | Domain not whitelisted or `NEXERP_APP_BASE_URL` wrong | Whitelist domain in Cashfree Prod Dashboard & verify env var |
| DB `CHECK` constraint violation on `CASHFREE` | `V11` SQL not applied in Supabase | Run `V11__add_cashfree_provider.sql` in Supabase SQL Editor |
| `payment_transactions` relation does not exist | `V12` SQL not applied in Supabase | Run `V12__billing_integrity_and_monthly_bills.sql` |
| Vercel `/terms` returns 404 | Root directory misconfigured | Set Vercel Root Directory to `frontend` |
| Emails not arriving | `NEXERP_RESEND_API_KEY` unset | Configure Resend key in Render & verify sender domain |

## Backup, Restore & Monitoring (Proposed / Gaps)
- **Not configured in repo:** automated off-site DB backup scripts, Prometheus/Grafana metrics, uptime alerting, or centralized error tracking (Sentry).
- **Recommended procedure:** Enable Supabase automated daily backups/PITR (verify plan tier), add UptimeRobot/BetterStack ping on `/api/v1/billing/capabilities`, and document rollback via Render **Rollback to previous deploy** + Vercel instant rollback.
