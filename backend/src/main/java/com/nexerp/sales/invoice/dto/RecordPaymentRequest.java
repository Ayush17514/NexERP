package com.nexerp.sales.invoice.dto;

import com.nexerp.sales.invoice.entity.Payment;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record RecordPaymentRequest(
    @NotNull(message = "Payment amount is required")
    @DecimalMin(value = "0.0001", message = "Payment amount must be greater than zero")
    BigDecimal amount,

    @NotNull(message = "Payment method is required")
    Payment.PaymentMethod paymentMethod,

    @Size(max = 100)
    String referenceNumber,

    @Size(max = 500)
    String notes
) {
}
