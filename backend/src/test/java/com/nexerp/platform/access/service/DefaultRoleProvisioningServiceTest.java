package com.nexerp.platform.access.service;

import com.nexerp.platform.access.entity.Permission;
import com.nexerp.platform.access.entity.Role;
import com.nexerp.platform.access.entity.RolePermission;
import com.nexerp.platform.access.repository.PermissionRepository;
import com.nexerp.platform.access.repository.RolePermissionRepository;
import com.nexerp.platform.access.repository.RoleRepository;
import com.nexerp.platform.tenant.entity.Tenant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DefaultRoleProvisioningServiceTest {

    @Mock
    private RoleRepository roleRepository;
    @Mock
    private PermissionRepository permissionRepository;
    @Mock
    private RolePermissionRepository rolePermissionRepository;

    private DefaultRoleProvisioningService service;

    @BeforeEach
    void setUp() {
        service = new DefaultRoleProvisioningService(
            roleRepository, permissionRepository, rolePermissionRepository
        );
    }

    @Test
    void shouldProvisionAllFourDefaultSystemRoles() {
        Tenant tenant = new Tenant("Acme Corp", "acme-corp");
        ReflectionTestUtils.setField(tenant, "id", UUID.randomUUID());

        Permission p1 = perm("users.view", "users");
        Permission p2 = perm("inventory.view", "inventory");
        Permission p3 = perm("sales.view", "sales");
        Permission p4 = perm("sales.create", "sales");
        Permission p5 = perm("audit.view", "audit");

        when(permissionRepository.findAll()).thenReturn(List.of(p1, p2, p3, p4, p5));
        when(roleRepository.findByTenant_IdAndNameIgnoreCase(eq(tenant.getId()), any()))
            .thenReturn(Optional.empty());
        when(roleRepository.save(any(Role.class))).thenAnswer(inv -> {
            Role role = inv.getArgument(0);
            ReflectionTestUtils.setField(role, "id", UUID.randomUUID());
            return role;
        });

        Map<DefaultRoleType, Role> result = service.provisionDefaultRoles(tenant);

        assertEquals(4, result.size());
        assertTrue(result.containsKey(DefaultRoleType.OWNER));
        assertTrue(result.containsKey(DefaultRoleType.ADMIN));
        assertTrue(result.containsKey(DefaultRoleType.MANAGER));
        assertTrue(result.containsKey(DefaultRoleType.EMPLOYEE));
        result.values().forEach(role -> assertTrue(role.isSystem()));

        verify(roleRepository, times(4)).save(any(Role.class));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<RolePermission>> captor = ArgumentCaptor.forClass(List.class);
        verify(rolePermissionRepository, times(4)).saveAll(captor.capture());

        // OWNER receives all 5 permissions
        assertEquals(5, captor.getAllValues().get(0).size());
        // EMPLOYEE receives inventory.view, sales.view, sales.create (3 of our 5 sample perms)
        assertEquals(3, captor.getAllValues().get(3).size());
    }

    private static Permission perm(String code, String module) {
        Permission p = new Permission(code, module, code);
        ReflectionTestUtils.setField(p, "id", UUID.randomUUID());
        return p;
    }
}
