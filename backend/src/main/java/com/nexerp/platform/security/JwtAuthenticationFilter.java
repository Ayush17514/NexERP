package com.nexerp.platform.security;

import com.nexerp.common.exception.UnauthorizedException;
import com.nexerp.platform.access.repository.UserRoleRepository;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.user.entity.User;
import com.nexerp.platform.user.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;

    public JwtAuthenticationFilter(
        JwtService jwtService,
        UserRepository userRepository,
        UserRoleRepository userRoleRepository
    ) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        try {
            String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
            if (authHeader != null && authHeader.startsWith(BEARER_PREFIX)) {
                String token = authHeader.substring(BEARER_PREFIX.length()).trim();
                authenticateToken(token, request);
            }
            filterChain.doFilter(request, response);
        } catch (UnauthorizedException ex) {
            SecurityContextHolder.clearContext();
            TenantContext.clear();
            filterChain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }

    private void authenticateToken(String token, HttpServletRequest request) {
        JwtService.JwtClaims claims = jwtService.parseAndValidate(token);

        Optional<User> userOpt = userRepository.findByTenantIdAndIdWithTenant(
            claims.tenantId(),
            claims.userId()
        );
        if (userOpt.isEmpty()) {
            return;
        }

        User user = userOpt.get();
        if (user.getStatus() != User.Status.ACTIVE) {
            return;
        }

        Tenant tenant = user.getTenant();
        if (tenant.getStatus() != Tenant.Status.ACTIVE) {
            return;
        }

        // Load live roles and permissions so revocations and role updates apply immediately
        List<String> roles = userRoleRepository.findRoleNamesByTenantIdAndUserId(
            claims.tenantId(),
            claims.userId()
        );
        List<String> permissions = userRoleRepository.findPermissionCodesByTenantIdAndUserId(
            claims.tenantId(),
            claims.userId()
        );

        AuthenticatedUser principal = new AuthenticatedUser(
            user.getId(),
            tenant.getId(),
            tenant.getSlug(),
            user.getEmail(),
            roles,
            permissions
        );

        UsernamePasswordAuthenticationToken authentication =
            new UsernamePasswordAuthenticationToken(
                principal,
                null,
                principal.getAuthorities()
            );
        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

        SecurityContextHolder.getContext().setAuthentication(authentication);
        TenantContext.setTenantId(tenant.getId());
    }
}
