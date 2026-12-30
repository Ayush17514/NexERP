package com.nexerp.platform.audit.service;

import com.nexerp.platform.audit.dto.AuditLogResponse;
import com.nexerp.platform.audit.entity.AuditLog;
import com.nexerp.platform.audit.repository.AuditLogRepository;
import com.nexerp.platform.tenant.entity.Tenant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    // Uses REQUIRED propagation to avoid holding 2 Hikari connections per request (prevents pool deadlock on size=5).
    // AuthService.login() and refresh() use noRollbackFor=UnauthorizedException.class so failed-auth audit logs commit.
    @Transactional
    public AuditLog record(
        Tenant tenant,
        UUID actorUserId,
        String action,
        String resourceType,
        String resourceId,
        String details,
        String ipAddress
    ) {
        AuditLog entry = new AuditLog(
            tenant,
            actorUserId,
            action,
            resourceType,
            resourceId,
            details,
            ipAddress
        );
        return auditLogRepository.save(entry);
    }

    @Transactional(readOnly = true)
    public Page<AuditLogResponse> listForTenant(
        UUID tenantId,
        String action,
        String resourceType,
        UUID actorUserId,
        Pageable pageable
    ) {
        Page<AuditLog> page;
        if (action != null && !action.isBlank()) {
            page = auditLogRepository.findAllByTenant_IdAndActionIgnoreCaseOrderByCreatedAtDesc(
                tenantId,
                action.trim(),
                pageable
            );
        } else if (resourceType != null && !resourceType.isBlank()) {
            page = auditLogRepository.findAllByTenant_IdAndResourceTypeIgnoreCaseOrderByCreatedAtDesc(
                tenantId,
                resourceType.trim(),
                pageable
            );
        } else if (actorUserId != null) {
            page = auditLogRepository.findAllByTenant_IdAndActorUserIdOrderByCreatedAtDesc(
                tenantId,
                actorUserId,
                pageable
            );
        } else {
            page = auditLogRepository.findAllByTenant_IdOrderByCreatedAtDesc(
                tenantId,
                pageable
            );
        }
        return page.map(AuditLogResponse::from);
    }
}
