package com.nexerp.platform.billing.service;

import com.nexerp.common.exception.BadRequestException;
import com.nexerp.common.exception.ConflictException;
import com.nexerp.common.exception.ResourceNotFoundException;
import com.nexerp.common.exception.UnauthorizedException;
import com.nexerp.common.sequence.DocumentSequenceService;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.billing.dto.BillingDtos.*;
import com.nexerp.platform.billing.entity.BillingInvoice;
import com.nexerp.platform.billing.entity.PaymentTransaction;
import com.nexerp.platform.billing.entity.TenantSubscription;
import com.nexerp.platform.billing.entity.TenantSubscription.BillingCycle;
import com.nexerp.platform.billing.entity.TenantSubscription.Provider;
import com.nexerp.platform.billing.entity.TenantSubscription.Status;
import com.nexerp.platform.billing.repository.BillingInvoiceRepository;
import com.nexerp.platform.billing.repository.PaymentTransactionRepository;
import com.nexerp.platform.billing.repository.TenantSubscriptionRepository;
import com.nexerp.platform.module.dto.ModuleDtos.TenantSubscriptionSummary;
import com.nexerp.platform.module.service.ModuleSubscriptionService;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Single-gateway (Razorpay) SaaS billing service with strict payment integrity:
 * - Blocks double-payment when a subscription is already ACTIVE for the current period.
 * - Computes all prices strictly server-side from active catalog modules (never trusts client amounts/cycles).
 * - Uses consistent pessimistic row locking (subscription -> payment_tx -> invoice) inside ACID transactions.
 * - Guarantees idempotent settlement so retries/refreshes never double-charge or double-extend periods.
 */
@Service
public class BillingService {

    private static final BigDecimal ANNUAL_MULTIPLIER = new BigDecimal("12");
    private static final BigDecimal ANNUAL_DISCOUNT_FACTOR = new BigDecimal("0.80"); // 20% off annual

    public record PreparedOrder(
        BillingInvoice invoice,
        BillingCycle billingCycle,
        BigDecimal displayAmount,
        long amountPaise,
        String currency
    ) {}

    private final TenantSubscriptionRepository subscriptionRepository;
    private final BillingInvoiceRepository invoiceRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final TenantRepository tenantRepository;
    private final ModuleSubscriptionService moduleSubscriptionService;
    private final DocumentSequenceService sequenceService;
    private final AuditService auditService;

