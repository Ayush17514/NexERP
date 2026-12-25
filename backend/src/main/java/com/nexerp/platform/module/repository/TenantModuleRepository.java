package com.nexerp.platform.module.repository;

import com.nexerp.platform.module.entity.TenantModule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TenantModuleRepository extends JpaRepository<TenantModule, UUID> {

    List<TenantModule> findAllByTenant_Id(UUID tenantId);

    Optional<TenantModule> findByTenant_IdAndModuleCode(UUID tenantId, String moduleCode);

    @Query("""
        SELECT tm.moduleCode
        FROM TenantModule tm
        WHERE tm.tenant.id = :tenantId
          AND tm.status = com.nexerp.platform.module.entity.TenantModule.Status.ACTIVE
    """)
    List<String> findActiveModuleCodes(@Param("tenantId") UUID tenantId);
}
