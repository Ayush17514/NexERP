package com.nexerp.platform.billing.controller;

import com.nexerp.common.exception.UnauthorizedException;
import com.nexerp.platform.billing.dto.BillingDtos.*;
import com.nexerp.platform.billing.service.BillingService;
import com.nexerp.platform.billing.service.CashfreePaymentService;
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
    private final CashfreePaymentService cashfreePaymentService;
    private final EmailService emailService;
    private final ObjectMapper objectMapper;
    private final String webhookSecret;

    @org.springframework.beans.factory.annotation.Autowired
    public BillingController(
        BillingService billingService,
        StripeCheckoutService stripeCheckoutService,
        CashfreePaymentService cashfreePaymentService,
        EmailService emailService,
        ObjectMapper objectMapper,
        @Value("${nexerp.billing.webhook-secret:}") String webhookSecret
    ) {
        this.billingService = billingService;
        this.stripeCheckoutService = stripeCheckoutService;
        this.cashfreePaymentService = cashfreePaymentService;
        this.emailService = emailService;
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
            "stripeLive", stripeCheckoutService != null && stripeCheckoutService.isLive(),
            "cashfreeLive", cashfreePaymentService != null && cashfreePaymentService.isLive(),
            "cashfreeEnv", cashfreePaymentService != null ? cashfreePaymentService.getEnvironment() : "sandbox",
            "razorpayLive", false,
            "emailLive", emailService != null && emailService.isLive()
        );
    }

    public record CashfreeOrderRequest(
        String billingCycle,
        String customerPhone,
        String customerName
    ) {}

    @PostMapping("/cashfree/create-order")
    @PreAuthorize("hasAnyRole('OWNER', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> createCashfreeOrder(
        @AuthenticationPrincipal AuthenticatedUser user,
        @RequestBody(required = false) CashfreeOrderRequest request
    ) {
        if (cashfreePaymentService == null || !cashfreePaymentService.isLive()) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                "configured", false,
                "message", "Cashfree is not configured on the server yet. Set NEXERP_CASHFREE_APP_ID and NEXERP_CASHFREE_SECRET_KEY."
            ));
        }
        SubscriptionDetailsResponse details = billingService.getDetails(user.tenantId());
        boolean isAnnual = request != null && "ANNUAL".equalsIgnoreCase(request.billingCycle());
        java.math.BigDecimal usdAmount = isAnnual ? details.effectiveAnnualTotal() : details.monthlyTotal();
        java.math.BigDecimal rate = switch (details.currency().toUpperCase()) {
            case "INR" -> new java.math.BigDecimal("85.00");
            case "EUR" -> new java.math.BigDecimal("0.92");
            case "GBP" -> new java.math.BigDecimal("0.79");
            default -> java.math.BigDecimal.ONE;
        };
        java.math.BigDecimal amount = usdAmount.multiply(rate).setScale(2, java.math.RoundingMode.HALF_UP);
        String cycle = (request != null && "ANNUAL".equalsIgnoreCase(request.billingCycle())) ? "ANNUAL" : "MONTHLY";
        var billingCycleEnum = "ANNUAL".equals(cycle)
            ? com.nexerp.platform.billing.entity.TenantSubscription.BillingCycle.ANNUAL
            : com.nexerp.platform.billing.entity.TenantSubscription.BillingCycle.MONTHLY;
        var pendingBill = billingService.ensurePendingBillForCheckout(user.tenantId(), billingCycleEnum);
        var order = cashfreePaymentService.createOrder(
            user.tenantId().toString(),
            user.email(),
            request != null ? request.customerPhone() : null,
            request != null ? request.customerName() : user.email(),
            amount,
            details.currency(),
            cycle
        );
        if (order.isEmpty()) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.BAD_GATEWAY).body(Map.of(
                "configured", true,
                "message", "Could not create Cashfree payment order. Please verify your Cashfree credentials."
            ));
        }
        billingService.recordPaymentInitiated(
            user.tenantId(),
            pendingBill,
            com.nexerp.platform.billing.entity.TenantSubscription.Provider.CASHFREE,
            order.get().orderId(),
            amount,
            details.currency()
        );
        return ResponseEntity.ok(Map.of(
            "configured", true,
            "orderId", order.get().orderId(),
            "paymentSessionId", order.get().paymentSessionId(),
            "environment", order.get().environment(),
            "amount", amount,
            "currency", details.currency()
        ));
    }

    @GetMapping("/cashfree/verify-order")
    @PreAuthorize("hasAnyRole('OWNER', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> verifyCashfreeOrder(
        @AuthenticationPrincipal AuthenticatedUser user,
        @RequestParam String orderId,
        HttpServletRequest httpRequest
    ) {
        if (cashfreePaymentService == null || !cashfreePaymentService.isLive()) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                "verified", false,
                "message", "Cashfree is not configured on the server."
            ));
        }
        var verifiedOpt = cashfreePaymentService.verifyOrder(orderId);
        if (verifiedOpt.isEmpty()) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.BAD_GATEWAY).body(Map.of(
                "verified", false,
                "message", "Could not verify Cashfree order status."
            ));
        }
        var order = verifiedOpt.get();
        if (!order.tenantIdTag().isEmpty() && !order.tenantIdTag().equals(user.tenantId().toString())) {
            throw new UnauthorizedException("Cashfree order does not belong to this organization");
        }
        if (!"PAID".equalsIgnoreCase(order.orderStatus())) {
            if ("EXPIRED".equalsIgnoreCase(order.orderStatus()) || "TERMINATED".equalsIgnoreCase(order.orderStatus())) {
                billingService.markPaymentAttemptFailed(
                    com.nexerp.platform.billing.entity.TenantSubscription.Provider.CASHFREE,
                    order.orderId(),
                    "EXPIRED".equalsIgnoreCase(order.orderStatus())
                );
            }
            return ResponseEntity.ok(Map.of(
                "verified", false,
                "orderId", order.orderId(),
                "orderStatus", order.orderStatus(),
                "message", "Payment is not completed yet (status: " + order.orderStatus() + ")."
            ));
        }
        var cycle = "ANNUAL".equalsIgnoreCase(order.billingCycleTag())
            ? com.nexerp.platform.billing.entity.TenantSubscription.BillingCycle.ANNUAL
            : com.nexerp.platform.billing.entity.TenantSubscription.BillingCycle.MONTHLY;
        var updated = billingService.activateVerifiedCashfreePayment(
            user.tenantId(),
            user.userId(),
            order.orderId(),
            order.orderId(),
            cycle,
            order.orderAmount(),
            order.orderCurrency(),
            httpRequest.getRemoteAddr()
        );
        return ResponseEntity.ok(Map.of(
            "verified", true,
            "orderId", order.orderId(),
            "orderStatus", order.orderStatus(),
            "orderAmount", order.orderAmount(),
            "orderCurrency", order.orderCurrency(),
            "subscription", updated
        ));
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
