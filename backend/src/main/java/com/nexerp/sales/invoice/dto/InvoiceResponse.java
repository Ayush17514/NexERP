package com.nexerp.sales.invoice.dto;

import com.nexerp.sales.invoice.entity.Invoice;
import com.nexerp.sales.invoice.entity.Payment;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record InvoiceResponse(
    UUID id,
    UUID tenantId,
    String invoiceNumber,
    UUID salesOrderId,
    String orderNumber,
    UUID customerId,
    String customerName,
    Invoice.Status status,
    BigDecimal subtotalAmount,
    BigDecimal discountAmount,
    BigDecimal taxRate,
    BigDecimal taxAmount,
    BigDecimal totalAmount,
    BigDecimal amountPaid,
    BigDecimal balanceDue,
    LocalDate dueDate,
    UUID issuedByUserId,
    OffsetDateTime issuedAt,
    List<PaymentResponse> payments
) {
    public static InvoiceResponse from(Invoice invoice, List<Payment> payments) {
        return new InvoiceResponse(
            invoice.getId(),
            invoice.getTenant().getId(),
            invoice.getInvoiceNumber(),
            invoice.getSalesOrder().getId(),
            invoice.getSalesOrder().getOrderNumber(),
            invoice.getCustomer().getId(),
            invoice.getCustomer().getName(),
            invoice.getStatus(),
            invoice.getSubtotalAmount(),
            invoice.getDiscountAmount(),
            invoice.getTaxRate(),
            invoice.getTaxAmount(),
            invoice.getTotalAmount(),
            invoice.getAmountPaid(),
            invoice.getBalanceDue(),
            invoice.getDueDate(),
            invoice.getIssuedByUserId(),
            invoice.getIssuedAt(),
            payments.stream().map(PaymentResponse::from).toList()
        );
    }
}
