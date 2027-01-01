package com.nexerp.platform.auth.service;

import com.nexerp.common.exception.BadRequestException;
import com.nexerp.common.exception.ResourceNotFoundException;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.notification.service.EmailService;
import com.nexerp.platform.auth.entity.AuthActionToken;
import com.nexerp.platform.auth.entity.AuthActionToken.TokenType;
import com.nexerp.platform.auth.repository.AuthActionTokenRepository;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import com.nexerp.platform.user.entity.User;
import com.nexerp.platform.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class AuthActionTokenService {

    private static final Logger log = LoggerFactory.getLogger(AuthActionTokenService.class);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final long PASSWORD_RESET_TTL_MINUTES = 30;
    private static final long EMAIL_OTP_TTL_MINUTES = 15;

    private final AuthActionTokenRepository tokenRepository;
    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final EmailService emailService;
    private RefreshTokenService refreshTokenService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setRefreshTokenService(RefreshTokenService refreshTokenService) {
        this.refreshTokenService = refreshTokenService;
    }

    @org.springframework.beans.factory.annotation.Autowired
    public AuthActionTokenService(
        AuthActionTokenRepository tokenRepository,
        TenantRepository tenantRepository,
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        AuditService auditService,
        EmailService emailService
    ) {
        this.tokenRepository = tokenRepository;
        this.tenantRepository = tenantRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.emailService = emailService;
    }

    public AuthActionTokenService(
        AuthActionTokenRepository tokenRepository,
        TenantRepository tenantRepository,
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        AuditService auditService
    ) {
        this(tokenRepository, tenantRepository, userRepository, passwordEncoder, auditService, null);
    }

    @Transactional
    public void requestPasswordReset(String tenantSlug, String email, String ipAddress) {
        if (tenantSlug == null || email == null) {
            return;
        }
        tenantRepository.findBySlug(tenantSlug.trim().toLowerCase(java.util.Locale.ROOT)).ifPresent(tenant ->
            userRepository.findByTenant_IdAndEmailIgnoreCase(tenant.getId(), email.trim()).ifPresent(user -> {
                tokenRepository.invalidateUnusedTokens(
                    tenant.getId(), user.getId(), TokenType.PASSWORD_RESET, OffsetDateTime.now()
                );
                String raw = generateRawToken();
                tokenRepository.save(new AuthActionToken(
                    tenant,
                    user.getId(),
                    TokenType.PASSWORD_RESET,
                    sha256Hex(raw),
                    OffsetDateTime.now().plusMinutes(PASSWORD_RESET_TTL_MINUTES)
                ));
                auditService.record(
                    tenant, user.getId(), "PASSWORD_RESET_REQUESTED", "USER", user.getId().toString(),
                    "Password reset token issued for " + user.getEmail(), ipAddress
                );
                if (emailService != null) {
                    emailService.sendPasswordReset(user.getEmail(), tenant.getSlug(), raw);
                } else {
                    log.warn("Password reset requested but EmailService is not configured (token suppressed)");
                }
            })
        );
    }

    @Transactional
    public void resetPassword(String rawToken, String newPassword, String ipAddress) {
        AuthActionToken token = tokenRepository
            .findForUpdateByTokenHashAndTypeWithTenant(sha256Hex(rawToken.trim()), TokenType.PASSWORD_RESET)
            .orElseThrow(() -> new BadRequestException("Invalid or expired password reset link"));

        if (!token.isUsable()) {
            throw new BadRequestException("Password reset link has expired or already been used");
        }

        User user = userRepository.findByTenant_IdAndId(token.getTenant().getId(), token.getUserId())
            .orElseThrow(() -> new ResourceNotFoundException("User account not found"));

        if (user.getStatus() == User.Status.INACTIVE) {
            throw new BadRequestException("Cannot reset password for an inactive account");
        }

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setFailedLoginAttempts(0);
        user.setLockedAt(null);
        if (user.getStatus() == User.Status.LOCKED) {
            user.setStatus(User.Status.ACTIVE);
        }
        userRepository.save(user);

        OffsetDateTime now = OffsetDateTime.now();
        token.setUsedAt(now);
        tokenRepository.save(token);
        tokenRepository.invalidateUnusedTokens(
            token.getTenant().getId(), user.getId(), TokenType.PASSWORD_RESET, now
        );

        // SEC-03: revoke all active refresh tokens on password reset to kick out stolen sessions
        if (refreshTokenService != null) {
            refreshTokenService.revokeAllForUser(token.getTenant().getId(), user.getId());
        }

        auditService.record(
            token.getTenant(), user.getId(), "PASSWORD_RESET_COMPLETED", "USER", user.getId().toString(),
            "Password reset completed via single-use token", ipAddress
        );
    }

    @Transactional
    public void requestEmailVerification(UUID tenantId, UUID userId, String ipAddress) {
        User user = userRepository.findByTenantIdAndIdWithTenant(tenantId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("User account not found"));
        if (user.isEmailVerified()) {
            return;
        }
        Tenant tenant = user.getTenant();
        tokenRepository.invalidateUnusedTokens(
            tenant.getId(), user.getId(), TokenType.EMAIL_VERIFY, OffsetDateTime.now()
        );
        String otp = generateOtp();
        tokenRepository.save(new AuthActionToken(
            tenant,
            user.getId(),
            TokenType.EMAIL_VERIFY,
            otpHash(tenant.getId(), user.getId(), otp),
            OffsetDateTime.now().plusMinutes(EMAIL_OTP_TTL_MINUTES)
        ));
        auditService.record(
            tenant, user.getId(), "EMAIL_VERIFICATION_REQUESTED", "USER", user.getId().toString(),
            "Verification OTP issued for " + user.getEmail(), ipAddress
        );
        if (emailService != null) {
            emailService.sendEmailVerificationOtp(user.getEmail(), otp);
        } else {
            log.warn("Email verification OTP requested but EmailService is not configured (code suppressed)");
        }
    }

    @Transactional
    public void verifyEmailOtp(UUID tenantId, UUID userId, String rawOtp, String ipAddress) {
        String cleaned = rawOtp == null ? "" : rawOtp.trim();
        AuthActionToken token = tokenRepository
            .findForUpdateByTokenHashAndTypeWithTenant(otpHash(tenantId, userId, cleaned), TokenType.EMAIL_VERIFY)
            .orElseThrow(() -> new BadRequestException("Invalid or expired verification code"));

        if (!token.isUsable()
            || !token.getTenant().getId().equals(tenantId)
            || !token.getUserId().equals(userId)) {
            throw new BadRequestException("Verification code has expired or already been used");
        }

        User user = userRepository.findByTenant_IdAndId(tenantId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("User account not found"));

        if (user.getStatus() == User.Status.INACTIVE) {
            throw new BadRequestException("Cannot verify email for an inactive account");
        }

        user.setEmailVerified(true);
        userRepository.save(user);

        OffsetDateTime now = OffsetDateTime.now();
        token.setUsedAt(now);
        tokenRepository.save(token);
        tokenRepository.invalidateUnusedTokens(tenantId, userId, TokenType.EMAIL_VERIFY, now);

        auditService.record(
            token.getTenant(), user.getId(), "EMAIL_VERIFIED", "USER", user.getId().toString(),
            "Email verified via 6-digit OTP for " + user.getEmail(), ipAddress
        );
    }

    @Transactional
    public void verifyEmail(String rawToken, String ipAddress) {
        AuthActionToken token = tokenRepository
            .findForUpdateByTokenHashAndTypeWithTenant(sha256Hex(rawToken.trim()), TokenType.EMAIL_VERIFY)
            .orElseThrow(() -> new BadRequestException("Invalid or expired verification link"));

        if (!token.isUsable()) {
            throw new BadRequestException("Verification link has expired or already been used");
        }

        User user = userRepository.findByTenant_IdAndId(token.getTenant().getId(), token.getUserId())
            .orElseThrow(() -> new ResourceNotFoundException("User account not found"));

        if (user.getStatus() == User.Status.INACTIVE) {
            throw new BadRequestException("Cannot verify email for an inactive account");
        }

        user.setEmailVerified(true);
        userRepository.save(user);

        OffsetDateTime now = OffsetDateTime.now();
        token.setUsedAt(now);
        tokenRepository.save(token);
        tokenRepository.invalidateUnusedTokens(
            token.getTenant().getId(), user.getId(), TokenType.EMAIL_VERIFY, now
        );

        auditService.record(
            token.getTenant(), user.getId(), "EMAIL_VERIFIED", "USER", user.getId().toString(),
            "Email verified for " + user.getEmail(), ipAddress
        );
    }

    private static String generateRawToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String generateOtp() {
        return String.valueOf(100_000 + RANDOM.nextInt(900_000));
    }

    static String otpHash(UUID tenantId, UUID userId, String otp) {
        return sha256Hex(tenantId + ":" + userId + ":" + otp);
    }

    static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }
}
