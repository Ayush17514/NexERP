package com.nexerp.inventory.warehouse.service;

import com.nexerp.common.exception.ConflictException;
import com.nexerp.common.exception.ResourceNotFoundException;
import com.nexerp.inventory.warehouse.dto.WarehouseRequest;
import com.nexerp.inventory.warehouse.dto.WarehouseResponse;
import com.nexerp.inventory.warehouse.entity.Warehouse;
import com.nexerp.inventory.warehouse.repository.WarehouseRepository;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class WarehouseService {

    private final WarehouseRepository warehouseRepository;
    private final TenantRepository tenantRepository;
    private final AuditService auditService;

    public WarehouseService(
        WarehouseRepository warehouseRepository,
        TenantRepository tenantRepository,
        AuditService auditService
    ) {
        this.warehouseRepository = warehouseRepository;
        this.tenantRepository = tenantRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<WarehouseResponse> list(UUID tenantId) {
        return warehouseRepository.findAllByTenant_IdOrderByNameAsc(tenantId).stream()
            .map(WarehouseResponse::from)
            .toList();
    }

    @Transactional(readOnly = true)
    public WarehouseResponse get(UUID tenantId, UUID warehouseId) {
        return WarehouseResponse.from(requireWarehouse(tenantId, warehouseId));
    }

    @Transactional
    public WarehouseResponse create(
        UUID tenantId,
        UUID actorUserId,
        WarehouseRequest request,
        String ipAddress
    ) {
        String code = request.code().trim().toUpperCase();
        if (warehouseRepository.existsByTenant_IdAndCodeIgnoreCase(tenantId, code)) {
            throw new ConflictException("Warehouse code '" + code + "' already exists in this organization");
        }

        Tenant tenant = tenantRepository.findById(tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));

        Warehouse warehouse = warehouseRepository.save(
            new Warehouse(tenant, code, request.name().trim(), trimOrNull(request.location()))
        );

        auditService.record(
            tenant, actorUserId, "WAREHOUSE_CREATED", "WAREHOUSE",
            warehouse.getId().toString(), "Created warehouse " + warehouse.getCode() + " (" + warehouse.getName() + ")", ipAddress
        );
        return WarehouseResponse.from(warehouse);
    }

    @Transactional
    public WarehouseResponse update(
        UUID tenantId,
        UUID actorUserId,
        UUID warehouseId,
        WarehouseRequest request,
        String ipAddress
    ) {
        Warehouse warehouse = requireWarehouse(tenantId, warehouseId);
        String code = request.code().trim().toUpperCase();
        if (warehouseRepository.existsByTenant_IdAndCodeIgnoreCaseAndIdNot(tenantId, code, warehouseId)) {
            throw new ConflictException("Warehouse code '" + code + "' already exists in this organization");
        }

        warehouse.setCode(code);
        warehouse.setName(request.name().trim());
        warehouse.setLocation(trimOrNull(request.location()));
        if (request.status() != null) {
            warehouse.setStatus(request.status());
        }
        warehouse = warehouseRepository.save(warehouse);

        auditService.record(
            warehouse.getTenant(), actorUserId, "WAREHOUSE_UPDATED", "WAREHOUSE",
            warehouse.getId().toString(), "Updated warehouse " + warehouse.getCode(), ipAddress
        );
        return WarehouseResponse.from(warehouse);
    }

    @Transactional
    public WarehouseResponse deactivate(
        UUID tenantId,
        UUID actorUserId,
        UUID warehouseId,
        String ipAddress
    ) {
        Warehouse warehouse = requireWarehouse(tenantId, warehouseId);
        warehouse.setStatus(Warehouse.Status.INACTIVE);
        warehouse = warehouseRepository.save(warehouse);

        auditService.record(
            warehouse.getTenant(), actorUserId, "WAREHOUSE_DEACTIVATED", "WAREHOUSE",
            warehouse.getId().toString(), "Deactivated warehouse " + warehouse.getCode(), ipAddress
        );
        return WarehouseResponse.from(warehouse);
    }

    private Warehouse requireWarehouse(UUID tenantId, UUID warehouseId) {
        return warehouseRepository.findByTenant_IdAndId(tenantId, warehouseId)
            .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found"));
    }

    private static String trimOrNull(String value) {
        return value == null ? null : value.trim();
    }
}
