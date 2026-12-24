package com.nexerp.inventory.warehouse.dto;

import com.nexerp.inventory.warehouse.entity.Warehouse;

import java.time.OffsetDateTime;
import java.util.UUID;

public record WarehouseResponse(
    UUID id,
    UUID tenantId,
    String code,
    String name,
    String location,
    Warehouse.Status status,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt
) {
    public static WarehouseResponse from(Warehouse warehouse) {
        return new WarehouseResponse(
            warehouse.getId(),
            warehouse.getTenant().getId(),
            warehouse.getCode(),
            warehouse.getName(),
            warehouse.getLocation(),
            warehouse.getStatus(),
            warehouse.getCreatedAt(),
            warehouse.getUpdatedAt()
        );
    }
}
