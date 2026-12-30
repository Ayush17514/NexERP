package com.nexerp.procurement.dto;

import com.nexerp.procurement.entity.Supplier;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public class ProcurementDtos {

    public record SupplierRequest(
        @NotBlank @Size(max = 32) String code,
        @NotBlank @Size(max = 150) String name,
        @Email @Size(max = 255) String email,
        @Size(max = 50) String phone,
        @Size(max = 255) String address
    ) {}

    public record SupplierResponse(
        UUID id, String code, String name, String email, String phone, String address, Supplier.Status status
    ) {
        public static SupplierResponse from(Supplier s) {
            return new SupplierResponse(s.getId(), s.getCode(), s.getName(), s.getEmail(), s.getPhone(), s.getAddress(), s.getStatus());
        }
    }

    public record CreatePurchaseOrderRequest(
        @NotNull UUID supplierId,
        @NotNull UUID warehouseId,
        @Size(max = 500) String notes,
        @NotEmpty @jakarta.validation.Valid List<ItemRequest> items
    ) {
        public record ItemRequest(
            @NotNull UUID productId,
            @NotNull @DecimalMin("0.0001") BigDecimal quantity,
            @NotNull @DecimalMin("0.0") BigDecimal unitCost
        ) {}
    }

    public record PurchaseOrderResponse(
        UUID id,
        String poNumber,
        UUID supplierId,
        String supplierName,
        UUID warehouseId,
        String warehouseCode,
        String status,
        BigDecimal totalAmount,
        String notes,
        List<ItemResponse> items
    ) {
        public record ItemResponse(
            UUID id, UUID productId, String productSku, String productName,
            BigDecimal quantity, BigDecimal unitCost, BigDecimal lineTotal
        ) {}
    }
}
