package com.nexerp.platform.security;

import com.nexerp.platform.automation.entity.ApiKey;
import com.nexerp.platform.automation.repository.ApiKeyRepository;
import com.nexerp.platform.billing.repository.TenantSubscriptionRepository;
import com.nexerp.platform.module.repository.TenantModuleRepository;
import com.nexerp.platform.tenant.entity.Tenant;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Authenticates requests carrying X-API-Key: nxk_...
 * Validates SHA-256 key hash, active flag, tenant status, and live subscription entitlements.
 */
@Component
public class ApiKeyAuthenticationFilter extends OncePerRequestFilter {

    private static final String API_KEY_HEADER = "X-API-Key";

    private final ApiKeyRepository apiKeyRepository;
    private final TenantModuleRepository tenantModuleRepository;
    private final TenantSubscriptionRepository tenantSubscriptionRepository;

    public ApiKeyAuthenticationFilter(
        ApiKeyRepository apiKeyRepository,
        TenantModuleRepository tenantModuleRepository,
        TenantSubscriptionRepository tenantSubscriptionRepository
    ) {
        this.apiKeyRepository = apiKeyRepository;
        this.tenantModuleRepository = tenantModuleRepository;
        this.tenantSubscriptionRepository = tenantSubscriptionRepository;
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        try {
            if (SecurityContextHolder.getContext().getAuthentication() == null) {
                String rawKey = request.getHeader(API_KEY_HEADER);
                if (rawKey != null && rawKey.startsWith("nxk_")) {
                    authenticateApiKey(rawKey.trim(), request);
                }
            }
            filterChain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }

    private void authenticateApiKey(String rawKey, HttpServletRequest request) {
        String hash = sha256Hex(rawKey);
        Optional<ApiKey> keyOpt = apiKeyRepository.findActiveByKeyHashWithTenant(hash);
        if (keyOpt.isEmpty()) {
            return;
        }
        ApiKey apiKey = keyOpt.get();
        Tenant tenant = apiKey.getTenant();
        if (tenant.getStatus() != Tenant.Status.ACTIVE) {
            return;
        }

        boolean entitled = tenantSubscriptionRepository.findByTenant_Id(tenant.getId())
            .map(sub -> sub.isEntitled(OffsetDateTime.now()))
            .orElse(true);
        List<String> activeModules = entitled
            ? tenantModuleRepository.findActiveModuleCodes(tenant.getId())
            : List.of("PLATFORM");

        List<String> permissions = permissionsForScope(apiKey.getScope());
        List<String> roles = "ADMIN".equalsIgnoreCase(apiKey.getScope()) ? List.of("ADMIN") : List.of("API_CLIENT");

        AuthenticatedUser principal = new AuthenticatedUser(
            UUID.nameUUIDFromBytes(("apikey:" + apiKey.getId()).getBytes(StandardCharsets.UTF_8)),
            tenant.getId(),
            tenant.getSlug(),
            "apikey:" + apiKey.getKeyPrefix(),
            roles,
            permissions,
            activeModules,
            tenant.getCurrency()
        );

        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
            principal, null, principal.getAuthorities()
        );
        auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(auth);
        TenantContext.setTenantId(tenant.getId());

        apiKey.setLastUsedAt(OffsetDateTime.now());
        apiKeyRepository.save(apiKey);
    }

    private static List<String> permissionsForScope(String scope) {
        if ("READ".equalsIgnoreCase(scope)) {
            return List.of("inventory.view", "warehouses.view", "sales.view", "invoices.view", "accounting.view", "crm.view", "hr.view");
        }
        if ("READ_WRITE".equalsIgnoreCase(scope)) {
            return List.of(
                "inventory.view", "inventory.create", "inventory.update",
                "warehouses.view",
                "sales.view", "sales.create", "sales.update",
                "invoices.view", "invoices.create",
                "accounting.view", "accounting.create",
                "crm.view", "crm.manage",
                "hr.view", "hr.manage"
            );
        }
        return List.of(
            "users.view", "roles.view", "audit.view",
            "inventory.view", "inventory.create", "inventory.update",
            "warehouses.view", "warehouses.create", "warehouses.update",
            "sales.view", "sales.create", "sales.update", "sales.approve",
            "invoices.view", "invoices.create",
            "accounting.view", "accounting.create", "accounting.post",
            "crm.view", "crm.manage",
            "hr.view", "hr.manage",
            "automation.view", "automation.manage"
        );
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
