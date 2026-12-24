package com.nexerp.procurement.entity;

import com.nexerp.inventory.warehouse.entity.Warehouse;
import com.nexerp.platform.tenant.entity.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "purchase_orders")
public class PurchaseOrder {

    public enum Status { DRAFT, APPROVED, RECEIVED, CANCELLED }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(name = "po_number", nullable = false, length = 50)
    private String poNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false)
    private Supplier supplier;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "warehouse_id", nullable = false)
    private Warehouse warehouse;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private Status status = Status.DRAFT;

    @Column(name = "total_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(length = 500)
    private String notes;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @Column(name = "approved_by_user_id")
    private UUID approvedByUserId;

    @Column(name = "received_by_user_id")
    private UUID receivedByUserId;

    @Column(name = "approved_at")
    private OffsetDateTime approvedAt;

    @Column(name = "received_at")
    private OffsetDateTime receivedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected PurchaseOrder() {}

    public PurchaseOrder(
        Tenant tenant, String poNumber, Supplier supplier, Warehouse warehouse,
        BigDecimal totalAmount, String notes, UUID createdByUserId
    ) {
        this.tenant = tenant;
        this.poNumber = poNumber;
        this.supplier = supplier;
        this.warehouse = warehouse;
        this.totalAmount = totalAmount;
        this.notes = notes;
        this.createdByUserId = createdByUserId;
        this.status = Status.DRAFT;
    }

    public UUID getId() { return id; }
    public Tenant getTenant() { return tenant; }
    public String getPoNumber() { return poNumber; }
    public Supplier getSupplier() { return supplier; }
    public Warehouse getWarehouse() { return warehouse; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public String getNotes() { return notes; }
    public UUID getApprovedByUserId() { return approvedByUserId; }
    public void setApprovedByUserId(UUID id) { this.approvedByUserId = id; }
    public UUID getReceivedByUserId() { return receivedByUserId; }
    public void setReceivedByUserId(UUID id) { this.receivedByUserId = id; }
    public OffsetDateTime getApprovedAt() { return approvedAt; }
    public void setApprovedAt(OffsetDateTime t) { this.approvedAt = t; }
    public OffsetDateTime getReceivedAt() { return receivedAt; }
    public void setReceivedAt(OffsetDateTime t) { this.receivedAt = t; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
