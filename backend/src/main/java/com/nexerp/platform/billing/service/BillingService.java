package com.nexerp.platform.billing.service;

import com.nexerp.common.exception.BadRequestException;
import com.nexerp.common.exception.ResourceNotFoundException;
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

@Service
public class BillingService {

    private static final BigDecimal ANNUAL_MULTIPLIER = new BigDecimal("12");
    private static final BigDecimal ANNUAL_DISCOUNT_FACTOR = new BigDecimal("0.80"); // 20% off annual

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

        // Keep monthly total synchronized with active modules
        if (sub.getMonthlyTotal().compareTo(moduleSummary.estimatedMonthlyTotal()) != 0) {
            sub.setMonthlyTotal(moduleSummary.estimatedMonthlyTotal());
            sub = subscriptionRepository.save(sub);
        }

        // Maintain at most ONE OPEN pending monthly bill when payment is due
        BillingInvoice pendingBill = ensureOrSyncPendingBill(tenant, sub, moduleSummary);
        return buildResponse(tenantId, sub, pendingBill);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BillingInvoice ensurePendingBillForCheckout(UUID tenantId, BillingCycle cycle) {
        Tenant tenant = requireTenant(tenantId);
        TenantSubscriptionSummary moduleSummary = moduleSubscriptionService.getSubscriptionSummary(tenantId);
        TenantSubscription sub = subscriptionRepository.findByTenantIdForUpdate(tenantId)
            .orElseGet(() -> subscriptionRepository.save(new TenantSubscription(
                tenant,
                moduleSummary.currency(),
                moduleSummary.estimatedMonthlyTotal(),
                OffsetDateTime.now().plusDays(14)
            )));

        BigDecimal chargeUsd = cycle == BillingCycle.ANNUAL
            ? calculateAnnualTotal(moduleSummary.estimatedMonthlyTotal())
            : moduleSummary.estimatedMonthlyTotal().setScale(2, RoundingMode.HALF_UP);
        String desc = "NexERP " + moduleSummary.activeCount() + " active modules (" + cycle.name() + " bill)";
        OffsetDateTime now = OffsetDateTime.now();

        Optional<BillingInvoice> openOpt = invoiceRepository.findOpenByTenantIdForUpdate(tenantId);
        if (openOpt.isPresent()) {
            BillingInvoice open = openOpt.get();
            open.updateOpenBill(cycle, chargeUsd, desc);
            return invoiceRepository.save(open);
        }

        String invoiceNumber = sequenceService.nextNumber(tenantId, "SAAS");
        BillingInvoice created = new BillingInvoice(
            tenant,
            invoiceNumber,
            desc,
            cycle,
            Provider.SIMULATED,
            tenant.getCurrency(),
            chargeUsd,
            BillingInvoice.Status.OPEN,
            null,
            null
        );
        OffsetDateTime periodEnd = cycle == BillingCycle.ANNUAL ? now.plusYears(1) : now.plusMonths(1);
        OffsetDateTime dueDate = sub.getTrialEndsAt() != null && sub.getTrialEndsAt().isAfter(now)
            ? sub.getTrialEndsAt()
            : now.plusDays(7);
        created.setPeriod(now, periodEnd, dueDate);
        return invoiceRepository.save(created);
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

        BigDecimal chargeAmount = request.billingCycle() == BillingCycle.ANNUAL
            ? calculateAnnualTotal(monthlyTotal)
            : monthlyTotal.setScale(2, RoundingMode.HALF_UP);

        TenantSubscription sub = subscriptionRepository.findByTenantIdForUpdate(tenantId)
            .orElseGet(() -> subscriptionRepository.findByTenant_Id(tenantId)
                .orElseGet(() -> new TenantSubscription(tenant, tenant.getCurrency(), monthlyTotal, null)));

        OffsetDateTime now = OffsetDateTime.now();
        OffsetDateTime nextPeriodEnd = request.billingCycle() == BillingCycle.ANNUAL
            ? now.plusYears(1)
            : now.plusMonths(1);

        String externalSubId = request.provider().name().toLowerCase(Locale.ROOT)
            + "_sub_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);

        sub.setBillingCycle(request.billingCycle());
        sub.setProvider(request.provider());
        sub.setStatus(Status.ACTIVE);
        sub.setCurrency(tenant.getCurrency());
        sub.setMonthlyTotal(monthlyTotal);
        sub.setCurrentPeriodEnd(nextPeriodEnd);
        sub.setCanceledAt(null);
        sub.setExternalSubscriptionId(externalSubId);
        subscriptionRepository.save(sub);

        String desc = "NexERP " + moduleSummary.activeCount() + " active modules ("
            + request.billingCycle().name() + " via " + request.provider().name() + ")";

        // Settle the OPEN pending monthly bill in-place so it is removed from pending bills
        BillingInvoice settled = invoiceRepository.findOpenByTenantIdForUpdate(tenantId).orElse(null);
        String invoiceNumber;
        if (settled != null) {
            settled.markPaid(request.provider(), request.billingCycle(), chargeAmount, desc, externalSubId, now);
            settled.setPeriod(now, nextPeriodEnd, settled.getDueDate() != null ? settled.getDueDate() : now);
            invoiceRepository.save(settled);
            invoiceNumber = settled.getInvoiceNumber();
        } else {
            invoiceNumber = sequenceService.nextNumber(tenantId, "SAAS");
            BillingInvoice created = new BillingInvoice(
                tenant,
                invoiceNumber,
                desc,
                request.billingCycle(),
                request.provider(),
                tenant.getCurrency(),
                chargeAmount,
                BillingInvoice.Status.PAID,
                externalSubId,
                now
            );
            created.setPeriod(now, nextPeriodEnd, now);
            invoiceRepository.save(created);
        }

        auditService.record(
            tenant, actorUserId, "SUBSCRIPTION_ACTIVATED", "BILLING", sub.getId().toString(),
            "Activated " + request.billingCycle() + " via " + request.provider() + " amount " + chargeAmount.toPlainString()
                + " (" + invoiceNumber + ")",
            ipAddress
        );

        return buildResponse(tenantId, sub, null);
    }

