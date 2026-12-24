package com.nexerp.platform;

import com.nexerp.platform.access.entity.Permission;
import com.nexerp.platform.access.entity.Role;
import com.nexerp.platform.access.entity.RolePermission;
import com.nexerp.platform.access.entity.UserRole;
import com.nexerp.platform.access.repository.PermissionRepository;
import com.nexerp.platform.access.repository.RolePermissionRepository;
import com.nexerp.platform.access.repository.RoleRepository;
import com.nexerp.platform.access.repository.UserRoleRepository;
import com.nexerp.platform.audit.entity.AuditLog;
import com.nexerp.platform.audit.repository.AuditLogRepository;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import com.nexerp.platform.user.entity.User;
import com.nexerp.platform.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class PlatformPersistenceTest {

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PermissionRepository permissionRepository;

    @Autowired
    private RolePermissionRepository rolePermissionRepository;

    @Autowired
    private UserRoleRepository userRoleRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Test
    void shouldCreateTenantUserRoleAndAssignRole() {
        Tenant tenant = tenantRepository.saveAndFlush(
            new Tenant("Test Organization", "test-organization")
        );
        assertNotNull(tenant.getId());

        User user = userRepository.saveAndFlush(
            new User(tenant, "Ayush", "Agrawal", "test@nexerp.local", "test-password-hash")
        );
        assertNotNull(user.getId());

        Role role = roleRepository.saveAndFlush(
            new Role(tenant, "INVENTORY_MANAGER", "Manages inventory operations", false)
        );
        assertNotNull(role.getId());

        userRoleRepository.saveAndFlush(new UserRole(user, role));

        assertTrue(tenantRepository.findBySlug("test-organization").isPresent());
        assertTrue(userRepository.findByTenant_IdAndEmailIgnoreCase(
            tenant.getId(), "TEST@nexerp.local"
        ).isPresent());
        assertTrue(roleRepository.findByTenant_IdAndNameIgnoreCase(
            tenant.getId(), "inventory_manager"
        ).isPresent());
        assertEquals(List.of("INVENTORY_MANAGER"),
            userRoleRepository.findRoleNamesByTenantIdAndUserId(tenant.getId(), user.getId()));
    }

    @Test
    void shouldAssignAndQueryRolePermissions() {
        Tenant tenant = tenantRepository.saveAndFlush(
            new Tenant("Perm Org", "perm-org")
        );
        Role role = roleRepository.saveAndFlush(
            new Role(tenant, "SALES_LEAD", "Leads sales team", false)
        );
        User user = userRepository.saveAndFlush(
            new User(tenant, "Priya", "Sharma", "priya@perm.local", "hashed")
        );

        Permission salesView = permissionRepository.findByCode("sales.view").orElseThrow();
        Permission salesApprove = permissionRepository.findByCode("sales.approve").orElseThrow();

        rolePermissionRepository.saveAndFlush(new RolePermission(role, salesView));
        rolePermissionRepository.saveAndFlush(new RolePermission(role, salesApprove));
        userRoleRepository.saveAndFlush(new UserRole(user, role));

        List<String> rolePerms = rolePermissionRepository
            .findPermissionCodesByTenantIdAndRoleId(tenant.getId(), role.getId());
        assertEquals(List.of("sales.approve", "sales.view"), rolePerms);

        List<String> userPerms = userRoleRepository
            .findPermissionCodesByTenantIdAndUserId(tenant.getId(), user.getId());
        assertEquals(List.of("sales.approve", "sales.view"), userPerms);
    }

    @Test
    void shouldIsolateUsersRolesAndPermissionsAcrossTenants() {
        Tenant tenantA = tenantRepository.saveAndFlush(new Tenant("Alpha Corp", "alpha-corp"));
        Tenant tenantB = tenantRepository.saveAndFlush(new Tenant("Beta Corp", "beta-corp"));

        // Same email allowed in different tenants
        User userA = userRepository.saveAndFlush(
            new User(tenantA, "Alice", "A", "shared@company.local", "hash-a")
        );
        User userB = userRepository.saveAndFlush(
            new User(tenantB, "Bob", "B", "SHARED@company.local", "hash-b")
        );

        // Same role name allowed in different tenants
        Role roleA = roleRepository.saveAndFlush(
            new Role(tenantA, "MANAGER", "Alpha Manager", true)
        );
        Role roleB = roleRepository.saveAndFlush(
            new Role(tenantB, "manager", "Beta Manager", true)
        );

        Permission invView = permissionRepository.findByCode("inventory.view").orElseThrow();
        rolePermissionRepository.saveAndFlush(new RolePermission(roleA, invView));
        userRoleRepository.saveAndFlush(new UserRole(userA, roleA));
        userRoleRepository.saveAndFlush(new UserRole(userB, roleB));

        // Cross-tenant lookups return empty
        assertTrue(userRepository.findByTenant_IdAndId(tenantA.getId(), userB.getId()).isEmpty());
        assertTrue(roleRepository.findByTenant_IdAndId(tenantB.getId(), roleA.getId()).isEmpty());

        // Permissions assigned in Tenant A do NOT leak to Tenant B
        assertEquals(List.of("inventory.view"),
            userRoleRepository.findPermissionCodesByTenantIdAndUserId(tenantA.getId(), userA.getId()));
        assertTrue(
            userRoleRepository.findPermissionCodesByTenantIdAndUserId(tenantB.getId(), userB.getId()).isEmpty()
        );

        // Cross-tenant user-role assignment rejected
        assertThrows(IllegalArgumentException.class, () -> new UserRole(userA, roleB));
    }

    @Test
    void shouldRejectDuplicateEmailWithinSameTenant() {
        Tenant tenant = tenantRepository.saveAndFlush(new Tenant("Dup Org", "dup-org"));
        userRepository.saveAndFlush(
            new User(tenant, "First", "User", "dup@org.local", "hash-1")
        );
        User duplicate = new User(tenant, "Second", "User", "DUP@org.local", "hash-2");

        assertThrows(DataIntegrityViolationException.class, () -> {
            userRepository.saveAndFlush(duplicate);
        });
    }

    @Test
    void shouldPersistAndIsolateAuditLogsPerTenant() {
        Tenant tenantA = tenantRepository.saveAndFlush(new Tenant("Audit Alpha", "audit-alpha"));
        Tenant tenantB = tenantRepository.saveAndFlush(new Tenant("Audit Beta", "audit-beta"));
        User userA = userRepository.saveAndFlush(
            new User(tenantA, "Admin", "Alpha", "admin@alpha.local", "hash")
        );

        auditLogRepository.saveAndFlush(new AuditLog(
            tenantA, userA.getId(), "USER_CREATED", "USER", userA.getId().toString(),
            "Created user in Alpha", "127.0.0.1"
        ));

        var alphaLogs = auditLogRepository.findAllByTenant_IdOrderByCreatedAtDesc(
            tenantA.getId(), PageRequest.of(0, 10)
        );
        var betaLogs = auditLogRepository.findAllByTenant_IdOrderByCreatedAtDesc(
            tenantB.getId(), PageRequest.of(0, 10)
        );

        assertEquals(1, alphaLogs.getTotalElements());
        assertEquals(0, betaLogs.getTotalElements());
    }
}
