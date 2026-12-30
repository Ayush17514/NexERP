package com.nexerp.platform.automation.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WebhookSecretCipherTest {

    @Test
    void encryptDecrypt_roundTripAndTamperRejection() {
        WebhookSecretCipher cipher = new WebhookSecretCipher("test-master-key-minimum-16-chars");
        String secret = "whsec_live_super_secret_value";

        String encrypted1 = cipher.encrypt(secret).orElseThrow();
        String encrypted2 = cipher.encrypt(secret).orElseThrow();

        assertNotEquals(encrypted1, encrypted2, "Each encryption must use a fresh random IV");
        assertTrue(encrypted1.startsWith("v1:"));
        assertEquals(secret, cipher.decrypt(encrypted1).orElseThrow());

        // Tampering with ciphertext must fail GCM authentication
        String tampered = encrypted1.substring(0, encrypted1.length() - 2) + "AA";
        assertTrue(cipher.decrypt(tampered).isEmpty());
    }

    @Test
    void unconfiguredCipher_failsClosed() {
        WebhookSecretCipher cipher = new WebhookSecretCipher("");
        assertFalse(cipher.isConfigured());
        assertTrue(cipher.encrypt("whsec_test").isEmpty());
        assertTrue(cipher.decrypt("v1:abc:def").isEmpty());
    }
}
