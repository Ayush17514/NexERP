package com.nexerp.platform.billing.entity;

import com.nexerp.platform.billing.entity.TenantSubscription.BillingCycle;
import com.nexerp.platform.billing.entity.TenantSubscription.Provider;
import com.nexerp.platform.tenant.entity.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "billing_invoices")
public class BillingInvoice {

    public enum Status { OPEN, PAID, VOID }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(name = "invoice_number", nullable = false, length = 50)
    private String invoiceNumber;

    @Column(nullable = false, length = 255)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "billing_cycle", nullable = false, length = 20)
    private BillingCycle billingCycle;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Provider provider;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.PAID;

    @Column(name = "external_reference", length = 120)
    private String externalReference;

    @CreationTimestamp
    @Column(name = "issued_at", nullable = false, updatable = false)
    private OffsetDateTime issuedAt;

    @Column(name = "paid_at")
    private OffsetDateTime paidAt;

    @Column(name = "due_date")
    private OffsetDateTime dueDate;

    @Column(name = "period_start")
    private OffsetDateTime periodStart;

    @Column(name = "period_end")
    private OffsetDateTime periodEnd;

    @Column(name = "upgrade_modules", columnDefinition = "TEXT")
    private String upgradeModules;

    protected BillingInvoice() {}

    public BillingInvoice(
        Tenant tenant,
        String invoiceNumber,
        String description,
        BillingCycle billingCycle,
        Provider provider,
        String currency,
        BigDecimal amount,
        Status status,
        String externalReference,
        OffsetDateTime paidAt
    ) {
        this.tenant = tenant;
        this.invoiceNumber = invoiceNumber;
        this.description = description;
        this.billingCycle = billingCycle;
        this.provider = provider;
        this.currency = currency;
        this.amount = amount;
        this.status = status;
        this.externalReference = externalReference;
        this.paidAt = paidAt;
    }

    public void setPeriod(OffsetDateTime periodStart, OffsetDateTime periodEnd, OffsetDateTime dueDate) {
        this.periodStart = periodStart;
        this.periodEnd = periodEnd;
        this.dueDate = dueDate;
    }

    public void updateOpenBill(BillingCycle billingCycle, BigDecimal amount, String description) {
        if (this.status != Status.OPEN) {
            throw new IllegalStateException("Only OPEN bills can be updated");
        }
        this.billingCycle = billingCycle;
        this.amount = amount;
        this.description = description;
    }

    public void markPaid(
        Provider provider,
        BillingCycle billingCycle,
        BigDecimal amount,
        String description,
        String externalReference,
        OffsetDateTime paidAt
    ) {
        this.provider = provider;
        this.billingCycle = billingCycle;
        this.amount = amount;
        this.description = description;
        this.externalReference = externalReference;
        this.status = Status.PAID;
        this.paidAt = paidAt;
    }

    public void setUpgradeModules(String upgradeModules) {
        this.upgradeModules = upgradeModules;
    }

    public String getUpgradeModules() { return upgradeModules; }
    public UUID getId() { return id; }
    public String getInvoiceNumber() { return invoiceNumber; }
    public String getDescription() { return description; }
    public BillingCycle getBillingCycle() { return billingCycle; }
    public Provider getProvider() { return provider; }
    public String getCurrency() { return currency; }
    public BigDecimal getAmount() { return amount; }
    public Status getStatus() { return status; }
    public String getExternalReference() { return externalReference; }
    public OffsetDateTime getIssuedAt() { return issuedAt; }
    public OffsetDateTime getPaidAt() { return paidAt; }
    public OffsetDateTime getDueDate() { return dueDate; }
    public OffsetDateTime getPeriodStart() { return periodStart; }
    public OffsetDateTime getPeriodEnd() { return periodEnd; }
}
