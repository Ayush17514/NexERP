package com.nexerp.platform.automation.repository;

import com.nexerp.platform.automation.entity.ApiKey;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ApiKeyRepository extends JpaRepository<ApiKey, UUID> {
    List<ApiKey> findAllByTenant_IdOrderByCreatedAtDesc(UUID tenantId);
    Optional<ApiKey> findByTenant_IdAndId(UUID tenantId, UUID id);

    @Query("""
        SELECT k FROM ApiKey k
        JOIN FETCH k.tenant
        WHERE k.keyHash = :keyHash
          AND k.active = TRUE
    """)
    Optional<ApiKey> findActiveByKeyHashWithTenant(@Param("keyHash") String keyHash);
}
