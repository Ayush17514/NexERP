package com.nexerp.platform.auth.dto;

import com.nexerp.platform.tenant.dto.TenantResponse;

import java.util.List;
import java.util.UUID;

public record AuthResponse(
    String accessToken,
    String refreshToken,
    String tokenType,
    long expiresIn,
    UserSummary user,
    TenantResponse tenant,
    List<String> roles,
    List<String> permissions
) {
    public AuthResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        UserSummary user,
        TenantResponse tenant,
        List<String> roles,
        List<String> permissions
    ) {
        this(accessToken, null, tokenType, expiresIn, user, tenant, roles, permissions);
    }

    public record UserSummary(
        UUID id,
        String firstName,
        String lastName,
        String email
    ) {
    }
}
