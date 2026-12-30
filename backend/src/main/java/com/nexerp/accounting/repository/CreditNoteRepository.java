package com.nexerp.accounting.repository;

import com.nexerp.accounting.entity.CreditNote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface CreditNoteRepository extends JpaRepository<CreditNote, UUID> {
    List<CreditNote> findAllByTenant_IdOrderByCreatedAtDesc(UUID tenantId);

    @Query("SELECT COALESCE(SUM(c.amount), 0) FROM CreditNote c WHERE c.tenant.id = :tenantId AND c.invoice.id = :invoiceId AND c.status = 'ISSUED'")
    BigDecimal sumAmountByTenantIdAndInvoiceId(@Param("tenantId") UUID tenantId, @Param("invoiceId") UUID invoiceId);
}
