package com.nexerp.platform.access.dto;

import jakarta.validation.constraints.NotNull;

import java.util.List;

public record AssignRolePermissionsRequest(
    @NotNull(message = "permissionCodes is required")
    List<String> permissionCodes
) {
}
