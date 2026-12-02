
package com.nexerp.platform;

import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import com.nexerp.platform.user.entity.User;
import com.nexerp.platform.user.repository.UserRepository;
import com.nexerp.platform.access.entity.Role;
import com.nexerp.platform.access.entity.UserRole;
import com.nexerp.platform.access.repository.RoleRepository;
import com.nexerp.platform.access.repository.UserRoleRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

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
    private UserRoleRepository userRoleRepository;

    @Test
    void shouldCreateTenantUserRoleAndAssignRole() {

        // 1. Create tenant
        Tenant tenant = new Tenant(
            "Test Organization",
            "test-organization"
        );

        tenant = tenantRepository.saveAndFlush(tenant);

        assertNotNull(tenant.getId());

        // 2. Create user
        User user = new User(
            tenant,
            "Ayush",
            "Agrawal",
            "test@nexerp.local",
            "test-password-hash"
        );

        user = userRepository.saveAndFlush(user);

        assertNotNull(user.getId());

        // 3. Create role
        Role role = new Role(
            tenant,
            "INVENTORY_MANAGER",
            "Manages inventory operations",
            false
        );

        role = roleRepository.saveAndFlush(role);

        assertNotNull(role.getId());

        // 4. Assign role to user
        UserRole userRole = new UserRole(user, role);

        userRoleRepository.saveAndFlush(userRole);

        // 5. Verify persisted records
        assertTrue(
            tenantRepository.findBySlug("test-organization").isPresent()
        );

        assertTrue(
            userRepository.findByTenant_IdAndEmailIgnoreCase(
                tenant.getId(),
                "TEST@nexerp.local"
            ).isPresent()
        );

        assertTrue(
            roleRepository.findByTenant_IdAndNameIgnoreCase(
                tenant.getId(),
                "inventory_manager"
            ).isPresent()
        );

        assertEquals(1, userRoleRepository.count());
    }
}
