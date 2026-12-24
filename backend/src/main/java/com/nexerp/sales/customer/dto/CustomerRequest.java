package com.nexerp.sales.customer.dto;

import com.nexerp.sales.customer.entity.Customer;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CustomerRequest(
    @NotBlank(message = "Customer code is required")
    @Size(max = 32)
    String code,

    @NotBlank(message = "Customer name is required")
    @Size(max = 150)
    String name,

    @Email(message = "Email must be valid")
    @Size(max = 255)
    String email,

    @Size(max = 50)
    String phone,

    @Size(max = 255)
    String address,

    Customer.Status status
) {
}
