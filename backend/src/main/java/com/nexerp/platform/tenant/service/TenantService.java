package com.nexerp.platform.tenant.service;

import com.nexerp.common.exception.ResourceNotFoundException;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.tenant.dto.TenantResponse;
import com.nexerp.platform.tenant.dto.UpdateTenantRequest;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class TenantService {

    private final TenantRepository tenantRepository;
    private final AuditService auditService;

    public TenantService(TenantRepository tenantRepository, AuditService auditService) {
        this.tenantRepository = tenantRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public TenantResponse getCurrentTenant(UUID tenantId) {
        Tenant tenant = tenantRepository.findById(tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));
        return TenantResponse.from(tenant);
    }

    @Transactional
    public TenantResponse updateCurrentTenant(
        UUID tenantId,
        UUID actorUserId,
        UpdateTenantRequest request,
        String ipAddress
    ) {
        Tenant tenant = tenantRepository.findById(tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));

        String previousName = tenant.getName();
        tenant.setName(request.name().trim());
        tenant = tenantRepository.save(tenant);

        auditService.record(
            tenant,
            actorUserId,
            "TENANT_UPDATED",
            "TENANT",
            tenant.getId().toString(),
            "Updated organization name from '" + previousName + "' to '" + tenant.getName() + "'",
            ipAddress
        );

        return TenantResponse.from(tenant);
    }
}
