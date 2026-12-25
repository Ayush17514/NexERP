package com.nexerp.crm.repository;

import com.nexerp.crm.entity.CrmLead;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CrmLeadRepository extends JpaRepository<CrmLead, UUID> {
    List<CrmLead> findAllByTenant_IdOrderByCreatedAtDesc(UUID tenantId);
    Optional<CrmLead> findByTenant_IdAndId(UUID tenantId, UUID id);
}
