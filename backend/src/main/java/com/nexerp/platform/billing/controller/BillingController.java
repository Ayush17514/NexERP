package com.nexerp.platform.billing.controller;

import com.nexerp.common.exception.UnauthorizedException;
import com.nexerp.platform.billing.dto.BillingDtos.SubscriptionDetailsResponse;
import com.nexerp.platform.billing.dto.BillingDtos.WebhookEventRequest;
import com.nexerp.platform.billing.entity.TenantSubscription.BillingCycle;
import com.nexerp.platform.billing.entity.TenantSubscription.Provider;
import com.nexerp.platform.billing.service.BillingService;
import com.nexerp.platform.billing.service.ExchangeRateService;
import com.nexerp.platform.billing.service.RazorpayPaymentService;
import com.nexerp.platform.notification.service.EmailService;
import com.nexerp.platform.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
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

/**
 * Clean single-gateway (Razorpay) billing API.
 * All prices and billing cycles are computed and verified server-side.
 */
@RestController
@RequestMapping("/api/v1/billing")
public class BillingController {

    private static final String SIGNATURE_HEADER = "X-NexERP-Signature";

    private final BillingService billingService;
    private final RazorpayPaymentService razorpayPaymentService;
    private final EmailService emailService;
    private final ExchangeRateService exchangeRateService;
    private final ObjectMapper objectMapper;
    private final String webhookSecret;

    @Autowired
    public BillingController(
        BillingService billingService,
        RazorpayPaymentService razorpayPaymentService,
        EmailService emailService,
        ExchangeRateService exchangeRateService,
        ObjectMapper objectMapper,
        @Value("${nexerp.billing.webhook-secret:}") String webhookSecret
    ) {
        this.billingService = billingService;
        this.razorpayPaymentService = razorpayPaymentService;
        this.emailService = emailService;
        this.exchangeRateService = exchangeRateService;
        this.objectMapper = objectMapper;
        this.webhookSecret = webhookSecret == null ? "" : webhookSecret.trim();
    }

    public BillingController(
        BillingService billingService,
        ObjectMapper objectMapper,
        String webhookSecret
    ) {
        this(billingService, null, null, null, objectMapper, webhookSecret);
    }

    @GetMapping("/capabilities")
    public Map<String, Object> capabilities() {
        return Map.of(
            "razorpayLive", razorpayPaymentService != null && razorpayPaymentService.isLive(),
            "emailLive", emailService != null && emailService.isLive()
        );
    }

    @GetMapping("/exchange-rates")
    public Map<String, Object> exchangeRates() {
        if (exchangeRateService == null) {
            return Map.of(
                "base", "USD",
                "rates", Map.of("USD", 1, "INR", 85.0, "EUR", 0.92, "GBP", 0.79),
                "asOfDate", "",
                "source", "fallback"
            );
        }
        var snap = exchangeRateService.getSnapshot();
        return Map.of(
            "base", snap.base(),
            "rates", snap.rates(),
            "asOfDate", snap.asOfDate() == null ? "" : snap.asOfDate(),
            "source", snap.source()
        );
    }

    public record RazorpayOrderRequest(String billingCycle) {}

    public record RazorpayModuleUpgradeRequest(String moduleCode, java.util.List<String> moduleCodes) {}

    public record RazorpayVerifyRequest(
        String razorpay_order_id,
        String razorpay_payment_id,
        String razorpay_signature
    ) {}

