# Feature Catalog

## Purpose
Evidence-based catalog of NexERP features mapped directly to backend controllers, frontend pages, and database migrations.

| Feature | Description | Implementation Status | Evidence | Limitations |
|---|---|---|---|---|
| **Public Marketing Site** | Swiss monograph landing page with module catalog, live preview, contact link, and legal pages | Implemented & Verified | `LandingPage.tsx`, `LegalPage.tsx`, `vite build` | Static contact email (`mailto:`); no contact form backend |
| **5-Step Organization Onboarding** | Business, Personal, Contact, Services, and Payment steps with live slug check | Implemented & Verified | `RegisterPage.tsx`, `TenantController.java` (`/check-slug`, `/register`) | GSTIN format check is regex-only (no government API lookup) |
| **Authentication & Sessions** | Tenant-scoped login, HS256 JWT, refresh token rotation, logout | Implemented & Verified | `AuthController.java`, `JwtService.java`, `AuthServiceTest.java` | Tokens stored in browser storage; no MFA/2FA |
| **Password Reset & Email Verification** | SHA-256 hashed single-use action tokens via `EmailService` | Partially Implemented | `AuthActionTokenService.java`, `EmailService.java`, `ForgotPasswordPage.tsx`, `ResetPasswordPage.tsx` | Live email requires `NEXERP_RESEND_API_KEY`; `/verify-email` frontend route is missing in `App.tsx` |
| **RBAC (Users, Roles, Permissions)** | Custom roles, permission assignment, staff CRUD | Implemented & Verified | `UserController.java`, `RoleController.java`, `PermissionController.java` | No email invite flow with temporary magic link |
| **Audit Logging** | Tenant-scoped operational and security event trail | Implemented & Verified | `AuditLogController.java`, `AuditService.java`, `V2__create_audit_logs.sql` | Read-only viewer; no CSV export or automated retention purge |
| **Modular App Store & Entitlements** | Enable/disable modules with dependency validation and server-side gating | Implemented & Verified | `ModuleController.java`, `ModuleAccessInterceptor.java`, `EntitlementSecurityTest.java` | No scheduled downgrade at end-of-cycle |
| **SaaS Billing & Pending Monthly Bills** | Single `OPEN` pending bill per tenant, settled atomically via locked ACID transaction | Implemented & Verified | `BillingService.java`, `V12__billing_integrity_and_monthly_bills.sql`, `ModulesPage.tsx` | Fixed USD→INR rate (`85.00`); manual checkout (no auto-debit) |
| **Cashfree Payments** | Create order, JS SDK v3 checkout, server-side `GET /pg/orders/{id}` verification | Implemented (Unverified Live Prod) | `CashfreePaymentService.java`, `cashfree.ts`, `BillingController.java` | Requires `V11`+`V12` applied in Supabase & live KYC approval for prod |
| **Razorpay Standard Checkout** | Create order (`>=100` paise), modal checkout, constant-time HMAC-SHA256 verification | Implemented & Verified (Unit) | `RazorpayPaymentService.java`, `razorpay.ts`, `RazorpayPaymentServiceTest.java` | Requires live keys in Render/Vercel for prod payments |
| **Stripe Checkout** | Optional checkout-session redirect when `NEXERP_STRIPE_SECRET_KEY` is configured | Partially Implemented | `StripeCheckoutService.java`, `BillingController.java` | No dedicated Stripe webhook signature adapter distinct from `X-NexERP-Signature` |
| **Inventory Core** | Categories, products, stock balances, stock movements, low-stock alerts | Implemented & Verified | `ProductController.java`, `StockController.java`, `InventoryPage.tsx` | No barcode scanning or batch/serial tracking |
| **Multi-Warehouse** | Multiple hubs and inter-warehouse stock transfers | Implemented & Verified | `WarehouseController.java`, `WarehousesPage.tsx`, `V3` | No bin/rack-level location mapping |
| **Procurement & GRN** | Suppliers, purchase orders, approve, receive into stock, cancel | Implemented & Verified | `ProcurementController.java`, `ProcurementPage.tsx`, `V5` | No automated RFQ or 3-way supplier invoice matching |
| **Sales & Orders** | Customers, sales orders, submit, approve, cancel, stock reservation | Implemented & Verified | `CustomerController.java`, `SalesOrderController.java`, `SalesOrdersPage.tsx` | No online customer portal |
| **Invoicing & Payments** | Convert order to invoice, record partial/full payments, void, printable HTML | Implemented & Verified | `InvoiceController.java`, `InvoicesPage.tsx`, `V4` | HTML print view (no server-generated binary PDF engine) |
| **Accounting & GL** | Chart of accounts, double-entry journals, Trial Balance, P&L, credit notes | Implemented & Verified | `AccountingController.java`, `AccountingPage.tsx`, `V8` | No full bank feed sync or statutory tax filing |
| **CRM & Pipeline** | Leads and stage progression | Implemented & Verified | `CrmController.java`, `CrmPage.tsx`, `V10` | No email sync or campaign automation |
| **HR & Attendance** | Employee directory and leave request approve/reject | Implemented & Verified | `HrController.java`, `HrPage.tsx`, `V10` | No payroll calculation or biometric attendance |
| **Automation & API Extensibility** | Workflow rules, outbound webhooks, tenant-scoped `nxk_*` API keys | Partially Implemented | `AutomationController.java`, `WebhookDispatcherService.java`, `ApiKeyAuthenticationFilter.java` | Outbound webhook currently signs with `secretPrefix` (see [Security Limitations](../security/security-limitations.md)) |

---

## Related Documentation
- [Modules Overview](modules-overview.md)
- [Production Readiness Assessment](../quality/production-readiness-assessment.md)
- [Known Limitations](../quality/known-limitations.md)
