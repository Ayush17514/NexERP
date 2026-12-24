package com.nexerp.sales.order.dto;

import com.nexerp.sales.order.entity.SalesOrder;
import com.nexerp.sales.order.entity.SalesOrderItem;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record SalesOrderResponse(
    UUID id,
    UUID tenantId,
    String orderNumber,
    UUID customerId,
    String customerName,
    UUID warehouseId,
    String warehouseCode,
    SalesOrder.Status status,
    BigDecimal subtotalAmount,
    BigDecimal discountAmount,
    BigDecimal taxRate,
    BigDecimal taxAmount,
    BigDecimal totalAmount,
    String notes,
    UUID createdByUserId,
    UUID approvedByUserId,
    OffsetDateTime approvedAt,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt,
    List<OrderItemResponse> items
) {
    public record OrderItemResponse(
        UUID id,
        UUID productId,
        String productSku,
        String productName,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal
    ) {
        public static OrderItemResponse from(SalesOrderItem item) {
            return new OrderItemResponse(
                item.getId(),
                item.getProduct().getId(),
                item.getProduct().getSku(),
                item.getProduct().getName(),
                item.getQuantity(),
                item.getUnitPrice(),
                item.getLineTotal()
            );
        }
    }

    public static SalesOrderResponse from(SalesOrder order, List<SalesOrderItem> items) {
        return new SalesOrderResponse(
            order.getId(),
            order.getTenant().getId(),
            order.getOrderNumber(),
            order.getCustomer().getId(),
            order.getCustomer().getName(),
            order.getWarehouse().getId(),
            order.getWarehouse().getCode(),
            order.getStatus(),
            order.getSubtotalAmount(),
            order.getDiscountAmount(),
            order.getTaxRate(),
            order.getTaxAmount(),
            order.getTotalAmount(),
            order.getNotes(),
            order.getCreatedByUserId(),
            order.getApprovedByUserId(),
            order.getApprovedAt(),
            order.getCreatedAt(),
            order.getUpdatedAt(),
            items.stream().map(OrderItemResponse::from).toList()
        );
    }
}
