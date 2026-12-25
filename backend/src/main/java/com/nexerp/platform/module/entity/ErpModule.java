package com.nexerp.platform.module.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "erp_modules")
public class ErpModule {

    @Id
    @Column(length = 40)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 255)
    private String description;

    @Column(name = "monthly_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal monthlyPrice;

    @Column(name = "is_core", nullable = false)
    private boolean core;

    @Column(name = "requires_module", length = 40)
    private String requiresModule;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    protected ErpModule() {}

    public ErpModule(String code, String name, String description, BigDecimal monthlyPrice, boolean core, String requiresModule, int sortOrder) {
        this.code = code;
        this.name = name;
        this.description = description;
        this.monthlyPrice = monthlyPrice;
        this.core = core;
        this.requiresModule = requiresModule;
        this.sortOrder = sortOrder;
    }

    public String getCode() { return code; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public BigDecimal getMonthlyPrice() { return monthlyPrice; }
    public boolean isCore() { return core; }
    public String getRequiresModule() { return requiresModule; }
    public int getSortOrder() { return sortOrder; }
}
