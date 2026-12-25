package com.nexerp.accounting.repository;

import com.nexerp.accounting.entity.CreditNote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CreditNoteRepository extends JpaRepository<CreditNote, UUID> {
    List<CreditNote> findAllByTenant_IdOrderByCreatedAtDesc(UUID tenantId);
}
