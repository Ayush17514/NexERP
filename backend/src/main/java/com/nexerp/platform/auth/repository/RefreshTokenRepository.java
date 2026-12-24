package com.nexerp.platform.auth.repository;

import com.nexerp.platform.auth.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    @Query("""
        SELECT rt FROM RefreshToken rt
        JOIN FETCH rt.tenant t
        WHERE rt.tokenHash = :tokenHash
    """)
    Optional<RefreshToken> findByTokenHashWithTenant(@Param("tokenHash") String tokenHash);
}
