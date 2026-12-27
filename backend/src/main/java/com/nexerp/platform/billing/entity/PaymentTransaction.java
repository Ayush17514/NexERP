package com.nexerp.platform.billing.entity;

import com.nexerp.platform.billing.entity.TenantSubscription.Provider;
import com.nexerp.platform.tenant.entity.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Append-only normalized payment ledger (3NF).
 * Every gateway attempt is uniquely constrained by (provider, external_order_id)
 * to guarantee idempotent settlement at the database engine level.
 */
@Entity
@Table(
    name = "payment_transactions",
    uniqueConstraints = @UniqueConstraint(
        name = "uq_payment_tx_provider_order",
        columnNames = {"provider", "external_order_id"}
    )
)
public class PaymentTransaction {

    public enum Status { INITIATED, PAID, FAILED, EXPIRED }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false)
    private BillingInvoice invoice;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Provider provider;

    @Column(name = "external_order_id", nullable = false, length = 120)
    private String externalOrderId;

    @Column(name = "external_payment_id", length = 120)
    private String externalPaymentId;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.INITIATED;

    @Column(name = "verified_at")
    private OffsetDateTime verifiedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected PaymentTransaction() {}

    public PaymentTransaction(
        Tenant tenant,
        BillingInvoice invoice,
        Provider provider,
        String externalOrderId,
        BigDecimal amount,
        String currency
    ) {
        this.tenant = tenant;
        this.invoice = invoice;
        this.provider = provider;
        this.externalOrderId = externalOrderId;
        this.amount = amount;
        this.currency = currency;
        this.status = Status.INITIATED;
    }

    public void markPaid(String externalPaymentId, OffsetDateTime verifiedAt) {
        this.status = Status.PAID;
        this.externalPaymentId = externalPaymentId;
        this.verifiedAt = verifiedAt;
    }

    public void markFailed(Status terminalStatus) {
        this.status = terminalStatus == Status.EXPIRED ? Status.EXPIRED : Status.FAILED;
    }

    public UUID getId() { return id; }
    public Tenant getTenant() { return tenant; }
    public BillingInvoice getInvoice() { return invoice; }
    public Provider getProvider() { return provider; }
    public String getExternalOrderId() { return externalOrderId; }
    public String getExternalPaymentId() { return externalPaymentId; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public Status getStatus() { return status; }
    public OffsetDateTime getVerifiedAt() { return verifiedAt; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