    /**
     * Atomically verifies and settles a Cashfree payment inside a single ACID transaction
     * with pessimistic row locking on both tenant_subscriptions and billing_invoices.
     * Settling the OPEN monthly bill transitions it to PAID, removing it from pending bills.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SubscriptionDetailsResponse activateVerifiedCashfreePayment(
        UUID tenantId,
        UUID actorUserId,
        String orderId,
        String paymentId,
        BillingCycle billingCycle,
        BigDecimal paidAmount,
        String paidCurrency,
        String ipAddress
    ) {
        Tenant tenant = requireTenant(tenantId);

        // Lock subscription row first to prevent concurrent double-settlement (consistent lock ordering)
        TenantSubscription sub = subscriptionRepository.findByTenantIdForUpdate(tenantId)
            .orElseGet(() -> subscriptionRepository.save(new TenantSubscription(
                tenant, tenant.getCurrency(), BigDecimal.ZERO, null
            )));

        // Strict idempotency check: if already settled, return current state with no duplicate invoice
        Optional<PaymentTransaction> txOpt = paymentTransactionRepository
            .findForUpdateByProviderAndOrderId(Provider.CASHFREE, orderId);
        if (invoiceRepository.existsByExternalReference(orderId)
            || (txOpt.isPresent() && txOpt.get().getStatus() == PaymentTransaction.Status.PAID)) {
            return buildResponse(tenantId, sub, invoiceRepository.findByTenant_IdAndStatus(tenantId, BillingInvoice.Status.OPEN).orElse(null));
        }

        TenantSubscriptionSummary moduleSummary = moduleSubscriptionService.getSubscriptionSummary(tenantId);
        BigDecimal monthlyTotal = moduleSummary.estimatedMonthlyTotal();
        BigDecimal chargeAmountUsd = billingCycle == BillingCycle.ANNUAL
            ? calculateAnnualTotal(monthlyTotal)
            : monthlyTotal.setScale(2, RoundingMode.HALF_UP);

        OffsetDateTime now = OffsetDateTime.now();
        OffsetDateTime nextPeriodEnd = billingCycle == BillingCycle.ANNUAL
            ? now.plusYears(1)
            : now.plusMonths(1);

        sub.setBillingCycle(billingCycle);
        sub.setProvider(Provider.CASHFREE);
        sub.setStatus(Status.ACTIVE);
        sub.setCurrency(tenant.getCurrency());
        sub.setMonthlyTotal(monthlyTotal);
        sub.setCurrentPeriodEnd(nextPeriodEnd);
        sub.setCanceledAt(null);
        sub.setExternalSubscriptionId(orderId);
        subscriptionRepository.save(sub);

        String desc = "NexERP " + moduleSummary.activeCount() + " active modules ("
            + billingCycle.name() + " via CASHFREE — paid " + paidCurrency + " " + paidAmount.toPlainString() + ")";

        // Transition the OPEN pending monthly bill to PAID in-place (clears pending bill!)
        BillingInvoice bill = invoiceRepository.findOpenByTenantIdForUpdate(tenantId).orElse(null);
        String invoiceNumber;
        if (bill != null) {
            bill.markPaid(Provider.CASHFREE, billingCycle, chargeAmountUsd, desc, orderId, now);
            bill.setPeriod(now, nextPeriodEnd, bill.getDueDate() != null ? bill.getDueDate() : now);
            bill = invoiceRepository.save(bill);
            invoiceNumber = bill.getInvoiceNumber();
        } else {
            invoiceNumber = sequenceService.nextNumber(tenantId, "SAAS");
            bill = new BillingInvoice(
                tenant,
                invoiceNumber,
                desc,
                billingCycle,
                Provider.CASHFREE,
                tenant.getCurrency(),
                chargeAmountUsd,
                BillingInvoice.Status.PAID,
                orderId,
                now
            );
            bill.setPeriod(now, nextPeriodEnd, now);
            bill = invoiceRepository.save(bill);
        }

        // Update immutable payment ledger row (or record one if order originated before V12)
        if (txOpt.isPresent()) {
            PaymentTransaction tx = txOpt.get();
            tx.markPaid(paymentId, now);
            paymentTransactionRepository.save(tx);
        } else {
            PaymentTransaction tx = new PaymentTransaction(tenant, bill, Provider.CASHFREE, orderId, paidAmount, paidCurrency);
            tx.markPaid(paymentId, now);
            paymentTransactionRepository.save(tx);
        }

        auditService.record(
            tenant, actorUserId, "SUBSCRIPTION_ACTIVATED", "BILLING", sub.getId().toString(),
            "Verified Cashfree payment " + orderId + " (" + paidCurrency + " " + paidAmount.toPlainString()
                + ") — settled " + invoiceNumber + " (" + billingCycle + ")",
            ipAddress
        );

        return buildResponse(tenantId, sub, null);
    }

    /**
     * Atomically settles a verified Razorpay payment inside a single ACID transaction
     * with pessimistic row locking on tenant_subscriptions, payment_transactions, and billing_invoices.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SubscriptionDetailsResponse activateVerifiedRazorpayPayment(
        UUID tenantId,
        UUID actorUserId,
        String orderId,
        String paymentId,
        BillingCycle billingCycle,
        BigDecimal paidAmount,
        String paidCurrency,
        String ipAddress
    ) {
        Tenant tenant = requireTenant(tenantId);

        TenantSubscription sub = subscriptionRepository.findByTenantIdForUpdate(tenantId)
            .orElseGet(() -> subscriptionRepository.save(new TenantSubscription(
                tenant, tenant.getCurrency(), BigDecimal.ZERO, null
            )));

        Optional<PaymentTransaction> txOpt = paymentTransactionRepository
            .findForUpdateByProviderAndOrderId(Provider.RAZORPAY, orderId);
        if (invoiceRepository.existsByExternalReference(paymentId)
            || (txOpt.isPresent() && txOpt.get().getStatus() == PaymentTransaction.Status.PAID)) {
            return buildResponse(tenantId, sub, invoiceRepository.findByTenant_IdAndStatus(tenantId, BillingInvoice.Status.OPEN).orElse(null));
        }

        TenantSubscriptionSummary moduleSummary = moduleSubscriptionService.getSubscriptionSummary(tenantId);
        BigDecimal monthlyTotal = moduleSummary.estimatedMonthlyTotal();
        BigDecimal chargeAmountUsd = billingCycle == BillingCycle.ANNUAL
            ? calculateAnnualTotal(monthlyTotal)
            : monthlyTotal.setScale(2, RoundingMode.HALF_UP);

        OffsetDateTime now = OffsetDateTime.now();
        OffsetDateTime nextPeriodEnd = billingCycle == BillingCycle.ANNUAL
            ? now.plusYears(1)
            : now.plusMonths(1);

        sub.setBillingCycle(billingCycle);
        sub.setProvider(Provider.RAZORPAY);
        sub.setStatus(Status.ACTIVE);
        sub.setCurrency(tenant.getCurrency());
        sub.setMonthlyTotal(monthlyTotal);
        sub.setCurrentPeriodEnd(nextPeriodEnd);
        sub.setCanceledAt(null);
        sub.setExternalSubscriptionId(orderId);
        subscriptionRepository.save(sub);

        String desc = "NexERP " + moduleSummary.activeCount() + " active modules ("
            + billingCycle.name() + " via RAZORPAY — paid " + paidCurrency + " " + paidAmount.toPlainString() + ")";

        BillingInvoice bill = invoiceRepository.findOpenByTenantIdForUpdate(tenantId).orElse(null);
        String invoiceNumber;
        if (bill != null) {
            bill.markPaid(Provider.RAZORPAY, billingCycle, chargeAmountUsd, desc, paymentId, now);
            bill.setPeriod(now, nextPeriodEnd, bill.getDueDate() != null ? bill.getDueDate() : now);
            bill = invoiceRepository.save(bill);
            invoiceNumber = bill.getInvoiceNumber();
        } else {
            invoiceNumber = sequenceService.nextNumber(tenantId, "SAAS");
            bill = new BillingInvoice(
                tenant,
                invoiceNumber,
                desc,
                billingCycle,
                Provider.RAZORPAY,
                tenant.getCurrency(),
                chargeAmountUsd,
                BillingInvoice.Status.PAID,
                paymentId,
                now
            );
            bill.setPeriod(now, nextPeriodEnd, now);
            bill = invoiceRepository.save(bill);
        }

        if (txOpt.isPresent()) {
            PaymentTransaction tx = txOpt.get();
            tx.markPaid(paymentId, now);
            paymentTransactionRepository.save(tx);
        } else {
            PaymentTransaction tx = new PaymentTransaction(tenant, bill, Provider.RAZORPAY, orderId, paidAmount, paidCurrency);
            tx.markPaid(paymentId, now);
            paymentTransactionRepository.save(tx);
        }

        auditService.record(
            tenant, actorUserId, "SUBSCRIPTION_ACTIVATED", "BILLING", sub.getId().toString(),
            "Verified Razorpay payment " + paymentId + " (order " + orderId + ", " + paidCurrency + " "
                + paidAmount.toPlainString() + ") — settled " + invoiceNumber + " (" + billingCycle + ")",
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

    private BillingInvoice ensureOrSyncPendingBill(
        Tenant tenant,
        TenantSubscription sub,
        TenantSubscriptionSummary moduleSummary
    ) {
        OffsetDateTime now = OffsetDateTime.now();
        boolean periodExpired = sub.getCurrentPeriodEnd() == null || !sub.getCurrentPeriodEnd().isAfter(now);
        boolean paymentDue = sub.getStatus() == Status.TRIALING
            || sub.getStatus() == Status.PAST_DUE
            || (sub.getStatus() == Status.ACTIVE && periodExpired);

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
            Provider.SIMULATED,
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

    public static BigDecimal calculateAnnualTotal(BigDecimal monthlyTotal) {
        return monthlyTotal
            .multiply(ANNUAL_MULTIPLIER)
            .multiply(ANNUAL_DISCOUNT_FACTOR)
            .setScale(2, RoundingMode.HALF_UP);
    }

    private Tenant requireTenant(UUID tenantId) {
        return tenantRepository.findById(tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));
    }
}
