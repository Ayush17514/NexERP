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
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Single source of truth for USD-based FX conversion rates using the free
 * Frankfurter API (https://api.frankfurter.dev — no API key required).
 *
 * Caches live rates for 6 hours to avoid latency and upstream failures on checkout.
 * Retains the last known live rates if an upstream refresh fails.
 */
@Service
public class ExchangeRateService {

    private static final Logger log = LoggerFactory.getLogger(ExchangeRateService.class);
    private static final String DEFAULT_API_URL = "https://api.frankfurter.dev/v2/rates?base=USD&quotes=INR,EUR,GBP";
    private static final Duration CACHE_TTL = Duration.ofHours(6);

    private static final Map<String, BigDecimal> FALLBACK_RATES = Map.of(
        "USD", BigDecimal.ONE,
        "INR", new BigDecimal("85.00"),
        "EUR", new BigDecimal("0.92"),
        "GBP", new BigDecimal("0.79")
    );

    public record RateSnapshot(
        String base,
        Map<String, BigDecimal> rates,
        String asOfDate,
        String source,
        Instant fetchedAt
    ) {}

    private final String apiUrl;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    private volatile RateSnapshot cached = new RateSnapshot(
        "USD",
        FALLBACK_RATES,
        null,
        "fallback",
        Instant.EPOCH
    );

    public ExchangeRateService(
        @Value("${nexerp.billing.fx-api-url:" + DEFAULT_API_URL + "}") String apiUrl,
        ObjectMapper objectMapper
    ) {
        this.apiUrl = (apiUrl == null || apiUrl.isBlank()) ? DEFAULT_API_URL : apiUrl.trim();
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    public RateSnapshot getSnapshot() {
        RateSnapshot current = cached;
        if (Duration.between(current.fetchedAt(), Instant.now()).compareTo(CACHE_TTL) < 0) {
            return current;
        }
        return refreshIfStale();
    }

    public BigDecimal getRate(String currency) {
        String code = normalize(currency);
        if ("USD".equals(code)) {
            return BigDecimal.ONE;
        }
        return getSnapshot().rates().getOrDefault(code, FALLBACK_RATES.getOrDefault(code, BigDecimal.ONE));
    }

    public BigDecimal convertFromUsd(BigDecimal usdAmount, String currency) {
        if (usdAmount == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return usdAmount.multiply(getRate(currency)).setScale(2, RoundingMode.HALF_UP);
    }

    private synchronized RateSnapshot refreshIfStale() {
        RateSnapshot current = cached;
        if (Duration.between(current.fetchedAt(), Instant.now()).compareTo(CACHE_TTL) < 0) {
            return current;
        }
        try {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(apiUrl))
                .timeout(Duration.ofSeconds(8))
                .header("Accept", "application/json")
                .GET()
                .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 300) {
                log.warn("Frankfurter FX fetch failed ({}); keeping {} rates", response.statusCode(), current.source());
                return current;
            }
            RateSnapshot parsed = parseResponse(response.body(), Instant.now());
            if (parsed != null) {
                cached = parsed;
                log.info("Refreshed FX rates from Frankfurter (asOf={}): {}", parsed.asOfDate(), parsed.rates());
                return parsed;
            }
        } catch (Exception ex) {
            log.warn("Frankfurter FX fetch error ({}); keeping {} rates", ex.getMessage(), current.source());
        }
        return current;
    }

    /**
     * Parses both Frankfurter v2 array format ([{base, quote, rate, date}, ...])
     * and legacy v1 object format ({base, date, rates: {INR: ..., EUR: ..., GBP: ...}}).
     */
    RateSnapshot parseResponse(String json, Instant fetchedAt) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            JsonNode root = objectMapper.readTree(json);
            Map<String, BigDecimal> rates = new LinkedHashMap<>();
            rates.put("USD", BigDecimal.ONE);
            String asOfDate = null;

            if (root.isArray()) {
                for (JsonNode entry : root) {
                    if (entry.hasNonNull("quote") && entry.hasNonNull("rate")) {
                        String code = normalize(entry.get("quote").asText());
                        BigDecimal rate = new BigDecimal(entry.get("rate").asText());
                        if (rate.compareTo(BigDecimal.ZERO) > 0) {
                            rates.put(code, rate);
                        }
                        if (asOfDate == null && entry.hasNonNull("date")) {
                            asOfDate = entry.get("date").asText();
                        }
                    }
                }
            } else if (root.has("rates") && root.get("rates").isObject()) {
                JsonNode ratesNode = root.get("rates");
                for (String code : new String[]{"INR", "EUR", "GBP"}) {
                    if (ratesNode.hasNonNull(code)) {
                        BigDecimal rate = new BigDecimal(ratesNode.get(code).asText());
                        if (rate.compareTo(BigDecimal.ZERO) > 0) {
                            rates.put(code, rate);
                        }
                    }
                }
                if (root.hasNonNull("date")) {
                    asOfDate = root.get("date").asText();
                }
            }

            if (rates.size() <= 1) {
                return null;
            }
            return new RateSnapshot("USD", Map.copyOf(rates), asOfDate, "frankfurter", fetchedAt);
        } catch (Exception ex) {
            log.warn("Failed to parse Frankfurter FX response: {}", ex.getMessage());
            return null;
        }
    }

    private static String normalize(String currency) {
        return (currency == null || currency.isBlank()) ? "USD" : currency.trim().toUpperCase(Locale.ROOT);
    }
}
