package com.nexerp.sales.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record CreateSalesOrderRequest(
    @NotNull(message = "Customer ID is required")
    UUID customerId,

    @NotNull(message = "Warehouse ID is required")
    UUID warehouseId,

    @DecimalMin(value = "0.0", inclusive = true, message = "Discount amount must be non-negative")
    BigDecimal discountAmount,

    @DecimalMin(value = "0.0", inclusive = true, message = "Tax rate must be non-negative")
    @DecimalMax(value = "100.0", inclusive = true, message = "Tax rate cannot exceed 100%")
    BigDecimal taxRate,

    @Size(max = 500)
    String notes,

    @NotEmpty(message = "At least one order item is required")
    @Valid
    List<OrderItemRequest> items
) {
    public record OrderItemRequest(
        @NotNull(message = "Product ID is required")
        UUID productId,

        @NotNull(message = "Quantity is required")
        @DecimalMin(value = "0.0001", message = "Quantity must be greater than zero")
        BigDecimal quantity,

        @DecimalMin(value = "0.0", inclusive = true, message = "Unit price must be non-negative")
        BigDecimal unitPrice
    ) {
    }
}
