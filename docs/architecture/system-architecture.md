# System Architecture

## Purpose & Scope
High-level technical architecture of NexERP across client browser, edge hosting, API server, database, and external service integrations.

## Architecture Diagram

```mermaid
flowchart LR
    Browser["Browser (React 19 SPA)"]
    Vercel["Vercel Edge / CDN (nexerp-app.vercel.app)"]
    Render["Render Web Service (Spring Boot 4 / Java 21)"]
    Supabase["Supabase PostgreSQL 17 (EU-West-1, SSL)"]
    Cashfree["Cashfree PG API (2023-08-01)"]
    Razorpay["Razorpay Orders API (v1)"]
    Stripe["Stripe Checkout API (Optional)"]
    Resend["Resend Email API (Optional)"]
    ExtWH["Customer Webhook Endpoints (HTTPS)"]

    Browser -->|HTTPS SPA + assets| Vercel
    Vercel -->|/api/* rewrite proxy| Render
    Render -->|JDBC / HikariCP (max 5)| Supabase
    Render -->|REST + API keys| Cashfree
    Render -->|Basic Auth REST| Razorpay
    Render -->|Optional Checkout Session| Stripe
    Render -->|Optional Email| Resend
    Render -.->|Async HMAC POST + SSRF Guard| ExtWH
```

## Key Architectural Characteristics
- **Modular Monolith Backend:** Single deployable Spring Boot JAR organized cleanly into domain packages (`platform`, `inventory`, `procurement`, `sales`, `accounting`, `crm`, `hr`, `common`).
- **Stateless REST API:** Zero server-side HTTP session state (`SessionCreationPolicy.STATELESS`); every request authenticates via Bearer HS256 JWT or `X-API-Key: nxk_*`.
- **Shared-Database Multi-Tenancy:** All tenant records live in a single PostgreSQL database, isolated logically via `tenant_id` columns, indexes, and request-scoped `TenantContext`.
- **Strict Proxy Architecture:** `frontend/vercel.json` rewrites `/api/:path*` to `https://nexerp.onrender.com/api/:path*` and falls back all SPA routes to `/index.html`.
- **Zero Extra Gateway SDK Bloat:** Cashfree, Razorpay, and Resend integrations use Java 21's built-in `java.net.http.HttpClient` and `javax.crypto.Mac`.

## Related Documentation
- [Frontend Architecture](frontend-architecture.md)
- [Backend Architecture](backend-architecture.md)
- [Multi-Tenancy Design](multi-tenancy-design.md)
- [Integration Architecture](integration-architecture.md)
