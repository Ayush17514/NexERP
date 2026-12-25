package com.nexerp.accounting.repository;

import com.nexerp.accounting.entity.GlAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GlAccountRepository extends JpaRepository<GlAccount, UUID> {
    List<GlAccount> findAllByTenant_IdOrderByCodeAsc(UUID tenantId);
    Optional<GlAccount> findByTenant_IdAndId(UUID tenantId, UUID id);
    Optional<GlAccount> findByTenant_IdAndCodeIgnoreCase(UUID tenantId, String code);
    boolean existsByTenant_IdAndCodeIgnoreCase(UUID tenantId, String code);
}
