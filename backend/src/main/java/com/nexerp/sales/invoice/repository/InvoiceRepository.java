package com.nexerp.sales.invoice.repository;

import com.nexerp.sales.invoice.entity.Invoice;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {
    List<Invoice> findAllByTenant_IdOrderByIssuedAtDesc(UUID tenantId);
    Optional<Invoice> findByTenant_IdAndId(UUID tenantId, UUID id);
    boolean existsByTenant_IdAndSalesOrder_Id(UUID tenantId, UUID salesOrderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Invoice i WHERE i.tenant.id = :tenantId AND i.id = :id")
    Optional<Invoice> findForUpdateByTenantIdAndId(@Param("tenantId") UUID tenantId, @Param("id") UUID id);
}
