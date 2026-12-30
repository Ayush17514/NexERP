package com.nexerp.platform.notification.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Sends transactional emails (password reset, email verification) via Resend HTTP API
 * when NEXERP_RESEND_API_KEY is configured. Logs clearly in local dev when unset.
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final String apiKey;
    private final String fromAddress;
    private final String appBaseUrl;
    private final HttpClient httpClient;

    public EmailService(
        @Value("${nexerp.email.resend-api-key:}") String apiKey,
        @Value("${nexerp.email.from:NexERP <noreply@nexerp.app>}") String fromAddress,
        @Value("${nexerp.app.base-url:http://localhost:5173}") String appBaseUrl
    ) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.fromAddress = fromAddress;
        this.appBaseUrl = appBaseUrl.endsWith("/") ? appBaseUrl.substring(0, appBaseUrl.length() - 1) : appBaseUrl;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    public boolean isLive() {
        return !apiKey.isEmpty();
    }

    public void sendPasswordReset(String toEmail, String tenantSlug, String rawToken) {
        String link = appBaseUrl + "/reset-password?token=" + rawToken;
        String subject = "Reset your NexERP password (" + tenantSlug + ")";
        String html = "<p>A password reset was requested for your NexERP workspace <strong>" + escape(tenantSlug)
            + "</strong>.</p><p><a href=\"" + escape(link) + "\">Reset Password</a></p>"
            + "<p>This link expires in 30 minutes and can only be used once.</p>";
        send(toEmail, subject, html, link);
    }

    public void sendEmailVerification(String toEmail, String rawToken) {
        String link = appBaseUrl + "/verify-email?token=" + rawToken;
        String subject = "Verify your NexERP email address";
        String html = "<p>Confirm your email address by clicking the link below:</p>"
            + "<p><a href=\"" + escape(link) + "\">Verify Email</a></p>"
            + "<p>This link expires in 24 hours.</p>";
        send(toEmail, subject, html, link);
    }

    private void send(String toEmail, String subject, String html, String devLink) {
        if (!isLive()) {
            // Never log plaintext reset/verification tokens in any environment (closes SEC-02)
            log.warn("Email delivery skipped (NEXERP_RESEND_API_KEY not configured). Subject='{}'", subject);
            return;
        }
        String json = "{\"from\":\"" + jsonEscape(fromAddress)
            + "\",\"to\":[\"" + jsonEscape(toEmail)
            + "\"],\"subject\":\"" + jsonEscape(subject)
            + "\",\"html\":\"" + jsonEscape(html) + "\"}";
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create("https://api.resend.com/emails"))
            .timeout(Duration.ofSeconds(10))
            .header("Authorization", "Bearer " + apiKey)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
            .build();
        httpClient.sendAsync(req, HttpResponse.BodyHandlers.ofString())
            .thenAccept(res -> {
                if (res.statusCode() >= 300) {
                    log.error("Resend email delivery failed (status={})", res.statusCode());
                } else {
                    log.info("Email delivery succeeded (status={})", res.statusCode());
                }
            })
            .exceptionally(ex -> {
                log.error("Resend email request error: {}", ex.getClass().getSimpleName());
                return null;
            });
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private static String jsonEscape(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\' -> sb.append("\\\\");
                case '"' -> sb.append("\\\"");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }
}
