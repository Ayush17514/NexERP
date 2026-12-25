package com.nexerp.platform.billing.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;

/**
 * Creates real Stripe Checkout Sessions via Stripe REST API when NEXERP_STRIPE_SECRET_KEY is configured.
 */
@Service
public class StripeCheckoutService {

    private static final Logger log = LoggerFactory.getLogger(StripeCheckoutService.class);

    private final String secretKey;
    private final String appBaseUrl;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public StripeCheckoutService(
        @Value("${nexerp.billing.stripe-secret-key:}") String secretKey,
        @Value("${nexerp.app.base-url:http://localhost:5173}") String appBaseUrl,
        ObjectMapper objectMapper
    ) {
        this.secretKey = secretKey == null ? "" : secretKey.trim();
        this.appBaseUrl = appBaseUrl.endsWith("/") ? appBaseUrl.substring(0, appBaseUrl.length() - 1) : appBaseUrl;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    }

    public boolean isLive() {
        return !secretKey.isEmpty();
    }

    public Optional<String> createCheckoutUrl(String description, String currency, BigDecimal amount, String tenantId) {
        if (!isLive()) {
            return Optional.empty();
        }
        try {
            long unitAmountCents = amount.multiply(BigDecimal.valueOf(100)).longValueExact();
            String form = "mode=payment"
                + "&success_url=" + enc(appBaseUrl + "/app/modules?checkout=success")
                + "&cancel_url=" + enc(appBaseUrl + "/app/modules?checkout=cancel")
                + "&client_reference_id=" + enc(tenantId)
                + "&line_items[0][quantity]=1"
                + "&line_items[0][price_data][currency]=" + enc(currency.toLowerCase())
                + "&line_items[0][price_data][unit_amount]=" + unitAmountCents
                + "&line_items[0][price_data][product_data][name]=" + enc(description);

            HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("https://api.stripe.com/v1/checkout/sessions"))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", "Bearer " + secretKey)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form, StandardCharsets.UTF_8))
                .build();

            HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() >= 300) {
                log.error("Stripe checkout session creation failed ({}): {}", res.statusCode(), res.body());
                return Optional.empty();
            }
            JsonNode node = objectMapper.readTree(res.body());
            return node.has("url") ? Optional.of(node.get("url").asText()) : Optional.empty();
        } catch (Exception ex) {
            log.error("Stripe checkout error: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    private static String enc(String v) {
        return URLEncoder.encode(v, StandardCharsets.UTF_8);
    }
}
