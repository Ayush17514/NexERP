package com.nexerp.platform.billing.controller;

import com.nexerp.common.exception.UnauthorizedException;
import com.nexerp.platform.billing.dto.BillingDtos.*;
import com.nexerp.platform.billing.service.BillingService;
import com.nexerp.platform.billing.service.StripeCheckoutService;
import com.nexerp.platform.notification.service.EmailService;
import com.nexerp.platform.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/billing")
public class BillingController {

    private static final String SIGNATURE_HEADER = "X-NexERP-Signature";

    private final BillingService billingService;
    private final StripeCheckoutService stripeCheckoutService;
    private final EmailService emailService;
    private final ObjectMapper objectMapper;
    private final String webhookSecret;

    @org.springframework.beans.factory.annotation.Autowired
    public BillingController(
        BillingService billingService,
        StripeCheckoutService stripeCheckoutService,
        EmailService emailService,
        ObjectMapper objectMapper,
        @Value("${nexerp.billing.webhook-secret:}") String webhookSecret
    ) {
        this.billingService = billingService;
        this.stripeCheckoutService = stripeCheckoutService;
        this.emailService = emailService;
        this.objectMapper = objectMapper;
        this.webhookSecret = webhookSecret == null ? "" : webhookSecret.trim();
    }

    public BillingController(
        BillingService billingService,
        ObjectMapper objectMapper,
        String webhookSecret
    ) {
        this(billingService, null, null, objectMapper, webhookSecret);
    }

    @GetMapping("/capabilities")
    public Map<String, Boolean> capabilities() {
        return Map.of(
            "stripeLive", stripeCheckoutService != null && stripeCheckoutService.isLive(),
            "razorpayLive", false,
            "emailLive", emailService != null && emailService.isLive()
        );
    }

    @PostMapping("/checkout-session")
    @PreAuthorize("hasAnyRole('OWNER', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> createCheckoutSession(
        @AuthenticationPrincipal AuthenticatedUser user,
        @Valid @RequestBody CheckoutRequest request
    ) {
        SubscriptionDetailsResponse details = billingService.getDetails(user.tenantId());
        java.math.BigDecimal amount = request.billingCycle() == com.nexerp.platform.billing.entity.TenantSubscription.BillingCycle.ANNUAL
            ? details.effectiveAnnualTotal()
            : details.monthlyTotal();
        if (request.provider() == com.nexerp.platform.billing.entity.TenantSubscription.Provider.STRIPE
            && stripeCheckoutService != null && stripeCheckoutService.isLive()) {
            var url = stripeCheckoutService.createCheckoutUrl(
                "NexERP " + request.billingCycle() + " Plan",
                details.currency(),
                amount,
                user.tenantId().toString()
            );
            if (url.isPresent()) {
                return ResponseEntity.ok(Map.of("mode", "LIVE_STRIPE", "checkoutUrl", url.get()));
            }
        }
        return ResponseEntity.ok(Map.of("mode", "SANDBOX", "checkoutUrl", ""));
    }

    @GetMapping("/subscription")
    public SubscriptionDetailsResponse getSubscription(@AuthenticationPrincipal AuthenticatedUser user) {
        return billingService.getDetails(user.tenantId());
    }

    @PostMapping("/checkout")
    @PreAuthorize("hasAnyRole('OWNER', 'ADMIN')")
    public SubscriptionDetailsResponse checkout(
        @AuthenticationPrincipal AuthenticatedUser user,
        @Valid @RequestBody CheckoutRequest request,
        HttpServletRequest httpRequest
    ) {
        return billingService.checkout(user.tenantId(), user.userId(), request, httpRequest.getRemoteAddr());
    }

    @PostMapping("/cancel")
    @PreAuthorize("hasAnyRole('OWNER', 'ADMIN')")
    public SubscriptionDetailsResponse cancel(
        @AuthenticationPrincipal AuthenticatedUser user,
        HttpServletRequest httpRequest
    ) {
        return billingService.cancel(user.tenantId(), user.userId(), httpRequest.getRemoteAddr());
    }

    @PostMapping("/webhooks/{provider}")
    public ResponseEntity<Map<String, String>> webhook(
        @PathVariable String provider,
        @RequestHeader(value = SIGNATURE_HEADER, required = false) String signature,
        @RequestBody String rawBody
    ) {
        verifyWebhookSignature(rawBody, signature);
        WebhookEventRequest event;
        try {
            event = objectMapper.readValue(rawBody, WebhookEventRequest.class);
        } catch (Exception ex) {
            throw new UnauthorizedException("Invalid webhook payload");
        }
        billingService.handleWebhook(provider, event);
        return ResponseEntity.ok(Map.of("status", "received", "provider", provider));
    }

    void verifyWebhookSignature(String rawBody, String providedSignature) {
        if (webhookSecret.isEmpty()) {
            throw new UnauthorizedException("Webhook endpoint disabled: NEXERP_BILLING_WEBHOOK_SECRET is not configured");
        }
        if (providedSignature == null || providedSignature.isBlank()) {
            throw new UnauthorizedException("Missing webhook signature");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String expected = HexFormat.of().formatHex(mac.doFinal(rawBody.getBytes(StandardCharsets.UTF_8)));
            boolean valid = MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                providedSignature.trim().toLowerCase().getBytes(StandardCharsets.UTF_8)
            );
            if (!valid) {
                throw new UnauthorizedException("Invalid webhook signature");
            }
        } catch (UnauthorizedException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new UnauthorizedException("Webhook signature verification failed");
        }
    }
}
