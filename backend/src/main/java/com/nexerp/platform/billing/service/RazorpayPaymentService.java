package com.nexerp.platform.billing.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Integrates directly with Razorpay Standard Web Checkout Orders API.
 * Uses environment variables only — KEY_SECRET never leaves the server.
 */
@Service
public class RazorpayPaymentService {

    private static final Logger log = LoggerFactory.getLogger(RazorpayPaymentService.class);
    private static final String ORDERS_URL = "https://api.razorpay.com/v1/orders";
    private static final String PAYMENTS_URL = "https://api.razorpay.com/v1/payments/";

    public record RazorpayOrderResult(String orderId, long amountPaise, String currency, String keyId) {}
    public record RazorpayPaymentDetails(String paymentId, String orderId, String status, long amountPaise, String currency) {}

    private final String keyId;
    private final String keySecret;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public RazorpayPaymentService(
        @Value("${nexerp.billing.razorpay-key-id:}") String keyId,
        @Value("${nexerp.billing.razorpay-key-secret:}") String keySecret,
        ObjectMapper objectMapper
    ) {
        this.keyId = keyId == null ? "" : keyId.trim();
        this.keySecret = keySecret == null ? "" : keySecret.trim();
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    }

    public boolean isLive() {
        return !keyId.isEmpty() && !keySecret.isEmpty();
    }

    public String getKeyId() {
        return keyId;
    }

    /**
     * Calls POST https://api.razorpay.com/v1/orders.
     * Minimum amount is 100 paise (INR 1.00).
     */
    public Optional<RazorpayOrderResult> createOrder(
        long amountPaise,
        String currency,
        String receipt,
        String tenantId,
        String billingCycle
    ) {
        if (!isLive()) {
            return Optional.empty();
        }
        if (amountPaise < 100L) {
            throw new IllegalArgumentException("Razorpay minimum amount is 100 paise");
        }
        String safeCurrency = (currency == null || currency.isBlank()) ? "INR" : currency.trim().toUpperCase();
        String safeReceipt = (receipt == null || receipt.isBlank()) ? "nexerp_rcpt" : receipt.trim();
        if (safeReceipt.length() > 40) {
            safeReceipt = safeReceipt.substring(0, 40);
        }
        String safeCycle = "ANNUAL".equalsIgnoreCase(billingCycle) ? "ANNUAL" : "MONTHLY";

        String payload = "{"
            + "\"amount\":" + amountPaise + ","
            + "\"currency\":\"" + esc(safeCurrency) + "\","
            + "\"receipt\":\"" + esc(safeReceipt) + "\","
            + "\"notes\":{"
                + "\"nexerp_tenant_id\":\"" + esc(tenantId) + "\","
                + "\"nexerp_billing_cycle\":\"" + esc(safeCycle) + "\""
            + "}"
            + "}";

        String basicAuth = Base64.getEncoder().encodeToString(
            (keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8)
        );

        try {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(ORDERS_URL))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", "Basic " + basicAuth)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
                .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 401) {
                log.error("Razorpay auth failed (401): check RAZORPAY_KEY_ID / RAZORPAY_KEY_SECRET");
                throw new SecurityException("Razorpay authentication failed");
            }
            if (response.statusCode() >= 300) {
                log.error("Razorpay create order failed ({}): {}", response.statusCode(), response.body());
                return Optional.empty();
            }
            JsonNode node = objectMapper.readTree(response.body());
            if (node.hasNonNull("id")) {
                return Optional.of(new RazorpayOrderResult(
                    node.get("id").asText(),
                    node.hasNonNull("amount") ? node.get("amount").asLong() : amountPaise,
                    node.hasNonNull("currency") ? node.get("currency").asText() : safeCurrency,
                    keyId
                ));
            }
            return Optional.empty();
        } catch (SecurityException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("Razorpay order request error: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Fetches authoritative payment state directly from GET https://api.razorpay.com/v1/payments/{id}
     * to verify captured status, order association, amount, and currency (closes FIN-05).
     */
    public Optional<RazorpayPaymentDetails> fetchPayment(String paymentId) {
        if (!isLive() || paymentId == null || paymentId.isBlank()) {
            return Optional.empty();
        }
        String trimmed = paymentId.trim();
        if (!trimmed.matches("^pay_[A-Za-z0-9]{6,40}$")) {
            return Optional.empty();
        }
        String basicAuth = Base64.getEncoder().encodeToString(
            (keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8)
        );
        try {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(PAYMENTS_URL + trimmed))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", "Basic " + basicAuth)
                .GET()
                .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 300) {
                log.error("Razorpay fetch payment failed ({}) for {}: {}", response.statusCode(), trimmed, response.body());
                return Optional.empty();
            }
            JsonNode node = objectMapper.readTree(response.body());
            return Optional.of(new RazorpayPaymentDetails(
                node.hasNonNull("id") ? node.get("id").asText() : trimmed,
                node.hasNonNull("order_id") ? node.get("order_id").asText() : "",
                node.hasNonNull("status") ? node.get("status").asText() : "",
                node.hasNonNull("amount") ? node.get("amount").asLong() : 0L,
                node.hasNonNull("currency") ? node.get("currency").asText() : ""
            ));
        } catch (Exception ex) {
            log.error("Razorpay fetch payment error for {}: {}", trimmed, ex.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Verifies HMAC-SHA256(razorpay_order_id + "|" + razorpay_payment_id, RAZORPAY_KEY_SECRET)
     * using constant-time comparison to prevent timing attacks.
     */
    public boolean verifySignature(String orderId, String paymentId, String providedSignature) {
        if (!isLive()
            || orderId == null || orderId.isBlank()
            || paymentId == null || paymentId.isBlank()
            || providedSignature == null || providedSignature.isBlank()) {
            return false;
        }
        try {
            String message = orderId.trim() + "|" + paymentId.trim();
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(keySecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String expected = HexFormat.of().formatHex(mac.doFinal(message.getBytes(StandardCharsets.UTF_8)));
            return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                providedSignature.trim().toLowerCase().getBytes(StandardCharsets.UTF_8)
            );
        } catch (Exception ex) {
            log.error("Razorpay signature verification error: {}", ex.getMessage());
            return false;
        }
    }

    private static String esc(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
