package com.nexerp.inventory.stock.dto;

import com.nexerp.inventory.stock.entity.StockTransfer;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record StockTransferResponse(
    UUID id,
    UUID tenantId,
    UUID sourceWarehouseId,
    String sourceWarehouseCode,
    UUID destinationWarehouseId,
    String destinationWarehouseCode,
    UUID productId,
    String productSku,
    BigDecimal quantity,
    StockTransfer.Status status,
    String notes,
    UUID performedByUserId,
    OffsetDateTime createdAt
) {
    public static StockTransferResponse from(StockTransfer transfer) {
        return new StockTransferResponse(
            transfer.getId(),
            transfer.getTenant().getId(),
            transfer.getSourceWarehouse().getId(),
            transfer.getSourceWarehouse().getCode(),
            transfer.getDestinationWarehouse().getId(),
            transfer.getDestinationWarehouse().getCode(),
            transfer.getProduct().getId(),
            transfer.getProduct().getSku(),
            transfer.getQuantity(),
            transfer.getStatus(),
            transfer.getNotes(),
            transfer.getPerformedByUserId(),
            transfer.getCreatedAt()
        );
    }
}
