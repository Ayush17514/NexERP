package com.nexerp.platform.access.controller;

import com.nexerp.platform.access.dto.PermissionResponse;
import com.nexerp.platform.access.service.RoleService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/permissions")
public class PermissionController {

    private final RoleService roleService;

    public PermissionController(RoleService roleService) {
        this.roleService = roleService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_roles.view')")
    public List<PermissionResponse> listPermissions() {
        return roleService.listPermissions();
    }
}
