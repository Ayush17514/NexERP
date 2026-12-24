package com.nexerp.sales.invoice.dto;

import java.time.LocalDate;

public record GenerateInvoiceRequest(
    LocalDate dueDate
) {
}
