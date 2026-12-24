package com.nexerp.inventory.stock.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record StockTransferRequest(
    @NotNull(message = "Source warehouse ID is required")
    UUID sourceWarehouseId,

    @NotNull(message = "Destination warehouse ID is required")
    UUID destinationWarehouseId,

    @NotNull(message = "Product ID is required")
    UUID productId,

    @NotNull(message = "Quantity is required")
    @DecimalMin(value = "0.0001", message = "Quantity must be greater than zero")
    BigDecimal quantity,

    @Size(max = 500, message = "Notes must not exceed 500 characters")
    String notes
) {
}
