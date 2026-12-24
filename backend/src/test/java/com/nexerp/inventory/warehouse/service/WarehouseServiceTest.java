package com.nexerp.inventory.warehouse.service;

import com.nexerp.common.exception.ConflictException;
import com.nexerp.inventory.warehouse.dto.WarehouseRequest;
import com.nexerp.inventory.warehouse.dto.WarehouseResponse;
import com.nexerp.inventory.warehouse.entity.Warehouse;
import com.nexerp.inventory.warehouse.repository.WarehouseRepository;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WarehouseServiceTest {

    @Mock
    private WarehouseRepository warehouseRepository;
    @Mock
    private TenantRepository tenantRepository;
    @Mock
    private AuditService auditService;

    private WarehouseService warehouseService;
    private Tenant tenant;
    private UUID actorId;

    @BeforeEach
    void setUp() {
        warehouseService = new WarehouseService(warehouseRepository, tenantRepository, auditService);
        tenant = new Tenant("Acme Corp", "acme-corp");
        ReflectionTestUtils.setField(tenant, "id", UUID.randomUUID());
        actorId = UUID.randomUUID();
    }

    @Test
    void shouldCreateWarehouseWithUppercaseCode() {
        when(warehouseRepository.existsByTenant_IdAndCodeIgnoreCase(tenant.getId(), "WH-MAIN"))
            .thenReturn(false);
        when(tenantRepository.findById(tenant.getId())).thenReturn(Optional.of(tenant));
        when(warehouseRepository.save(any(Warehouse.class))).thenAnswer(inv -> {
            Warehouse w = inv.getArgument(0);
            ReflectionTestUtils.setField(w, "id", UUID.randomUUID());
            return w;
        });

        WarehouseResponse res = warehouseService.create(
            tenant.getId(), actorId,
            new WarehouseRequest("wh-main", "Main Warehouse", "Mumbai", null),
            "127.0.0.1"
        );

        assertEquals("WH-MAIN", res.code());
        assertEquals(Warehouse.Status.ACTIVE, res.status());
        verify(auditService).record(
            eq(tenant), eq(actorId), eq("WAREHOUSE_CREATED"),
            eq("WAREHOUSE"), anyString(), anyString(), eq("127.0.0.1")
        );
    }

    @Test
    void shouldRejectDuplicateWarehouseCode() {
        when(warehouseRepository.existsByTenant_IdAndCodeIgnoreCase(tenant.getId(), "WH-MAIN"))
            .thenReturn(true);

        assertThrows(ConflictException.class, () ->
            warehouseService.create(
                tenant.getId(), actorId,
                new WarehouseRequest("wh-main", "Duplicate", "Delhi", null),
                "127.0.0.1"
            )
        );
    }
}
