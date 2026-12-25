package com.nexerp.platform.security;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;

class RateLimitFilterTest {

    @Test
    void shouldAllowRequestsWithinLimitAndBlockExcess() {
        RateLimitFilter filter = new RateLimitFilter(new ObjectMapper());
        String key = "POST:/api/v1/auth/login:127.0.0.1";

        assertTrue(filter.tryAcquire(key, 3));
        assertTrue(filter.tryAcquire(key, 3));
        assertTrue(filter.tryAcquire(key, 3));
        assertFalse(filter.tryAcquire(key, 3));
    }

    @Test
    void shouldIsolateBucketsPerClientIp() {
        RateLimitFilter filter = new RateLimitFilter(new ObjectMapper());

        assertTrue(filter.tryAcquire("POST:/api/v1/auth/login:10.0.0.1", 1));
        assertFalse(filter.tryAcquire("POST:/api/v1/auth/login:10.0.0.1", 1));
        assertTrue(filter.tryAcquire("POST:/api/v1/auth/login:10.0.0.2", 1));
    }
}
