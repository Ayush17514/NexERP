package com.nexerp.platform.billing.repository;

import com.nexerp.platform.billing.entity.BillingInvoice;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BillingInvoiceRepository extends JpaRepository<BillingInvoice, UUID> {
    List<BillingInvoice> findAllByTenant_IdOrderByIssuedAtDesc(UUID tenantId);
    boolean existsByExternalReference(String externalReference);
    Optional<BillingInvoice> findByTenant_IdAndStatus(UUID tenantId, BillingInvoice.Status status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM BillingInvoice i WHERE i.tenant.id = :tenantId AND i.status = 'OPEN'")
    Optional<BillingInvoice> findOpenByTenantIdForUpdate(@Param("tenantId") UUID tenantId);
}
