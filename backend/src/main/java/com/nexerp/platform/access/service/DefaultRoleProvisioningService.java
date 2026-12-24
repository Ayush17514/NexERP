package com.nexerp.platform.access.service;

import com.nexerp.platform.access.entity.Permission;
import com.nexerp.platform.access.entity.Role;
import com.nexerp.platform.access.entity.RolePermission;
import com.nexerp.platform.access.repository.PermissionRepository;
import com.nexerp.platform.access.repository.RolePermissionRepository;
import com.nexerp.platform.access.repository.RoleRepository;
import com.nexerp.platform.tenant.entity.Tenant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class DefaultRoleProvisioningService {

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final RolePermissionRepository rolePermissionRepository;

    public DefaultRoleProvisioningService(
        RoleRepository roleRepository,
        PermissionRepository permissionRepository,
        RolePermissionRepository rolePermissionRepository
    ) {
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
        this.rolePermissionRepository = rolePermissionRepository;
    }

    @Transactional
    public Map<DefaultRoleType, Role> provisionDefaultRoles(Tenant tenant) {
        List<Permission> allPermissions = permissionRepository.findAll();
        Map<String, Permission> permissionsByCode = allPermissions.stream()
            .collect(Collectors.toMap(Permission::getCode, p -> p));

        Map<DefaultRoleType, Role> provisionedRoles = new EnumMap<>(DefaultRoleType.class);

        for (DefaultRoleType roleType : DefaultRoleType.values()) {
            Role role = roleRepository
                .findByTenant_IdAndNameIgnoreCase(tenant.getId(), roleType.getRoleName())
                .orElseGet(() -> createSystemRole(tenant, roleType, allPermissions, permissionsByCode));
            provisionedRoles.put(roleType, role);
        }

        return provisionedRoles;
    }

    private Role createSystemRole(
        Tenant tenant,
        DefaultRoleType roleType,
        List<Permission> allPermissions,
        Map<String, Permission> permissionsByCode
    ) {
        Role role = roleRepository.save(
            new Role(tenant, roleType.getRoleName(), roleType.getDescription(), true)
        );

        List<Permission> targetPermissions;
        if (roleType.grantsAllPermissions()) {
            targetPermissions = allPermissions;
        } else {
            targetPermissions = roleType.getPermissionCodes().stream()
                .map(permissionsByCode::get)
                .filter(p -> p != null)
                .toList();
        }

        List<RolePermission> mappings = targetPermissions.stream()
            .map(permission -> new RolePermission(role, permission))
            .toList();
        rolePermissionRepository.saveAll(mappings);

        return role;
    }
}
