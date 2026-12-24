package com.nexerp.sales.invoice.repository;

import com.nexerp.sales.invoice.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {
    List<Payment> findAllByTenant_IdAndInvoice_IdOrderByPaidAtDesc(UUID tenantId, UUID invoiceId);
}
