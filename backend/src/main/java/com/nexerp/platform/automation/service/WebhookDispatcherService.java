package com.nexerp.platform.automation.service;

import com.nexerp.platform.automation.entity.WebhookEndpoint;
import com.nexerp.platform.automation.repository.WebhookEndpointRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

/**
 * Dispatches signed outbound webhook events with SSRF protection
 * (blocks localhost, loopback, link-local, and private RFC 1918 addresses).
 */
@Service
public class WebhookDispatcherService {

    private static final Logger log = LoggerFactory.getLogger(WebhookDispatcherService.class);

    private final WebhookEndpointRepository webhookRepository;
    private final HttpClient httpClient;

    public WebhookDispatcherService(WebhookEndpointRepository webhookRepository) {
        this.webhookRepository = webhookRepository;
        this.httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    }

    public int dispatch(UUID tenantId, String eventType, String jsonPayload) {
        List<WebhookEndpoint> targets = webhookRepository
            .findAllByTenant_IdAndEventTypeIgnoreCaseAndActiveTrue(tenantId, eventType);
        int sent = 0;
        for (WebhookEndpoint endpoint : targets) {
            if (postSigned(endpoint.getTargetUrl(), eventType, jsonPayload, endpoint.getSecretPrefix())) {
                sent++;
            }
        }
        return sent;
    }

    public boolean postSigned(String url, String eventType, String jsonPayload, String signingKey) {
        if (!isSafePublicUrl(url)) {
            log.warn("Blocked unsafe webhook target URL (SSRF guard): {}", url);
            return false;
        }
        try {
            String signature = hmacSha256(jsonPayload, signingKey);
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .header("X-NexERP-Event", eventType)
                .header("X-NexERP-Signature", signature)
                .POST(HttpRequest.BodyPublishers.ofString(jsonPayload, StandardCharsets.UTF_8))
                .build();
            httpClient.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                .exceptionally(ex -> {
                    log.warn("Webhook delivery failed for {}: {}", url, ex.getMessage());
                    return null;
                });
            return true;
        } catch (Exception ex) {
            log.warn("Webhook dispatch error for {}: {}", url, ex.getMessage());
            return false;
        }
    }

    public static boolean isSafePublicUrl(String rawUrl) {
        try {
            URI uri = URI.create(rawUrl);
            String scheme = uri.getScheme();
            if (scheme == null || (!scheme.equalsIgnoreCase("https") && !scheme.equalsIgnoreCase("http"))) {
                return false;
            }
            String host = uri.getHost();
            if (host == null || host.isBlank()) {
                return false;
            }
            String lower = host.toLowerCase();
            if (lower.equals("localhost") || lower.endsWith(".local")) {
                return false;
            }
            InetAddress addr = InetAddress.getByName(host);
            return !(addr.isLoopbackAddress()
                || addr.isAnyLocalAddress()
                || addr.isLinkLocalAddress()
                || addr.isSiteLocalAddress()
                || addr.isMulticastAddress());
        } catch (Exception ex) {
            return false;
        }
    }

    private static String hmacSha256(String payload, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    }
}
