# Frontend Architecture

## Technology & Build Stack
- **Framework:** React `19.1.0` + React Router `7.6.0`
- **Language:** TypeScript `5.8.3`
- **Bundler:** Vite `6.3.5` (`tsc -b && vite build`)
- **Styling:** Tailwind CSS v4 (`@tailwindcss/vite`)
- **Icons:** `lucide-react` `0.511.0`

## Route Reference

| Route | Page Component | Access Requirement | Functionality | Status |
|---|---|---|---|---|
| `/` | `LandingPage.tsx` | Public | Swiss architectural monograph landing page, module pricing preview, contact, footer legal links | Implemented & Verified |
| `/login` | `LoginPage.tsx` | Public | Workspace slug + email + password login | Implemented & Verified |
| `/register` | `RegisterPage.tsx` | Public | 5-step onboarding (Business → Personal → Contact → Services → Payment) with live slug check | Implemented & Verified |
| `/forgot-password` | `ForgotPasswordPage.tsx` | Public | Requests SHA-256 reset token email | Implemented & Verified |
| `/reset-password` | `ResetPasswordPage.tsx` | Public | Redeems single-use reset token | Implemented & Verified |
| `/terms` | `LegalPage.tsx` (`terms`) | Public | Terms of Service (17 clauses) | Implemented & Verified |
| `/privacy` | `LegalPage.tsx` (`privacy`) | Public | Privacy Policy (11 clauses) | Implemented & Verified |
| `/refund` | `LegalPage.tsx` (`refund`) | Public | Refund & Cancellation Policy (8 clauses) | Implemented & Verified |
| `/app` | `DashboardPage.tsx` | Authenticated | Operational KPIs & low-stock alerts | Implemented & Verified |
| `/app/inventory` | `InventoryPage.tsx` | Auth + `INVENTORY` | Categories, products, stock balances/movements | Implemented & Verified |
| `/app/warehouses` | `WarehousesPage.tsx` | Auth + `WAREHOUSES` | Warehouses & inter-warehouse transfers | Implemented & Verified |
| `/app/procurement` | `ProcurementPage.tsx` | Auth + `PROCUREMENT` | Suppliers, POs, approve, receive GRN | Implemented & Verified |
| `/app/sales` | `SalesOrdersPage.tsx` | Auth + `SALES` | Customers, sales orders lifecycle | Implemented & Verified |
| `/app/invoices` | `InvoicesPage.tsx` | Auth + `INVOICING` | Invoices, payments, void, printable HTML | Implemented & Verified |
| `/app/accounting` | `AccountingPage.tsx` | Auth + `ACCOUNTING` | CoA, journals, Trial Balance, P&L, credit notes | Implemented & Verified |
| `/app/crm` | `CrmPage.tsx` | Auth + `CRM` | Leads & pipeline stages | Implemented & Verified |
| `/app/hr` | `HrPage.tsx` | Auth + `HR` | Employees & leave approvals | Implemented & Verified |
| `/app/automation` | `AutomationPage.tsx` | Authenticated | Workflow rules, webhooks, API keys | Implemented & Verified |
| `/app/users` | `UsersPage.tsx` | Authenticated | Staff CRUD & role assignment | Implemented & Verified |
| `/app/roles` | `RolesPage.tsx` | Authenticated | Custom roles & permission bindings | Implemented & Verified |
| `/app/audit-logs` | `AuditLogsPage.tsx` | Auth + `AUDIT` | Tenant audit log viewer | Implemented & Verified |
| `/app/modules` | `ModulesPage.tsx` | Authenticated | Module toggles, pending monthly bill, Cashfree/Razorpay/Stripe checkout | Implemented & Verified |
| `/verify-email` | *(missing)* | — | Referenced in `EmailService.java` email template; **not wired in `App.tsx`** | **Gap** |

## State Management & Guards
- **`AuthContext.tsx`:** Holds `user`, `tenantName`, `loading`, `login`, `register`, `logout`, `refreshMe`, `hasPermission`, and `hasModule` (fails closed when missing).
- **`ToastContext.tsx`:** Lightweight transient notification queue (`notify(msg, type)`).
- **`ModuleGuard.tsx`:** Client-side UX guard wrapping paid module routes (authoritative enforcement always lives on the backend).
- **`ErrorBoundary.tsx`:** Root crash catcher preventing white-screen failures.

## Payment & Utility Modules (`frontend/src/utils/`)
- `currency.ts` — Fixed FX conversion (`USD: 1, INR: 85, EUR: 0.92, GBP: 0.79`) and locale formatting.
- `cashfree.ts` — Dynamic Cashfree JS SDK v3 loader and `openCashfreeCheckout()`.
- `razorpay.ts` — Dynamic Razorpay Checkout JS loader, modal dismissal handling, and `payment.failed` rejection handling.

---

## Related Documentation
- [System Architecture](system-architecture.md)
- [Backend Architecture](backend-architecture.md)
- [Production Deployment](../deployment/production-deployment.md)
