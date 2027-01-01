package com.nexerp.platform.security;

import com.nexerp.common.exception.ApiErrorResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lightweight sliding-window rate limiter protecting public auth and signup endpoints
 * against brute-force attacks and credential stuffing.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class RateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_SECONDS = 60;
    private static final int MAX_BUCKETS = 10_000;
    private static final Map<String, Integer> ENDPOINT_LIMITS = Map.ofEntries(
        Map.entry("POST:/api/v1/auth/login", 10),
        Map.entry("POST:/api/v1/auth/refresh", 20),
        Map.entry("POST:/api/v1/auth/forgot-password", 5),
        Map.entry("POST:/api/v1/auth/reset-password", 10),
        Map.entry("POST:/api/v1/auth/verify-email", 10),
        Map.entry("POST:/api/v1/auth/verify-email-otp", 5),
        Map.entry("POST:/api/v1/auth/request-email-verification", 5),
        Map.entry("POST:/api/v1/tenants/register", 5),
        Map.entry("POST:/api/v1/tenants/email-otp/send", 5),
        Map.entry("POST:/api/v1/tenants/email-otp/verify", 5),
        Map.entry("GET:/api/v1/tenants/check-slug", 30)
    );

    private final ObjectMapper objectMapper;
    private final Map<String, Deque<Long>> requestWindows = new ConcurrentHashMap<>();

    public RateLimitFilter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        String normalizedPath = normalizePath(request.getRequestURI());
        String endpointKey = request.getMethod() + ":" + normalizedPath;
        Integer limit = ENDPOINT_LIMITS.get(endpointKey);

        if (limit != null) {
            String clientIp = resolveClientIp(request);
            String bucketKey = endpointKey + ":" + clientIp;
            if (!tryAcquire(bucketKey, limit)) {
                response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                response.setHeader("Retry-After", String.valueOf(WINDOW_SECONDS));
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                ApiErrorResponse body = ApiErrorResponse.of(
                    HttpStatus.TOO_MANY_REQUESTS.value(),
                    HttpStatus.TOO_MANY_REQUESTS.getReasonPhrase(),
                    "Too many requests. Please wait a minute and try again.",
                    request.getRequestURI()
                );
                response.getWriter().write(objectMapper.writeValueAsString(body));
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    boolean tryAcquire(String bucketKey, int maxRequests) {
        long now = Instant.now().getEpochSecond();
        long cutoff = now - WINDOW_SECONDS;
        if (requestWindows.size() >= MAX_BUCKETS) {
            requestWindows.entrySet().removeIf(entry -> {
                Deque<Long> q = entry.getValue();
                synchronized (q) {
                    while (!q.isEmpty() && q.peekFirst() <= cutoff) {
                        q.pollFirst();
                    }
                    return q.isEmpty();
                }
            });
            if (requestWindows.size() >= MAX_BUCKETS) {
                return false;
            }
        }
        Deque<Long> timestamps = requestWindows.computeIfAbsent(bucketKey, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst() <= cutoff) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxRequests) {
                return false;
            }
            timestamps.addLast(now);
            return true;
        }
    }

    private static String normalizePath(String uri) {
        if (uri == null || uri.isEmpty()) {
            return "/";
        }
        String decoded;
        try {
            decoded = java.net.URLDecoder.decode(uri, java.nio.charset.StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ex) {
            decoded = uri;
        }
        String cleaned = decoded.replaceAll(";[^/]*", "").replaceAll("/+", "/").toLowerCase(java.util.Locale.ROOT);
        if (cleaned.length() > 1 && cleaned.endsWith("/")) {
            cleaned = cleaned.substring(0, cleaned.length() - 1);
        }
        return cleaned;
    }

    public static String resolveClientIp(HttpServletRequest request) {
        String ip = request.getRemoteAddr();
        if (ip == null || ip.isBlank()) {
            return "unknown";
        }
        String trimmed = ip.trim();
        return trimmed.length() > 64 ? trimmed.substring(0, 64) : trimmed;
    }
}
