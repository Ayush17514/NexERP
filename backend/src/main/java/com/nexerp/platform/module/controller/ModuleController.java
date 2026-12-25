package com.nexerp.platform.module.controller;

import com.nexerp.platform.module.dto.ModuleDtos.*;
import com.nexerp.platform.module.service.ModuleSubscriptionService;
import com.nexerp.platform.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/modules")
public class ModuleController {

    private final ModuleSubscriptionService moduleSubscriptionService;

    public ModuleController(ModuleSubscriptionService moduleSubscriptionService) {
        this.moduleSubscriptionService = moduleSubscriptionService;
    }

    @GetMapping("/catalog")
    public List<ModuleCatalogItem> catalog() {
        return moduleSubscriptionService.listCatalog();
    }

    @GetMapping
    public TenantSubscriptionSummary current(@AuthenticationPrincipal AuthenticatedUser user) {
        return moduleSubscriptionService.getSubscriptionSummary(user.tenantId());
    }

    @PutMapping("/{moduleCode}")
    @PreAuthorize("hasAnyRole('OWNER', 'ADMIN')")
    public TenantSubscriptionSummary toggle(
        @AuthenticationPrincipal AuthenticatedUser user,
        @PathVariable String moduleCode,
        @Valid @RequestBody ToggleModuleRequest request,
        HttpServletRequest httpRequest
    ) {
        return moduleSubscriptionService.toggleModule(
            user.tenantId(), user.userId(), moduleCode, request.enabled(), httpRequest.getRemoteAddr()
        );
    }
}
