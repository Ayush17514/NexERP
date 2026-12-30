package com.nexerp.platform.billing.entity;

import com.nexerp.platform.tenant.entity.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "tenant_subscriptions")
public class TenantSubscription {

    public enum BillingCycle { MONTHLY, ANNUAL }
    public enum Provider { SIMULATED, STRIPE, RAZORPAY, CASHFREE }
    public enum Status { TRIALING, ACTIVE, PAST_DUE, CANCELED }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false, unique = true)
    private Tenant tenant;

    @Enumerated(EnumType.STRING)
    @Column(name = "billing_cycle", nullable = false, length = 20)
    private BillingCycle billingCycle = BillingCycle.MONTHLY;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Provider provider = Provider.RAZORPAY;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.TRIALING;

    @Column(nullable = false, length = 3)
    private String currency = "USD";

    @Column(name = "monthly_total", nullable = false, precision = 19, scale = 2)
    private BigDecimal monthlyTotal = BigDecimal.ZERO;

    @Column(name = "external_customer_id", length = 120)
    private String externalCustomerId;

    @Column(name = "external_subscription_id", length = 120)
    private String externalSubscriptionId;

    @Column(name = "trial_ends_at")
    private OffsetDateTime trialEndsAt;

    @Column(name = "current_period_end")
    private OffsetDateTime currentPeriodEnd;

    @Column(name = "canceled_at")
    private OffsetDateTime canceledAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected TenantSubscription() {}

    public TenantSubscription(Tenant tenant, String currency, BigDecimal monthlyTotal, OffsetDateTime trialEndsAt) {
        this.tenant = tenant;
        this.currency = currency;
        this.monthlyTotal = monthlyTotal;
        this.billingCycle = BillingCycle.MONTHLY;
        this.provider = Provider.RAZORPAY;
        this.status = Status.TRIALING;
        this.trialEndsAt = trialEndsAt;
        this.currentPeriodEnd = trialEndsAt;
    }

    public boolean isEntitled(OffsetDateTime now) {
        if (status == Status.ACTIVE) {
            return currentPeriodEnd == null || currentPeriodEnd.isAfter(now);
        }
        if (status == Status.TRIALING) {
            return trialEndsAt == null || trialEndsAt.isAfter(now);
        }
        // Cancel-at-period-end (ETH-01): retain paid access until prepaid currentPeriodEnd expires
        if (status == Status.CANCELED && currentPeriodEnd != null && currentPeriodEnd.isAfter(now)) {
            return true;
        }
        return false;
    }

    public UUID getId() { return id; }
    public Tenant getTenant() { return tenant; }
    public BillingCycle getBillingCycle() { return billingCycle; }
    public void setBillingCycle(BillingCycle billingCycle) { this.billingCycle = billingCycle; }
    public Provider getProvider() { return provider; }
    public void setProvider(Provider provider) { this.provider = provider; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public BigDecimal getMonthlyTotal() { return monthlyTotal; }
    public void setMonthlyTotal(BigDecimal monthlyTotal) { this.monthlyTotal = monthlyTotal; }
    public String getExternalCustomerId() { return externalCustomerId; }
    public void setExternalCustomerId(String externalCustomerId) { this.externalCustomerId = externalCustomerId; }
    public String getExternalSubscriptionId() { return externalSubscriptionId; }
    public void setExternalSubscriptionId(String externalSubscriptionId) { this.externalSubscriptionId = externalSubscriptionId; }
    public OffsetDateTime getTrialEndsAt() { return trialEndsAt; }
    public OffsetDateTime getCurrentPeriodEnd() { return currentPeriodEnd; }
    public void setCurrentPeriodEnd(OffsetDateTime currentPeriodEnd) { this.currentPeriodEnd = currentPeriodEnd; }
    public OffsetDateTime getCanceledAt() { return canceledAt; }
    public void setCanceledAt(OffsetDateTime canceledAt) { this.canceledAt = canceledAt; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
}
