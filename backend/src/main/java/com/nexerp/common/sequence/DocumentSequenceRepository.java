package com.nexerp.common.sequence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface DocumentSequenceRepository extends JpaRepository<DocumentSequence, DocumentSequenceId> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT ds FROM DocumentSequence ds
        WHERE ds.id.tenantId = :tenantId
          AND ds.id.docType = :docType
          AND ds.id.year = :year
    """)
    Optional<DocumentSequence> findForUpdate(
        @Param("tenantId") UUID tenantId,
        @Param("docType") String docType,
        @Param("year") int year
    );
}
