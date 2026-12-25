package com.nexerp.platform.tenant.dto;

import com.nexerp.platform.tenant.entity.Tenant;

import java.time.OffsetDateTime;
import java.util.UUID;

public record TenantResponse(
    UUID id,
    String name,
    String slug,
    Tenant.Status status,
    String currency,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt
) {
    public static TenantResponse from(Tenant tenant) {
        return new TenantResponse(
            tenant.getId(),
            tenant.getName(),
            tenant.getSlug(),
            tenant.getStatus(),
            tenant.getCurrency(),
            tenant.getCreatedAt(),
            tenant.getUpdatedAt()
        );
    }
}
