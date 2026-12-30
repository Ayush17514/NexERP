package com.nexerp.platform.auth.repository;

import com.nexerp.platform.auth.entity.RefreshToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    @Query("""
        SELECT rt FROM RefreshToken rt
        JOIN FETCH rt.tenant t
        WHERE rt.tokenHash = :tokenHash
    """)
    Optional<RefreshToken> findByTokenHashWithTenant(@Param("tokenHash") String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT rt FROM RefreshToken rt
        JOIN FETCH rt.tenant t
        WHERE rt.tokenHash = :tokenHash
    """)
    Optional<RefreshToken> findForUpdateByTokenHashWithTenant(@Param("tokenHash") String tokenHash);

    @Modifying
    @Query("""
        UPDATE RefreshToken rt
        SET rt.revokedAt = :now
        WHERE rt.tenant.id = :tenantId AND rt.userId = :userId AND rt.revokedAt IS NULL
    """)
    int revokeAllForUser(@Param("tenantId") UUID tenantId, @Param("userId") UUID userId, @Param("now") OffsetDateTime now);
}
