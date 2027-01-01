package com.nexerp.platform.tenant.controller;

import com.nexerp.platform.auth.dto.AuthResponse;
import com.nexerp.platform.auth.service.PreRegistrationOtpService;
import com.nexerp.platform.security.AuthenticatedUser;
import com.nexerp.platform.tenant.dto.TenantRegistrationRequest;
import com.nexerp.platform.tenant.dto.TenantResponse;
import com.nexerp.platform.tenant.dto.UpdateTenantRequest;
import com.nexerp.platform.tenant.repository.TenantRepository;
import com.nexerp.platform.tenant.service.TenantRegistrationService;
import com.nexerp.platform.tenant.service.TenantService;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.beans.factory.annotation.Autowired;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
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

    private static final Pattern SLUG_PATTERN = Pattern.compile("^[a-z0-9]+(?:-[a-z0-9]+)*$");

    private final TenantRegistrationService tenantRegistrationService;
    private final TenantService tenantService;
    private final TenantRepository tenantRepository;
    private PreRegistrationOtpService preRegistrationOtpService;

    @Autowired(required = false)
    public void setPreRegistrationOtpService(PreRegistrationOtpService preRegistrationOtpService) {
        this.preRegistrationOtpService = preRegistrationOtpService;
    }

    public TenantController(
        TenantRegistrationService tenantRegistrationService,
        TenantService tenantService,
        TenantRepository tenantRepository
    ) {
        this.tenantRegistrationService = tenantRegistrationService;
        this.tenantService = tenantService;
        this.tenantRepository = tenantRepository;
    }

    @GetMapping("/check-slug")
    public Map<String, Object> checkSlug(@RequestParam String slug) {
        String normalized = slug == null ? "" : slug.trim().toLowerCase(Locale.ROOT);
        if (normalized.length() < 3 || normalized.length() > 100 || !SLUG_PATTERN.matcher(normalized).matches()) {
            return Map.of(
                "slug", normalized,
                "valid", false,
                "available", false,
                "message", "Use 3+ lowercase letters, numbers, or single hyphens."
            );
        }
        boolean exists = tenantRepository.existsBySlug(normalized);
        return Map.of(
            "slug", normalized,
            "valid", true,
            "available", !exists,
            "message", exists ? "This workspace slug is already taken." : "Available."
        );
    }

    @PostMapping("/email-otp/send")
    public PreRegistrationOtpService.SendOtpResult sendRegistrationOtp(
        @Valid @RequestBody SendPreRegOtpRequest request
    ) {
        return preRegistrationOtpService.sendOtp(request.email());
    }

    @PostMapping("/email-otp/verify")
    public PreRegistrationOtpService.VerifyOtpResult verifyRegistrationOtp(
        @Valid @RequestBody VerifyPreRegOtpRequest request
    ) {
        return preRegistrationOtpService.verifyOtp(request.email(), request.code(), request.challengeToken());
    }

    public record SendPreRegOtpRequest(
        @NotBlank @Email String email
    ) {}

    public record VerifyPreRegOtpRequest(
        @NotBlank @Email String email,
        @NotBlank @jakarta.validation.constraints.Pattern(regexp = "^\\d{6}$", message = "Enter a valid 6-digit verification code") String code,
        @NotBlank String challengeToken
    ) {}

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
