package com.nexerp.platform.security;

import com.nexerp.common.exception.UnauthorizedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private static final String SECRET =
        "unit-test-jwt-secret-key-that-is-well-over-32-bytes-long";

    private JwtService jwtService;
    private AuthenticatedUser sampleUser;

    @BeforeEach
    void setUp() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret(SECRET);
        properties.setIssuer("nexerp-test");
        properties.setExpirationSeconds(3600);
        jwtService = new JwtService(properties, new ObjectMapper());

        sampleUser = new AuthenticatedUser(
            UUID.randomUUID(),
            UUID.randomUUID(),
            "acme-corp",
            "owner@acme.local",
            List.of("OWNER"),
            List.of("users.view", "roles.view")
        );
    }

    @Test
    void shouldGenerateAndValidateTokenRoundTrip() {
        String token = jwtService.generateToken(sampleUser);
        JwtService.JwtClaims claims = jwtService.parseAndValidate(token);

        assertEquals(sampleUser.userId(), claims.userId());
        assertEquals(sampleUser.tenantId(), claims.tenantId());
        assertEquals(sampleUser.tenantSlug(), claims.tenantSlug());
        assertEquals(sampleUser.email(), claims.email());
        assertEquals(sampleUser.roles(), claims.roles());
        assertEquals(sampleUser.permissions(), claims.permissions());
    }

    @Test
    void shouldRejectTamperedSignature() {
        String token = jwtService.generateToken(sampleUser);
        String tampered = token.substring(0, token.length() - 2) + "XX";
        assertThrows(UnauthorizedException.class, () -> jwtService.parseAndValidate(tampered));
    }

    @Test
    void shouldRejectExpiredToken() {
        JwtProperties expiredProps = new JwtProperties();
        expiredProps.setSecret(SECRET);
        expiredProps.setIssuer("nexerp-test");
        expiredProps.setExpirationSeconds(-10);
        JwtService expiredService = new JwtService(expiredProps, new ObjectMapper());

        String token = expiredService.generateToken(sampleUser);
        assertThrows(UnauthorizedException.class, () -> jwtService.parseAndValidate(token));
    }

    @Test
    void shouldRejectWrongIssuer() {
        JwtProperties otherIssuer = new JwtProperties();
        otherIssuer.setSecret(SECRET);
        otherIssuer.setIssuer("other-app");
        otherIssuer.setExpirationSeconds(3600);
        JwtService otherService = new JwtService(otherIssuer, new ObjectMapper());

        String token = otherService.generateToken(sampleUser);
        assertThrows(UnauthorizedException.class, () -> jwtService.parseAndValidate(token));
    }

    @Test
    void shouldRejectShortSecret() {
        JwtProperties shortProps = new JwtProperties();
        shortProps.setSecret("too-short");
        assertThrows(IllegalStateException.class, () -> new JwtService(shortProps, new ObjectMapper()));
    }
}
