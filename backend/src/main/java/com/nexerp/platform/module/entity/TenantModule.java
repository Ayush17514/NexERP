package com.nexerp.platform.module.entity;

import com.nexerp.platform.tenant.entity.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "tenant_modules")
public class TenantModule {

    public enum Status { ACTIVE, DISABLED }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(name = "module_code", nullable = false, length = 40)
    private String moduleCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.ACTIVE;

    @Column(name = "monthly_price_snapshot", nullable = false, precision = 10, scale = 2)
    private BigDecimal monthlyPriceSnapshot;

    @CreationTimestamp
    @Column(name = "enabled_at", nullable = false, updatable = false)
    private OffsetDateTime enabledAt;

    @Column(name = "disabled_at")
    private OffsetDateTime disabledAt;

    protected TenantModule() {}

    public TenantModule(Tenant tenant, String moduleCode, BigDecimal monthlyPriceSnapshot) {
        this.tenant = tenant;
        this.moduleCode = moduleCode;
        this.monthlyPriceSnapshot = monthlyPriceSnapshot;
        this.status = Status.ACTIVE;
    }

    public UUID getId() { return id; }
    public Tenant getTenant() { return tenant; }
    public String getModuleCode() { return moduleCode; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public BigDecimal getMonthlyPriceSnapshot() { return monthlyPriceSnapshot; }
    public void setMonthlyPriceSnapshot(BigDecimal price) { this.monthlyPriceSnapshot = price; }
    public OffsetDateTime getEnabledAt() { return enabledAt; }
    public OffsetDateTime getDisabledAt() { return disabledAt; }
    public void setDisabledAt(OffsetDateTime disabledAt) { this.disabledAt = disabledAt; }
}
