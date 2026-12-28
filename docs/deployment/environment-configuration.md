# Local Development & Environment Configuration

## Prerequisites (Windows)
- **Java 21** (Temurin / OpenJDK)
- **Node.js 20+** and `npm`
- **PostgreSQL 17** (or **Docker Desktop** using `docker-compose.yml`)
- **Git**

## Option A: Docker Compose (Recommended)
```powershell
Copy-Item .env.example .env
# Edit .env with local passwords
docker compose up --build
```
- Frontend: `http://localhost:5173`
- Backend: `http://localhost:8080`
- PostgreSQL: `localhost:5432` (`nexerp`)

## Option B: Run Manually
```powershell
# Backend (dev profile runs Flyway V1-V12 automatically)
Set-Location backend
$env:NEXERP_DB_PASSWORD="<your-local-postgres-password>"
.\mvnw spring-boot:run

# Frontend (separate terminal)
Set-Location frontend
npm install
npm run dev
```

## Complete Environment Variable Reference

| Variable | Side | Required in Prod | Purpose |
|---|---|:---:|---|
| `SPRING_PROFILES_ACTIVE` | Backend | Yes (`prod`) | Selects `application-prod.yml` |
| `SPRING_FLYWAY_ENABLED` | Backend | Yes (`false`) | Disables Flyway in prod when schema is managed manually |
| `PORT` | Backend | Render auto-sets | HTTP server port (default `8080`) |
| `NEXERP_DB_URL` | Backend | Yes | JDBC URL (`jdbc:postgresql://<host>:5432/postgres?sslmode=require`) |
| `NEXERP_DB_USERNAME` | Backend | Yes | PostgreSQL username |
| `NEXERP_DB_PASSWORD` | Backend | Yes | PostgreSQL password |
| `NEXERP_JWT_SECRET` | Backend | Yes (`>=32` bytes) | HS256 JWT signing key |
| `NEXERP_JWT_EXPIRATION_SECONDS` | Backend | Optional (`3600`) | Access token TTL in seconds |
| `NEXERP_APP_BASE_URL` | Backend | Yes | Frontend URL (`https://nexerp-app.vercel.app`) for redirects & emails |
| `NEXERP_CORS_ALLOWED_ORIGINS` | Backend | Yes | Comma-separated allowed browser origins |
| `NEXERP_BILLING_WEBHOOK_SECRET` | Backend | Yes | HMAC-SHA256 secret for `POST /api/v1/billing/webhooks/{provider}` |
| `NEXERP_CASHFREE_APP_ID` | Backend | Optional | Cashfree PG App ID |
| `NEXERP_CASHFREE_SECRET_KEY` | Backend | Optional | Cashfree PG Secret Key |
| `NEXERP_CASHFREE_ENV` | Backend | Optional (`sandbox`) | `sandbox` or `production` |
| `NEXERP_RAZORPAY_KEY_ID` / `RAZORPAY_KEY_ID` | Backend | Optional | Razorpay Key ID |
| `NEXERP_RAZORPAY_KEY_SECRET` / `RAZORPAY_KEY_SECRET` | Backend | Optional | Razorpay Key Secret |
| `NEXERP_STRIPE_SECRET_KEY` | Backend | Optional | Stripe secret key |
| `NEXERP_RESEND_API_KEY` | Backend | Optional | Resend API key for live emails |
| `NEXERP_EMAIL_FROM` | Backend | Optional | Sender header (`NexERP <noreply@nexerp.app>`) |
| `VITE_RAZORPAY_KEY_ID` | Frontend | Optional | Public Razorpay Key ID (**never** the secret) |

> Use placeholders only in version-controlled files; store real values in Render / Vercel dashboards.
