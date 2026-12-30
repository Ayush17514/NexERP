package com.nexerp.platform.access.service;

import com.nexerp.common.exception.ConflictException;
import com.nexerp.common.exception.ForbiddenException;
import com.nexerp.platform.access.dto.AssignRolePermissionsRequest;
import com.nexerp.platform.access.dto.CreateRoleRequest;
import com.nexerp.platform.access.dto.RoleResponse;
import com.nexerp.platform.access.entity.Permission;
import com.nexerp.platform.access.entity.Role;
import com.nexerp.platform.access.repository.PermissionRepository;
import com.nexerp.platform.access.repository.RolePermissionRepository;
import com.nexerp.platform.access.repository.RoleRepository;
import com.nexerp.platform.access.repository.UserRoleRepository;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RoleServiceTest {

    @Mock
    private RoleRepository roleRepository;
    @Mock
    private PermissionRepository permissionRepository;
    @Mock
    private RolePermissionRepository rolePermissionRepository;
    @Mock
    private UserRoleRepository userRoleRepository;
    @Mock
    private TenantRepository tenantRepository;
    @Mock
    private AuditService auditService;

    private RoleService roleService;
    private Tenant tenant;
    private UUID actorId;

    @BeforeEach
    void setUp() {
        roleService = new RoleService(
            roleRepository, permissionRepository, rolePermissionRepository,
            userRoleRepository, tenantRepository, auditService
        );
        tenant = new Tenant("Acme Corp", "acme-corp");
        ReflectionTestUtils.setField(tenant, "id", UUID.randomUUID());
        actorId = UUID.randomUUID();
    }

    @Test
    void shouldCreateCustomRoleWithPermissionsAndAudit() {
        Permission invView = new Permission("inventory.view", "inventory", "View inventory");
        ReflectionTestUtils.setField(invView, "id", UUID.randomUUID());

        when(roleRepository.existsByTenant_IdAndNameIgnoreCase(tenant.getId(), "WAREHOUSE_AUDITOR"))
            .thenReturn(false);
        when(tenantRepository.findById(tenant.getId())).thenReturn(Optional.of(tenant));
        when(roleRepository.save(any(Role.class))).thenAnswer(inv -> {
            Role r = inv.getArgument(0);
            ReflectionTestUtils.setField(r, "id", UUID.randomUUID());
            return r;
        });
        when(permissionRepository.findAllByCodeIn(List.of("inventory.view")))
            .thenReturn(List.of(invView));
        when(userRoleRepository.findRoleNamesByTenantIdAndUserId(tenant.getId(), actorId))
            .thenReturn(List.of("OWNER"));

        RoleResponse response = roleService.createRole(
            tenant.getId(), actorId,
            new CreateRoleRequest("WAREHOUSE_AUDITOR", "Audit stock", List.of("inventory.view")),
            "127.0.0.1"
        );

        assertEquals("WAREHOUSE_AUDITOR", response.name());
        assertFalse(response.system());
        assertEquals(List.of("inventory.view"), response.permissions());
        verify(auditService).record(
            eq(tenant), eq(actorId), eq("ROLE_CREATED"),
            eq("ROLE"), anyString(), anyString(), eq("127.0.0.1")
        );
    }

    @Test
    void shouldPreventModifyingOwnerPermissions() {
        Role ownerRole = new Role(tenant, "OWNER", "Owner", true);
        UUID roleId = UUID.randomUUID();
        ReflectionTestUtils.setField(ownerRole, "id", roleId);
        when(roleRepository.findByTenant_IdAndId(tenant.getId(), roleId))
            .thenReturn(Optional.of(ownerRole));

        assertThrows(ForbiddenException.class, () ->
            roleService.assignPermissions(
                tenant.getId(), actorId, roleId,
                new AssignRolePermissionsRequest(List.of()), "127.0.0.1"
            )
        );
    }

    @Test
    void shouldPreventDeletingAssignedCustomRole() {
        Role customRole = new Role(tenant, "CUSTOM_ROLE", "Custom", false);
        UUID roleId = UUID.randomUUID();
        ReflectionTestUtils.setField(customRole, "id", roleId);
        when(roleRepository.findForUpdateByTenant_IdAndId(tenant.getId(), roleId))
            .thenReturn(Optional.of(customRole));
        when(userRoleRepository.countById_TenantIdAndId_RoleId(tenant.getId(), roleId))
            .thenReturn(2L);

        assertThrows(ConflictException.class, () ->
            roleService.deleteRole(tenant.getId(), actorId, roleId, "127.0.0.1")
        );
    }

    @Test
    void shouldPreventDeletingSystemRole() {
        Role adminRole = new Role(tenant, "ADMIN", "Admin", true);
        UUID roleId = UUID.randomUUID();
        ReflectionTestUtils.setField(adminRole, "id", roleId);
        when(roleRepository.findForUpdateByTenant_IdAndId(tenant.getId(), roleId))
            .thenReturn(Optional.of(adminRole));

        assertThrows(ForbiddenException.class, () ->
            roleService.deleteRole(tenant.getId(), actorId, roleId, "127.0.0.1")
        );
    }
}
