package com.nexerp.platform.access.repository;

import com.nexerp.platform.access.entity.Role;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RoleRepository extends JpaRepository<Role, UUID> {

    List<Role> findAllByTenant_Id(UUID tenantId);

    List<Role> findAllByTenant_IdAndIdIn(UUID tenantId, List<UUID> ids);

    Optional<Role> findByTenant_IdAndId(UUID tenantId, UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Role r WHERE r.tenant.id = :tenantId AND r.id = :id")
    Optional<Role> findForUpdateByTenant_IdAndId(@Param("tenantId") UUID tenantId, @Param("id") UUID id);

    Optional<Role> findByTenant_IdAndNameIgnoreCase(
        UUID tenantId,
        String name
    );

    boolean existsByTenant_IdAndNameIgnoreCase(
        UUID tenantId,
        String name
    );

    boolean existsByTenant_IdAndNameIgnoreCaseAndIdNot(
        UUID tenantId,
        String name,
        UUID id
    );
}
