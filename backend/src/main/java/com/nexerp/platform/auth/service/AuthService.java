package com.nexerp.platform.auth.service;

import com.nexerp.common.exception.UnauthorizedException;
import com.nexerp.platform.access.repository.UserRoleRepository;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.auth.dto.AuthResponse;
import com.nexerp.platform.auth.dto.LoginRequest;
import com.nexerp.platform.security.AuthenticatedUser;
import com.nexerp.platform.security.JwtService;
import com.nexerp.platform.tenant.dto.TenantResponse;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import com.nexerp.platform.user.entity.User;
import com.nexerp.platform.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class AuthService {

    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;

    public AuthService(
        TenantRepository tenantRepository,
        UserRepository userRepository,
        UserRoleRepository userRoleRepository,
        PasswordEncoder passwordEncoder,
        JwtService jwtService,
        AuditService auditService
    ) {
        this.tenantRepository = tenantRepository;
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditService = auditService;
    }

    @Transactional
    public AuthResponse login(LoginRequest request, String ipAddress) {
        String normalizedSlug = request.tenantSlug().trim().toLowerCase(Locale.ROOT);
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);

        Tenant tenant = tenantRepository.findBySlug(normalizedSlug)
            .orElseThrow(() -> new UnauthorizedException("Invalid organization, email, or password"));

        if (tenant.getStatus() != Tenant.Status.ACTIVE) {
            throw new UnauthorizedException("Organization is not active");
        }

        User user = userRepository.findByTenant_IdAndEmailIgnoreCase(tenant.getId(), normalizedEmail)
            .orElseThrow(() -> new UnauthorizedException("Invalid organization, email, or password"));

        if (user.getStatus() != User.Status.ACTIVE) {
            auditService.record(
                tenant,
                user.getId(),
                "AUTH_LOGIN_BLOCKED",
                "USER",
                user.getId().toString(),
                "Login blocked for user status " + user.getStatus(),
                ipAddress
            );
            throw new UnauthorizedException("User account is " + user.getStatus().name().toLowerCase(Locale.ROOT));
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            auditService.record(
                tenant,
                user.getId(),
                "AUTH_LOGIN_FAILED",
                "USER",
                user.getId().toString(),
                "Invalid password attempt for " + user.getEmail(),
                ipAddress
            );
            throw new UnauthorizedException("Invalid organization, email, or password");
        }

        List<String> roles = userRoleRepository.findRoleNamesByTenantIdAndUserId(
            tenant.getId(),
            user.getId()
        );
        List<String> permissions = userRoleRepository.findPermissionCodesByTenantIdAndUserId(
            tenant.getId(),
            user.getId()
        );

        AuthenticatedUser principal = new AuthenticatedUser(
            user.getId(),
            tenant.getId(),
            tenant.getSlug(),
            user.getEmail(),
            roles,
            permissions
        );

        String accessToken = jwtService.generateToken(principal);

        auditService.record(
            tenant,
            user.getId(),
            "AUTH_LOGIN_SUCCESS",
            "USER",
            user.getId().toString(),
            "User signed in: " + user.getEmail(),
            ipAddress
        );

        return new AuthResponse(
            accessToken,
            "Bearer",
            jwtService.getExpirationSeconds(),
            new AuthResponse.UserSummary(
                user.getId(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail()
            ),
            TenantResponse.from(tenant),
            roles,
            permissions
        );
    }
}
