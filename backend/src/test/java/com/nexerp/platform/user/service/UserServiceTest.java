package com.nexerp.platform.user.service;

import com.nexerp.common.exception.BadRequestException;
import com.nexerp.common.exception.ConflictException;
import com.nexerp.platform.access.repository.RoleRepository;
import com.nexerp.platform.access.repository.UserRoleRepository;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import com.nexerp.platform.user.dto.CreateUserRequest;
import com.nexerp.platform.user.dto.UserResponse;
import com.nexerp.platform.user.entity.User;
import com.nexerp.platform.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private TenantRepository tenantRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private UserRoleRepository userRoleRepository;
    @Mock
    private AuditService auditService;

    private UserService userService;
    private Tenant tenant;
    private UUID actorId;

    @BeforeEach
    void setUp() {
        userService = new UserService(
            userRepository, tenantRepository, roleRepository,
            userRoleRepository, new BCryptPasswordEncoder(), auditService
        );
        tenant = new Tenant("Acme Corp", "acme-corp");
        ReflectionTestUtils.setField(tenant, "id", UUID.randomUUID());
        actorId = UUID.randomUUID();
    }

    @Test
    void shouldCreateUserAndAudit() {
        var req = new CreateUserRequest("Neha", "Verma", "neha@acme.local", "Password123!", List.of());
        when(userRepository.existsByTenant_IdAndEmailIgnoreCase(tenant.getId(), "neha@acme.local"))
            .thenReturn(false);
        when(tenantRepository.findById(tenant.getId())).thenReturn(Optional.of(tenant));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            ReflectionTestUtils.setField(u, "id", UUID.randomUUID());
            return u;
        });
        when(userRoleRepository.findRoleNamesByTenantIdAndUserId(eq(tenant.getId()), any()))
            .thenReturn(List.of());

        UserResponse res = userService.createUser(tenant.getId(), actorId, req, "127.0.0.1");

        assertEquals("neha@acme.local", res.email());
        assertEquals(User.Status.ACTIVE, res.status());
        verify(auditService).record(
            eq(tenant), eq(actorId), eq("USER_CREATED"),
            eq("USER"), anyString(), anyString(), eq("127.0.0.1")
        );
    }

    @Test
    void shouldRejectDuplicateEmailInSameTenant() {
        var req = new CreateUserRequest("Neha", "Verma", "neha@acme.local", "Password123!", List.of());
        when(userRepository.existsByTenant_IdAndEmailIgnoreCase(tenant.getId(), "neha@acme.local"))
            .thenReturn(true);

        assertThrows(ConflictException.class, () ->
            userService.createUser(tenant.getId(), actorId, req, "127.0.0.1")
        );
    }

    @Test
    void shouldPreventSelfDeactivation() {
        assertThrows(BadRequestException.class, () ->
            userService.deactivateUser(tenant.getId(), actorId, actorId, "127.0.0.1")
        );
    }

    @Test
    void shouldRejectCrossTenantRoleAssignment() {
        UUID foreignRoleId = UUID.randomUUID();
        var req = new CreateUserRequest("Neha", "Verma", "neha@acme.local", "Password123!", List.of(foreignRoleId));
        when(userRepository.existsByTenant_IdAndEmailIgnoreCase(tenant.getId(), "neha@acme.local"))
            .thenReturn(false);
        when(tenantRepository.findById(tenant.getId())).thenReturn(Optional.of(tenant));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            ReflectionTestUtils.setField(u, "id", UUID.randomUUID());
            return u;
        });
        when(roleRepository.findAllByTenant_IdAndIdIn(tenant.getId(), List.of(foreignRoleId)))
            .thenReturn(List.of());

        assertThrows(BadRequestException.class, () ->
            userService.createUser(tenant.getId(), actorId, req, "127.0.0.1")
        );
    }
}
