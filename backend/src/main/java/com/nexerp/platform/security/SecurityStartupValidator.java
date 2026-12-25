package com.nexerp.platform.security;

import jakarta.annotation.PostConstruct;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/**
 * Fail-fast startup check ensuring non-dev deployments never boot with
 * weak, missing, or default dev JWT secrets.
 */
@Component
public class SecurityStartupValidator {

    private static final String DEV_MARKER = "nexerp-dev-only-jwt-secret";

    private final Environment environment;
    private final JwtProperties jwtProperties;

    public SecurityStartupValidator(Environment environment, JwtProperties jwtProperties) {
        this.environment = environment;
        this.jwtProperties = jwtProperties;
    }

    @PostConstruct
    public void validate() {
        boolean isDev = Arrays.stream(environment.getActiveProfiles())
            .anyMatch(p -> p.equalsIgnoreCase("dev") || p.equalsIgnoreCase("test"));
        if (isDev) {
            return;
        }
        String secret = jwtProperties.getSecret();
        if (secret == null || secret.isBlank() || secret.length() < 32 || secret.contains(DEV_MARKER)) {
            throw new IllegalStateException(
                "Refusing to start in non-dev profile with a missing, short (<32 chars), or default dev NEXERP_JWT_SECRET."
            );
        }
    }
}
