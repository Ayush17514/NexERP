package com.nexerp.platform.billing.repository;

import com.nexerp.platform.billing.entity.ProcessedBillingEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ProcessedBillingEventRepository extends JpaRepository<ProcessedBillingEvent, UUID> {
    boolean existsByProviderAndEventId(String provider, String eventId);
}
