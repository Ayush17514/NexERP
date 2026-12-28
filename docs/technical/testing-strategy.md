# Error Handling, Logging & Testing

## Standard API Error Format (`ApiErrorResponse`)
Unauthenticated or denied requests (and handled exceptions) return structured JSON:

```json
{
  "timestamp": "2026-12-27T13:49:16.425Z",
  "status": 401,
  "error": "Unauthorized",
  "message": "Authentication required",
  "path": "/",
  "validationErrors": null
}
```

### Key Exception Classes
- `BadRequestException` → `400 Bad Request`
- `UnauthorizedException` → `401 Unauthorized`
- `ForbiddenException` → `403 Forbidden`
- `ResourceNotFoundException` → `404 Not Found`
- Spring Security entry point (`401`) and access denied handler (`403`) configured in `SecurityConfig.java`.

## Logging
- Uses SLF4J (default Spring Boot Logback) writing structured text logs to `stdout` (captured automatically by Render logs in production).
- Notable logged events: Cashfree/Razorpay API failures, SSRF-blocked webhook attempts, Resend delivery failures (or `[DEV EMAIL]` warning when `NEXERP_RESEND_API_KEY` is unset).
- **Gap:** No centralized log aggregator (e.g., Loki/Datadog/Sentry), metrics dashboard, or automated alerting configured in-repo.

## Testing Strategy (`backend/src/test/java`)
Total test files: **24 Java test classes**.

| Category | Test Classes | Status |
|---|---|---|
| **Accounting** | `AccountingServiceTest` | Unit (Mockito) — Passing |
| **CRM & HR** | `CrmServiceTest`, `HrServiceTest` | Unit (Mockito) — Passing |
| **Inventory** | `ProductServiceTest`, `StockServiceTest`, `WarehouseServiceTest` | Unit (Mockito) — Passing |
| **Sales** | `InvoiceServiceTest`, `SalesOrderServiceTest` | Unit (Mockito) — Passing |
| **Platform / Auth / RBAC** | `AuthServiceTest`, `AuthActionTokenServiceTest`, `UserServiceTest`, `RoleServiceTest`, `DefaultRoleProvisioningServiceTest`, `TenantRegistrationServiceTest` | Unit (Mockito) — Passing |
| **Billing & Gateways** | `BillingServiceTest`, `RazorpayPaymentServiceTest` | Unit — Passing (`4/4` verified Dec 28, 2026) |
| **Automation** | `AutomationServiceTest` | Unit (Mockito) — Passing |
| **Security & Hardening** | `JwtServiceTest`, `EntitlementSecurityTest`, `ProductionHardeningTest`, `RateLimitFilterTest`, `ModuleSubscriptionServiceTest` | Unit — Passing |
| **Spring Boot Context / Persistence** | `BackendApplicationTests`, `PlatformPersistenceTest` | **Requires live PostgreSQL** (failed locally with password auth error for `postgres`) |

### Test Execution Commands
```powershell
# Frontend type-check + production bundle
Set-Location frontend; npm run build

# Backend unit tests (billing & Razorpay example)
Set-Location backend; ./mvnw "-Dtest=BillingServiceTest,RazorpayPaymentServiceTest" test
```

### Testing Gaps
- **No frontend automated tests** (unit, component, or E2E Playwright).
- **No CashfreePaymentService unit test** (mock HTTP response verification).
- **No Testcontainers** setup for running `PlatformPersistenceTest` automatically without a manually configured local Postgres instance.
- **No measured JaCoCo code coverage report.**
