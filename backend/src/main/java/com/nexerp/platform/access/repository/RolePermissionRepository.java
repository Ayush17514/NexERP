
package com.nexerp.platform.access.repository;

import com.nexerp.platform.access.entity.RolePermission;
import com.nexerp.platform.access.entity.id.RolePermissionId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RolePermissionRepository
        extends JpaRepository<RolePermission, RolePermissionId> {
}
