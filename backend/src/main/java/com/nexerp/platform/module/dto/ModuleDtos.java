package com.nexerp.platform.module.dto;

import com.nexerp.platform.module.entity.ErpModule;

import java.math.BigDecimal;
import java.util.List;

public class ModuleDtos {

    public record ModuleCatalogItem(
        String code,
        String name,
        String description,
        BigDecimal monthlyPrice,
        boolean core,
        String requiresModule
    ) {
        public static ModuleCatalogItem from(ErpModule m) {
            return new ModuleCatalogItem(
                m.getCode(), m.getName(), m.getDescription(),
                m.getMonthlyPrice(), m.isCore(), m.getRequiresModule()
            );
        }
    }

    public record TenantModuleItem(
        String code,
        String name,
        String description,
        BigDecimal monthlyPrice,
        boolean core,
        String requiresModule,
        boolean enabled
    ) {}

    public record TenantSubscriptionSummary(
        String currency,
        BigDecimal estimatedMonthlyTotal,
        int activeCount,
        List<TenantModuleItem> modules
    ) {}

    public record ToggleModuleRequest(boolean enabled) {}
}
