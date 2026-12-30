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
    private WebhookSecretCipher webhookSecretCipher;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setWebhookSecretCipher(WebhookSecretCipher webhookSecretCipher) {
        this.webhookSecretCipher = webhookSecretCipher;
    }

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
            // CRIT-06: NEVER sign with public secretPrefix — decrypt AES-256-GCM secret or skip safely
            String signingKey = (webhookSecretCipher != null && endpoint.getSecretEncrypted() != null)
                ? webhookSecretCipher.decrypt(endpoint.getSecretEncrypted()).orElse(null)
                : null;
            if (signingKey == null) {
                log.warn("Skipping webhook '{}' ({}): encrypted signing secret missing or NEXERP_WEBHOOK_ENCRYPTION_KEY unset",
                    endpoint.getName(), endpoint.getId());
                continue;
            }
            if (postSigned(endpoint.getTargetUrl(), eventType, jsonPayload, signingKey)) {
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
        if (signingKey == null || signingKey.isBlank()) {
            log.warn("Blocked unsigned webhook dispatch for {}", url);
            return false;
        }
        try {
            String timestamp = String.valueOf(java.time.Instant.now().getEpochSecond());
            String signature = hmacSha256(timestamp + "." + jsonPayload, signingKey);
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .header("X-NexERP-Event", eventType)
                .header("X-NexERP-Timestamp", timestamp)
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
            if (scheme == null || !scheme.equalsIgnoreCase("https")) {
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
            InetAddress[] addresses = InetAddress.getAllByName(host);
            if (addresses.length == 0) {
                return false;
            }
            for (InetAddress addr : addresses) {
                if (isBlockedAddress(addr)) {
                    return false;
                }
            }
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    private static boolean isBlockedAddress(InetAddress addr) {
        if (addr.isLoopbackAddress()
            || addr.isAnyLocalAddress()
            || addr.isLinkLocalAddress()
            || addr.isSiteLocalAddress()
            || addr.isMulticastAddress()) {
            return true;
        }
        byte[] bytes = addr.getAddress();
        if (bytes.length == 4) {
            int b0 = bytes[0] & 0xFF;
            int b1 = bytes[1] & 0xFF;
            int b2 = bytes[2] & 0xFF;
            // 0.0.0.0/8, CGNAT 100.64.0.0/10, 192.0.0.0/24, TEST-NET-1 192.0.2.0/24,
            // 198.18.0.0/15, TEST-NET-2 198.51.100.0/24, TEST-NET-3 203.0.113.0/24, 240.0.0.0/4
            if (b0 == 0 || b0 >= 240) return true;
            if (b0 == 100 && b1 >= 64 && b1 <= 127) return true;
            if (b0 == 192 && b1 == 0 && (b2 == 0 || b2 == 2)) return true;
            if (b0 == 198 && (b1 == 18 || b1 == 19)) return true;
            if (b0 == 198 && b1 == 51 && b2 == 100) return true;
            if (b0 == 203 && b1 == 0 && b2 == 113) return true;
        } else if (bytes.length == 16) {
            // IPv6 Unique Local Address fc00::/7
            int first = bytes[0] & 0xFE;
            if (first == 0xFC) return true;
        }
        return false;
    }

    private static String hmacSha256(String payload, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    }
}
