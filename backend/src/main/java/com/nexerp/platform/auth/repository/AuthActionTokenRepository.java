package com.nexerp.platform.auth.repository;

import com.nexerp.platform.auth.entity.AuthActionToken;
import com.nexerp.platform.auth.entity.AuthActionToken.TokenType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AuthActionTokenRepository extends JpaRepository<AuthActionToken, java.util.UUID> {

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
}
