package com.nexerp.platform.access.repository;

import com.nexerp.platform.access.entity.UserRole;
import com.nexerp.platform.access.entity.id.UserRoleId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface UserRoleRepository
        extends JpaRepository<UserRole, UserRoleId> {

    List<UserRole> findAllById_TenantIdAndId_UserId(
        UUID tenantId,
        UUID userId
    );

    void deleteAllById_TenantIdAndId_UserId(UUID tenantId, UUID userId);

    long countById_TenantIdAndId_RoleId(UUID tenantId, UUID roleId);

    boolean existsById_TenantIdAndId_UserIdAndId_RoleId(
        UUID tenantId,
        UUID userId,
        UUID roleId
    );

    @Query("""
        SELECT r.name
        FROM UserRole ur
        JOIN ur.role r
        WHERE ur.id.tenantId = :tenantId
          AND ur.id.userId = :userId
        ORDER BY r.name
    """)
    List<String> findRoleNamesByTenantIdAndUserId(
        @Param("tenantId") UUID tenantId,
        @Param("userId") UUID userId
    );

    @Query("""
        SELECT DISTINCT p.code
        FROM UserRole ur
        JOIN RolePermission rp
          ON rp.id.tenantId = ur.id.tenantId
         AND rp.id.roleId = ur.id.roleId
        JOIN rp.permission p
        WHERE ur.id.tenantId = :tenantId
          AND ur.id.userId = :userId
        ORDER BY p.code
    """)
    List<String> findPermissionCodesByTenantIdAndUserId(
        @Param("tenantId") UUID tenantId,
        @Param("userId") UUID userId
    );
}
