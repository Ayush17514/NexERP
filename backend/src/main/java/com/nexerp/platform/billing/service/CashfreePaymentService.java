package com.nexerp.platform.billing.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/**
 * Integrates directly with Cashfree Payment Gateway (PG API 2023-08-01).
 * Uses sandbox or production endpoint based on NEXERP_CASHFREE_ENV.
 * Never simulates payment success when credentials are missing.
 */
@Service
public class CashfreePaymentService {

    private static final Logger log = LoggerFactory.getLogger(CashfreePaymentService.class);
    private static final String API_VERSION = "2023-08-01";

    public record CashfreeOrderResult(String orderId, String paymentSessionId, String environment) {}
    public record CashfreeOrderVerification(
        String orderId,
        String orderStatus,
        BigDecimal orderAmount,
        String orderCurrency,
        String tenantIdTag,
        String billingCycleTag
    ) {}

    private final String appId;
    private final String secretKey;
    private final String env;
    private final String appBaseUrl;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public CashfreePaymentService(
        @Value("${nexerp.billing.cashfree-app-id:}") String appId,
        @Value("${nexerp.billing.cashfree-secret-key:}") String secretKey,
        @Value("${nexerp.billing.cashfree-env:sandbox}") String env,
        @Value("${nexerp.app.base-url:http://localhost:5173}") String appBaseUrl,
        ObjectMapper objectMapper
    ) {
        this.appId = appId == null ? "" : appId.trim();
        this.secretKey = secretKey == null ? "" : secretKey.trim();
        this.env = "production".equalsIgnoreCase(env) ? "production" : "sandbox";
        this.appBaseUrl = appBaseUrl.endsWith("/") ? appBaseUrl.substring(0, appBaseUrl.length() - 1) : appBaseUrl;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    }

    public boolean isLive() {
        return !appId.isEmpty() && !secretKey.isEmpty();
    }

    public String getEnvironment() {
        return env;
    }

    public Optional<CashfreeOrderResult> createOrder(
        String tenantId,
        String customerEmail,
        String customerPhone,
        String customerName,
        BigDecimal amount,
        String currency,
        String billingCycle
    ) {
        if (!isLive()) {
            return Optional.empty();
        }
        String orderId = "nexerp_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        String endpoint = baseApiUrl() + "/orders";

        String safePhone = sanitizePhone(customerPhone);
        String safeCurrency = (currency == null || currency.isBlank()) ? "INR" : currency.trim().toUpperCase();
        String safeCycle = "ANNUAL".equalsIgnoreCase(billingCycle) ? "ANNUAL" : "MONTHLY";
        BigDecimal rounded = amount.setScale(2, RoundingMode.HALF_UP);

        String payload = "{"
            + "\"order_id\":\"" + esc(orderId) + "\","
            + "\"order_amount\":" + rounded.toPlainString() + ","
            + "\"order_currency\":\"" + esc(safeCurrency) + "\","
            + "\"customer_details\":{"
                + "\"customer_id\":\"" + esc(tenantId.replace("-", "").substring(0, 24)) + "\","
                + "\"customer_email\":\"" + esc(customerEmail) + "\","
                + "\"customer_phone\":\"" + esc(safePhone) + "\","
                + "\"customer_name\":\"" + esc(customerName == null ? "NexERP Customer" : customerName) + "\""
            + "},"
            + "\"order_meta\":{"
                + "\"return_url\":\"" + esc(appBaseUrl + "/app/modules?cashfree_order_id={order_id}") + "\""
            + "},"
            + "\"order_tags\":{"
                + "\"nexerp_tenant_id\":\"" + esc(tenantId) + "\","
                + "\"nexerp_billing_cycle\":\"" + esc(safeCycle) + "\""
            + "}"
            + "}";

        try {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .timeout(Duration.ofSeconds(15))
                .header("x-api-version", API_VERSION)
                .header("x-client-id", appId)
                .header("x-client-secret", secretKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
                .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 300) {
                log.error("Cashfree create order failed ({}): {}", response.statusCode(), response.body());
                return Optional.empty();
            }
            JsonNode node = objectMapper.readTree(response.body());
            if (node.has("payment_session_id")) {
                return Optional.of(new CashfreeOrderResult(
                    orderId,
                    node.get("payment_session_id").asText(),
                    env
                ));
            }
            return Optional.empty();
        } catch (Exception ex) {
            log.error("Cashfree order request error: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    public Optional<CashfreeOrderVerification> verifyOrder(String orderId) {
        if (!isLive() || orderId == null || orderId.isBlank()) {
            return Optional.empty();
        }
        String trimmed = orderId.trim();
        if (!trimmed.matches("^[A-Za-z0-9_-]{4,64}$")) {
            return Optional.empty();
        }
        String endpoint = baseApiUrl() + "/orders/" + trimmed;
        try {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .timeout(Duration.ofSeconds(15))
                .header("x-api-version", API_VERSION)
                .header("x-client-id", appId)
                .header("x-client-secret", secretKey)
                .GET()
                .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 300) {
                log.error("Cashfree verify order failed ({}) for {}: {}", response.statusCode(), trimmed, response.body());
                return Optional.empty();
            }
            JsonNode node = objectMapper.readTree(response.body());
            String status = node.hasNonNull("order_status") ? node.get("order_status").asText() : "";
            BigDecimal amount = node.hasNonNull("order_amount")
                ? new BigDecimal(node.get("order_amount").asText())
                : BigDecimal.ZERO;
            String currency = node.hasNonNull("order_currency") ? node.get("order_currency").asText() : "INR";
            JsonNode tags = node.get("order_tags");
            String tenantTag = (tags != null && tags.hasNonNull("nexerp_tenant_id"))
                ? tags.get("nexerp_tenant_id").asText()
                : "";
            String cycleTag = (tags != null && tags.hasNonNull("nexerp_billing_cycle"))
                ? tags.get("nexerp_billing_cycle").asText()
                : "MONTHLY";
            return Optional.of(new CashfreeOrderVerification(
                trimmed,
                status,
                amount,
                currency,
                tenantTag,
                cycleTag
            ));
        } catch (Exception ex) {
            log.error("Cashfree verify order error for {}: {}", trimmed, ex.getMessage());
            return Optional.empty();
        }
    }

    private String baseApiUrl() {
        return "production".equals(env)
            ? "https://api.cashfree.com/pg"
            : "https://sandbox.cashfree.com/pg";
    }

    private static String sanitizePhone(String phone) {
        if (phone == null) return "9999999999";
        String digits = phone.replaceAll("\\D", "");
        if (digits.length() > 10) {
            return digits.substring(digits.length() - 10);
        }
        return digits.length() == 10 ? digits : "9999999999";
    }

    private static String esc(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
