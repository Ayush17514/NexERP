package com.nexerp.platform.access.controller;

import com.nexerp.platform.access.dto.AssignRolePermissionsRequest;
import com.nexerp.platform.access.dto.CreateRoleRequest;
import com.nexerp.platform.access.dto.RoleResponse;
import com.nexerp.platform.access.dto.UpdateRoleRequest;
import com.nexerp.platform.access.service.RoleService;
import com.nexerp.platform.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/roles")
public class RoleController {

    private final RoleService roleService;

    public RoleController(RoleService roleService) {
        this.roleService = roleService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_roles.view')")
    public List<RoleResponse> listRoles(
        @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return roleService.listRoles(currentUser.tenantId());
    }

    @GetMapping("/{roleId}")
    @PreAuthorize("hasAuthority('PERM_roles.view')")
    public RoleResponse getRole(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID roleId
    ) {
        return roleService.getRole(currentUser.tenantId(), roleId);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PERM_roles.create')")
    public ResponseEntity<RoleResponse> createRole(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @Valid @RequestBody CreateRoleRequest request,
        HttpServletRequest httpRequest
    ) {
        RoleResponse created = roleService.createRole(
            currentUser.tenantId(),
            currentUser.userId(),
            request,
            httpRequest.getRemoteAddr()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{roleId}")
    @PreAuthorize("hasAuthority('PERM_roles.update')")
    public RoleResponse updateRole(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID roleId,
        @Valid @RequestBody UpdateRoleRequest request,
        HttpServletRequest httpRequest
    ) {
        return roleService.updateRole(
            currentUser.tenantId(),
            currentUser.userId(),
            roleId,
            request,
            httpRequest.getRemoteAddr()
        );
    }

    @PutMapping("/{roleId}/permissions")
    @PreAuthorize("hasAuthority('PERM_roles.update')")
    public RoleResponse assignPermissions(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID roleId,
        @Valid @RequestBody AssignRolePermissionsRequest request,
        HttpServletRequest httpRequest
    ) {
        return roleService.assignPermissions(
            currentUser.tenantId(),
            currentUser.userId(),
            roleId,
            request,
            httpRequest.getRemoteAddr()
        );
    }

    @DeleteMapping("/{roleId}")
    @PreAuthorize("hasAuthority('PERM_roles.delete')")
    public ResponseEntity<Void> deleteRole(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID roleId,
        HttpServletRequest httpRequest
    ) {
        roleService.deleteRole(
            currentUser.tenantId(),
            currentUser.userId(),
            roleId,
            httpRequest.getRemoteAddr()
        );
        return ResponseEntity.noContent().build();
    }
}
