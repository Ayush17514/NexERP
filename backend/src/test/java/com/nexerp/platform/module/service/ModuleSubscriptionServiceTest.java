package com.nexerp.platform.module.service;

import com.nexerp.common.exception.BadRequestException;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.module.dto.ModuleDtos.TenantSubscriptionSummary;
import com.nexerp.platform.module.entity.ErpModule;
import com.nexerp.platform.module.entity.TenantModule;
import com.nexerp.platform.module.repository.ErpModuleRepository;
import com.nexerp.platform.module.repository.TenantModuleRepository;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ModuleSubscriptionServiceTest {

    @Mock private ErpModuleRepository erpModuleRepository;
    @Mock private TenantModuleRepository tenantModuleRepository;
    @Mock private TenantRepository tenantRepository;
    @Mock private AuditService auditService;

    private ModuleSubscriptionService service;
    private Tenant tenant;
    private UUID actorId;
    private ErpModule platform;
    private ErpModule inventory;
    private ErpModule sales;
    private ErpModule invoicing;

    @BeforeEach
    void setUp() {
        service = new ModuleSubscriptionService(erpModuleRepository, tenantModuleRepository, tenantRepository, auditService);
        tenant = new Tenant("Acme Corp", "acme-corp");
        ReflectionTestUtils.setField(tenant, "id", UUID.randomUUID());
        actorId = UUID.randomUUID();

        platform = new ErpModule("PLATFORM", "Platform Core", "Core", BigDecimal.ZERO, true, null, 1);
        inventory = new ErpModule("INVENTORY", "Inventory", "Stock", new BigDecimal("19.00"), false, null, 2);
        sales = new ErpModule("SALES", "Sales", "Orders", new BigDecimal("24.00"), false, "INVENTORY", 5);
        invoicing = new ErpModule("INVOICING", "Invoicing", "Billing", new BigDecimal("19.00"), false, "SALES", 6);
    }

    @Test
    void shouldAutoIncludeDependenciesAndCalculateMonthlyTotal() {
        when(erpModuleRepository.findAllByOrderBySortOrderAsc())
            .thenReturn(List.of(platform, inventory, sales, invoicing));
        when(tenantModuleRepository.findByTenant_IdAndModuleCode(any(), any()))
            .thenReturn(Optional.empty());

        List<String> provisioned = service.provisionModules(tenant, List.of("INVOICING"));

        assertEquals(List.of("PLATFORM", "INVENTORY", "SALES", "INVOICING"), provisioned);
        verify(tenantModuleRepository, times(4)).save(any(TenantModule.class));
    }

    @Test
    void shouldPreventDisablingCorePlatformModule() {
        when(erpModuleRepository.findById("PLATFORM")).thenReturn(Optional.of(platform));

        assertThrows(BadRequestException.class, () ->
            service.toggleModule(tenant.getId(), actorId, "PLATFORM", false, "127.0.0.1")
        );
    }

    @Test
    void shouldPreventDisablingDependencyWhileChildActive() {
        when(erpModuleRepository.findById("INVENTORY")).thenReturn(Optional.of(inventory));
        when(tenantRepository.findById(tenant.getId())).thenReturn(Optional.of(tenant));
        when(tenantModuleRepository.findActiveModuleCodes(tenant.getId()))
            .thenReturn(List.of("PLATFORM", "INVENTORY", "SALES"));
        when(erpModuleRepository.findAllByOrderBySortOrderAsc())
            .thenReturn(List.of(platform, inventory, sales, invoicing));

        assertThrows(BadRequestException.class, () ->
            service.toggleModule(tenant.getId(), actorId, "INVENTORY", false, "127.0.0.1")
        );
    }

    @Test
    void shouldCalculateEstimatedMonthlyBill() {
        when(tenantRepository.findById(tenant.getId())).thenReturn(Optional.of(tenant));
        when(erpModuleRepository.findAllByOrderBySortOrderAsc())
            .thenReturn(List.of(platform, inventory, sales, invoicing));
        when(tenantModuleRepository.findActiveModuleCodes(tenant.getId()))
            .thenReturn(List.of("PLATFORM", "INVENTORY", "SALES"));

        TenantSubscriptionSummary summary = service.getSubscriptionSummary(tenant.getId());

        assertEquals(3, summary.activeCount());
        assertEquals(new BigDecimal("43.00"), summary.estimatedMonthlyTotal());
    }
}
