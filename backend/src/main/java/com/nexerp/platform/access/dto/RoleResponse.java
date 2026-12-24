package com.nexerp.platform.access.dto;

import com.nexerp.platform.access.entity.Role;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record RoleResponse(
    UUID id,
    UUID tenantId,
    String name,
    String description,
    boolean system,
    List<String> permissions,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt
) {
    public static RoleResponse from(Role role, List<String> permissions) {
        return new RoleResponse(
            role.getId(),
            role.getTenant().getId(),
            role.getName(),
            role.getDescription(),
            role.isSystem(),
            permissions,
            role.getCreatedAt(),
            role.getUpdatedAt()
        );
    }
}
