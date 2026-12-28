package com.nexerp.platform.billing.service;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.*;

class RazorpayPaymentServiceTest {

    @Test
    void verifySignature_acceptsValidHmacAndRejectsTamperedOrMissing() throws Exception {
        String secret = "test_secret_for_unit_test_only";
        RazorpayPaymentService service = new RazorpayPaymentService("rzp_test_dummy", secret, new ObjectMapper());

        String orderId = "order_123456";
        String paymentId = "pay_abcdef";

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String validSig = HexFormat.of().formatHex(
            mac.doFinal((orderId + "|" + paymentId).getBytes(StandardCharsets.UTF_8))
        );

        assertTrue(service.verifySignature(orderId, paymentId, validSig));
        assertFalse(service.verifySignature(orderId, paymentId, "deadbeef"));
        assertFalse(service.verifySignature(orderId, "pay_tampered", validSig));
        assertFalse(service.verifySignature(orderId, "", validSig));
        assertFalse(service.verifySignature(null, paymentId, validSig));
    }
}
