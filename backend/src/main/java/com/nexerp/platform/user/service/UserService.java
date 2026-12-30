package com.nexerp.platform.user.service;

import com.nexerp.common.exception.BadRequestException;
import com.nexerp.common.exception.ConflictException;
import com.nexerp.common.exception.ForbiddenException;
import com.nexerp.common.exception.ResourceNotFoundException;
import com.nexerp.platform.access.service.DefaultRoleType;
import com.nexerp.platform.access.entity.Role;
import com.nexerp.platform.access.entity.UserRole;
import com.nexerp.platform.access.repository.RoleRepository;
import com.nexerp.platform.access.repository.UserRoleRepository;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.auth.service.RefreshTokenService;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import com.nexerp.platform.user.dto.AssignUserRolesRequest;
import com.nexerp.platform.user.dto.CreateUserRequest;
import com.nexerp.platform.user.dto.UpdateUserRequest;
import com.nexerp.platform.user.dto.UserResponse;
import com.nexerp.platform.user.entity.User;
import com.nexerp.platform.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final TenantRepository tenantRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private RefreshTokenService refreshTokenService;

    @Autowired(required = false)
    public void setRefreshTokenService(RefreshTokenService refreshTokenService) {
        this.refreshTokenService = refreshTokenService;
    }

    public UserService(
        UserRepository userRepository,
        TenantRepository tenantRepository,
        RoleRepository roleRepository,
        UserRoleRepository userRoleRepository,
        PasswordEncoder passwordEncoder,
        AuditService auditService
    ) {
        this.userRepository = userRepository;
        this.tenantRepository = tenantRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> listUsers(UUID tenantId) {
        return userRepository.findAllByTenant_IdOrderByCreatedAtAsc(tenantId).stream()
            .map(user -> UserResponse.from(
                user,
                userRoleRepository.findRoleNamesByTenantIdAndUserId(tenantId, user.getId())
            ))
            .toList();
    }

    @Transactional(readOnly = true)
    public UserResponse getUser(UUID tenantId, UUID userId) {
        User user = requireUser(tenantId, userId);
        List<String> roles = userRoleRepository.findRoleNamesByTenantIdAndUserId(tenantId, userId);
        return UserResponse.from(user, roles);
    }

    @Transactional
    public UserResponse createUser(
        UUID tenantId,
        UUID actorUserId,
        CreateUserRequest request,
        String ipAddress
    ) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByTenant_IdAndEmailIgnoreCase(tenantId, normalizedEmail)) {
            throw new ConflictException(
                "A user with email '" + normalizedEmail + "' already exists in this organization"
            );
        }

        Tenant tenant = tenantRepository.findById(tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));

        List<Role> requestedRoles = (request.roleIds() != null && !request.roleIds().isEmpty())
            ? requireTenantRoles(tenantId, request.roleIds())
            : List.of();
        if (hasOwnerRole(requestedRoles) && !isActorOwner(tenantId, actorUserId)) {
            throw new ForbiddenException("Only an OWNER can assign the OWNER role");
        }

        User user = userRepository.save(
            new User(
                tenant,
                request.firstName().trim(),
                request.lastName() == null ? null : request.lastName().trim(),
                normalizedEmail,
                passwordEncoder.encode(request.password())
            )
        );

        if (!requestedRoles.isEmpty()) {
            List<UserRole> assignments = requestedRoles.stream()
                .map(role -> new UserRole(user, role))
                .toList();
            userRoleRepository.saveAll(assignments);
        }

        List<String> roleNames = userRoleRepository.findRoleNamesByTenantIdAndUserId(
            tenantId,
            user.getId()
        );

        auditService.record(
            tenant,
            actorUserId,
            "USER_CREATED",
            "USER",
            user.getId().toString(),
            "Created user " + user.getEmail() + " with roles " + roleNames,
            ipAddress
        );

        return UserResponse.from(user, roleNames);
    }

    @Transactional
    public UserResponse updateUser(
        UUID tenantId,
        UUID actorUserId,
        UUID userId,
        UpdateUserRequest request,
        String ipAddress
    ) {
        User user = requireUser(tenantId, userId);
        List<String> targetRoles = userRoleRepository.findRoleNamesByTenantIdAndUserId(tenantId, userId);
        boolean targetIsOwner = targetRoles.stream()
            .anyMatch(r -> DefaultRoleType.OWNER.getRoleName().equalsIgnoreCase(r));
        if (targetIsOwner && !isActorOwner(tenantId, actorUserId)) {
            throw new ForbiddenException("Only an OWNER can modify an OWNER account");
        }

        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);

        if (userRepository.existsByTenant_IdAndEmailIgnoreCaseAndIdNot(
            tenantId, normalizedEmail, userId
        )) {
            throw new ConflictException(
                "A user with email '" + normalizedEmail + "' already exists in this organization"
            );
        }

        if (request.status() == User.Status.INACTIVE && userId.equals(actorUserId)) {
            throw new BadRequestException("You cannot deactivate your own account");
        }
        if (targetIsOwner && (request.status() == User.Status.INACTIVE || request.status() == User.Status.LOCKED)) {
            tenantRepository.findForUpdateById(tenantId);
            if (countActiveOwners(tenantId) <= 1) {
                throw new ConflictException("Cannot deactivate or lock the last active OWNER of the organization");
            }
        }

        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName() == null ? null : request.lastName().trim());
        user.setEmail(normalizedEmail);
        if (request.status() != null) {
            user.setStatus(request.status());
            if (request.status() == User.Status.LOCKED && user.getLockedAt() == null) {
                user.setLockedAt(OffsetDateTime.now());
            } else if (request.status() == User.Status.ACTIVE) {
                user.setFailedLoginAttempts(0);
                user.setLockedAt(null);
            }
        }
        user = userRepository.save(user);

        if ((request.status() == User.Status.INACTIVE || request.status() == User.Status.LOCKED)
            && refreshTokenService != null) {
            refreshTokenService.revokeAllForUser(tenantId, userId);
        }

        List<String> roles = userRoleRepository.findRoleNamesByTenantIdAndUserId(tenantId, userId);

        auditService.record(
            user.getTenant(),
            actorUserId,
            "USER_UPDATED",
            "USER",
            user.getId().toString(),
            "Updated user " + user.getEmail() + " (status=" + user.getStatus() + ")",
            ipAddress
        );

        return UserResponse.from(user, roles);
    }

    @Transactional
    public UserResponse deactivateUser(
        UUID tenantId,
        UUID actorUserId,
        UUID userId,
        String ipAddress
    ) {
        if (userId.equals(actorUserId)) {
            throw new BadRequestException("You cannot deactivate your own account");
        }

        User user = requireUser(tenantId, userId);
        List<String> targetRoles = userRoleRepository.findRoleNamesByTenantIdAndUserId(tenantId, userId);
        boolean targetIsOwner = targetRoles.stream()
            .anyMatch(r -> DefaultRoleType.OWNER.getRoleName().equalsIgnoreCase(r));
        if (targetIsOwner && !isActorOwner(tenantId, actorUserId)) {
            throw new ForbiddenException("Only an OWNER can deactivate an OWNER account");
        }
        if (targetIsOwner) {
            tenantRepository.findForUpdateById(tenantId);
            if (countActiveOwners(tenantId) <= 1) {
                throw new ConflictException("Cannot deactivate the last active OWNER of the organization");
            }
        }
        user.setStatus(User.Status.INACTIVE);
        user = userRepository.save(user);
        if (refreshTokenService != null) {
            refreshTokenService.revokeAllForUser(tenantId, userId);
        }

        List<String> roles = userRoleRepository.findRoleNamesByTenantIdAndUserId(tenantId, userId);

        auditService.record(
            user.getTenant(),
            actorUserId,
            "USER_DEACTIVATED",
            "USER",
            user.getId().toString(),
            "Deactivated user " + user.getEmail(),
            ipAddress
        );

        return UserResponse.from(user, roles);
    }

    @Transactional
    public UserResponse assignRoles(
        UUID tenantId,
        UUID actorUserId,
        UUID userId,
        AssignUserRolesRequest request,
        String ipAddress
    ) {
        if (userId.equals(actorUserId)) {
            throw new ForbiddenException("You cannot modify your own roles");
        }
        User user = requireUser(tenantId, userId);
        List<String> existingRoles = userRoleRepository.findRoleNamesByTenantIdAndUserId(tenantId, userId);
        boolean targetIsOwner = existingRoles.stream()
            .anyMatch(r -> DefaultRoleType.OWNER.getRoleName().equalsIgnoreCase(r));
        List<Role> roles = request.roleIds().isEmpty()
            ? List.of()
            : requireTenantRoles(tenantId, request.roleIds());
        boolean assigningOwner = hasOwnerRole(roles);

        if ((assigningOwner || targetIsOwner) && !isActorOwner(tenantId, actorUserId)) {
            throw new ForbiddenException("Only an OWNER can assign or remove the OWNER role");
        }
        if (targetIsOwner && !assigningOwner) {
            tenantRepository.findForUpdateById(tenantId);
            if (countActiveOwners(tenantId) <= 1) {
                throw new ConflictException("Cannot remove the OWNER role from the last active OWNER");
            }
        }

        userRoleRepository.deleteAllById_TenantIdAndId_UserId(tenantId, userId);
        if (!roles.isEmpty()) {
            List<UserRole> assignments = roles.stream()
                .map(role -> new UserRole(user, role))
                .toList();
            userRoleRepository.saveAll(assignments);
        }

        List<String> roleNames = roles.stream().map(Role::getName).sorted().toList();

        auditService.record(
            user.getTenant(),
            actorUserId,
            "USER_ROLES_UPDATED",
            "USER",
            user.getId().toString(),
            "Updated roles for " + user.getEmail() + " to " + roleNames,
            ipAddress
        );

        return UserResponse.from(user, roleNames);
    }

    private boolean isActorOwner(UUID tenantId, UUID actorUserId) {
        return userRoleRepository.findRoleNamesByTenantIdAndUserId(tenantId, actorUserId).stream()
            .anyMatch(r -> DefaultRoleType.OWNER.getRoleName().equalsIgnoreCase(r));
    }

    private static boolean hasOwnerRole(List<Role> roles) {
        return roles.stream().anyMatch(r -> DefaultRoleType.OWNER.getRoleName().equalsIgnoreCase(r.getName()));
    }

    private long countActiveOwners(UUID tenantId) {
        return userRepository.findAllByTenant_IdOrderByCreatedAtAsc(tenantId).stream()
            .filter(u -> u.getStatus() == User.Status.ACTIVE)
            .filter(u -> userRoleRepository.findRoleNamesByTenantIdAndUserId(tenantId, u.getId()).stream()
                .anyMatch(r -> DefaultRoleType.OWNER.getRoleName().equalsIgnoreCase(r)))
            .count();
    }

    private User requireUser(UUID tenantId, UUID userId) {
        return userRepository.findByTenant_IdAndId(tenantId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private List<Role> requireTenantRoles(UUID tenantId, List<UUID> roleIds) {
        List<UUID> distinctIds = roleIds.stream().distinct().toList();
        List<Role> roles = roleRepository.findAllByTenant_IdAndIdIn(tenantId, distinctIds);
        if (roles.size() != distinctIds.size()) {
            throw new BadRequestException(
                "One or more roles were not found in this organization"
            );
        }
        return roles;
    }
}
