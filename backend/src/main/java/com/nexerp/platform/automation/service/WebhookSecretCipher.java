package com.nexerp.platform.automation.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Optional;

/**
 * Encrypts and decrypts outbound webhook signing secrets using AES-256-GCM.
 * Master key is supplied strictly via NEXERP_WEBHOOK_ENCRYPTION_KEY environment variable.
 * Never falls back to hardcoded keys or public prefixes.
 */
@Component
public class WebhookSecretCipher {

    private static final String CIPHER = "AES/GCM/NoPadding";
    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SecretKeySpec keySpec;

    public WebhookSecretCipher(
        @Value("${nexerp.automation.webhook-encryption-key:}") String masterKey
    ) {
        if (masterKey == null || masterKey.trim().length() < 16) {
            this.keySpec = null;
        } else {
            try {
                byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(masterKey.trim().getBytes(StandardCharsets.UTF_8));
                this.keySpec = new SecretKeySpec(hash, "AES");
            } catch (Exception ex) {
                throw new IllegalStateException("Failed to initialize AES-256-GCM key", ex);
            }
        }
    }

    public boolean isConfigured() {
        return keySpec != null;
    }

    public Optional<String> encrypt(String plaintext) {
        if (keySpec == null || plaintext == null || plaintext.isEmpty()) {
            return Optional.empty();
        }
        try {
            byte[] iv = new byte[IV_LENGTH];
            RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(CIPHER);
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, new GCMParameterSpec(TAG_BITS, iv));
            byte[] ct = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            return Optional.of("v1:" + Base64.getEncoder().encodeToString(iv)
                + ":" + Base64.getEncoder().encodeToString(ct));
        } catch (Exception ex) {
            throw new IllegalStateException("Webhook secret encryption failed", ex);
        }
    }

    public Optional<String> decrypt(String stored) {
        if (keySpec == null || stored == null || !stored.startsWith("v1:")) {
            return Optional.empty();
        }
        String[] parts = stored.split(":", 3);
        if (parts.length != 3) {
            return Optional.empty();
        }
        try {
            byte[] iv = Base64.getDecoder().decode(parts[1]);
            byte[] ct = Base64.getDecoder().decode(parts[2]);
            Cipher cipher = Cipher.getInstance(CIPHER);
            cipher.init(Cipher.DECRYPT_MODE, keySpec, new GCMParameterSpec(TAG_BITS, iv));
            byte[] pt = cipher.doFinal(ct);
            return Optional.of(new String(pt, StandardCharsets.UTF_8));
        } catch (Exception ex) {
            return Optional.empty();
        }
    }
}
