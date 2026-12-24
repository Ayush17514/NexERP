package com.nexerp.platform.access.dto;

import com.nexerp.platform.access.entity.Permission;

import java.util.UUID;

public record PermissionResponse(
    UUID id,
    String code,
    String module,
    String description
) {
    public static PermissionResponse from(Permission permission) {
        return new PermissionResponse(
            permission.getId(),
            permission.getCode(),
            permission.getModule(),
            permission.getDescription()
        );
    }
}
