package com.nexerp.platform.tenant.controller;

import com.nexerp.platform.auth.dto.AuthResponse;
import com.nexerp.platform.security.AuthenticatedUser;
import com.nexerp.platform.tenant.dto.TenantRegistrationRequest;
import com.nexerp.platform.tenant.dto.TenantResponse;
import com.nexerp.platform.tenant.dto.UpdateTenantRequest;
import com.nexerp.platform.tenant.service.TenantRegistrationService;
import com.nexerp.platform.tenant.service.TenantService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/tenants")
public class TenantController {

    private final TenantRegistrationService tenantRegistrationService;
    private final TenantService tenantService;

    public TenantController(
        TenantRegistrationService tenantRegistrationService,
        TenantService tenantService
    ) {
        this.tenantRegistrationService = tenantRegistrationService;
        this.tenantService = tenantService;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(
        @Valid @RequestBody TenantRegistrationRequest request,
        HttpServletRequest httpRequest
    ) {
        AuthResponse response = tenantRegistrationService.register(
            request,
            httpRequest.getRemoteAddr()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/current")
    public TenantResponse getCurrentTenant(
        @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return tenantService.getCurrentTenant(currentUser.tenantId());
    }

    @PutMapping("/current")
    @PreAuthorize("hasAnyRole('OWNER', 'ADMIN')")
    public TenantResponse updateCurrentTenant(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @Valid @RequestBody UpdateTenantRequest request,
        HttpServletRequest httpRequest
    ) {
        return tenantService.updateCurrentTenant(
            currentUser.tenantId(),
            currentUser.userId(),
            request,
            httpRequest.getRemoteAddr()
        );
    }
}
