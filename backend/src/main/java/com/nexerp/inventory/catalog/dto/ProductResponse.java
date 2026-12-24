package com.nexerp.inventory.catalog.dto;

import com.nexerp.inventory.catalog.entity.Product;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record ProductResponse(
    UUID id,
    UUID tenantId,
    UUID categoryId,
    String categoryName,
    String sku,
    String name,
    String description,
    String unitOfMeasure,
    BigDecimal unitPrice,
    BigDecimal reorderLevel,
    Product.Status status,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt
) {
    public static ProductResponse from(Product product) {
        return new ProductResponse(
            product.getId(),
            product.getTenant().getId(),
            product.getCategory() == null ? null : product.getCategory().getId(),
            product.getCategory() == null ? null : product.getCategory().getName(),
            product.getSku(),
            product.getName(),
            product.getDescription(),
            product.getUnitOfMeasure(),
            product.getUnitPrice(),
            product.getReorderLevel(),
            product.getStatus(),
            product.getCreatedAt(),
            product.getUpdatedAt()
        );
    }
}
