package com.nexerp.platform.billing.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Deduplication ledger for inbound billing webhooks (backed by V14 processed_billing_events).
 * Enforces UNIQUE (provider, event_id) to block replay and duplicate processing.
 */
@Entity
@Table(
    name = "processed_billing_events",
    uniqueConstraints = @UniqueConstraint(
        name = "uq_processed_billing_event",
        columnNames = {"provider", "event_id"}
    )
)
public class ProcessedBillingEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 20)
    private String provider;

    @Column(name = "event_id", nullable = false, length = 120)
    private String eventId;

    @Column(name = "event_type", nullable = false, length = 80)
    private String eventType;

    @CreationTimestamp
    @Column(name = "processed_at", nullable = false, updatable = false)
    private OffsetDateTime processedAt;

    protected ProcessedBillingEvent() {}

    public ProcessedBillingEvent(String provider, String eventId, String eventType) {
        this.provider = provider;
        this.eventId = eventId;
        this.eventType = eventType;
    }

    public UUID getId() { return id; }
    public String getProvider() { return provider; }
    public String getEventId() { return eventId; }
    public String getEventType() { return eventType; }
    public OffsetDateTime getProcessedAt() { return processedAt; }
}
