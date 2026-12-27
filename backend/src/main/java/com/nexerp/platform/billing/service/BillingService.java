package com.nexerp.platform.billing.service;

import com.nexerp.common.exception.BadRequestException;
import com.nexerp.common.exception.ResourceNotFoundException;
import com.nexerp.common.sequence.DocumentSequenceService;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.billing.dto.BillingDtos.*;
import com.nexerp.platform.billing.entity.BillingInvoice;
import com.nexerp.platform.billing.entity.TenantSubscription;
import com.nexerp.platform.billing.entity.TenantSubscription.BillingCycle;
import com.nexerp.platform.billing.entity.TenantSubscription.Provider;
import com.nexerp.platform.billing.entity.TenantSubscription.Status;
import com.nexerp.platform.billing.repository.BillingInvoiceRepository;
import com.nexerp.platform.billing.repository.TenantSubscriptionRepository;
import com.nexerp.platform.module.dto.ModuleDtos.TenantSubscriptionSummary;
import com.nexerp.platform.module.service.ModuleSubscriptionService;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class BillingService {

    private static final BigDecimal ANNUAL_MULTIPLIER = new BigDecimal("12");
    private static final BigDecimal ANNUAL_DISCOUNT_FACTOR = new BigDecimal("0.80"); // 20% off annual

    private final TenantSubscriptionRepository subscriptionRepository;
    private final BillingInvoiceRepository invoiceRepository;
    private final TenantRepository tenantRepository;
    private final ModuleSubscriptionService moduleSubscriptionService;
    private final DocumentSequenceService sequenceService;
    private final AuditService auditService;

    public BillingService(
        TenantSubscriptionRepository subscriptionRepository,
        BillingInvoiceRepository invoiceRepository,
        TenantRepository tenantRepository,
        ModuleSubscriptionService moduleSubscriptionService,
        DocumentSequenceService sequenceService,
        AuditService auditService
    ) {
        this.subscriptionRepository = subscriptionRepository;
        this.invoiceRepository = invoiceRepository;
        this.tenantRepository = tenantRepository;
        this.moduleSubscriptionService = moduleSubscriptionService;
        this.sequenceService = sequenceService;
        this.auditService = auditService;
    }

    @Transactional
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

        List<BillingInvoiceItem> invoices = invoiceRepository
            .findAllByTenant_IdOrderByIssuedAtDesc(tenantId).stream()
            .map(BillingInvoiceItem::from)
            .toList();

        return toResponse(sub, invoices);
    }

    @Transactional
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

        TenantSubscription sub = subscriptionRepository.findByTenant_Id(tenantId)
            .orElseGet(() -> new TenantSubscription(tenant, tenant.getCurrency(), monthlyTotal, null));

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

        String invoiceNumber = sequenceService.nextNumber(tenantId, "SAAS");
        String desc = "NexERP " + moduleSummary.activeCount() + " active modules ("
            + request.billingCycle().name() + " via " + request.provider().name() + ")";
        invoiceRepository.save(new BillingInvoice(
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
        ));

        auditService.record(
            tenant, actorUserId, "SUBSCRIPTION_ACTIVATED", "BILLING", sub.getId().toString(),
            "Activated " + request.billingCycle() + " via " + request.provider() + " amount " + chargeAmount.toPlainString()
                + " (" + invoiceNumber + ")",
            ipAddress
        );

        List<BillingInvoiceItem> invoices = invoiceRepository
            .findAllByTenant_IdOrderByIssuedAtDesc(tenantId).stream()
            .map(BillingInvoiceItem::from)
            .toList();
        return toResponse(sub, invoices);
    }

    @Transactional
    public SubscriptionDetailsResponse activateVerifiedCashfreePayment(
        UUID tenantId,
        UUID actorUserId,
        String orderId,
        BillingCycle billingCycle,
        BigDecimal paidAmount,
        String paidCurrency,
        String ipAddress
    ) {
        Tenant tenant = requireTenant(tenantId);
        // Idempotent: do not double-invoice if the user refreshes the return URL
        if (invoiceRepository.existsByExternalReference(orderId)) {
            return getDetails(tenantId);
        }

        TenantSubscriptionSummary moduleSummary = moduleSubscriptionService.getSubscriptionSummary(tenantId);
        BigDecimal monthlyTotal = moduleSummary.estimatedMonthlyTotal();
        BigDecimal chargeAmountUsd = billingCycle == BillingCycle.ANNUAL
            ? calculateAnnualTotal(monthlyTotal)
            : monthlyTotal.setScale(2, RoundingMode.HALF_UP);

        TenantSubscription sub = subscriptionRepository.findByTenant_Id(tenantId)
            .orElseGet(() -> new TenantSubscription(tenant, tenant.getCurrency(), monthlyTotal, null));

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

        String invoiceNumber = sequenceService.nextNumber(tenantId, "SAAS");
        String desc = "NexERP " + moduleSummary.activeCount() + " active modules ("
            + billingCycle.name() + " via CASHFREE — paid " + paidCurrency + " " + paidAmount.toPlainString() + ")";
        invoiceRepository.save(new BillingInvoice(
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
        ));

        auditService.record(
            tenant, actorUserId, "SUBSCRIPTION_ACTIVATED", "BILLING", sub.getId().toString(),
            "Verified Cashfree payment " + orderId + " (" + paidCurrency + " " + paidAmount.toPlainString()
                + ") — " + billingCycle + " (" + invoiceNumber + ")",
            ipAddress
        );

        List<BillingInvoiceItem> invoices = invoiceRepository
            .findAllByTenant_IdOrderByIssuedAtDesc(tenantId).stream()
            .map(BillingInvoiceItem::from)
            .toList();
        return toResponse(sub, invoices);
    }

    @Transactional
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

        List<BillingInvoiceItem> invoices = invoiceRepository
            .findAllByTenant_IdOrderByIssuedAtDesc(tenantId).stream()
            .map(BillingInvoiceItem::from)
            .toList();
        return toResponse(sub, invoices);
    }

    @Transactional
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

    public static BigDecimal calculateAnnualTotal(BigDecimal monthlyTotal) {
        return monthlyTotal
            .multiply(ANNUAL_MULTIPLIER)
            .multiply(ANNUAL_DISCOUNT_FACTOR)
            .setScale(2, RoundingMode.HALF_UP);
    }

    private SubscriptionDetailsResponse toResponse(TenantSubscription sub, List<BillingInvoiceItem> invoices) {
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
            invoices
        );
    }

    private Tenant requireTenant(UUID tenantId) {
        return tenantRepository.findById(tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));
    }
}
