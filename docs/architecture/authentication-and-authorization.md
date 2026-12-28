# Authentication & Authorization

## Authentication Mechanisms

### 1. Stateless HS256 JWT (`JwtService.java`)
- **Algorithm:** `HMAC-SHA256` with secret minimum length of **32 bytes** (enforced at startup).
- **Claims:** `iss` (`nexerp`), `sub` (`userId`), `tid` (`tenantId`), `tslug` (`tenantSlug`), `email`, `roles`, `perms`, `iat`, `exp` (default `3600` seconds).
- **Signature Verification:** Constant-time `MessageDigest.isEqual` to mitigate timing attacks.
- **Refresh Tokens:** Stored in PostgreSQL table `refresh_tokens` (`V5`) supporting `/api/v1/auth/refresh` and `/api/v1/auth/logout`.

### 2. Tenant-Scoped API Keys (`ApiKeyAuthenticationFilter.java`)
- Header: `X-API-Key: nxk_...`
- Stored hashed with **SHA-256** (`api_keys.key_hash`, unique index `uq_api_keys_hash`).
- Checks active flag, `Tenant.Status == ACTIVE`, and live `TenantSubscription.isEntitled(now)`.

### 3. Single-Use Action Tokens (`AuthActionTokenService.java`)
- Password reset and email verification tokens stored hashed in `auth_action_tokens` (`V9`).

## Authentication Flow

```mermaid
sequenceDiagram
    participant Client
    participant AuthCtrl as AuthController
    participant AuthSvc as AuthService
    participant DB as PostgreSQL
    participant Jwt as JwtService

    Client->>AuthCtrl: POST /api/v1/auth/login (tenantSlug, email, password)
    AuthCtrl->>AuthSvc: authenticate()
    AuthSvc->>DB: Lookup tenant + user by (tenant_id, LOWER(email))
    AuthSvc->>AuthSvc: BCryptPasswordEncoder.matches()
    AuthSvc->>Jwt: generateToken(user, roles, perms)
    AuthSvc->>DB: Persist refresh_token
    AuthCtrl-->>Client: accessToken, refreshToken, tenant, roles, permissions
```

## Authorization Layers
1. **URL Security Rules (`SecurityConfig.java`):** Explicit `permitAll()` whitelist; all other routes require authentication (`anyRequest().authenticated()`).
2. **Module Entitlement Gate (`ModuleAccessInterceptor.java`):** Normalizes URI and blocks access to disabled or unentitled modules.
3. **Method Security (`@PreAuthorize`):** Checks either `hasAnyRole('OWNER', 'ADMIN')` (billing, modules, tenant update) or `hasAuthority('PERM_<code>')`.

---

## Related Documentation
- [User Roles & Permissions](../product/user-roles-and-permissions.md)
- [API Keys & Webhooks](../api/api-key-management.md)
- [Security Overview](../security/security-overview.md)
