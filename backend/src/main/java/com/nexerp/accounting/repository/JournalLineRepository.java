package com.nexerp.accounting.repository;

import com.nexerp.accounting.entity.JournalLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface JournalLineRepository extends JpaRepository<JournalLine, UUID> {

    @Query("""
        SELECT jl FROM JournalLine jl
        JOIN FETCH jl.account a
        WHERE jl.tenant.id = :tenantId
          AND jl.journalEntry.id = :entryId
    """)
    List<JournalLine> findAllByTenantIdAndEntryIdWithAccount(
        @Param("tenantId") UUID tenantId,
        @Param("entryId") UUID entryId
    );

    @Query("""
        SELECT jl FROM JournalLine jl
        JOIN FETCH jl.account a
        JOIN jl.journalEntry je
        WHERE jl.tenant.id = :tenantId
          AND je.status = com.nexerp.accounting.entity.JournalEntry.Status.POSTED
    """)
    List<JournalLine> findAllPostedByTenantIdWithAccount(@Param("tenantId") UUID tenantId);
}
