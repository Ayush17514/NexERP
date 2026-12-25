package com.nexerp.platform.module.security;

import com.nexerp.common.exception.ApiErrorResponse;
import com.nexerp.platform.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

@Component
public class ModuleAccessInterceptor implements HandlerInterceptor {

    private static final Map<String, String> PREFIX_TO_MODULE = Map.of(
        "/api/v1/inventory", "INVENTORY",
        "/api/v1/warehouses", "WAREHOUSES",
        "/api/v1/procurement", "PROCUREMENT",
        "/api/v1/sales", "SALES",
        "/api/v1/invoices", "INVOICING",
        "/api/v1/accounting", "ACCOUNTING",
        "/api/v1/crm", "CRM",
        "/api/v1/hr", "HR",
        "/api/v1/audit-logs", "AUDIT"
    );

    private final ObjectMapper objectMapper;

    public ModuleAccessInterceptor(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String normalizedPath = normalizePath(request.getRequestURI());
        String requiredModule = null;
        for (Map.Entry<String, String> entry : PREFIX_TO_MODULE.entrySet()) {
            String prefix = entry.getKey();
            if (normalizedPath.equals(prefix) || normalizedPath.startsWith(prefix + "/")) {
                requiredModule = entry.getValue();
                break;
            }
        }
        if (requiredModule == null) {
            return true;
        }

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof AuthenticatedUser user)) {
            return true;
        }

        if (user.hasModule(requiredModule)) {
            return true;
        }

        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        ApiErrorResponse body = ApiErrorResponse.of(
            HttpStatus.FORBIDDEN.value(),
            HttpStatus.FORBIDDEN.getReasonPhrase(),
            "Module '" + requiredModule + "' is not enabled or your subscription is inactive. Activate it in Modules & Billing.",
            normalizedPath
        );
        response.getWriter().write(objectMapper.writeValueAsString(body));
        return false;
    }

    /**
     * Canonicalizes request URI to block double-slash (//api/v1/crm),
     * matrix-parameter (/api/v1/crm;v=1/leads), and case-variation bypasses.
     */
    static String normalizePath(String rawUri) {
        if (rawUri == null || rawUri.isBlank()) {
            return "/";
        }
        String collapsed = rawUri.replaceAll("/{2,}", "/");
        String[] segments = collapsed.split("/");
        StringBuilder sb = new StringBuilder();
        for (String seg : segments) {
            if (seg.isEmpty()) continue;
            int semi = seg.indexOf(';');
            String clean = semi >= 0 ? seg.substring(0, semi) : seg;
            if (!clean.isEmpty()) {
                sb.append('/').append(clean.toLowerCase(java.util.Locale.ROOT));
            }
        }
        return sb.length() == 0 ? "/" : sb.toString();
    }
}
