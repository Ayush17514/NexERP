package com.nexerp.crm.controller;

import com.nexerp.crm.service.CrmService;
import com.nexerp.crm.service.CrmService.*;
import com.nexerp.platform.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/crm")
public class CrmController {

    private final CrmService crmService;

    public CrmController(CrmService crmService) {
        this.crmService = crmService;
    }

    @GetMapping("/pipeline")
    @PreAuthorize("hasAuthority('PERM_crm.view')")
    public PipelineSummary pipeline(@AuthenticationPrincipal AuthenticatedUser user) {
        return crmService.getPipeline(user.tenantId());
    }

    @PostMapping("/leads")
    @PreAuthorize("hasAuthority('PERM_crm.manage')")
    public ResponseEntity<LeadResponse> createLead(
        @AuthenticationPrincipal AuthenticatedUser user,
        @Valid @RequestBody CreateLeadRequest request,
        HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
            crmService.createLead(user.tenantId(), user.userId(), request, httpRequest.getRemoteAddr())
        );
    }

    @PatchMapping("/leads/{leadId}/stage")
    @PreAuthorize("hasAuthority('PERM_crm.manage')")
    public LeadResponse updateStage(
        @AuthenticationPrincipal AuthenticatedUser user,
        @PathVariable UUID leadId,
        @Valid @RequestBody UpdateStageRequest request,
        HttpServletRequest httpRequest
    ) {
        return crmService.updateStage(user.tenantId(), user.userId(), leadId, request.stage(), httpRequest.getRemoteAddr());
    }
}
