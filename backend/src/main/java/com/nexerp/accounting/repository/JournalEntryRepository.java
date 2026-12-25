package com.nexerp.accounting.repository;

import com.nexerp.accounting.entity.JournalEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface JournalEntryRepository extends JpaRepository<JournalEntry, UUID> {
    List<JournalEntry> findAllByTenant_IdOrderByEntryDateDescCreatedAtDesc(UUID tenantId);
}
