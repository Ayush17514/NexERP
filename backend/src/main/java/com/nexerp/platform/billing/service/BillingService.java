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
import com.nexerp.platform.billing.entity.ProcessedBillingEvent;
import com.nexerp.platform.billing.entity.TenantSubscription;
import com.nexerp.platform.billing.entity.TenantSubscription.BillingCycle;
import com.nexerp.platform.billing.entity.TenantSubscription.Provider;
import com.nexerp.platform.billing.entity.TenantSubscription.Status;
import com.nexerp.platform.billing.repository.BillingInvoiceRepository;
import com.nexerp.platform.billing.repository.PaymentTransactionRepository;
import com.nexerp.platform.billing.repository.ProcessedBillingEventRepository;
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
    private ExchangeRateService exchangeRateService;
    private ProcessedBillingEventRepository processedBillingEventRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setProcessedBillingEventRepository(ProcessedBillingEventRepository processedBillingEventRepository) {
        this.processedBillingEventRepository = processedBillingEventRepository;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setExchangeRateService(ExchangeRateService exchangeRateService) {
        this.exchangeRateService = exchangeRateService;
    }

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
        BigDecimal fxRate = exchangeRateService != null
            ? exchangeRateService.getRate(currency)
            : exchangeRateFor(currency);
        BigDecimal displayAmount = chargeUsd.multiply(fxRate).setScale(2, RoundingMode.HALF_UP);
        long amountPaise = displayAmount.multiply(new BigDecimal("100"))
            .setScale(0, RoundingMode.HALF_UP)
            .longValue();
        if (amountPaise < 100L) {
            throw new BadRequestException("Minimum Razorpay order amount is 100 paise (INR 1.00).");
        }

        String desc = "NexERP " + moduleSummary.activeCount() + " active modules (" + cycle.name() + " bill)";
        BillingInvoice open = invoiceRepository.findOpenByTenantIdForUpdate(tenantId).orElse(null);
        if (open != null) {
            open.updateOpenBill(cycle, displayAmount, desc);
            open.setUpgradeModules(null);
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
                displayAmount,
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

    /**
     * Prepares a dedicated Razorpay order for adding one or more paid modules together.
     * Works both mid-cycle on an ACTIVE plan AND on CANCELED / PAST_DUE / expired plans.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PreparedOrder prepareModuleUpgradeOrder(UUID tenantId, String moduleCode) {
        return prepareModuleUpgradeOrder(tenantId, List.of(moduleCode == null ? "" : moduleCode));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PreparedOrder prepareModuleUpgradeOrder(UUID tenantId, List<String> moduleCodes) {
        Tenant tenant = requireTenant(tenantId);
        TenantSubscription sub = subscriptionRepository.findByTenantIdForUpdate(tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Subscription not found"));
        OffsetDateTime now = OffsetDateTime.now();
        boolean activePaid = isPaidThroughCurrentPeriod(sub, now);

        List<com.nexerp.platform.module.entity.ErpModule> toEnable =
            moduleSubscriptionService.resolveInactiveUpgradeModules(tenantId, moduleCodes);
        if (toEnable.isEmpty()) {
            throw new ConflictException("Selected module(s) are already active for your organization.");
        }

        BigDecimal totalUsd = toEnable.stream()
            .map(com.nexerp.platform.module.entity.ErpModule::getMonthlyPrice)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);
        if (totalUsd.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Selected module requires no payment.");
        }

        String currency = tenant.getCurrency() == null || tenant.getCurrency().isBlank()
            ? "INR"
            : tenant.getCurrency().trim().toUpperCase(Locale.ROOT);
        BigDecimal fxRate = exchangeRateService != null
            ? exchangeRateService.getRate(currency)
            : exchangeRateFor(currency);
        BigDecimal displayAmount = totalUsd.multiply(fxRate).setScale(2, RoundingMode.HALF_UP);
        long amountPaise = displayAmount.multiply(new BigDecimal("100"))
            .setScale(0, RoundingMode.HALF_UP)
            .longValue();
        if (amountPaise < 100L) {
            throw new BadRequestException("Minimum Razorpay order amount is 100 paise (INR 1.00).");
        }

        String codes = toEnable.stream()
            .map(com.nexerp.platform.module.entity.ErpModule::getCode)
            .collect(java.util.stream.Collectors.joining(","));
        String names = toEnable.stream()
            .map(com.nexerp.platform.module.entity.ErpModule::getName)
            .collect(java.util.stream.Collectors.joining(", "));
        String desc = "NexERP module upgrade: " + names;
        OffsetDateTime periodEnd = activePaid && sub.getCurrentPeriodEnd() != null
            ? sub.getCurrentPeriodEnd()
            : now.plusMonths(1);

        // Reuse any existing OPEN invoice to respect uq_billing_invoices_one_open_per_tenant (V12)
        BillingInvoice upgradeBill = invoiceRepository.findOpenByTenantIdForUpdate(tenantId).orElse(null);
        if (upgradeBill != null) {
            upgradeBill.updateOpenBill(BillingCycle.MONTHLY, displayAmount, desc);
        } else {
            String invoiceNumber = sequenceService.nextNumber(tenantId, "SAAS");
            upgradeBill = new BillingInvoice(
                tenant,
                invoiceNumber,
                desc,
                BillingCycle.MONTHLY,
                Provider.RAZORPAY,
                currency,
                displayAmount,
                BillingInvoice.Status.OPEN,
                null,
                null
            );
        }
        upgradeBill.setUpgradeModules(codes);
        upgradeBill.setPeriod(now, periodEnd, now);
        upgradeBill = invoiceRepository.save(upgradeBill);

        return new PreparedOrder(upgradeBill, BillingCycle.MONTHLY, displayAmount, amountPaise, currency);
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
        markPaymentAttemptFailed(null, provider, externalOrderId, expired);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void markPaymentAttemptFailed(UUID tenantId, Provider provider, String externalOrderId, boolean expired) {
        paymentTransactionRepository.findForUpdateByProviderAndOrderId(provider, externalOrderId)
            .ifPresent(tx -> {
                if (tenantId != null && !tx.getTenant().getId().equals(tenantId)) {
                    throw new UnauthorizedException("Order does not belong to this organization");
                }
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
     * Always requires captured amount (paise) and currency from Razorpay's API.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SubscriptionDetailsResponse settleVerifiedRazorpayOrder(
        UUID tenantId,
        UUID actorUserId,
        String orderId,
        String paymentId,
        long capturedAmountPaise,
        String capturedCurrency,
        String ipAddress
    ) {
        if (capturedAmountPaise < 100L || capturedCurrency == null || capturedCurrency.isBlank()) {
            throw new BadRequestException("Verified captured amount and currency are required to settle payment");
        }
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

        // FIN-05: verify captured amount and currency match the authoritative server-created order
        long expectedPaise = tx.getAmount().multiply(new BigDecimal("100"))
            .setScale(0, RoundingMode.HALF_UP)
            .longValue();
        if (capturedAmountPaise != expectedPaise) {
            throw new BadRequestException("Captured payment amount does not match expected order amount");
        }
        if (!capturedCurrency.trim().equalsIgnoreCase(tx.getCurrency())) {
            throw new BadRequestException("Captured payment currency does not match expected order currency");
        }

        BillingInvoice bill = tx.getInvoice();
        // Close FIN-03 double-settlement bug: never overwrite externalReference on an already-PAID invoice
        if (bill.getStatus() == BillingInvoice.Status.PAID) {
            throw new ConflictException(
                "Invoice " + bill.getInvoiceNumber() + " has already been settled. If you were charged twice, please contact support for a refund."
            );
        }
        // HIGH-08: prevent a stale MONTHLY order from granting an ANNUAL subscription after an OPEN invoice overwrite
        if (bill.getAmount().compareTo(tx.getAmount()) != 0) {
            throw new ConflictException(
                "This payment order is stale because the pending bill amount changed. Please start a new payment."
            );
        }
        BillingCycle authoritativeCycle = bill.getBillingCycle();
        BigDecimal authoritativeAmount = tx.getAmount();
        OffsetDateTime now = OffsetDateTime.now();

        // Module purchase / upgrade invoice: activate ONLY the exact paid module codes.
        // Preserves existing period end if already ACTIVE; otherwise activates for 1 month.
        if (bill.getUpgradeModules() != null && !bill.getUpgradeModules().isBlank()) {
            List<String> upgradeCodes = java.util.Arrays.stream(bill.getUpgradeModules().split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
            moduleSubscriptionService.enableModulesAfterUpgradePayment(tenantId, upgradeCodes);

            TenantSubscriptionSummary updatedSummary = moduleSubscriptionService.getSubscriptionSummary(tenantId);
            boolean wasActivePaid = isPaidThroughCurrentPeriod(sub, now);
            sub.setMonthlyTotal(updatedSummary.estimatedMonthlyTotal());
            if (!wasActivePaid) {
                sub.setStatus(Status.ACTIVE);
                sub.setProvider(Provider.RAZORPAY);
                sub.setBillingCycle(BillingCycle.MONTHLY);
                sub.setCurrency(tx.getCurrency());
                sub.setCurrentPeriodEnd(now.plusMonths(1));
                sub.setCanceledAt(null);
                sub.setExternalSubscriptionId(orderId);
            }
            subscriptionRepository.save(sub);

            bill.markPaid(Provider.RAZORPAY, authoritativeCycle, authoritativeAmount, bill.getDescription(), paymentId, now);
            invoiceRepository.save(bill);

            tx.markPaid(paymentId, now);
            paymentTransactionRepository.save(tx);

            auditService.record(
                tenant, actorUserId, "MODULE_UPGRADE_PAID", "BILLING", sub.getId().toString(),
                "Verified Razorpay upgrade payment " + paymentId + " (order " + orderId + ", " + tx.getCurrency() + " "
                    + tx.getAmount().toPlainString() + ") — enabled modules " + upgradeCodes,
                ipAddress
            );

            return buildResponse(tenantId, sub, null);
        }

        OffsetDateTime nextPeriodEnd = authoritativeCycle == BillingCycle.ANNUAL
            ? now.plusYears(1)
            : now.plusMonths(1);

        TenantSubscriptionSummary moduleSummary = moduleSubscriptionService.getSubscriptionSummary(tenantId);
        sub.setBillingCycle(authoritativeCycle);
        sub.setProvider(Provider.RAZORPAY);
        sub.setStatus(Status.ACTIVE);
        sub.setCurrency(tx.getCurrency());
        sub.setMonthlyTotal(moduleSummary.estimatedMonthlyTotal());
        sub.setCurrentPeriodEnd(nextPeriodEnd);
        sub.setCanceledAt(null);
        sub.setExternalSubscriptionId(orderId);
        subscriptionRepository.save(sub);

        String desc = "NexERP " + moduleSummary.activeCount() + " active modules ("
            + authoritativeCycle.name() + " via RAZORPAY — paid " + tx.getCurrency() + " " + tx.getAmount().toPlainString() + ")";
        bill.markPaid(Provider.RAZORPAY, authoritativeCycle, authoritativeAmount, desc, paymentId, now);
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

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SubscriptionDetailsResponse cancel(UUID tenantId, UUID actorUserId, String ipAddress) {
        Tenant tenant = requireTenant(tenantId);
        TenantSubscription sub = subscriptionRepository.findByTenantIdForUpdate(tenantId)
            .or(() -> subscriptionRepository.findByTenant_Id(tenantId))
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
        String normalizedProvider = (providerRaw == null || providerRaw.isBlank())
            ? "UNKNOWN"
            : providerRaw.trim().toUpperCase(Locale.ROOT);
        String normalizedEvent = event.eventType() == null ? "" : event.eventType().trim().toLowerCase(Locale.ROOT);

        // CRIT-05: Deduplicate webhook events via processed_billing_events ledger (blocks replay attacks)
        String eventId = event.referenceId() != null && !event.referenceId().isBlank()
            ? event.referenceId().trim()
            : null;
        if (eventId != null && processedBillingEventRepository != null
            && processedBillingEventRepository.existsByProviderAndEventId(normalizedProvider, eventId)) {
            return;
        }

        TenantSubscription sub = subscriptionRepository
            .findForUpdateByExternalSubscriptionId(event.externalSubscriptionId().trim())
            .or(() -> subscriptionRepository.findByExternalSubscriptionId(event.externalSubscriptionId().trim()))
            .orElseThrow(() -> new ResourceNotFoundException("Subscription not found for webhook"));

        if (!normalizedProvider.equals("UNKNOWN") && !normalizedProvider.equals(sub.getProvider().name())) {
            throw new UnauthorizedException("Webhook provider mismatch for subscription");
        }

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

        if (eventId != null && processedBillingEventRepository != null) {
            processedBillingEventRepository.save(new ProcessedBillingEvent(
                normalizedProvider, eventId, normalizedEvent.isEmpty() ? "unknown" : normalizedEvent
            ));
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
        String currency = tenant.getCurrency() == null || tenant.getCurrency().isBlank()
            ? "INR"
            : tenant.getCurrency().trim().toUpperCase(Locale.ROOT);
        BigDecimal fxRate = exchangeRateService != null
            ? exchangeRateService.getRate(currency)
            : exchangeRateFor(currency);
        BigDecimal chargeInCurrency = chargeUsd.multiply(fxRate).setScale(2, RoundingMode.HALF_UP);
        String desc = "NexERP " + moduleSummary.activeCount() + " active modules (" + sub.getBillingCycle().name() + " bill)";

        if (openOpt.isPresent()) {
            BillingInvoice open = openOpt.get();
            if (open.getAmount().compareTo(chargeInCurrency) != 0 || open.getBillingCycle() != sub.getBillingCycle()) {
                open.updateOpenBill(sub.getBillingCycle(), chargeInCurrency, desc);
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
            currency,
            chargeInCurrency,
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
