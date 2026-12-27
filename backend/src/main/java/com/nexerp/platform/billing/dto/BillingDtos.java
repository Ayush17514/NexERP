package com.nexerp.platform.billing.dto;

import com.nexerp.platform.billing.entity.BillingInvoice;
import com.nexerp.platform.billing.entity.TenantSubscription;
import com.nexerp.platform.billing.entity.TenantSubscription.BillingCycle;
import com.nexerp.platform.billing.entity.TenantSubscription.Provider;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class BillingDtos {

    private BillingDtos() {}

    public record CheckoutRequest(
        @NotNull BillingCycle billingCycle,
        @NotNull Provider provider
    ) {}

    public record BillingInvoiceItem(
        UUID id,
        String invoiceNumber,
        String description,
        BillingCycle billingCycle,
        Provider provider,
        String currency,
        BigDecimal amount,
        BillingInvoice.Status status,
        String externalReference,
        OffsetDateTime issuedAt,
        OffsetDateTime paidAt,
        OffsetDateTime dueDate,
        OffsetDateTime periodStart,
        OffsetDateTime periodEnd
    ) {
        public static BillingInvoiceItem from(BillingInvoice inv) {
            return new BillingInvoiceItem(
                inv.getId(),
                inv.getInvoiceNumber(),
                inv.getDescription(),
                inv.getBillingCycle(),
                inv.getProvider(),
                inv.getCurrency(),
                inv.getAmount(),
                inv.getStatus(),
                inv.getExternalReference(),
                inv.getIssuedAt(),
                inv.getPaidAt(),
                inv.getDueDate(),
                inv.getPeriodStart(),
                inv.getPeriodEnd()
            );
        }
    }

    public record SubscriptionDetailsResponse(
        TenantSubscription.Status status,
        BillingCycle billingCycle,
        Provider provider,
        String currency,
        BigDecimal monthlyTotal,
        BigDecimal effectiveAnnualTotal,
        OffsetDateTime trialEndsAt,
        OffsetDateTime currentPeriodEnd,
        OffsetDateTime canceledAt,
        String externalSubscriptionId,
        BillingInvoiceItem pendingBill,
        List<BillingInvoiceItem> invoices
    ) {}

    public record WebhookEventRequest(
        String eventType,
        String externalSubscriptionId,
        String referenceId
    ) {}
}
