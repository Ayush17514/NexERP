package com.nexerp.platform.user.repository;

import com.nexerp.platform.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    List<User> findAllByTenant_IdOrderByCreatedAtAsc(UUID tenantId);

    Optional<User> findByTenant_IdAndId(UUID tenantId, UUID id);

    Optional<User> findByTenant_IdAndEmailIgnoreCase(
        UUID tenantId,
        String email
    );

    boolean existsByTenant_IdAndEmailIgnoreCase(
        UUID tenantId,
        String email
    );

    boolean existsByTenant_IdAndEmailIgnoreCaseAndIdNot(
        UUID tenantId,
        String email,
        UUID id
    );
}
