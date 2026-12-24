package com.nexerp.platform.audit.controller;

import com.nexerp.platform.audit.dto.AuditLogResponse;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.security.AuthenticatedUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/audit-logs")
public class AuditLogController {

    private final AuditService auditService;

    public AuditLogController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_audit.view')")
    public Page<AuditLogResponse> list(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @RequestParam(required = false) String action,
        @RequestParam(required = false) String resourceType,
        @RequestParam(required = false) UUID actorUserId,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "25") int size
    ) {
        int boundedSize = Math.min(Math.max(size, 1), 100);
        int boundedPage = Math.max(page, 0);
        return auditService.listForTenant(
            currentUser.tenantId(),
            action,
            resourceType,
            actorUserId,
            PageRequest.of(boundedPage, boundedSize)
        );
    }
}
