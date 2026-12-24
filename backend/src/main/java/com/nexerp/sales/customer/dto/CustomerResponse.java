package com.nexerp.sales.customer.dto;

import com.nexerp.sales.customer.entity.Customer;

import java.time.OffsetDateTime;
import java.util.UUID;

public record CustomerResponse(
    UUID id,
    UUID tenantId,
    String code,
    String name,
    String email,
    String phone,
    String address,
    Customer.Status status,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt
) {
    public static CustomerResponse from(Customer customer) {
        return new CustomerResponse(
            customer.getId(),
            customer.getTenant().getId(),
            customer.getCode(),
            customer.getName(),
            customer.getEmail(),
            customer.getPhone(),
            customer.getAddress(),
            customer.getStatus(),
            customer.getCreatedAt(),
            customer.getUpdatedAt()
        );
    }
}
