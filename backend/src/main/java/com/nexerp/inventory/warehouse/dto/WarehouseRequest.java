package com.nexerp.inventory.warehouse.dto;

import com.nexerp.inventory.warehouse.entity.Warehouse;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record WarehouseRequest(
    @NotBlank(message = "Warehouse code is required")
    @Size(max = 32, message = "Warehouse code must not exceed 32 characters")
    String code,

    @NotBlank(message = "Warehouse name is required")
    @Size(max = 150, message = "Warehouse name must not exceed 150 characters")
    String name,

    @Size(max = 255, message = "Location must not exceed 255 characters")
    String location,

    Warehouse.Status status
) {
}
