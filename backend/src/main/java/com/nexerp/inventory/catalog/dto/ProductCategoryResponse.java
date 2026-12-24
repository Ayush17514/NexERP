package com.nexerp.inventory.catalog.dto;

import com.nexerp.inventory.catalog.entity.ProductCategory;

import java.time.OffsetDateTime;
import java.util.UUID;

public record ProductCategoryResponse(
    UUID id,
    UUID tenantId,
    String name,
    String description,
    ProductCategory.Status status,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt
) {
    public static ProductCategoryResponse from(ProductCategory category) {
        return new ProductCategoryResponse(
            category.getId(),
            category.getTenant().getId(),
            category.getName(),
            category.getDescription(),
            category.getStatus(),
            category.getCreatedAt(),
            category.getUpdatedAt()
        );
    }
}
