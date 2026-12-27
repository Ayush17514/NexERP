package com.nexerp.platform.billing.repository;

import com.nexerp.platform.billing.entity.BillingInvoice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface BillingInvoiceRepository extends JpaRepository<BillingInvoice, UUID> {
    List<BillingInvoice> findAllByTenant_IdOrderByIssuedAtDesc(UUID tenantId);
    boolean existsByExternalReference(String externalReference);
}
