package com.nexerp.platform.access.service;

import com.nexerp.common.exception.BadRequestException;
import com.nexerp.common.exception.ConflictException;
import com.nexerp.common.exception.ForbiddenException;
import com.nexerp.common.exception.ResourceNotFoundException;
import com.nexerp.platform.access.dto.AssignRolePermissionsRequest;
import com.nexerp.platform.access.dto.CreateRoleRequest;
import com.nexerp.platform.access.dto.PermissionResponse;
import com.nexerp.platform.access.dto.RoleResponse;
import com.nexerp.platform.access.dto.UpdateRoleRequest;
import com.nexerp.platform.access.entity.Permission;
import com.nexerp.platform.access.entity.Role;
import com.nexerp.platform.access.entity.RolePermission;
import com.nexerp.platform.access.repository.PermissionRepository;
import com.nexerp.platform.access.repository.RolePermissionRepository;
import com.nexerp.platform.access.repository.RoleRepository;
import com.nexerp.platform.access.repository.UserRoleRepository;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class RoleService {

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final UserRoleRepository userRoleRepository;
    private final TenantRepository tenantRepository;
    private final AuditService auditService;

    public RoleService(
        RoleRepository roleRepository,
        PermissionRepository permissionRepository,
        RolePermissionRepository rolePermissionRepository,
        UserRoleRepository userRoleRepository,
        TenantRepository tenantRepository,
        AuditService auditService
    ) {
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
        this.rolePermissionRepository = rolePermissionRepository;
        this.userRoleRepository = userRoleRepository;
        this.tenantRepository = tenantRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<PermissionResponse> listPermissions() {
        return permissionRepository.findAllByOrderByModuleAscCodeAsc().stream()
            .map(PermissionResponse::from)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<RoleResponse> listRoles(UUID tenantId) {
        return roleRepository.findAllByTenant_Id(tenantId).stream()
            .map(role -> RoleResponse.from(
                role,
                rolePermissionRepository.findPermissionCodesByTenantIdAndRoleId(
                    tenantId,
                    role.getId()
                )
            ))
            .toList();
    }

    @Transactional(readOnly = true)
    public RoleResponse getRole(UUID tenantId, UUID roleId) {
        Role role = requireRole(tenantId, roleId);
        List<String> permissions = rolePermissionRepository.findPermissionCodesByTenantIdAndRoleId(
            tenantId,
            roleId
        );
        return RoleResponse.from(role, permissions);
    }

    @Transactional
    public RoleResponse createRole(
        UUID tenantId,
        UUID actorUserId,
        CreateRoleRequest request,
        String ipAddress
    ) {
        String normalizedName = request.name().trim();
        if (roleRepository.existsByTenant_IdAndNameIgnoreCase(tenantId, normalizedName)) {
            throw new ConflictException(
                "A role named '" + normalizedName + "' already exists in this organization"
            );
        }

        Tenant tenant = tenantRepository.findById(tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));

        Role role = roleRepository.save(
            new Role(
                tenant,
                normalizedName,
                request.description() == null ? null : request.description().trim(),
                false
            )
        );

        List<String> assignedCodes = List.of();
        if (request.permissionCodes() != null && !request.permissionCodes().isEmpty()) {
            List<Permission> permissions = requirePermissions(request.permissionCodes());
            assertActorCanGrantPermissions(tenantId, actorUserId, permissions);
            List<RolePermission> mappings = permissions.stream()
                .map(permission -> new RolePermission(role, permission))
                .toList();
            rolePermissionRepository.saveAll(mappings);
            assignedCodes = permissions.stream().map(Permission::getCode).sorted().toList();
        }

        auditService.record(
            tenant,
            actorUserId,
            "ROLE_CREATED",
            "ROLE",
            role.getId().toString(),
            "Created custom role '" + role.getName() + "' with permissions " + assignedCodes,
            ipAddress
        );

        return RoleResponse.from(role, assignedCodes);
    }

    @Transactional
    public RoleResponse updateRole(
        UUID tenantId,
        UUID actorUserId,
        UUID roleId,
        UpdateRoleRequest request,
        String ipAddress
    ) {
        Role role = requireRole(tenantId, roleId);
        if (role.isSystem()) {
            throw new ForbiddenException("System roles cannot be renamed or modified");
        }

        String normalizedName = request.name().trim();
        if (roleRepository.existsByTenant_IdAndNameIgnoreCaseAndIdNot(
            tenantId, normalizedName, roleId
        )) {
            throw new ConflictException(
                "A role named '" + normalizedName + "' already exists in this organization"
            );
        }

        role.setName(normalizedName);
        role.setDescription(request.description() == null ? null : request.description().trim());
        role = roleRepository.save(role);

        List<String> permissions = rolePermissionRepository.findPermissionCodesByTenantIdAndRoleId(
            tenantId,
            roleId
        );

        auditService.record(
            role.getTenant(),
            actorUserId,
            "ROLE_UPDATED",
            "ROLE",
            role.getId().toString(),
            "Updated custom role '" + role.getName() + "'",
            ipAddress
        );

        return RoleResponse.from(role, permissions);
    }

    @Transactional
    public RoleResponse assignPermissions(
        UUID tenantId,
        UUID actorUserId,
        UUID roleId,
        AssignRolePermissionsRequest request,
        String ipAddress
    ) {
        Role role = requireRole(tenantId, roleId);
        if (role.isSystem() && DefaultRoleType.OWNER.getRoleName().equalsIgnoreCase(role.getName())) {
            throw new ForbiddenException("Permissions for the OWNER role cannot be modified");
        }
        boolean actorIsOwner = isActorOwner(tenantId, actorUserId);
        if (role.isSystem() && !actorIsOwner) {
            throw new ForbiddenException("Only an OWNER can modify permissions on system roles");
        }
        if (!actorIsOwner) {
            List<String> actorRoles = userRoleRepository.findRoleNamesByTenantIdAndUserId(tenantId, actorUserId);
            if (actorRoles.stream().anyMatch(r -> r.equalsIgnoreCase(role.getName()))) {
                throw new ForbiddenException("You cannot modify permissions on a role assigned to yourself");
            }
        }

        List<Permission> permissions = request.permissionCodes().isEmpty()
            ? List.of()
            : requirePermissions(request.permissionCodes());
        assertActorCanGrantPermissions(tenantId, actorUserId, permissions);

        rolePermissionRepository.deleteAllById_TenantIdAndId_RoleId(tenantId, roleId);
        if (!permissions.isEmpty()) {
            List<RolePermission> mappings = permissions.stream()
                .map(permission -> new RolePermission(role, permission))
                .toList();
            rolePermissionRepository.saveAll(mappings);
        }

        List<String> codes = permissions.stream().map(Permission::getCode).sorted().toList();

        auditService.record(
            role.getTenant(),
            actorUserId,
            "ROLE_PERMISSIONS_UPDATED",
            "ROLE",
            role.getId().toString(),
            "Updated permissions for role '" + role.getName() + "' to " + codes,
            ipAddress
        );

        return RoleResponse.from(role, codes);
    }

    @Transactional
    public void deleteRole(
        UUID tenantId,
        UUID actorUserId,
        UUID roleId,
        String ipAddress
    ) {
        Role role = roleRepository.findForUpdateByTenant_IdAndId(tenantId, roleId)
            .orElseThrow(() -> new ResourceNotFoundException("Role not found"));
        if (role.isSystem()) {
            throw new ForbiddenException("System roles cannot be deleted");
        }

        long assignedUsers = userRoleRepository.countById_TenantIdAndId_RoleId(tenantId, roleId);
        if (assignedUsers > 0) {
            throw new ConflictException(
                "Cannot delete role '" + role.getName() + "' because it is assigned to "
                    + assignedUsers + " user(s)"
            );
        }

        rolePermissionRepository.deleteAllById_TenantIdAndId_RoleId(tenantId, roleId);
        roleRepository.delete(role);

        auditService.record(
            role.getTenant(),
            actorUserId,
            "ROLE_DELETED",
            "ROLE",
            role.getId().toString(),
            "Deleted custom role '" + role.getName() + "'",
            ipAddress
        );
    }

    private boolean isActorOwner(UUID tenantId, UUID actorUserId) {
        return userRoleRepository.findRoleNamesByTenantIdAndUserId(tenantId, actorUserId).stream()
            .anyMatch(r -> DefaultRoleType.OWNER.getRoleName().equalsIgnoreCase(r));
    }

    private void assertActorCanGrantPermissions(UUID tenantId, UUID actorUserId, List<Permission> requested) {
        if (requested.isEmpty() || isActorOwner(tenantId, actorUserId)) {
            return;
        }
        java.util.Set<String> held = new java.util.HashSet<>(
            userRoleRepository.findPermissionCodesByTenantIdAndUserId(tenantId, actorUserId)
        );
        List<String> unheld = requested.stream()
            .map(Permission::getCode)
            .filter(code -> !held.contains(code))
            .toList();
        if (!unheld.isEmpty()) {
            throw new ForbiddenException(
                "You cannot grant permissions you do not possess: " + String.join(", ", unheld)
            );
        }
    }

    private Role requireRole(UUID tenantId, UUID roleId) {
        return roleRepository.findByTenant_IdAndId(tenantId, roleId)
            .orElseThrow(() -> new ResourceNotFoundException("Role not found"));
    }

    private List<Permission> requirePermissions(List<String> permissionCodes) {
        List<String> distinctCodes = permissionCodes.stream()
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .distinct()
            .toList();
        List<Permission> permissions = permissionRepository.findAllByCodeIn(distinctCodes);
        if (permissions.size() != distinctCodes.size()) {
            throw new BadRequestException("One or more permission codes are invalid");
        }
        return permissions;
    }
}
