package com.nexerp.platform.auth.repository;

import com.nexerp.platform.auth.entity.AuthActionToken;
import com.nexerp.platform.auth.entity.AuthActionToken.TokenType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

public interface AuthActionTokenRepository extends JpaRepository<AuthActionToken, UUID> {

    @Query("""
        SELECT t FROM AuthActionToken t
        JOIN FETCH t.tenant
        WHERE t.tokenHash = :hash
          AND t.tokenType = :type
    """)
    Optional<AuthActionToken> findByTokenHashAndTypeWithTenant(
        @Param("hash") String hash,
        @Param("type") TokenType type
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT t FROM AuthActionToken t
        JOIN FETCH t.tenant
        WHERE t.tokenHash = :hash
          AND t.tokenType = :type
    """)
    Optional<AuthActionToken> findForUpdateByTokenHashAndTypeWithTenant(
        @Param("hash") String hash,
        @Param("type") TokenType type
    );

    @Modifying
    @Query("""
        UPDATE AuthActionToken t
        SET t.usedAt = :now
        WHERE t.tenant.id = :tenantId
          AND t.userId = :userId
          AND t.tokenType = :type
          AND t.usedAt IS NULL
    """)
    int invalidateUnusedTokens(
        @Param("tenantId") UUID tenantId,
        @Param("userId") UUID userId,
        @Param("type") TokenType type,
        @Param("now") OffsetDateTime now
    );
}
