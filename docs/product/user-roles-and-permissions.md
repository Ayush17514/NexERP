# User Roles & Permissions

## Purpose
Describes NexERP's Role-Based Access Control (RBAC) model enforced via Spring Security `@PreAuthorize` annotations and frontend `hasPermission()` checks.

## Built-In Role Model
When a tenant registers, `DefaultRoleProvisioningService` seeds tenant-scoped roles in `roles` and assigns permission mappings in `role_permissions`.
- **`OWNER`:** Full tenant administration, billing, module toggling, user/role management, and all operational permissions.
- **`ADMIN`:** Broad administrative access including billing checkout, module toggling (`@PreAuthorize("hasAnyRole('OWNER', 'ADMIN')")`), users, and roles.
- **Custom Roles:** Owners/Admins can create additional tenant-scoped roles via `/app/roles` (`POST /api/v1/roles`) and bind specific permissions (`PUT /api/v1/roles/{roleId}/permissions`).

## Verified Permission Codes (From `@PreAuthorize` Annotations)

| Domain | Permission Codes |
|---|---|
| **Users & Roles** | `users.view`, `users.create`, `users.update`, `users.delete`, `roles.view`, `roles.create`, `roles.update`, `roles.delete`, `roles.assign` |
| **Audit** | `audit.view` |
| **Inventory** | `inventory.view`, `inventory.create`, `inventory.update`, `inventory.delete` |
| **Warehouses** | `warehouses.view`, `warehouses.create`, `warehouses.update`, `warehouses.delete` |
| **Procurement** | `procurement.view`, `procurement.create`, `procurement.approve`, `procurement.receive`, `procurement.cancel` |
| **Sales** | `sales.view`, `sales.create`, `sales.update`, `sales.approve`, `sales.cancel` |
| **Invoices** | `invoices.view`, `invoices.create`, `invoices.void` |
| **Accounting** | `accounting.view`, `accounting.create`, `accounting.post` |
| **CRM** | `crm.view`, `crm.manage` |
| **HR** | `hr.view`, `hr.manage` |
| **Automation** | `automation.view`, `automation.manage` |

*Spring Security maps each permission string in the JWT/API-key context to authority `PERM_<permission>`.*

## API Key Scopes
Requests authenticated via `X-API-Key: nxk_*` receive role/permission sets computed in `ApiKeyAuthenticationFilter.permissionsForScope(scope)`.

---

## Related Documentation
- [Authentication & Authorization](../architecture/authentication-and-authorization.md)
- [Security Overview & Threat Model](../security/security-overview.md)