    public BillingService(
        TenantSubscriptionRepository subscriptionRepository,
        BillingInvoiceRepository invoiceRepository,
        PaymentTransactionRepository paymentTransactionRepository,
        TenantRepository tenantRepository,
        ModuleSubscriptionService moduleSubscriptionService,
        DocumentSequenceService sequenceService,
        AuditService auditService
    ) {
        this.subscriptionRepository = subscriptionRepository;
        this.invoiceRepository = invoiceRepository;
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.tenantRepository = tenantRepository;
        this.moduleSubscriptionService = moduleSubscriptionService;
        this.sequenceService = sequenceService;
        this.auditService = auditService;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SubscriptionDetailsResponse getDetails(UUID tenantId) {
        Tenant tenant = requireTenant(tenantId);
        TenantSubscriptionSummary moduleSummary = moduleSubscriptionService.getSubscriptionSummary(tenantId);
        TenantSubscription sub = subscriptionRepository.findByTenant_Id(tenantId)
            .orElseGet(() -> subscriptionRepository.save(new TenantSubscription(
                tenant,
                moduleSummary.currency(),
                moduleSummary.estimatedMonthlyTotal(),
                OffsetDateTime.now().plusDays(14)
            )));

        if (sub.getMonthlyTotal().compareTo(moduleSummary.estimatedMonthlyTotal()) != 0) {
            sub.setMonthlyTotal(moduleSummary.estimatedMonthlyTotal());
            sub = subscriptionRepository.save(sub);
        }

        BillingInvoice pendingBill = ensureOrSyncPendingBill(tenant, sub, moduleSummary);
        return buildResponse(tenantId, sub, pendingBill);
    }

    /**
     * Prepares a Razorpay order strictly from server-side catalog prices.
     * Rejects with 409 Conflict if the tenant already has an ACTIVE, paid subscription
     * covering the current period (prevents accidental or malicious double-payment).
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PreparedOrder prepareRazorpayOrder(UUID tenantId, BillingCycle requestedCycle) {
        Tenant tenant = requireTenant(tenantId);
        BillingCycle cycle = requestedCycle == null ? BillingCycle.MONTHLY : requestedCycle;
        TenantSubscriptionSummary moduleSummary = moduleSubscriptionService.getSubscriptionSummary(tenantId);
        BigDecimal monthlyUsd = moduleSummary.estimatedMonthlyTotal();

        if (monthlyUsd.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("No paid modules are active. Free Platform Core requires no payment.");
        }

        TenantSubscription sub = subscriptionRepository.findByTenantIdForUpdate(tenantId)
            .orElseGet(() -> subscriptionRepository.save(new TenantSubscription(
                tenant,
                moduleSummary.currency(),
                monthlyUsd,
                OffsetDateTime.now().plusDays(14)
            )));

        OffsetDateTime now = OffsetDateTime.now();
        if (isPaidThroughCurrentPeriod(sub, now)) {
            throw new ConflictException(
                "Your subscription is already ACTIVE and paid through "
                    + sub.getCurrentPeriodEnd().toLocalDate()
                    + ". No payment is due right now."
            );
        }

        BigDecimal chargeUsd = cycle == BillingCycle.ANNUAL
            ? calculateAnnualTotal(monthlyUsd)
            : monthlyUsd.setScale(2, RoundingMode.HALF_UP);
        String currency = tenant.getCurrency() == null || tenant.getCurrency().isBlank()
            ? "INR"
            : tenant.getCurrency().trim().toUpperCase(Locale.ROOT);
        BigDecimal displayAmount = convertFromUsd(chargeUsd, currency);
        long amountPaise = displayAmount.multiply(new BigDecimal("100"))
            .setScale(0, RoundingMode.HALF_UP)
            .longValue();
        if (amountPaise < 100L) {
            throw new BadRequestException("Minimum Razorpay order amount is 100 paise (INR 1.00).");
        }

        String desc = "NexERP " + moduleSummary.activeCount() + " active modules (" + cycle.name() + " bill)";
        BillingInvoice open = invoiceRepository.findOpenByTenantIdForUpdate(tenantId).orElse(null);
        if (open != null) {
            open.updateOpenBill(cycle, chargeUsd, desc);
            open = invoiceRepository.save(open);
        } else {
            String invoiceNumber = sequenceService.nextNumber(tenantId, "SAAS");
            open = new BillingInvoice(
                tenant,
                invoiceNumber,
                desc,
                cycle,
                Provider.RAZORPAY,
                currency,
                chargeUsd,
                BillingInvoice.Status.OPEN,
                null,
                null
            );
            OffsetDateTime periodEnd = cycle == BillingCycle.ANNUAL ? now.plusYears(1) : now.plusMonths(1);
            OffsetDateTime dueDate = sub.getTrialEndsAt() != null && sub.getTrialEndsAt().isAfter(now)
                ? sub.getTrialEndsAt()
                : now.plusDays(7);
            open.setPeriod(now, periodEnd, dueDate);
            open = invoiceRepository.save(open);
        }

        return new PreparedOrder(open, cycle, displayAmount, amountPaise, currency);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void recordPaymentInitiated(
        UUID tenantId,
        BillingInvoice invoice,
        Provider provider,
        String externalOrderId,
        BigDecimal amount,
        String currency
    ) {
        Tenant tenant = requireTenant(tenantId);
        PaymentTransaction tx = new PaymentTransaction(tenant, invoice, provider, externalOrderId, amount, currency);
        paymentTransactionRepository.save(tx);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void markPaymentAttemptFailed(Provider provider, String externalOrderId, boolean expired) {
        paymentTransactionRepository.findForUpdateByProviderAndOrderId(provider, externalOrderId)
            .ifPresent(tx -> {
                if (tx.getStatus() == PaymentTransaction.Status.INITIATED) {
                    tx.markFailed(expired ? PaymentTransaction.Status.EXPIRED : PaymentTransaction.Status.FAILED);
                    paymentTransactionRepository.save(tx);
                }
            });
    }

    /**
     * Atomically verifies ownership and settles a verified Razorpay order.
     * Uses authoritative billingCycle, amount, and currency from the server-stored
     * PaymentTransaction + BillingInvoice records — NEVER from the client request.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SubscriptionDetailsResponse settleVerifiedRazorpayOrder(
        UUID tenantId,
        UUID actorUserId,
        String orderId,
        String paymentId,
        String ipAddress
    ) {
        Tenant tenant = requireTenant(tenantId);

        // Consistent lock ordering: subscription -> payment_tx -> invoice
        TenantSubscription sub = subscriptionRepository.findByTenantIdForUpdate(tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Subscription not found"));

        PaymentTransaction tx = paymentTransactionRepository
            .findForUpdateByProviderAndOrderId(Provider.RAZORPAY, orderId)
            .orElseThrow(() -> new BadRequestException("Unknown Razorpay order ID: " + orderId));

        if (!tx.getTenant().getId().equals(tenantId)) {
            throw new UnauthorizedException("Order does not belong to this organization");
        }

        // Strict idempotency: already settled -> return current state without double-invoicing or extending period
        if (tx.getStatus() == PaymentTransaction.Status.PAID || invoiceRepository.existsByExternalReference(paymentId)) {
            return buildResponse(tenantId, sub, invoiceRepository.findByTenant_IdAndStatus(tenantId, BillingInvoice.Status.OPEN).orElse(null));
        }

        BillingInvoice bill = tx.getInvoice();
        BillingCycle authoritativeCycle = bill.getBillingCycle();
        BigDecimal authoritativeUsd = bill.getAmount();
        OffsetDateTime now = OffsetDateTime.now();
        OffsetDateTime nextPeriodEnd = authoritativeCycle == BillingCycle.ANNUAL
            ? now.plusYears(1)
            : now.plusMonths(1);

        TenantSubscriptionSummary moduleSummary = moduleSubscriptionService.getSubscriptionSummary(tenantId);
        sub.setBillingCycle(authoritativeCycle);
        sub.setProvider(Provider.RAZORPAY);
        sub.setStatus(Status.ACTIVE);
        sub.setCurrency(tenant.getCurrency());
        sub.setMonthlyTotal(moduleSummary.estimatedMonthlyTotal());
        sub.setCurrentPeriodEnd(nextPeriodEnd);
        sub.setCanceledAt(null);
        sub.setExternalSubscriptionId(orderId);
        subscriptionRepository.save(sub);

        String desc = "NexERP " + moduleSummary.activeCount() + " active modules ("
            + authoritativeCycle.name() + " via RAZORPAY — paid " + tx.getCurrency() + " " + tx.getAmount().toPlainString() + ")";
        bill.markPaid(Provider.RAZORPAY, authoritativeCycle, authoritativeUsd, desc, paymentId, now);
        bill.setPeriod(now, nextPeriodEnd, bill.getDueDate() != null ? bill.getDueDate() : now);
        bill = invoiceRepository.save(bill);

        tx.markPaid(paymentId, now);
        paymentTransactionRepository.save(tx);

        auditService.record(
            tenant, actorUserId, "SUBSCRIPTION_ACTIVATED", "BILLING", sub.getId().toString(),
            "Verified Razorpay payment " + paymentId + " (order " + orderId + ", " + tx.getCurrency() + " "
                + tx.getAmount().toPlainString() + ") — settled " + bill.getInvoiceNumber() + " (" + authoritativeCycle + ")",
            ipAddress
        );

        return buildResponse(tenantId, sub, null);
    }

    /**
     * Dev-only simulated checkout fallback. Blocked by BillingController whenever Razorpay is live.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SubscriptionDetailsResponse checkout(
        UUID tenantId,
        UUID actorUserId,
        CheckoutRequest request,
        String ipAddress
    ) {
        Tenant tenant = requireTenant(tenantId);
        TenantSubscriptionSummary moduleSummary = moduleSubscriptionService.getSubscriptionSummary(tenantId);
        BigDecimal monthlyTotal = moduleSummary.estimatedMonthlyTotal();

        TenantSubscription sub = subscriptionRepository.findByTenantIdForUpdate(tenantId)
            .orElseGet(() -> subscriptionRepository.findByTenant_Id(tenantId)
                .orElseGet(() -> new TenantSubscription(tenant, tenant.getCurrency(), monthlyTotal, null)));

        OffsetDateTime now = OffsetDateTime.now();
        if (isPaidThroughCurrentPeriod(sub, now)) {
            throw new ConflictException(
                "Your subscription is already ACTIVE and paid through " + sub.getCurrentPeriodEnd().toLocalDate() + "."
            );
        }

        BigDecimal chargeAmount = request.billingCycle() == BillingCycle.ANNUAL
            ? calculateAnnualTotal(monthlyTotal)
            : monthlyTotal.setScale(2, RoundingMode.HALF_UP);
        OffsetDateTime nextPeriodEnd = request.billingCycle() == BillingCycle.ANNUAL
            ? now.plusYears(1)
            : now.plusMonths(1);
        String externalSubId = "sim_sub_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);

        sub.setBillingCycle(request.billingCycle());
        sub.setProvider(Provider.SIMULATED);
        sub.setStatus(Status.ACTIVE);
        sub.setCurrency(tenant.getCurrency());
        sub.setMonthlyTotal(monthlyTotal);
        sub.setCurrentPeriodEnd(nextPeriodEnd);
        sub.setCanceledAt(null);
        sub.setExternalSubscriptionId(externalSubId);
        subscriptionRepository.save(sub);

        String desc = "NexERP " + moduleSummary.activeCount() + " active modules ("
            + request.billingCycle().name() + " via SIMULATED)";
        BillingInvoice settled = invoiceRepository.findOpenByTenantIdForUpdate(tenantId).orElse(null);
        String invoiceNumber;
        if (settled != null) {
            settled.markPaid(Provider.SIMULATED, request.billingCycle(), chargeAmount, desc, externalSubId, now);
            settled.setPeriod(now, nextPeriodEnd, settled.getDueDate() != null ? settled.getDueDate() : now);
            invoiceRepository.save(settled);
            invoiceNumber = settled.getInvoiceNumber();
        } else {
            invoiceNumber = sequenceService.nextNumber(tenantId, "SAAS");
            BillingInvoice created = new BillingInvoice(
                tenant, invoiceNumber, desc, request.billingCycle(), Provider.SIMULATED,
                tenant.getCurrency(), chargeAmount, BillingInvoice.Status.PAID, externalSubId, now
            );
            created.setPeriod(now, nextPeriodEnd, now);
            invoiceRepository.save(created);
        }

        auditService.record(
            tenant, actorUserId, "SUBSCRIPTION_ACTIVATED", "BILLING", sub.getId().toString(),
            "Simulated " + request.billingCycle() + " amount " + chargeAmount.toPlainString() + " (" + invoiceNumber + ")",
            ipAddress
        );

        return buildResponse(tenantId, sub, null);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SubscriptionDetailsResponse cancel(UUID tenantId, UUID actorUserId, String ipAddress) {
        Tenant tenant = requireTenant(tenantId);
        TenantSubscription sub = subscriptionRepository.findByTenant_Id(tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Subscription not found"));

        if (sub.getStatus() == Status.CANCELED) {
            throw new BadRequestException("Subscription is already canceled");
        }

        sub.setStatus(Status.CANCELED);
        sub.setCanceledAt(OffsetDateTime.now());
        subscriptionRepository.save(sub);

        auditService.record(
            tenant, actorUserId, "SUBSCRIPTION_CANCELED", "BILLING", sub.getId().toString(),
            "Canceled subscription " + sub.getExternalSubscriptionId(),
            ipAddress
        );

        return buildResponse(tenantId, sub, null);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void handleWebhook(String providerRaw, WebhookEventRequest event) {
        if (event == null || event.externalSubscriptionId() == null || event.externalSubscriptionId().isBlank()) {
            throw new BadRequestException("Missing externalSubscriptionId in webhook payload");
        }
        String normalizedEvent = event.eventType() == null ? "" : event.eventType().trim().toLowerCase(Locale.ROOT);
        TenantSubscription sub = subscriptionRepository
            .findByExternalSubscriptionId(event.externalSubscriptionId().trim())
            .orElseThrow(() -> new ResourceNotFoundException("Subscription not found for webhook"));

        switch (normalizedEvent) {
            case "payment_succeeded", "invoice.paid", "subscription.charged" -> {
                sub.setStatus(Status.ACTIVE);
                sub.setCanceledAt(null);
                sub.setCurrentPeriodEnd(
                    sub.getBillingCycle() == BillingCycle.ANNUAL
                        ? OffsetDateTime.now().plusYears(1)
                        : OffsetDateTime.now().plusMonths(1)
                );
                subscriptionRepository.save(sub);
            }
            case "payment_failed", "invoice.payment_failed" -> {
                sub.setStatus(Status.PAST_DUE);
                subscriptionRepository.save(sub);
            }
            case "subscription_canceled", "customer.subscription.deleted" -> {
                sub.setStatus(Status.CANCELED);
                sub.setCanceledAt(OffsetDateTime.now());
                subscriptionRepository.save(sub);
            }
            default -> {
                // Ignore unknown event types cleanly to avoid webhook retry storms
            }
        }
    }

    public static boolean isPaidThroughCurrentPeriod(TenantSubscription sub, OffsetDateTime now) {
        return sub.getStatus() == Status.ACTIVE
            && sub.getCurrentPeriodEnd() != null
            && sub.getCurrentPeriodEnd().isAfter(now);
    }

    public static BigDecimal exchangeRateFor(String currency) {
        return switch (currency == null ? "USD" : currency.trim().toUpperCase(Locale.ROOT)) {
            case "INR" -> new BigDecimal("85.00");
            case "EUR" -> new BigDecimal("0.92");
            case "GBP" -> new BigDecimal("0.79");
            default -> BigDecimal.ONE;
        };
    }

    public static BigDecimal convertFromUsd(BigDecimal usdAmount, String currency) {
        return usdAmount.multiply(exchangeRateFor(currency)).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal calculateAnnualTotal(BigDecimal monthlyTotal) {
        return monthlyTotal
            .multiply(ANNUAL_MULTIPLIER)
            .multiply(ANNUAL_DISCOUNT_FACTOR)
            .setScale(2, RoundingMode.HALF_UP);
    }

    private BillingInvoice ensureOrSyncPendingBill(
        Tenant tenant,
        TenantSubscription sub,
        TenantSubscriptionSummary moduleSummary
    ) {
        OffsetDateTime now = OffsetDateTime.now();
        boolean paymentDue = !isPaidThroughCurrentPeriod(sub, now)
            && sub.getStatus() != Status.CANCELED;

        Optional<BillingInvoice> openOpt = invoiceRepository.findByTenant_IdAndStatus(tenant.getId(), BillingInvoice.Status.OPEN);
        if (!paymentDue || moduleSummary.estimatedMonthlyTotal().compareTo(BigDecimal.ZERO) <= 0) {
            return openOpt.orElse(null);
        }

        BigDecimal chargeUsd = sub.getBillingCycle() == BillingCycle.ANNUAL
            ? calculateAnnualTotal(moduleSummary.estimatedMonthlyTotal())
            : moduleSummary.estimatedMonthlyTotal().setScale(2, RoundingMode.HALF_UP);
        String desc = "NexERP " + moduleSummary.activeCount() + " active modules (" + sub.getBillingCycle().name() + " bill)";

        if (openOpt.isPresent()) {
            BillingInvoice open = openOpt.get();
            if (open.getAmount().compareTo(chargeUsd) != 0 || open.getBillingCycle() != sub.getBillingCycle()) {
                open.updateOpenBill(sub.getBillingCycle(), chargeUsd, desc);
                open = invoiceRepository.save(open);
            }
            return open;
        }

        String invoiceNumber = sequenceService.nextNumber(tenant.getId(), "SAAS");
        BillingInvoice pending = new BillingInvoice(
            tenant,
            invoiceNumber,
            desc,
            sub.getBillingCycle(),
            Provider.RAZORPAY,
            tenant.getCurrency(),
            chargeUsd,
            BillingInvoice.Status.OPEN,
            null,
            null
        );
        OffsetDateTime dueDate = sub.getTrialEndsAt() != null && sub.getTrialEndsAt().isAfter(now)
            ? sub.getTrialEndsAt()
            : now.plusDays(7);
        OffsetDateTime periodEnd = sub.getBillingCycle() == BillingCycle.ANNUAL
            ? now.plusYears(1)
            : now.plusMonths(1);
        pending.setPeriod(now, periodEnd, dueDate);
        return invoiceRepository.save(pending);
    }

    private SubscriptionDetailsResponse buildResponse(
        UUID tenantId,
        TenantSubscription sub,
        BillingInvoice pendingBill
    ) {
        List<BillingInvoiceItem> allInvoices = invoiceRepository
            .findAllByTenant_IdOrderByIssuedAtDesc(tenantId).stream()
            .map(BillingInvoiceItem::from)
            .toList();
        BillingInvoiceItem pendingItem = pendingBill != null
            ? BillingInvoiceItem.from(pendingBill)
            : allInvoices.stream().filter(i -> i.status() == BillingInvoice.Status.OPEN).findFirst().orElse(null);
        List<BillingInvoiceItem> history = allInvoices.stream()
            .filter(i -> i.status() != BillingInvoice.Status.OPEN)
            .toList();

        return new SubscriptionDetailsResponse(
            sub.getStatus(),
            sub.getBillingCycle(),
            sub.getProvider(),
            sub.getCurrency(),
            sub.getMonthlyTotal(),
            calculateAnnualTotal(sub.getMonthlyTotal()),
            sub.getTrialEndsAt(),
            sub.getCurrentPeriodEnd(),
            sub.getCanceledAt(),
            sub.getExternalSubscriptionId(),
            pendingItem,
            history
        );
    }

    private Tenant requireTenant(UUID tenantId) {
        return tenantRepository.findById(tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));
    }
}
