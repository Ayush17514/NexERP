package com.nexerp.platform.user.dto;

import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

public record AssignUserRolesRequest(
    @NotNull(message = "roleIds is required")
    List<UUID> roleIds
) {
}
