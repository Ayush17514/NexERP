package com.nexerp.platform.audit.dto;

import com.nexerp.platform.audit.entity.AuditLog;

import java.time.OffsetDateTime;
import java.util.UUID;

public record AuditLogResponse(
    UUID id,
    UUID tenantId,
    UUID actorUserId,
    String action,
    String resourceType,
    String resourceId,
    String details,
    String ipAddress,
    OffsetDateTime createdAt
) {
    public static AuditLogResponse from(AuditLog log) {
        return new AuditLogResponse(
            log.getId(),
            log.getTenant().getId(),
            log.getActorUserId(),
            log.getAction(),
            log.getResourceType(),
            log.getResourceId(),
            log.getDetails(),
            log.getIpAddress(),
            log.getCreatedAt()
        );
    }
}
