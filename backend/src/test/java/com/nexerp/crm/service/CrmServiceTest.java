package com.nexerp.crm.service;

import com.nexerp.common.sequence.DocumentSequenceService;
import com.nexerp.crm.entity.CrmLead;
import com.nexerp.crm.entity.CrmLead.Stage;
import com.nexerp.crm.repository.CrmLeadRepository;
import com.nexerp.crm.service.CrmService.CreateLeadRequest;
import com.nexerp.crm.service.CrmService.LeadResponse;
import com.nexerp.crm.service.CrmService.PipelineSummary;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CrmServiceTest {

    @Mock CrmLeadRepository leadRepository;
    @Mock TenantRepository tenantRepository;
    @Mock DocumentSequenceService sequenceService;
    @Mock AuditService auditService;

    @InjectMocks CrmService crmService;

    @Test
    void getPipeline_computesOpenAndWonTotals() {
        UUID tenantId = UUID.randomUUID();
        Tenant tenant = new Tenant("Acme", "acme");
        CrmLead open = new CrmLead(tenant, "LD-1", "Deal A", "Alice", "Beta", null, null, new BigDecimal("1200.00"), "Web", null, null);
        CrmLead won = new CrmLead(tenant, "LD-2", "Deal B", "Bob", "Gamma", null, null, new BigDecimal("3000.00"), "Referral", null, null);
        won.setStage(Stage.WON);
        CrmLead lost = new CrmLead(tenant, "LD-3", "Deal C", "Eve", "Delta", null, null, new BigDecimal("500.00"), "Cold", null, null);
        lost.setStage(Stage.LOST);

        when(leadRepository.findAllByTenant_IdOrderByCreatedAtDesc(tenantId)).thenReturn(List.of(open, won, lost));

        PipelineSummary summary = crmService.getPipeline(tenantId);
        assertEquals(3, summary.totalLeads());
        assertEquals(1, summary.wonCount());
        assertEquals(0, new BigDecimal("1200.00").compareTo(summary.openPipelineValue()));
        assertEquals(0, new BigDecimal("3000.00").compareTo(summary.wonValue()));
    }

    @Test
    void createLead_generatesSequenceAndAudits() throws Exception {
        UUID tenantId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Tenant tenant = new Tenant("Acme", "acme");
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(sequenceService.nextNumber(tenantId, "LD")).thenReturn("LD-2026-0001");
        when(leadRepository.save(any(CrmLead.class))).thenAnswer(inv -> {
            CrmLead l = inv.getArgument(0);
            Field f = CrmLead.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(l, UUID.randomUUID());
            return l;
        });

        LeadResponse res = crmService.createLead(
            tenantId, userId,
            new CreateLeadRequest("Annual Supply", "Jane", "Globex", "jane@globex.io", null, new BigDecimal("5000.00"), "Inbound", null),
            "127.0.0.1"
        );
        assertEquals("LD-2026-0001", res.leadNumber());
        assertEquals(Stage.NEW, res.stage());
        verify(auditService).record(eq(tenant), eq(userId), eq("CRM_LEAD_CREATED"), eq("CRM_LEAD"), anyString(), anyString(), eq("127.0.0.1"));
    }
}
