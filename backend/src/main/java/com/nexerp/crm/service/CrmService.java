package com.nexerp.crm.service;

import com.nexerp.common.exception.ResourceNotFoundException;
import com.nexerp.common.sequence.DocumentSequenceService;
import com.nexerp.crm.entity.CrmLead;
import com.nexerp.crm.entity.CrmLead.Stage;
import com.nexerp.crm.repository.CrmLeadRepository;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class CrmService {

    public record CreateLeadRequest(
        @NotBlank String title,
        @NotBlank String contactName,
        String companyName,
        @Email String email,
        String phone,
        @DecimalMin("0.00") BigDecimal estimatedValue,
        String source,
        String notes
    ) {}

    public record UpdateStageRequest(@NotNull Stage stage) {}

    public record LeadResponse(
        UUID id,
        String leadNumber,
        String title,
        String contactName,
        String companyName,
        String email,
        String phone,
        Stage stage,
        BigDecimal estimatedValue,
        String source,
        String notes,
        OffsetDateTime createdAt
    ) {
        public static LeadResponse from(CrmLead l) {
            return new LeadResponse(
                l.getId(), l.getLeadNumber(), l.getTitle(), l.getContactName(),
                l.getCompanyName(), l.getEmail(), l.getPhone(), l.getStage(),
                l.getEstimatedValue(), l.getSource(), l.getNotes(), l.getCreatedAt()
            );
        }
    }

    public record PipelineSummary(
        int totalLeads,
        int wonCount,
        BigDecimal openPipelineValue,
        BigDecimal wonValue,
        List<LeadResponse> leads
    ) {}

    private final CrmLeadRepository leadRepository;
    private final TenantRepository tenantRepository;
    private final DocumentSequenceService sequenceService;
    private final AuditService auditService;

    public CrmService(
        CrmLeadRepository leadRepository,
        TenantRepository tenantRepository,
        DocumentSequenceService sequenceService,
        AuditService auditService
    ) {
        this.leadRepository = leadRepository;
        this.tenantRepository = tenantRepository;
        this.sequenceService = sequenceService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PipelineSummary getPipeline(UUID tenantId) {
        List<LeadResponse> leads = leadRepository.findAllByTenant_IdOrderByCreatedAtDesc(tenantId).stream()
            .map(LeadResponse::from)
            .toList();
        BigDecimal openValue = leads.stream()
            .filter(l -> l.stage() != Stage.WON && l.stage() != Stage.LOST)
            .map(LeadResponse::estimatedValue)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal wonValue = leads.stream()
            .filter(l -> l.stage() == Stage.WON)
            .map(LeadResponse::estimatedValue)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        int wonCount = (int) leads.stream().filter(l -> l.stage() == Stage.WON).count();
        return new PipelineSummary(leads.size(), wonCount, openValue, wonValue, leads);
    }

    @Transactional
    public LeadResponse createLead(UUID tenantId, UUID actorUserId, CreateLeadRequest req, String ipAddress) {
        Tenant tenant = tenantRepository.findById(tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Tenant not found"));
        String number = sequenceService.nextNumber(tenantId, "LD");
        CrmLead saved = leadRepository.save(new CrmLead(
            tenant, number, req.title().trim(), req.contactName().trim(),
            trimOrNull(req.companyName()), trimOrNull(req.email()), trimOrNull(req.phone()),
            req.estimatedValue(), trimOrNull(req.source()), trimOrNull(req.notes()), actorUserId
        ));
        auditService.record(tenant, actorUserId, "CRM_LEAD_CREATED", "CRM_LEAD", saved.getId().toString(),
            "Created lead " + number + ": " + saved.getTitle(), ipAddress);
        return LeadResponse.from(saved);
    }

    @Transactional
    public LeadResponse updateStage(UUID tenantId, UUID actorUserId, UUID leadId, Stage newStage, String ipAddress) {
        CrmLead lead = leadRepository.findByTenant_IdAndId(tenantId, leadId)
            .orElseThrow(() -> new ResourceNotFoundException("CRM lead not found"));
        Stage oldStage = lead.getStage();
        lead.setStage(newStage);
        CrmLead saved = leadRepository.save(lead);
        Tenant tenant = tenantRepository.findById(tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Tenant not found"));
        auditService.record(tenant, actorUserId, "CRM_LEAD_STAGE_CHANGED", "CRM_LEAD", saved.getId().toString(),
            saved.getLeadNumber() + " moved " + oldStage + " -> " + newStage, ipAddress);
        return LeadResponse.from(saved);
    }

    private static String trimOrNull(String v) {
        return (v == null || v.isBlank()) ? null : v.trim();
    }
}
