# API Endpoint Reference

## API Overview
- **Base Path:** `/api/v1` (proxied via Vercel `/api/:path*` → `https://nexerp.onrender.com/api/:path*`).
- **Content Type:** `application/json` (except `GET /api/v1/invoices/{invoiceId}/document` → `text/html`).
- **OpenAPI / Swagger:** **Not implemented** (gap: consider adding `springdoc-openapi` in a future iteration).
- **Public Endpoints (`permitAll`):**
  - `POST /api/v1/tenants/register`, `GET /api/v1/tenants/check-slug`
  - `GET /api/v1/modules/catalog`, `GET /api/v1/billing/capabilities`
  - `POST /api/v1/auth/login`, `/refresh`, `/logout`, `/forgot-password`, `/reset-password`, `/verify-email`
  - `POST /api/v1/billing/webhooks/{provider}` (HMAC verified via `X-NexERP-Signature`)
  - `GET /actuator/health`

## Complete Controller Endpoint Inventory

### Platform & Auth
| Method | Endpoint | Auth / Permission |
|---|---|---|
| `GET` | `/api/v1/tenants/check-slug?slug=` | Public |
| `POST` | `/api/v1/tenants/register` | Public |
| `GET` | `/api/v1/tenants/current` | Authenticated |
| `PUT` | `/api/v1/tenants/current` | `OWNER` / `ADMIN` |
| `POST` | `/api/v1/auth/login`, `/refresh`, `/logout` | Public |
| `POST` | `/api/v1/auth/forgot-password`, `/reset-password`, `/verify-email` | Public |
| `POST` | `/api/v1/auth/request-email-verification` | Authenticated |
| `GET` | `/api/v1/auth/me` | Authenticated |
| `GET` | `/api/v1/users`, `/{userId}` | `users.view` |
| `POST` / `PUT` / `DELETE` | `/api/v1/users`, `/{userId}` | `users.create` / `update` / `delete` |
| `PUT` | `/api/v1/users/{userId}/roles` | `roles.assign` |
| `GET` | `/api/v1/permissions` | `roles.view` |
| `GET` / `POST` / `PUT` / `DELETE` | `/api/v1/roles`, `/{roleId}`, `/{roleId}/permissions` | `roles.view` / `create` / `update` / `delete` |
| `GET` | `/api/v1/audit-logs` | `audit.view` (`AUDIT`) |

### Modules & Billing
| Method | Endpoint | Auth / Permission |
|---|---|---|
| `GET` | `/api/v1/modules/catalog` | Public |
| `GET` | `/api/v1/modules` | Authenticated |
| `PUT` | `/api/v1/modules/{moduleCode}` | `OWNER` / `ADMIN` |
| `GET` | `/api/v1/billing/capabilities` | Public |
| `GET` | `/api/v1/billing/subscription` | Authenticated |
| `POST` | `/api/v1/billing/checkout` | `OWNER` / `ADMIN` (sandbox fallback) |
| `POST` | `/api/v1/billing/cancel` | `OWNER` / `ADMIN` |
| `POST` | `/api/v1/billing/checkout-session` | `OWNER` / `ADMIN` (Stripe) |
| `POST` | `/api/v1/billing/cashfree/create-order` | `OWNER` / `ADMIN` |
| `GET` | `/api/v1/billing/cashfree/verify-order?orderId=` | `OWNER` / `ADMIN` |
| `POST` | `/api/v1/billing/razorpay/create-order` | `OWNER` / `ADMIN` |
| `POST` | `/api/v1/billing/razorpay/verify-payment` | `OWNER` / `ADMIN` |
| `POST` | `/api/v1/billing/webhooks/{provider}` | `X-NexERP-Signature` HMAC-SHA256 |

### Business Modules
| Module | Base Path | Endpoints |
|---|---|---|
| `INVENTORY` | `/api/v1/inventory/categories` | `GET`, `GET /{id}`, `POST`, `PUT /{id}`, `DELETE /{id}` |
| `INVENTORY` | `/api/v1/inventory/products` | `GET`, `GET /{id}`, `POST`, `PUT /{id}`, `DELETE /{id}` |
| `INVENTORY` | `/api/v1/inventory/stock` | `GET /balances`, `GET /movements`, `POST /movements`, `GET /transfers`, `POST /transfers`, `GET /alerts/low-stock` |
| `WAREHOUSES` | `/api/v1/warehouses` | `GET`, `GET /{id}`, `POST`, `PUT /{id}`, `DELETE /{id}` |
| `PROCUREMENT` | `/api/v1/procurement` | `GET/POST /suppliers`, `GET/POST /orders`, `POST /orders/{id}/approve`, `/receive`, `/cancel` |
| `SALES` | `/api/v1/sales/customers` | `GET`, `GET /{id}`, `POST`, `PUT /{id}`, `DELETE /{id}` |
| `SALES` | `/api/v1/sales/orders` | `GET`, `GET /{id}`, `POST`, `POST /{id}/submit`, `/approve`, `/cancel` |
| `INVOICING` | `/api/v1/invoices` | `GET`, `GET /{id}`, `POST /from-order/{orderId}`, `POST /{id}/payments`, `POST /{id}/void`, `GET /{id}/document` (`text/html`) |
| `ACCOUNTING` | `/api/v1/accounting` | `GET/POST /accounts`, `POST /accounts/seed-defaults`, `GET/POST /journals`, `GET /reports/trial-balance`, `GET /reports/profit-and-loss`, `GET/POST /credit-notes` |
| `CRM` | `/api/v1/crm` | `GET /pipeline`, `POST /leads`, `PATCH /leads/{id}/stage` |
| `HR` | `/api/v1/hr` | `GET/POST /employees`, `GET/POST /leaves`, `POST /leaves/{id}/approve`, `/reject` |
| `PLATFORM` | `/api/v1/automation` | `GET/POST /api-keys`, `POST /api-keys/{id}/revoke`, `GET/POST /webhooks`, `PATCH /webhooks/{id}`, `GET/POST /rules`, `PATCH /rules/{id}` |

---

## Related Documentation
- [Authentication & API Keys](../api/api-key-management.md)
- [Error Handling](../technical/testing-strategy.md)
