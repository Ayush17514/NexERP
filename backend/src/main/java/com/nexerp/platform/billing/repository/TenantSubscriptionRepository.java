package com.nexerp.platform.billing.repository;

import com.nexerp.platform.billing.entity.TenantSubscription;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface TenantSubscriptionRepository extends JpaRepository<TenantSubscription, UUID> {
    Optional<TenantSubscription> findByTenant_Id(UUID tenantId);
    Optional<TenantSubscription> findByExternalSubscriptionId(String externalSubscriptionId);
}
