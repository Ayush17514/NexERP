# NexERP Technical & Product Documentation

> **Status:** Active Development — Evidence-based documentation derived directly from repository source code, migrations (`V1`–`V12`), configuration profiles, and automated tests.
> **Last Audited:** December 28, 2026
> **Application Stack:** Java 21 · Spring Boot `4.1.3` · PostgreSQL 17 · Flyway · React 19 · TypeScript 5.8 · Vite 6 · Tailwind CSS v4

Welcome to the central engineering, product, security, and operations documentation suite for **NexERP** — a modular, multi-tenant cloud ERP platform designed for small and medium enterprises (SMEs).

---

## Navigation by Audience

| Role | Start Here | Key Next Docs |
|---|---|---|
| **Product / Stakeholders** | [Product Overview](product/product-overview.md) | [Feature Catalog](product/feature-catalog.md) · [Modules Overview](product/modules-overview.md) · [Production Readiness](quality/production-readiness-assessment.md) |
| **Backend Engineers** | [Backend Architecture](architecture/backend-architecture.md) | [API Endpoint Reference](api/endpoint-reference.md) · [Database Schema](database/schema-reference.md) · [Development Workflow](development/development-workflow.md) |
| **Frontend Engineers** | [Frontend Architecture](architecture/frontend-architecture.md) | [Project Structure](technical/project-structure.md) · [Auth & Authorization](architecture/authentication-and-authorization.md) · [Environment & Local Dev](deployment/environment-configuration.md) |
| **Security & Compliance** | [Security Overview & Threat Model](security/security-overview.md) | [Security Limitations](security/security-limitations.md) · [Multi-Tenancy Design](architecture/multi-tenancy-design.md) · [Legal Review Report](quality/legal-documentation-audit.md) |
| **DevOps / Operations** | [System Architecture](architecture/system-architecture.md) | [Environment Configuration](deployment/environment-configuration.md) · [Production Deployment & Ops](deployment/production-deployment.md) · [Production Readiness](quality/production-readiness-assessment.md) |

---

## Documentation Directory Structure

### Product (`docs/product/`)
- [Product Overview](product/product-overview.md) — Vision, target users, Platform Core vs. modular apps, and scope boundaries.
- [Feature Catalog](product/feature-catalog.md) — Evidence-based feature matrix with implementation status (`Implemented`, `Partial`, `Planned`).
- [Modules Overview](product/modules-overview.md) — Module catalog, pricing, dependencies, and entitlement rules.
- [User Roles & Permissions](product/user-roles-and-permissions.md) — RBAC model, built-in roles, and permission codes.
- [User Workflows](product/user-workflows.md) — Onboarding, billing settlement, order-to-cash, procure-to-pay, and automation flows.

### Architecture (`docs/architecture/`)
- [System Architecture](architecture/system-architecture.md) — High-level architecture, component boundaries, and Mermaid diagrams.
- [Frontend Architecture](architecture/frontend-architecture.md) — React 19 + Vite 6 SPA, routing, guards, state management, and design system.
- [Backend Architecture](architecture/backend-architecture.md) — Spring Boot 4 modular monolith layers, filters, interceptors, and transactions.
- [Multi-Tenancy Design](architecture/multi-tenancy-design.md) — Shared-database `tenant_id` isolation, context propagation, and enforcement points.
- [Authentication & Authorization](architecture/authentication-and-authorization.md) — JWT lifecycle, refresh tokens, `X-API-Key`, RBAC, and module guards.
- [Integration Architecture](architecture/integration-architecture.md) — Cashfree, Razorpay, Stripe, Resend email, and outbound webhooks.

### Technical (`docs/technical/`)
- [Technology Stack](technical/technology-stack.md) — Verified framework versions, build tools, and runtime requirements.
- [Project Structure](technical/project-structure.md) — Repository layout mapped to responsibilities.
- [Error Handling, Logging & Testing](technical/testing-strategy.md) — Standard API error shape, exception mapping, logging, and 24 test classes.

### Database (`docs/database/`)
- [Schema Reference & Overview](database/schema-reference.md) — PostgreSQL 17, Flyway vs. manual Supabase schema, pooling, and complete table inventory (`V1`–`V12`).
- [Entity Relationships](database/entity-relationships.md) — Mermaid ER diagram covering Platform, Billing, Inventory, Sales, Accounting, CRM, HR, and Automation.
- [Migrations & Data Integrity](database/migrations.md) — Migration sequence, constraints, partial unique indexes, and ACID settlement rules.

### API (`docs/api/`)
- [Endpoint Reference & Overview](api/endpoint-reference.md) — REST conventions, versioning (`/api/v1`), OpenAPI gap, and every verified endpoint across 20 controllers.
- [API Keys & Webhooks](api/api-key-management.md) — Tenant API key lifecycle, HMAC signing, SSRF protection, and known webhook limitation.

### Security (`docs/security/`)
- [Security Overview & Threat Model](security/security-overview.md) — Defense-in-depth controls and risk matrix covering multi-tenancy, auth, billing, APIs, and webhooks.
- [Secrets Management & Limitations](security/security-limitations.md) — Safe env handling, verified limitations, and remediation items.

### Deployment & Operations (`docs/deployment/`)
- [Local Development & Env Config](deployment/environment-configuration.md) — Windows setup, Docker Compose, Maven, Vite, and complete env var matrix (no secret values).
- [Production Deployment & Operations](deployment/production-deployment.md) — Vercel, Render, Supabase, health checks, troubleshooting, and backup/monitoring gaps.

### Development (`docs/development/`)
- [Development Workflow](development/development-workflow.md) — Adding a module, adding an endpoint, DB migrations, and quality gates.

### Quality & Readiness (`docs/quality/`)
- [Production Readiness Assessment](quality/production-readiness-assessment.md) — Evidence-based `PASS`/`PARTIAL`/`FAIL`/`NOT VERIFIED` scorecard and P0–P3 roadmap.
- [Legal & Website Documentation Audit](quality/legal-documentation-audit.md) — Implementation vs. `/terms`, `/privacy`, `/refund` claim matrix.
- [Known Limitations & Technical Debt](quality/known-limitations.md) — Verified code gaps, missing tests, and prioritized fixes.

### Reference (`docs/reference/`)
- [Glossary & Changelog](reference/glossary.md) — Domain terminology, status definitions, and documentation changelog.

---

## Status Classification Key

Every claim in this documentation suite uses these definitions:

| Label | Meaning |
|---|---|
| **Implemented & Verified** | Source code exists and relevant unit/build verification succeeded in this repository. |
| **Implemented (Untested / Unverified E2E)** | Code exists, but automated integration or live production E2E proof is incomplete. |
| **Partially Implemented** | Core scaffolding exists, but key production behaviors or edge cases are missing. |
| **Planned / Not Implemented** | Not present in current source code or configuration. |
| **Requires Confirmation** | Depends on external hosting settings, business decisions, or legal review. |

> **Important Note:** Documentation completeness does **not** imply NexERP is ready for unrestricted commercial production or legally certified. See [Production Readiness Assessment](quality/production-readiness-assessment.md) and [Legal & Website Documentation Audit](quality/legal-documentation-audit.md).
