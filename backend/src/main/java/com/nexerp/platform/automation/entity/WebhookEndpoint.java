package com.nexerp.platform.automation.entity;

import com.nexerp.platform.tenant.entity.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "webhooks")
public class WebhookEndpoint {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "target_url", nullable = false, length = 500)
    private String targetUrl;

    @Column(name = "event_type", nullable = false, length = 80)
    private String eventType;

    @Column(name = "secret_prefix", nullable = false, length = 20)
    private String secretPrefix;

    @Column(name = "secret_hash", nullable = false, length = 64)
    private String secretHash;

    @Column(name = "secret_encrypted", columnDefinition = "TEXT")
    private String secretEncrypted;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected WebhookEndpoint() {}

    public WebhookEndpoint(Tenant tenant, String name, String targetUrl, String eventType, String secretPrefix, String secretHash, UUID createdByUserId) {
        this(tenant, name, targetUrl, eventType, secretPrefix, secretHash, null, createdByUserId);
    }

    public WebhookEndpoint(Tenant tenant, String name, String targetUrl, String eventType, String secretPrefix, String secretHash, String secretEncrypted, UUID createdByUserId) {
        this.tenant = tenant;
        this.name = name;
        this.targetUrl = targetUrl;
        this.eventType = eventType;
        this.secretPrefix = secretPrefix;
        this.secretHash = secretHash;
        this.secretEncrypted = secretEncrypted;
        this.createdByUserId = createdByUserId;
        this.active = true;
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getTargetUrl() { return targetUrl; }
    public String getEventType() { return eventType; }
    public String getSecretPrefix() { return secretPrefix; }
    public String getSecretEncrypted() { return secretEncrypted; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
