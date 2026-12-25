package com.nexerp.platform.automation.repository;

import com.nexerp.platform.automation.entity.WebhookEndpoint;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WebhookEndpointRepository extends JpaRepository<WebhookEndpoint, UUID> {
    List<WebhookEndpoint> findAllByTenant_IdOrderByCreatedAtDesc(UUID tenantId);
    Optional<WebhookEndpoint> findByTenant_IdAndId(UUID tenantId, UUID id);
    List<WebhookEndpoint> findAllByTenant_IdAndEventTypeIgnoreCaseAndActiveTrue(UUID tenantId, String eventType);
}
