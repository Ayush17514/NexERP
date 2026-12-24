package com.nexerp.inventory.stock.dto;

import com.nexerp.inventory.stock.entity.StockBalance;

import java.math.BigDecimal;
import java.util.UUID;

public record LowStockAlertResponse(
    UUID warehouseId,
    String warehouseCode,
    String warehouseName,
    UUID productId,
    String productSku,
    String productName,
    BigDecimal quantity,
    BigDecimal reservedQuantity,
    BigDecimal availableQuantity,
    BigDecimal reorderLevel,
    BigDecimal shortfall
) {
    public static LowStockAlertResponse from(StockBalance balance) {
        BigDecimal available = balance.getAvailableQuantity();
        BigDecimal reorderLevel = balance.getProduct().getReorderLevel();
        BigDecimal shortfall = reorderLevel.subtract(available).max(BigDecimal.ZERO);
        return new LowStockAlertResponse(
            balance.getWarehouse().getId(),
            balance.getWarehouse().getCode(),
            balance.getWarehouse().getName(),
            balance.getProduct().getId(),
            balance.getProduct().getSku(),
            balance.getProduct().getName(),
            balance.getQuantity(),
            balance.getReservedQuantity(),
            available,
            reorderLevel,
            shortfall
        );
    }
}