    @PostMapping("/razorpay/upgrade-module-order")
    @PreAuthorize("hasAnyRole('OWNER', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> createModuleUpgradeOrder(
        @AuthenticationPrincipal AuthenticatedUser user,
        @RequestBody(required = false) RazorpayModuleUpgradeRequest request
    ) {
        if (razorpayPaymentService == null || !razorpayPaymentService.isLive()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                "message", "Razorpay is not configured on the server."
            ));
        }
        java.util.List<String> codes = new java.util.ArrayList<>();
        if (request != null && request.moduleCodes() != null) {
            codes.addAll(request.moduleCodes());
        } else if (request != null && request.moduleCode() != null && !request.moduleCode().isBlank()) {
            codes.add(request.moduleCode());
        }
        if (codes.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Select at least one module to upgrade."));
        }
        var prepared = billingService.prepareModuleUpgradeOrder(user.tenantId(), codes);
        try {
            var orderOpt = razorpayPaymentService.createOrder(
                prepared.amountPaise(),
                prepared.currency(),
                prepared.invoice().getInvoiceNumber(),
                user.tenantId().toString(),
                "UPGRADE:" + codes.size() + "_MODULES"
            );
            if (orderOpt.isEmpty()) {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                    "message", "Failed to create Razorpay upgrade order."
                ));
            }
            var order = orderOpt.get();
            billingService.recordPaymentInitiated(
                user.tenantId(),
                prepared.invoice(),
                Provider.RAZORPAY,
                order.orderId(),
                prepared.displayAmount(),
                order.currency()
            );
            return ResponseEntity.ok(Map.of(
                "order_id", order.orderId(),
                "amount", order.amountPaise(),
                "currency", order.currency(),
                "key_id", order.keyId()
            ));
        } catch (SecurityException ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                "message", "Payment gateway authentication failed. Please contact support."
            ));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("message", ex.getMessage()));
        }
    }

    @PostMapping("/razorpay/create-order")
    @PreAuthorize("hasAnyRole('OWNER', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> createRazorpayOrder(
        @AuthenticationPrincipal AuthenticatedUser user,
        @RequestBody(required = false) RazorpayOrderRequest request
    ) {
        if (razorpayPaymentService == null || !razorpayPaymentService.isLive()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                "message", "Razorpay is not configured on the server."
            ));
        }

        BillingCycle cycle = (request != null && "ANNUAL".equalsIgnoreCase(request.billingCycle()))
            ? BillingCycle.ANNUAL
            : BillingCycle.MONTHLY;

        // Server computes authoritative amount & rejects 409 if already ACTIVE and paid for current period
        var prepared = billingService.prepareRazorpayOrder(user.tenantId(), cycle);

        try {
            var orderOpt = razorpayPaymentService.createOrder(
                prepared.amountPaise(),
                prepared.currency(),
                prepared.invoice().getInvoiceNumber(),
                user.tenantId().toString(),
                cycle.name()
            );
            if (orderOpt.isEmpty()) {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                    "message", "Failed to create Razorpay order."
                ));
            }
            var order = orderOpt.get();
            billingService.recordPaymentInitiated(
                user.tenantId(),
                prepared.invoice(),
                Provider.RAZORPAY,
                order.orderId(),
                prepared.displayAmount(),
                order.currency()
            );
            return ResponseEntity.ok(Map.of(
                "order_id", order.orderId(),
                "amount", order.amountPaise(),
                "currency", order.currency(),
                "key_id", order.keyId()
            ));
        } catch (SecurityException ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                "message", "Payment gateway authentication failed. Please contact support."
            ));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("message", ex.getMessage()));
        }
    }

    @PostMapping("/razorpay/verify-payment")
    @PreAuthorize("hasAnyRole('OWNER', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> verifyRazorpayPayment(
        @AuthenticationPrincipal AuthenticatedUser user,
        @RequestBody(required = false) RazorpayVerifyRequest request,
        HttpServletRequest httpRequest
    ) {
        if (razorpayPaymentService == null || !razorpayPaymentService.isLive()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                "verified", false,
                "message", "Razorpay is not configured on the server."
            ));
        }
        if (request == null
            || request.razorpay_order_id() == null || request.razorpay_order_id().isBlank()
            || request.razorpay_payment_id() == null || request.razorpay_payment_id().isBlank()
            || request.razorpay_signature() == null || request.razorpay_signature().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of(
                "verified", false,
                "message", "Missing required fields: razorpay_order_id, razorpay_payment_id, razorpay_signature."
            ));
        }

        String orderId = request.razorpay_order_id().trim();
        String paymentId = request.razorpay_payment_id().trim();
        boolean valid = razorpayPaymentService.verifySignature(orderId, paymentId, request.razorpay_signature());
        if (!valid) {
            billingService.markPaymentAttemptFailed(user.tenantId(), Provider.RAZORPAY, orderId, false);
            return ResponseEntity.badRequest().body(Map.of(
                "verified", false,
                "message", "Invalid Razorpay payment signature. Payment not verified."
            ));
        }

        // FIN-05: Independently fetch payment status from Razorpay API to confirm captured status
        var paymentOpt = razorpayPaymentService.fetchPayment(paymentId);
        if (paymentOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of(
                "verified", false,
                "message", "Could not confirm payment status with Razorpay. Please try again."
            ));
        }
        var payment = paymentOpt.get();
        if (!orderId.equals(payment.orderId())) {
            billingService.markPaymentAttemptFailed(user.tenantId(), Provider.RAZORPAY, orderId, false);
            return ResponseEntity.badRequest().body(Map.of(
                "verified", false,
                "message", "Payment does not match the expected order."
            ));
        }
        if (!"captured".equalsIgnoreCase(payment.status())) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                "verified", false,
                "status", payment.status(),
                "message", "Payment is not captured yet (status: " + payment.status() + ")."
            ));
        }

        // Authoritative tenant, amount, currency & billing cycle are loaded from DB (never from client)
        var updated = billingService.settleVerifiedRazorpayOrder(
            user.tenantId(),
            user.userId(),
            orderId,
            paymentId,
            payment.amountPaise(),
            payment.currency(),
            httpRequest.getRemoteAddr()
        );
        return ResponseEntity.ok(Map.of(
            "verified", true,
            "orderId", orderId,
            "paymentId", paymentId,
            "subscription", updated
        ));
    }

    @GetMapping("/subscription")
    public SubscriptionDetailsResponse getSubscription(@AuthenticationPrincipal AuthenticatedUser user) {
        return billingService.getDetails(user.tenantId());
    }

    @PostMapping("/cancel")
    @PreAuthorize("hasAnyRole('OWNER', 'ADMIN')")
    public SubscriptionDetailsResponse cancel(
        @AuthenticationPrincipal AuthenticatedUser user,
        HttpServletRequest httpRequest
    ) {
        return billingService.cancel(user.tenantId(), user.userId(), httpRequest.getRemoteAddr());
    }

    public ResponseEntity<Map<String, String>> webhook(String provider, String signature, String rawBody) {
        return webhook(provider, null, signature, null, rawBody);
    }

    @PostMapping("/webhooks/{provider}")
    public ResponseEntity<Map<String, String>> webhook(
        @PathVariable String provider,
        @RequestHeader(value = "X-Razorpay-Signature", required = false) String razorpaySignature,
        @RequestHeader(value = SIGNATURE_HEADER, required = false) String nexerpSignature,
        @RequestHeader(value = "X-Razorpay-Event-Id", required = false) String razorpayEventId,
        @RequestBody String rawBody
    ) {
        String signature = (razorpaySignature != null && !razorpaySignature.isBlank())
            ? razorpaySignature
            : nexerpSignature;
        verifyWebhookSignature(rawBody, signature);
        WebhookEventRequest event;
        try {
            event = objectMapper.readValue(rawBody, WebhookEventRequest.class);
        } catch (Exception ex) {
            throw new UnauthorizedException("Invalid webhook payload");
        }
        String dedupEventId = (razorpayEventId != null && !razorpayEventId.isBlank())
            ? razorpayEventId.trim()
            : event.referenceId();
        if (dedupEventId == null || dedupEventId.isBlank()) {
            throw new UnauthorizedException("Missing webhook event ID for replay protection");
        }
        billingService.handleWebhook(provider, new WebhookEventRequest(
            event.eventType(), event.externalSubscriptionId(), dedupEventId
        ));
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
