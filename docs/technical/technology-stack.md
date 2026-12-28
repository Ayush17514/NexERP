# Technology Stack

| Layer | Technology | Version | Source |
|---|---|---|---|
| **Backend Language** | Java (Temurin) | 21 | `backend/pom.xml` |
| **Backend Framework** | Spring Boot | `4.1.3` | `backend/pom.xml` |
| **ORM** | Hibernate ORM (via Spring Data JPA) | `7.4.15.Final` | Render boot log |
| **Servlet Container** | Apache Tomcat | `11.0.27` | Render boot log |
| **JSON Serialization** | Jackson 3 (`tools.jackson.databind`) | Managed by Boot 4.1.3 | Backend imports |
| **DB Migrations** | Flyway + `flyway-database-postgresql` | Managed by Boot 4.1.3 | `backend/pom.xml` |
| **Database** | PostgreSQL (Supabase / Docker `postgres:17-alpine`) | 17 | `docker-compose.yml` / Render log |
| **Frontend Framework** | React | `19.1.0` | `frontend/package.json` |
| **Frontend Routing** | React Router | `7.6.0` | `frontend/package.json` |
| **Frontend Language** | TypeScript | `~5.8.3` | `frontend/package.json` |
| **Frontend Bundler** | Vite | `6.3.5` (lock `6.4.6`) | `frontend/package.json` / build |
| **CSS Framework** | Tailwind CSS v4 (`@tailwindcss/vite`) | `4.1.7` | `frontend/package.json` |
| **Icons** | `lucide-react` | `0.511.0` | `frontend/package.json` |
| **Containerization** | Docker + Docker Compose | Compose v2 | `docker-compose.yml` |
| **Hosting** | Vercel (FE) · Render (BE) · Supabase (DB) | Managed | `vercel.json` / `application-prod.yml` |

## Dependencies Not Present
- No OpenAPI / Swagger UI (`springdoc-openapi`) dependency.
- No frontend unit/E2E test runner (Vitest / Playwright / Jest) in `frontend/package.json`.
- No third-party Cashfree/Razorpay/Stripe/Resend SDK jars (direct `java.net.http.HttpClient`).
- No Redis/distributed cache (in-memory rate limit filter / direct PostgreSQL).
