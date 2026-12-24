package com.nexerp.inventory.catalog.dto;

import com.nexerp.inventory.catalog.entity.ProductCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProductCategoryRequest(
    @NotBlank(message = "Category name is required")
    @Size(max = 120, message = "Category name must not exceed 120 characters")
    String name,

    @Size(max = 255, message = "Description must not exceed 255 characters")
    String description,

    ProductCategory.Status status
) {
}
