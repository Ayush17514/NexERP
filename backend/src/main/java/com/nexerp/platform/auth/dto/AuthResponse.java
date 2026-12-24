package com.nexerp.platform.auth.dto;

import com.nexerp.platform.tenant.dto.TenantResponse;

import java.util.List;
import java.util.UUID;

public record AuthResponse(
    String accessToken,
    String tokenType,
    long expiresIn,
    UserSummary user,
    TenantResponse tenant,
    List<String> roles,
    List<String> permissions
) {
    public record UserSummary(
        UUID id,
        String firstName,
        String lastName,
        String email
    ) {
    }
}
