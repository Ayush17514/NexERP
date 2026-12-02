
package com.nexerp.platform.access.repository;

import com.nexerp.platform.access.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RoleRepository extends JpaRepository<Role, UUID> {

    List<Role> findAllByTenant_Id(UUID tenantId);

    Optional<Role> findByTenant_IdAndNameIgnoreCase(
        UUID tenantId,
        String name
    );

    boolean existsByTenant_IdAndNameIgnoreCase(
        UUID tenantId,
        String name
    );
}
