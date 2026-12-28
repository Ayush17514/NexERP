# Project Structure

```text
NexERP/
├── .env.example                 # Safe local Docker Compose env template
├── .gitignore                   # Ignores .env, *.env, render.env, node_modules, dist, target
├── docker-compose.yml           # Local postgres:17-alpine + backend + frontend stack
├── README.md                    # Short repository summary
├── .github/                     # CI workflows
├── database/
│   └── supabase_full_schema.sql # Combined V1-V12 SQL for manual Supabase provisioning
├── docs/                        # This documentation suite
├── backend/
│   ├── pom.xml                  # Maven project (Java 21, Spring Boot 4.1.3)
│   ├── Dockerfile               # Multi-stage eclipse-temurin:21 build & runtime image
│   └── src/
│       ├── main/java/com/nexerp/
│       │   ├── accounting/      # GL accounts, journals, credit notes, Trial Balance, P&L
│       │   ├── common/          # Exceptions, error response, document sequences, idempotency
│       │   ├── crm/             # Leads and pipeline stages
│       │   ├── hr/              # Employees and leave requests
│       │   ├── inventory/       # Catalog (products, categories), warehouses, stock
│       │   ├── platform/        # Tenant, auth, user, access, module, billing, audit, automation, notification, security
│       │   ├── procurement/     # Suppliers and purchase orders (GRN)
│       │   └── sales/           # Customers, sales orders, invoices, payments
│       ├── main/resources/
│       │   ├── application.yaml
│       │   ├── application-dev.yml
│       │   ├── application-prod.yml
│       │   └── db/migration/    # V1..V12 Flyway SQL migrations
│       └── test/java/com/nexerp/ # 24 test classes (unit, security, persistence)
└── frontend/
    ├── index.html               # Fonts + Cashfree JS SDK v3 + Razorpay Checkout JS
    ├── package.json             # React 19, Vite 6, Tailwind v4, React Router 7
    ├── vercel.json              # /api/* rewrite proxy to Render + SPA fallback
    ├── public/images/           # Landing monograph photography & dashboard preview
    └── src/
        ├── App.tsx              # Public and protected route tree
        ├── api/                 # Fetch client wrapper & auth event bus
        ├── components/          # BrandMark, ErrorBoundary, Layout, Modal, ModuleGuard, etc.
        ├── context/             # AuthContext, ToastContext
        ├── pages/               # 20 route pages (public + /app/* ERP pages)
        ├── types/               # Shared TypeScript interfaces
        └── utils/               # cashfree.ts, razorpay.ts, currency.ts
```

## Notes
- Local secret files (`.env`, `frontend/.env.local`, `render.env`) are intentionally excluded from git via `.gitignore`.
- `Reference.mp4` exists at repo root as a non-runtime reference asset.
