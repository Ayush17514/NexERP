package com.nexerp.inventory.stock.dto;

import com.nexerp.inventory.stock.entity.StockBalance;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record StockBalanceResponse(
    UUID id,
    UUID tenantId,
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
    boolean lowStock,
    OffsetDateTime updatedAt
) {
    public static StockBalanceResponse from(StockBalance balance) {
        BigDecimal available = balance.getAvailableQuantity();
        BigDecimal reorderLevel = balance.getProduct().getReorderLevel();
        return new StockBalanceResponse(
            balance.getId(),
            balance.getTenant().getId(),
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
            available.compareTo(reorderLevel) <= 0,
            balance.getUpdatedAt()
        );
    }
}
