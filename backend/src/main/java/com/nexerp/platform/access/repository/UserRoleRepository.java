
package com.nexerp.platform.access.repository;

import com.nexerp.platform.access.entity.UserRole;
import com.nexerp.platform.access.entity.id.UserRoleId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRoleRepository
        extends JpaRepository<UserRole, UserRoleId> {
}
