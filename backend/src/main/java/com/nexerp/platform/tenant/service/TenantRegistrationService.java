package com.nexerp.platform.tenant.service;

import com.nexerp.common.exception.BadRequestException;
import com.nexerp.common.exception.ConflictException;
import com.nexerp.platform.access.entity.Role;
import com.nexerp.platform.access.entity.UserRole;
import com.nexerp.platform.access.repository.UserRoleRepository;
import com.nexerp.platform.access.service.DefaultRoleProvisioningService;
import com.nexerp.platform.access.service.DefaultRoleType;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.auth.dto.AuthResponse;
import com.nexerp.platform.auth.service.AuthActionTokenService;
import com.nexerp.platform.auth.service.PreRegistrationOtpService;
import com.nexerp.platform.billing.entity.TenantSubscription;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.nexerp.platform.billing.entity.TrialConsumption;
import com.nexerp.platform.billing.repository.TenantSubscriptionRepository;
import com.nexerp.platform.billing.repository.TrialConsumptionRepository;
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

    private static final Logger log = LoggerFactory.getLogger(TenantRegistrationService.class);

    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final DefaultRoleProvisioningService defaultRoleProvisioningService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;
    private final ModuleSubscriptionService moduleSubscriptionService;
    private final TenantSubscriptionRepository tenantSubscriptionRepository;
    private TrialConsumptionRepository trialConsumptionRepository;
    private AuthActionTokenService authActionTokenService;
    private PreRegistrationOtpService preRegistrationOtpService;

    @Autowired(required = false)
    public void setTrialConsumptionRepository(TrialConsumptionRepository trialConsumptionRepository) {
        this.trialConsumptionRepository = trialConsumptionRepository;
    }

    @Autowired(required = false)
    public void setAuthActionTokenService(AuthActionTokenService authActionTokenService) {
        this.authActionTokenService = authActionTokenService;
    }

    @Autowired(required = false)
    public void setPreRegistrationOtpService(PreRegistrationOtpService preRegistrationOtpService) {
        this.preRegistrationOtpService = preRegistrationOtpService;
    }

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

        if (Boolean.FALSE.equals(request.consentAccepted())) {
            throw new BadRequestException("You must accept the Terms of Service, Privacy Policy, and Refund Policy to register");
        }

        // Enforce pre-registration email ownership proof BEFORE creating any tenant, user, trial, or billing row
        boolean emailVerifiedAtSignup = false;
        if (preRegistrationOtpService != null) {
            preRegistrationOtpService.assertValidProof(normalizedEmail, request.emailVerificationProof());
            emailVerifiedAtSignup = true;
        }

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

        // 2c. Create subscription record:
        // - PAID flow -> PAST_DUE (unpaid, ZERO paid-module access until Razorpay verifies)
        // - TRIAL flow -> 14-day TRIALING if email hasn't consumed a trial before; otherwise PAST_DUE (no email oracle!)
        boolean isPaidSignup = "PAID".equalsIgnoreCase(request.planMode());
        boolean trialAlreadyUsed = false;
        if (!isPaidSignup && trialConsumptionRepository != null) {
            String emailHash = TrialConsumption.hashCanonicalEmail(normalizedEmail);
            if (trialConsumptionRepository.existsById(emailHash)) {
                trialAlreadyUsed = true;
            } else {
                trialConsumptionRepository.saveAndFlush(new TrialConsumption(emailHash));
            }
        }
        boolean requirePaymentNow = isPaidSignup || trialAlreadyUsed;
        if (tenantSubscriptionRepository != null) {
            java.math.BigDecimal monthlyTotal = moduleSubscriptionService != null
                ? moduleSubscriptionService.getSubscriptionSummary(tenant.getId()).estimatedMonthlyTotal()
                : java.math.BigDecimal.ZERO;
            TenantSubscription sub = new TenantSubscription(
                tenant,
                tenant.getCurrency(),
                monthlyTotal,
                requirePaymentNow ? null : java.time.OffsetDateTime.now().plusDays(14)
            );
            if (requirePaymentNow && monthlyTotal.compareTo(java.math.BigDecimal.ZERO) > 0) {
                sub.setStatus(TenantSubscription.Status.PAST_DUE);
                sub.setCurrentPeriodEnd(null);
            }
            tenantSubscriptionRepository.save(sub);
        }

        // For unpaid signups with paid modules (PAID flow or repeat trial), omit paid modules from initial JWT
        List<String> jwtModules = (requirePaymentNow && activeModules.size() > 1)
            ? List.of("PLATFORM")
            : activeModules;

        // 3. Create initial OWNER user with BCrypt password hash
        String passwordHash = passwordEncoder.encode(request.ownerPassword());
        User ownerEntity = new User(
            tenant,
            request.ownerFirstName().trim(),
            request.ownerLastName() == null ? null : request.ownerLastName().trim(),
            normalizedEmail,
            passwordHash
        );
        if (emailVerifiedAtSignup) {
            ownerEntity.setEmailVerified(true);
        }
        User owner = userRepository.save(ownerEntity);

        // 4. Assign OWNER role
        userRoleRepository.save(new UserRole(owner, ownerRole));

        // 5. Audit log (persists optional onboarding metadata & policy consent evidence — HIGH-12/HIGH-13)
        StringBuilder details = new StringBuilder("Registered organization '")
            .append(tenant.getSlug())
            .append("' with owner ")
            .append(owner.getEmail());
        if (request.industry() != null && !request.industry().isBlank()) {
            details.append(" | industry=").append(request.industry().trim());
        }
        if (request.gstin() != null && !request.gstin().isBlank()) {
            details.append(" | gstin=").append(request.gstin().trim().toUpperCase(Locale.ROOT));
        }
        if (request.city() != null && !request.city().isBlank()) {
            details.append(" | city=").append(request.city().trim());
        }
        if (Boolean.TRUE.equals(request.consentAccepted())) {
            details.append(" | consentAccepted=true | policyVersion=")
                .append(request.policyVersion() == null || request.policyVersion().isBlank() ? "2026-12-27" : request.policyVersion().trim());
        }
        auditService.record(
            tenant,
            owner.getId(),
            "TENANT_REGISTERED",
            "TENANT",
            tenant.getId().toString(),
            details.toString(),
            ipAddress
        );

        // 5b. Only dispatch post-signup OTP when pre-registration proof wasn't enforced (e.g. legacy callers/tests)
        if (!emailVerifiedAtSignup && authActionTokenService != null) {
            try {
                authActionTokenService.requestEmailVerification(tenant.getId(), owner.getId(), ipAddress);
            } catch (Exception ex) {
                log.warn("Could not send initial verification email for tenant '{}': {}", tenant.getSlug(), ex.getClass().getSimpleName());
            }
        }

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
            jwtModules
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
