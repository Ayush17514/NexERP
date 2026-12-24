package com.nexerp.platform.auth.service;

import com.nexerp.common.exception.UnauthorizedException;
import com.nexerp.platform.access.repository.UserRoleRepository;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.auth.dto.AuthResponse;
import com.nexerp.platform.auth.dto.LoginRequest;
import com.nexerp.platform.security.JwtProperties;
import com.nexerp.platform.security.JwtService;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import com.nexerp.platform.user.entity.User;
import com.nexerp.platform.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private TenantRepository tenantRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private UserRoleRepository userRoleRepository;
    @Mock
    private AuditService auditService;

    private PasswordEncoder passwordEncoder;
    private AuthService authService;
    private Tenant tenant;
    private User user;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        JwtProperties props = new JwtProperties();
        props.setSecret("auth-service-test-secret-key-at-least-32-bytes-long");
        props.setIssuer("nexerp");
        props.setExpirationSeconds(3600);
        JwtService jwtService = new JwtService(props, new ObjectMapper());

        authService = new AuthService(
            tenantRepository, userRepository, userRoleRepository,
            passwordEncoder, jwtService, auditService
        );

        tenant = new Tenant("Acme Corp", "acme-corp");
        ReflectionTestUtils.setField(tenant, "id", UUID.randomUUID());

        user = new User(
            tenant, "Ayush", "Agrawal", "ayush@acme.local",
            passwordEncoder.encode("CorrectPass123!")
        );
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
    }

    @Test
    void shouldAuthenticateValidUserAndIssueJwt() {
        when(tenantRepository.findBySlug("acme-corp")).thenReturn(Optional.of(tenant));
        when(userRepository.findByTenant_IdAndEmailIgnoreCase(tenant.getId(), "ayush@acme.local"))
            .thenReturn(Optional.of(user));
        when(userRoleRepository.findRoleNamesByTenantIdAndUserId(tenant.getId(), user.getId()))
            .thenReturn(List.of("ADMIN"));
        when(userRoleRepository.findPermissionCodesByTenantIdAndUserId(tenant.getId(), user.getId()))
            .thenReturn(List.of("users.view"));

        AuthResponse response = authService.login(
            new LoginRequest("acme-corp", "ayush@acme.local", "CorrectPass123!"),
            "127.0.0.1"
        );

        assertNotNull(response.accessToken());
        assertEquals("ayush@acme.local", response.user().email());
        verify(auditService).record(
            eq(tenant), eq(user.getId()), eq("AUTH_LOGIN_SUCCESS"),
            eq("USER"), eq(user.getId().toString()), anyString(), eq("127.0.0.1")
        );
    }

    @Test
    void shouldRejectWrongPasswordAndRecordAudit() {
        when(tenantRepository.findBySlug("acme-corp")).thenReturn(Optional.of(tenant));
        when(userRepository.findByTenant_IdAndEmailIgnoreCase(tenant.getId(), "ayush@acme.local"))
            .thenReturn(Optional.of(user));

        assertThrows(UnauthorizedException.class, () ->
            authService.login(new LoginRequest("acme-corp", "ayush@acme.local", "WrongPass!"), "127.0.0.1")
        );
        verify(auditService).record(
            eq(tenant), eq(user.getId()), eq("AUTH_LOGIN_FAILED"),
            eq("USER"), eq(user.getId().toString()), anyString(), eq("127.0.0.1")
        );
    }

    @Test
    void shouldBlockInactiveUser() {
        user.setStatus(User.Status.INACTIVE);
        when(tenantRepository.findBySlug("acme-corp")).thenReturn(Optional.of(tenant));
        when(userRepository.findByTenant_IdAndEmailIgnoreCase(tenant.getId(), "ayush@acme.local"))
            .thenReturn(Optional.of(user));

        assertThrows(UnauthorizedException.class, () ->
            authService.login(new LoginRequest("acme-corp", "ayush@acme.local", "CorrectPass123!"), "127.0.0.1")
        );
        verify(auditService).record(
            eq(tenant), eq(user.getId()), eq("AUTH_LOGIN_BLOCKED"),
            eq("USER"), eq(user.getId().toString()), anyString(), eq("127.0.0.1")
        );
    }
}
