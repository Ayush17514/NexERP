package com.nexerp.platform.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public record AuthenticatedUser(
    UUID userId,
    UUID tenantId,
    String tenantSlug,
    String email,
    List<String> roles,
    List<String> permissions,
    List<String> activeModules,
    String currency
) {
    public AuthenticatedUser {
        roles = roles == null ? List.of() : List.copyOf(roles);
        permissions = permissions == null ? List.of() : List.copyOf(permissions);
        activeModules = activeModules == null ? List.of() : List.copyOf(activeModules);
        currency = (currency == null || currency.isBlank()) ? "USD" : currency.trim().toUpperCase();
    }

    public AuthenticatedUser(
        UUID userId,
        UUID tenantId,
        String tenantSlug,
        String email,
        List<String> roles,
        List<String> permissions,
        List<String> activeModules
    ) {
        this(userId, tenantId, tenantSlug, email, roles, permissions, activeModules, "USD");
    }

    public AuthenticatedUser(
        UUID userId,
        UUID tenantId,
        String tenantSlug,
        String email,
        List<String> roles,
        List<String> permissions
    ) {
        this(userId, tenantId, tenantSlug, email, roles, permissions, List.of("PLATFORM"), "USD");
    }

    public Collection<? extends GrantedAuthority> getAuthorities() {
        List<GrantedAuthority> authorities = new ArrayList<>();
        for (String role : roles) {
            authorities.add(new SimpleGrantedAuthority("ROLE_" + role.toUpperCase()));
        }
        for (String permission : permissions) {
            authorities.add(new SimpleGrantedAuthority("PERM_" + permission));
        }
        return Collections.unmodifiableList(authorities);
    }

    public boolean hasPermission(String permissionCode) {
        return permissions.contains(permissionCode);
    }

    public boolean hasRole(String roleName) {
        return roles.stream().anyMatch(r -> r.equalsIgnoreCase(roleName));
    }

    public boolean hasModule(String moduleCode) {
        if ("PLATFORM".equalsIgnoreCase(moduleCode)) {
            return true;
        }
        return activeModules.stream().anyMatch(m -> m.equalsIgnoreCase(moduleCode));
    }
}
