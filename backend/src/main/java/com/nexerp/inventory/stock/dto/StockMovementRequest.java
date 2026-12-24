package com.nexerp.inventory.stock.dto;

import com.nexerp.inventory.stock.entity.StockMovement;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record StockMovementRequest(
    @NotNull(message = "Warehouse ID is required")
    UUID warehouseId,

    @NotNull(message = "Product ID is required")
    UUID productId,

    @NotNull(message = "Movement type is required")
    StockMovement.MovementType movementType,

    @NotNull(message = "Quantity is required")
    @DecimalMin(value = "0.0001", message = "Quantity must be greater than zero")
    BigDecimal quantity,

    @Size(max = 50, message = "Reference type must not exceed 50 characters")
    String referenceType,

    @Size(max = 100, message = "Reference ID must not exceed 100 characters")
    String referenceId,

    @Size(max = 500, message = "Notes must not exceed 500 characters")
    String notes
) {
}
