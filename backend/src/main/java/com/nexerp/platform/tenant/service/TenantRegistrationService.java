package com.nexerp.platform.tenant.service;

import com.nexerp.common.exception.ConflictException;
import com.nexerp.platform.access.entity.Role;
import com.nexerp.platform.access.entity.UserRole;
import com.nexerp.platform.access.repository.UserRoleRepository;
import com.nexerp.platform.access.service.DefaultRoleProvisioningService;
import com.nexerp.platform.access.service.DefaultRoleType;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.auth.dto.AuthResponse;
import com.nexerp.platform.billing.entity.TenantSubscription;
import com.nexerp.platform.billing.repository.TenantSubscriptionRepository;
import com.nexerp.platform.module.service.ModuleSubscriptionService;
import com.nexerp.platform.security.AuthenticatedUser;
import org.springframework.beans.factory.annotation.Autowired;
import com.nexerp.platform.security.JwtService;
import com.nexerp.platform.tenant.dto.TenantRegistrationRequest;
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
import java.util.Map;

@Service
public class TenantRegistrationService {

    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final DefaultRoleProvisioningService defaultRoleProvisioningService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;
    private final ModuleSubscriptionService moduleSubscriptionService;
    private final TenantSubscriptionRepository tenantSubscriptionRepository;

    @Autowired
    public TenantRegistrationService(
        TenantRepository tenantRepository,
        UserRepository userRepository,
        UserRoleRepository userRoleRepository,
        DefaultRoleProvisioningService defaultRoleProvisioningService,
        PasswordEncoder passwordEncoder,
        JwtService jwtService,
        AuditService auditService,
        ModuleSubscriptionService moduleSubscriptionService,
        TenantSubscriptionRepository tenantSubscriptionRepository
    ) {
        this.tenantRepository = tenantRepository;
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.defaultRoleProvisioningService = defaultRoleProvisioningService;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditService = auditService;
        this.moduleSubscriptionService = moduleSubscriptionService;
        this.tenantSubscriptionRepository = tenantSubscriptionRepository;
    }

    public TenantRegistrationService(
        TenantRepository tenantRepository,
        UserRepository userRepository,
        UserRoleRepository userRoleRepository,
        DefaultRoleProvisioningService defaultRoleProvisioningService,
        PasswordEncoder passwordEncoder,
        JwtService jwtService,
        AuditService auditService
    ) {
        this(tenantRepository, userRepository, userRoleRepository, defaultRoleProvisioningService,
            passwordEncoder, jwtService, auditService, null, null);
    }

    @Transactional
    public AuthResponse register(TenantRegistrationRequest request, String ipAddress) {
        String normalizedSlug = request.organizationSlug().trim().toLowerCase(Locale.ROOT);
        String normalizedEmail = request.ownerEmail().trim().toLowerCase(Locale.ROOT);

        if (tenantRepository.existsBySlug(normalizedSlug)) {
            throw new ConflictException(
                "Organization slug '" + normalizedSlug + "' is already taken"
            );
        }

        // 1. Create tenant organization
        Tenant newTenant = new Tenant(request.organizationName().trim(), normalizedSlug);
        if (request.currency() != null && !request.currency().isBlank()) {
            newTenant.setCurrency(request.currency().trim().toUpperCase(Locale.ROOT));
        }
        Tenant tenant = tenantRepository.save(newTenant);

        // 2. Provision default system roles (OWNER, ADMIN, MANAGER, EMPLOYEE)
        Map<DefaultRoleType, Role> defaultRoles =
            defaultRoleProvisioningService.provisionDefaultRoles(tenant);
        Role ownerRole = defaultRoles.get(DefaultRoleType.OWNER);

        // 2b. Provision selected ERP modules (fail-closed to PLATFORM if omitted)
        List<String> activeModules = moduleSubscriptionService != null
            ? moduleSubscriptionService.provisionModules(tenant, request.selectedModules())
            : List.of("PLATFORM");

        // 2c. Immediately create a 14-day TRIALING subscription record (closes FIN-01 permanent free-access bypass)
        if (tenantSubscriptionRepository != null) {
            java.math.BigDecimal monthlyTotal = moduleSubscriptionService != null
                ? moduleSubscriptionService.getSubscriptionSummary(tenant.getId()).estimatedMonthlyTotal()
                : java.math.BigDecimal.ZERO;
            tenantSubscriptionRepository.save(new TenantSubscription(
                tenant,
                tenant.getCurrency(),
                monthlyTotal,
                java.time.OffsetDateTime.now().plusDays(14)
            ));
        }

        // 3. Create initial OWNER user with BCrypt password hash
        String passwordHash = passwordEncoder.encode(request.ownerPassword());
        User owner = userRepository.save(
            new User(
                tenant,
                request.ownerFirstName().trim(),
                request.ownerLastName() == null ? null : request.ownerLastName().trim(),
                normalizedEmail,
                passwordHash
            )
        );

        // 4. Assign OWNER role
        userRoleRepository.save(new UserRole(owner, ownerRole));

        // 5. Audit log
        auditService.record(
            tenant,
            owner.getId(),
            "TENANT_REGISTERED",
            "TENANT",
            tenant.getId().toString(),
            "Registered organization '" + tenant.getSlug() + "' with owner " + owner.getEmail(),
            ipAddress
        );

        // 6. Issue JWT for immediate sign-in
        List<String> roles = userRoleRepository.findRoleNamesByTenantIdAndUserId(
            tenant.getId(),
            owner.getId()
        );
        List<String> permissions = userRoleRepository.findPermissionCodesByTenantIdAndUserId(
            tenant.getId(),
            owner.getId()
        );

        AuthenticatedUser principal = new AuthenticatedUser(
            owner.getId(),
            tenant.getId(),
            tenant.getSlug(),
            owner.getEmail(),
            roles,
            permissions,
            activeModules
        );
        String accessToken = jwtService.generateToken(principal);

        return new AuthResponse(
            accessToken,
            "Bearer",
            jwtService.getExpirationSeconds(),
            new AuthResponse.UserSummary(
                owner.getId(),
                owner.getFirstName(),
                owner.getLastName(),
                owner.getEmail()
            ),
            TenantResponse.from(tenant),
            roles,
            permissions
        );
    }
}
