package com.nexerp.platform.security;

import com.nexerp.common.exception.UnauthorizedException;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class JwtService {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final String JWT_HEADER_JSON = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";
    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();

    private final JwtProperties properties;
    private final ObjectMapper objectMapper;
    private final byte[] signingKey;

    public JwtService(JwtProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        String secret = properties.getSecret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                "JWT secret must be configured and at least 32 bytes long"
            );
        }
        this.signingKey = secret.getBytes(StandardCharsets.UTF_8);
    }

    public String generateToken(AuthenticatedUser user) {
        Instant now = Instant.now();
        Instant expiresAt = now.plusSeconds(properties.getExpirationSeconds());

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("iss", properties.getIssuer());
        payload.put("sub", user.userId().toString());
        payload.put("tid", user.tenantId().toString());
        payload.put("tslug", user.tenantSlug());
        payload.put("email", user.email());
        payload.put("roles", user.roles());
        payload.put("perms", user.permissions());
        payload.put("iat", now.getEpochSecond());
        payload.put("exp", expiresAt.getEpochSecond());

        String headerPart = URL_ENCODER.encodeToString(
            JWT_HEADER_JSON.getBytes(StandardCharsets.UTF_8)
        );
        byte[] payloadBytes = objectMapper.writeValueAsBytes(payload);
        String payloadPart = URL_ENCODER.encodeToString(payloadBytes);

        String signingInput = headerPart + "." + payloadPart;
        String signaturePart = URL_ENCODER.encodeToString(sign(signingInput));
        return signingInput + "." + signaturePart;
    }

    public JwtClaims parseAndValidate(String token) {
        if (token == null || token.isBlank()) {
            throw new UnauthorizedException("Missing authentication token");
        }

        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            throw new UnauthorizedException("Malformed authentication token");
        }

        String signingInput = parts[0] + "." + parts[1];
        byte[] providedSig;
        byte[] headerBytes;
        byte[] payloadBytes;
        try {
            headerBytes = URL_DECODER.decode(parts[0]);
            payloadBytes = URL_DECODER.decode(parts[1]);
            providedSig = URL_DECODER.decode(parts[2]);
        } catch (IllegalArgumentException ex) {
            throw new UnauthorizedException("Invalid authentication token encoding");
        }

        byte[] expectedSig = sign(signingInput);
        if (!MessageDigest.isEqual(expectedSig, providedSig)) {
            throw new UnauthorizedException("Invalid authentication token signature");
        }

        Map<String, Object> header;
        Map<String, Object> payload;
        try {
            header = objectMapper.readValue(headerBytes, new TypeReference<>() {});
            payload = objectMapper.readValue(payloadBytes, new TypeReference<>() {});
        } catch (Exception ex) {
            throw new UnauthorizedException("Invalid authentication token payload");
        }

        if (!"HS256".equals(header.get("alg"))) {
            throw new UnauthorizedException("Unsupported authentication token algorithm");
        }

        String issuer = asString(payload.get("iss"));
        if (!properties.getIssuer().equals(issuer)) {
            throw new UnauthorizedException("Invalid authentication token issuer");
        }

        long exp = asLong(payload.get("exp"));
        if (exp <= Instant.now().getEpochSecond()) {
            throw new UnauthorizedException("Authentication token has expired");
        }

        try {
            UUID userId = UUID.fromString(asString(payload.get("sub")));
            UUID tenantId = UUID.fromString(asString(payload.get("tid")));
            String tenantSlug = asString(payload.get("tslug"));
            String email = asString(payload.get("email"));
            List<String> roles = asStringList(payload.get("roles"));
            List<String> permissions = asStringList(payload.get("perms"));
            return new JwtClaims(userId, tenantId, tenantSlug, email, roles, permissions, exp);
        } catch (Exception ex) {
            throw new UnauthorizedException("Invalid authentication token claims");
        }
    }

    public long getExpirationSeconds() {
        return properties.getExpirationSeconds();
    }

    private byte[] sign(String signingInput) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(signingKey, HMAC_ALGORITHM));
            return mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to sign JWT token", ex);
        }
    }

    private static String asString(Object value) {
        if (value == null) {
            throw new IllegalArgumentException("Missing claim");
        }
        return String.valueOf(value);
    }

    private static long asLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        throw new UnauthorizedException("Invalid expiration claim");
    }

    @SuppressWarnings("unchecked")
    private static List<String> asStringList(Object value) {
        if (value == null) {
            return List.of();
        }
        if (value instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return List.of();
    }

    public record JwtClaims(
        UUID userId,
        UUID tenantId,
        String tenantSlug,
        String email,
        List<String> roles,
        List<String> permissions,
        long expiresAtEpochSeconds
    ) {
    }
}
