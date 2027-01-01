package com.nexerp.platform.auth.service;

import com.nexerp.common.exception.BadRequestException;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.auth.entity.AuthActionToken;
import com.nexerp.platform.auth.entity.AuthActionToken.TokenType;
import com.nexerp.platform.auth.repository.AuthActionTokenRepository;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import com.nexerp.platform.user.entity.User;
import com.nexerp.platform.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.lang.reflect.Field;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthActionTokenServiceTest {

    @Mock AuthActionTokenRepository tokenRepository;
    @Mock TenantRepository tenantRepository;
    @Mock UserRepository userRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock AuditService auditService;

    @InjectMocks AuthActionTokenService service;

    private Tenant tenant;
    private User user;

    @BeforeEach
    void setUp() throws Exception {
        tenant = new Tenant("Acme Corp", "acme-corp");
        setId(tenant, UUID.randomUUID());
        user = new User(tenant, "Alice", "Owner", "alice@acme.local", "old-hash");
        setId(user, UUID.randomUUID());
        user.setStatus(User.Status.LOCKED);
        user.setFailedLoginAttempts(5);
    }

    @Test
    void resetPassword_validToken_updatesPasswordUnlocksUserAndConsumesToken() {
        String raw = "valid-reset-token";
        AuthActionToken token = new AuthActionToken(
            tenant, user.getId(), TokenType.PASSWORD_RESET,
            AuthActionTokenService.sha256Hex(raw), OffsetDateTime.now().plusMinutes(15)
        );
        when(tokenRepository.findForUpdateByTokenHashAndTypeWithTenant(token.getTokenHash(), TokenType.PASSWORD_RESET))
            .thenReturn(Optional.of(token));
        when(userRepository.findByTenant_IdAndId(tenant.getId(), user.getId())).thenReturn(Optional.of(user));
        when(passwordEncoder.encode("NewPass@123")).thenReturn("new-bcrypt-hash");

        service.resetPassword(raw, "NewPass@123", "127.0.0.1");

        assertEquals("new-bcrypt-hash", user.getPasswordHash());
        assertEquals(0, user.getFailedLoginAttempts());
        assertEquals(User.Status.ACTIVE, user.getStatus());
        assertNotNull(token.getUsedAt());
        verify(auditService).record(eq(tenant), eq(user.getId()), eq("PASSWORD_RESET_COMPLETED"), eq("USER"), anyString(), anyString(), eq("127.0.0.1"));
    }

    @Test
    void resetPassword_expiredToken_throwsBadRequest() {
        String raw = "expired-token";
        AuthActionToken token = new AuthActionToken(
            tenant, user.getId(), TokenType.PASSWORD_RESET,
            AuthActionTokenService.sha256Hex(raw), OffsetDateTime.now().minusMinutes(1)
        );
        when(tokenRepository.findForUpdateByTokenHashAndTypeWithTenant(token.getTokenHash(), TokenType.PASSWORD_RESET))
            .thenReturn(Optional.of(token));

        assertThrows(BadRequestException.class, () -> service.resetPassword(raw, "NewPass@123", "127.0.0.1"));
        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    void verifyEmail_validToken_marksEmailVerified() {
        String raw = "verify-token";
        AuthActionToken token = new AuthActionToken(
            tenant, user.getId(), TokenType.EMAIL_VERIFY,
            AuthActionTokenService.sha256Hex(raw), OffsetDateTime.now().plusHours(2)
        );
        when(tokenRepository.findForUpdateByTokenHashAndTypeWithTenant(token.getTokenHash(), TokenType.EMAIL_VERIFY))
            .thenReturn(Optional.of(token));
        when(userRepository.findByTenant_IdAndId(tenant.getId(), user.getId())).thenReturn(Optional.of(user));
        RefreshTokenService refreshTokenService = mock(RefreshTokenService.class);
        service.setRefreshTokenService(refreshTokenService);

        service.verifyEmail(raw, "127.0.0.1");

        assertTrue(user.isEmailVerified());
        assertNotNull(token.getUsedAt());
        verifyNoInteractions(refreshTokenService);
    }

    @Test
    void verifyEmailOtp_validCode_marksEmailVerifiedAndConsumesToken() {
        String otp = "482913";
        String expectedHash = AuthActionTokenService.otpHash(tenant.getId(), user.getId(), otp);
        AuthActionToken token = new AuthActionToken(
            tenant, user.getId(), TokenType.EMAIL_VERIFY,
            expectedHash, OffsetDateTime.now().plusMinutes(15)
        );
        when(tokenRepository.findForUpdateByTokenHashAndTypeWithTenant(expectedHash, TokenType.EMAIL_VERIFY))
            .thenReturn(Optional.of(token));
        when(userRepository.findByTenant_IdAndId(tenant.getId(), user.getId())).thenReturn(Optional.of(user));

        service.verifyEmailOtp(tenant.getId(), user.getId(), otp, "127.0.0.1");

        assertTrue(user.isEmailVerified());
        assertNotNull(token.getUsedAt());
        verify(auditService).record(eq(tenant), eq(user.getId()), eq("EMAIL_VERIFIED"), eq("USER"), anyString(), anyString(), eq("127.0.0.1"));
    }

    @Test
    void verifyEmailOtp_invalidCode_throwsBadRequest() {
        String expectedHash = AuthActionTokenService.otpHash(tenant.getId(), user.getId(), "999999");
        when(tokenRepository.findForUpdateByTokenHashAndTypeWithTenant(expectedHash, TokenType.EMAIL_VERIFY))
            .thenReturn(Optional.empty());

        assertThrows(BadRequestException.class, () -> service.verifyEmailOtp(tenant.getId(), user.getId(), "999999", "127.0.0.1"));
        verifyNoInteractions(userRepository);
    }

    private static void setId(Object target, UUID id) throws Exception {
        Field f = target.getClass().getDeclaredField("id");
        f.setAccessible(true);
        f.set(target, id);
    }
}
