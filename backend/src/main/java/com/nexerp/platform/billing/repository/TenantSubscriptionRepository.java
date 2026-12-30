package com.nexerp.platform.billing.repository;

import com.nexerp.platform.billing.entity.TenantSubscription;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface TenantSubscriptionRepository extends JpaRepository<TenantSubscription, UUID> {
    Optional<TenantSubscription> findByTenant_Id(UUID tenantId);
    Optional<TenantSubscription> findByExternalSubscriptionId(String externalSubscriptionId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM TenantSubscription s WHERE s.tenant.id = :tenantId")
    Optional<TenantSubscription> findByTenantIdForUpdate(@Param("tenantId") UUID tenantId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM TenantSubscription s WHERE s.externalSubscriptionId = :externalId")
    Optional<TenantSubscription> findForUpdateByExternalSubscriptionId(@Param("externalId") String externalId);
}
