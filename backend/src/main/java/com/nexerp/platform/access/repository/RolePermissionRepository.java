package com.nexerp.platform.access.repository;

import com.nexerp.platform.access.entity.RolePermission;
import com.nexerp.platform.access.entity.id.RolePermissionId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface RolePermissionRepository
        extends JpaRepository<RolePermission, RolePermissionId> {

    List<RolePermission> findAllById_TenantIdAndId_RoleId(
        UUID tenantId,
        UUID roleId
    );

    void deleteAllById_TenantIdAndId_RoleId(UUID tenantId, UUID roleId);

    @Query("""
        SELECT p.code
        FROM RolePermission rp
        JOIN rp.permission p
        WHERE rp.id.tenantId = :tenantId
          AND rp.id.roleId = :roleId
        ORDER BY p.code
    """)
    List<String> findPermissionCodesByTenantIdAndRoleId(
        @Param("tenantId") UUID tenantId,
        @Param("roleId") UUID roleId
    );
}
