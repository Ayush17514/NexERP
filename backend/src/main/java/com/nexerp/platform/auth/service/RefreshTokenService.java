package com.nexerp.platform.auth.service;

import com.nexerp.common.exception.UnauthorizedException;
import com.nexerp.platform.auth.entity.RefreshToken;
import com.nexerp.platform.auth.repository.RefreshTokenRepository;
import com.nexerp.platform.tenant.entity.Tenant;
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
public class RefreshTokenService {

    private static final long REFRESH_TTL_DAYS = 7;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final RefreshTokenRepository refreshTokenRepository;

    public RefreshTokenService(RefreshTokenRepository refreshTokenRepository) {
        this.refreshTokenRepository = refreshTokenRepository;
    }

    @Transactional
    public String issue(Tenant tenant, UUID userId) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        String hash = sha256Hex(rawToken);
        refreshTokenRepository.save(new RefreshToken(
            tenant,
            userId,
            hash,
            OffsetDateTime.now().plusDays(REFRESH_TTL_DAYS)
        ));
        return rawToken;
    }

    @Transactional(noRollbackFor = UnauthorizedException.class)
    public RefreshToken rotate(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new UnauthorizedException("Missing refresh token");
        }
        RefreshToken existing = refreshTokenRepository
            .findForUpdateByTokenHashWithTenant(sha256Hex(rawToken.trim()))
            .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));

        if (!existing.isActive()) {
            // SEC-03 reuse detection: if a previously revoked token is replayed, revoke all user sessions
            if (existing.getRevokedAt() != null) {
                refreshTokenRepository.revokeAllForUser(
                    existing.getTenant().getId(), existing.getUserId(), OffsetDateTime.now()
                );
            }
            throw new UnauthorizedException("Refresh token has expired or been revoked");
        }
        existing.setRevokedAt(OffsetDateTime.now());
        return refreshTokenRepository.save(existing);
    }

    @Transactional
    public int revokeAllForUser(UUID tenantId, UUID userId) {
        return refreshTokenRepository.revokeAllForUser(tenantId, userId, OffsetDateTime.now());
    }

    @Transactional
    public void revoke(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        refreshTokenRepository.findByTokenHashWithTenant(sha256Hex(rawToken.trim()))
            .ifPresent(token -> {
                token.setRevokedAt(OffsetDateTime.now());
                refreshTokenRepository.save(token);
            });
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }
}
