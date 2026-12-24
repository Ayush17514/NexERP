package com.nexerp.platform.audit.repository;

import com.nexerp.platform.audit.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {

    Page<AuditLog> findAllByTenant_IdOrderByCreatedAtDesc(
        UUID tenantId,
        Pageable pageable
    );

    Page<AuditLog> findAllByTenant_IdAndActionIgnoreCaseOrderByCreatedAtDesc(
        UUID tenantId,
        String action,
        Pageable pageable
    );

    Page<AuditLog> findAllByTenant_IdAndResourceTypeIgnoreCaseOrderByCreatedAtDesc(
        UUID tenantId,
        String resourceType,
        Pageable pageable
    );

    Page<AuditLog> findAllByTenant_IdAndActorUserIdOrderByCreatedAtDesc(
        UUID tenantId,
        UUID actorUserId,
        Pageable pageable
    );
}
