package com.nexerp.inventory.catalog.dto;

import com.nexerp.inventory.catalog.entity.Product;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record UpdateProductRequest(
    UUID categoryId,

    @NotBlank(message = "SKU is required")
    @Size(max = 64, message = "SKU must not exceed 64 characters")
    String sku,

    @NotBlank(message = "Product name is required")
    @Size(max = 150, message = "Product name must not exceed 150 characters")
    String name,

    @Size(max = 500, message = "Description must not exceed 500 characters")
    String description,

    @Size(max = 32, message = "Unit of measure must not exceed 32 characters")
    String unitOfMeasure,

    @NotNull(message = "Unit price is required")
    @DecimalMin(value = "0.0", inclusive = true, message = "Unit price must be non-negative")
    BigDecimal unitPrice,

    @DecimalMin(value = "0.0", inclusive = true, message = "Reorder level must be non-negative")
    BigDecimal reorderLevel,

    Product.Status status
) {
}
