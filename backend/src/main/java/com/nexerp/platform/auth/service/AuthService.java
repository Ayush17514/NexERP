package com.nexerp.platform.auth.service;

import com.nexerp.common.exception.UnauthorizedException;
import com.nexerp.platform.access.repository.UserRoleRepository;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.auth.dto.AuthResponse;
import com.nexerp.platform.auth.dto.LoginRequest;
import com.nexerp.platform.auth.entity.RefreshToken;
import com.nexerp.platform.security.AuthenticatedUser;
import com.nexerp.platform.security.JwtService;
import com.nexerp.platform.tenant.dto.TenantResponse;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import com.nexerp.platform.user.entity.User;
import com.nexerp.platform.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;

@Service
public class AuthService {

    static final int MAX_FAILED_ATTEMPTS = 5;
    static final long LOCKOUT_MINUTES = 15;
    private static final String DUMMY_BCRYPT_HASH =
        "$2a$10$7EqJtq98hPqEX7fNZaFWoOHi7mN2R0mP4dG2L5b8x9z1q2w3e4r5t";

    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;
    private final RefreshTokenService refreshTokenService;

    @Autowired
    public AuthService(
        TenantRepository tenantRepository,
        UserRepository userRepository,
        UserRoleRepository userRoleRepository,
        PasswordEncoder passwordEncoder,
        JwtService jwtService,
        AuditService auditService,
        RefreshTokenService refreshTokenService
    ) {
        this.tenantRepository = tenantRepository;
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditService = auditService;
        this.refreshTokenService = refreshTokenService;
    }

    public AuthService(
        TenantRepository tenantRepository,
        UserRepository userRepository,
        UserRoleRepository userRoleRepository,
        PasswordEncoder passwordEncoder,
        JwtService jwtService,
        AuditService auditService
    ) {
        this(tenantRepository, userRepository, userRoleRepository, passwordEncoder, jwtService, auditService, null);
    }

    @Transactional(noRollbackFor = UnauthorizedException.class)
    public AuthResponse login(LoginRequest request, String ipAddress) {
        String normalizedSlug = request.tenantSlug().trim().toLowerCase(Locale.ROOT);
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);

        Tenant tenant = tenantRepository.findBySlug(normalizedSlug).orElse(null);
        if (tenant == null || tenant.getStatus() != Tenant.Status.ACTIVE) {
            passwordEncoder.matches(request.password(), DUMMY_BCRYPT_HASH);
            throw new UnauthorizedException("Invalid organization, email, or password");
        }

        User user = userRepository.findByTenant_IdAndEmailIgnoreCase(tenant.getId(), normalizedEmail).orElse(null);
        if (user == null) {
            passwordEncoder.matches(request.password(), DUMMY_BCRYPT_HASH);
            throw new UnauthorizedException("Invalid organization, email, or password");
        }

        if (user.getStatus() == User.Status.LOCKED
            && user.getLockedAt() != null
            && user.getLockedAt().plusMinutes(LOCKOUT_MINUTES).isBefore(OffsetDateTime.now())) {
            user.setStatus(User.Status.ACTIVE);
            user.setFailedLoginAttempts(0);
            user.setLockedAt(null);
            userRepository.save(user);
        }

        if (user.getStatus() != User.Status.ACTIVE) {
            passwordEncoder.matches(request.password(), DUMMY_BCRYPT_HASH);
            auditService.record(
                tenant, user.getId(), "AUTH_LOGIN_BLOCKED", "USER", user.getId().toString(),
                "Login blocked for user status " + user.getStatus(), ipAddress
            );
            throw new UnauthorizedException("Invalid organization, email, or password");
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            int attempts = user.getFailedLoginAttempts() + 1;
            user.setFailedLoginAttempts(attempts);
            if (attempts >= MAX_FAILED_ATTEMPTS) {
                user.setStatus(User.Status.LOCKED);
                user.setLockedAt(OffsetDateTime.now());
                userRepository.save(user);
                auditService.record(
                    tenant, user.getId(), "AUTH_ACCOUNT_LOCKED", "USER", user.getId().toString(),
                    "Account temporarily locked after " + attempts + " failed login attempts", ipAddress
                );
                throw new UnauthorizedException("Invalid organization, email, or password");
            }
            userRepository.save(user);
            auditService.record(
                tenant, user.getId(), "AUTH_LOGIN_FAILED", "USER", user.getId().toString(),
                "Invalid password attempt (" + attempts + "/" + MAX_FAILED_ATTEMPTS + ") for " + user.getEmail(), ipAddress
            );
            throw new UnauthorizedException("Invalid organization, email, or password");
        }

        if (user.getFailedLoginAttempts() > 0 || user.getLockedAt() != null) {
            user.setFailedLoginAttempts(0);
            user.setLockedAt(null);
            userRepository.save(user);
        }

        AuthResponse response = buildAuthResponse(tenant, user);
        auditService.record(
            tenant, user.getId(), "AUTH_LOGIN_SUCCESS", "USER", user.getId().toString(),
            "User signed in: " + user.getEmail(), ipAddress
        );
        return response;
    }

    @Transactional(noRollbackFor = UnauthorizedException.class)
    public AuthResponse refresh(String rawRefreshToken, String ipAddress) {
        if (refreshTokenService == null) {
            throw new UnauthorizedException("Refresh tokens are not configured");
        }
        RefreshToken rotated = refreshTokenService.rotate(rawRefreshToken);
        Tenant tenant = rotated.getTenant();
        if (tenant.getStatus() != Tenant.Status.ACTIVE) {
            throw new UnauthorizedException("Organization is not active");
        }
        User user = userRepository.findByTenant_IdAndId(tenant.getId(), rotated.getUserId())
            .orElseThrow(() -> new UnauthorizedException("User not found"));
        if (user.getStatus() != User.Status.ACTIVE) {
            throw new UnauthorizedException("User account is not active");
        }
        AuthResponse response = buildAuthResponse(tenant, user);
        auditService.record(
            tenant, user.getId(), "AUTH_TOKEN_REFRESHED", "USER", user.getId().toString(),
            "Refreshed access token for " + user.getEmail(), ipAddress
        );
        return response;
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (refreshTokenService != null) {
            refreshTokenService.revoke(rawRefreshToken);
        }
    }

    private AuthResponse buildAuthResponse(Tenant tenant, User user) {
        List<String> roles = userRoleRepository.findRoleNamesByTenantIdAndUserId(tenant.getId(), user.getId());
        List<String> permissions = userRoleRepository.findPermissionCodesByTenantIdAndUserId(tenant.getId(), user.getId());

        AuthenticatedUser principal = new AuthenticatedUser(
            user.getId(), tenant.getId(), tenant.getSlug(), user.getEmail(), roles, permissions
        );
        String accessToken = jwtService.generateToken(principal);
        String refreshToken = refreshTokenService != null
            ? refreshTokenService.issue(tenant, user.getId())
            : null;

        return new AuthResponse(
            accessToken,
            refreshToken,
            "Bearer",
            jwtService.getExpirationSeconds(),
            new AuthResponse.UserSummary(user.getId(), user.getFirstName(), user.getLastName(), user.getEmail()),
            TenantResponse.from(tenant),
            roles,
            permissions
        );
    }
}
