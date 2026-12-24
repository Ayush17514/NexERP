package com.nexerp.sales.invoice.dto;

import com.nexerp.sales.invoice.entity.Payment;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record PaymentResponse(
    UUID id,
    UUID tenantId,
    UUID invoiceId,
    BigDecimal amount,
    Payment.PaymentMethod paymentMethod,
    String referenceNumber,
    String notes,
    UUID recordedByUserId,
    OffsetDateTime paidAt
) {
    public static PaymentResponse from(Payment payment) {
        return new PaymentResponse(
            payment.getId(),
            payment.getTenant().getId(),
            payment.getInvoice().getId(),
            payment.getAmount(),
            payment.getPaymentMethod(),
            payment.getReferenceNumber(),
            payment.getNotes(),
            payment.getRecordedByUserId(),
            payment.getPaidAt()
        );
    }
}
