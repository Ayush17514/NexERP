package com.nexerp.platform.tenant.service;

import com.nexerp.common.exception.ConflictException;
import com.nexerp.platform.access.entity.Role;
import com.nexerp.platform.access.repository.UserRoleRepository;
import com.nexerp.platform.access.service.DefaultRoleProvisioningService;
import com.nexerp.platform.access.service.DefaultRoleType;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.auth.dto.AuthResponse;
import com.nexerp.platform.security.JwtProperties;
import com.nexerp.platform.security.JwtService;
import com.nexerp.platform.tenant.dto.TenantRegistrationRequest;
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
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TenantRegistrationServiceTest {

    @Mock
    private TenantRepository tenantRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private UserRoleRepository userRoleRepository;
    @Mock
    private DefaultRoleProvisioningService defaultRoleProvisioningService;
    @Mock
    private AuditService auditService;

    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private TenantRegistrationService service;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        JwtProperties props = new JwtProperties();
        props.setSecret("registration-test-secret-key-at-least-32-bytes-long");
        props.setIssuer("nexerp");
        props.setExpirationSeconds(3600);
        jwtService = new JwtService(props, new ObjectMapper());

        service = new TenantRegistrationService(
            tenantRepository,
            userRepository,
            userRoleRepository,
            defaultRoleProvisioningService,
            passwordEncoder,
            jwtService,
            auditService
        );
    }

    @Test
    void shouldRegisterTenantProvisionRolesHashPasswordAndAudit() {
        var req = new TenantRegistrationRequest(
            "Acme Corp", "acme-corp", "Ayush", "Agrawal", "Owner@Acme.Local", "StrongPass123!"
        );

        when(tenantRepository.existsBySlug("acme-corp")).thenReturn(false);
        when(tenantRepository.save(any(Tenant.class))).thenAnswer(inv -> {
            Tenant t = inv.getArgument(0);
            ReflectionTestUtils.setField(t, "id", UUID.randomUUID());
            return t;
        });
        when(defaultRoleProvisioningService.provisionDefaultRoles(any(Tenant.class)))
            .thenAnswer(inv -> {
                Tenant t = inv.getArgument(0);
                Role ownerRole = new Role(t, "OWNER", "Owner", true);
                ReflectionTestUtils.setField(ownerRole, "id", UUID.randomUUID());
                return Map.of(DefaultRoleType.OWNER, ownerRole);
            });
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            ReflectionTestUtils.setField(u, "id", UUID.randomUUID());
            return u;
        });
        when(userRoleRepository.findRoleNamesByTenantIdAndUserId(any(), any()))
            .thenReturn(List.of("OWNER"));
        when(userRoleRepository.findPermissionCodesByTenantIdAndUserId(any(), any()))
            .thenReturn(List.of("users.view", "roles.view"));

        AuthResponse response = service.register(req, "127.0.0.1");

        assertNotNull(response.accessToken());
        assertEquals("Bearer", response.tokenType());
        assertEquals("owner@acme.local", response.user().email());
        assertEquals(List.of("OWNER"), response.roles());

        // Verify password stored is a BCrypt hash, not plaintext
        verify(userRepository).save(argThat(u ->
            !u.getPasswordHash().equals("StrongPass123!")
                && passwordEncoder.matches("StrongPass123!", u.getPasswordHash())
        ));
        verify(auditService).record(
            any(Tenant.class), any(UUID.class), eq("TENANT_REGISTERED"),
            eq("TENANT"), anyString(), anyString(), eq("127.0.0.1")
        );
    }

    @Test
    void shouldRejectDuplicateTenantSlug() {
        var req = new TenantRegistrationRequest(
            "Acme Corp", "acme-corp", "Ayush", "Agrawal", "owner@acme.local", "StrongPass123!"
        );
        when(tenantRepository.existsBySlug("acme-corp")).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.register(req, "127.0.0.1"));
        verify(tenantRepository, never()).save(any());
    }
}
