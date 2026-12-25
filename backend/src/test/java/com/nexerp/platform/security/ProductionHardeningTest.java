package com.nexerp.platform.security;

import com.nexerp.platform.automation.service.WebhookDispatcherService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.*;

class ProductionHardeningTest {

    @Test
    void ssrfGuard_blocksLocalhostPrivateAndNonHttp() {
        assertFalse(WebhookDispatcherService.isSafePublicUrl("http://localhost:8080/hook"));
        assertFalse(WebhookDispatcherService.isSafePublicUrl("http://127.0.0.1/hook"));
        assertFalse(WebhookDispatcherService.isSafePublicUrl("http://169.254.169.254/latest/meta-data"));
        assertFalse(WebhookDispatcherService.isSafePublicUrl("http://10.0.0.5/internal"));
        assertFalse(WebhookDispatcherService.isSafePublicUrl("http://192.168.1.1/admin"));
        assertFalse(WebhookDispatcherService.isSafePublicUrl("file:///etc/passwd"));
    }

    @Test
    void startupValidator_rejectsDevOrShortSecretOutsideDev() {
        MockEnvironment prodEnv = new MockEnvironment().withProperty("dummy", "1");
        prodEnv.setActiveProfiles("prod");

        JwtProperties devSecret = new JwtProperties();
        devSecret.setSecret("nexerp-dev-only-jwt-secret-change-in-production-2026-minimum-32-bytes");
        assertThrows(IllegalStateException.class, () -> new SecurityStartupValidator(prodEnv, devSecret).validate());

        JwtProperties shortSecret = new JwtProperties();
        shortSecret.setSecret("too-short");
        assertThrows(IllegalStateException.class, () -> new SecurityStartupValidator(prodEnv, shortSecret).validate());

        JwtProperties strongSecret = new JwtProperties();
        strongSecret.setSecret("A9f!kL2pQ8zX5mN1vB4cR7tY0wE3uI6oP");
        assertDoesNotThrow(() -> new SecurityStartupValidator(prodEnv, strongSecret).validate());
    }
}
