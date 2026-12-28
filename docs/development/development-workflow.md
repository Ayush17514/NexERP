# Development Workflow

## Adding a New ERP Module
1. Add a Flyway migration (`V<next>__...sql`) inserting into `erp_modules` and creating tenant-scoped tables (`tenant_id NOT NULL REFERENCES tenants(id)` + unique indexes per tenant).
2. Add backend package (`entity`, `repository`, `dto`, `service`, `controller`) under `com.nexerp.<module>`.
3. Annotate endpoints with `@PreAuthorize("hasAuthority('PERM_<module>.<action>')")`.
4. Register path prefix mapping in `ModuleAccessInterceptor.java` (`PREFIX_TO_MODULE`).
5. Seed module permissions in `DefaultRoleProvisioningService`.
6. Create frontend page in `frontend/src/pages/`, add `<ModuleGuard>` route in `App.tsx`, and add sidebar link in `Layout.tsx`.
7. Add unit tests (and apply SQL migration manually in Supabase before prod deploy while Flyway is disabled in `prod`).

## Quality Gates Before Merging to `main`
- `Set-Location frontend; npm run build` exits `0`.
- Backend unit tests pass (`./mvnw test` or targeted `-Dtest=...`).
- Zero secrets staged (`git diff --cached` check).
- Any DB schema change includes both a Flyway migration and an update to `database/supabase_full_schema.sql`.
