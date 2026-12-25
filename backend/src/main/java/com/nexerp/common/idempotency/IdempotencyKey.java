package com.nexerp.common.idempotency;

import com.nexerp.platform.tenant.entity.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "idempotency_keys")
public class IdempotencyKey {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(name = "key_value", nullable = false, length = 128)
    private String keyValue;

    @Column(nullable = false, length = 150)
    private String endpoint;

    @Column(name = "response_status", nullable = false)
    private int responseStatus;

    @Column(name = "resource_id", length = 100)
    private String resourceId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected IdempotencyKey() {}

    public IdempotencyKey(Tenant tenant, String keyValue, String endpoint, int responseStatus, String resourceId) {
        this.tenant = tenant;
        this.keyValue = keyValue;
        this.endpoint = endpoint;
        this.responseStatus = responseStatus;
        this.resourceId = resourceId;
    }

    public UUID getId() { return id; }
    public String getKeyValue() { return keyValue; }
    public String getEndpoint() { return endpoint; }
    public int getResponseStatus() { return responseStatus; }
    public String getResourceId() { return resourceId; }
}
