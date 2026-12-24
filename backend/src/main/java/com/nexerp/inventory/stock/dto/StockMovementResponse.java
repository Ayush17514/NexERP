package com.nexerp.inventory.stock.dto;

import com.nexerp.inventory.stock.entity.StockMovement;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record StockMovementResponse(
    UUID id,
    UUID tenantId,
    UUID warehouseId,
    String warehouseCode,
    UUID productId,
    String productSku,
    StockMovement.MovementType movementType,
    BigDecimal quantity,
    BigDecimal balanceAfter,
    String referenceType,
    String referenceId,
    String notes,
    UUID performedByUserId,
    OffsetDateTime createdAt
) {
    public static StockMovementResponse from(StockMovement movement) {
        return new StockMovementResponse(
            movement.getId(),
            movement.getTenant().getId(),
            movement.getWarehouse().getId(),
            movement.getWarehouse().getCode(),
            movement.getProduct().getId(),
            movement.getProduct().getSku(),
            movement.getMovementType(),
            movement.getQuantity(),
            movement.getBalanceAfter(),
            movement.getReferenceType(),
            movement.getReferenceId(),
            movement.getNotes(),
            movement.getPerformedByUserId(),
            movement.getCreatedAt()
        );
    }
}
