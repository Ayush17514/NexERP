package com.nexerp.inventory.stock.entity;

import com.nexerp.inventory.catalog.entity.Product;
import com.nexerp.inventory.warehouse.entity.Warehouse;
import com.nexerp.platform.tenant.entity.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "stock_movements")
public class StockMovement {

    public enum MovementType {
        INBOUND,
        OUTBOUND,
        ADJUSTMENT_IN,
        ADJUSTMENT_OUT,
        TRANSFER_IN,
        TRANSFER_OUT;

        public boolean isInbound() {
            return this == INBOUND || this == ADJUSTMENT_IN || this == TRANSFER_IN;
        }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "warehouse_id", nullable = false)
    private Warehouse warehouse;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Enumerated(EnumType.STRING)
    @Column(name = "movement_type", nullable = false, length = 30)
    private MovementType movementType;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal quantity;

    @Column(name = "balance_after", nullable = false, precision = 19, scale = 4)
    private BigDecimal balanceAfter;

    @Column(name = "reference_type", length = 50)
    private String referenceType;

    @Column(name = "reference_id", length = 100)
    private String referenceId;

    @Column(length = 500)
    private String notes;

    @Column(name = "performed_by_user_id")
    private UUID performedByUserId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected StockMovement() {
    }

    public StockMovement(
        Tenant tenant,
        Warehouse warehouse,
        Product product,
        MovementType movementType,
        BigDecimal quantity,
        BigDecimal balanceAfter,
        String referenceType,
        String referenceId,
        String notes,
        UUID performedByUserId
    ) {
        this.tenant = tenant;
        this.warehouse = warehouse;
        this.product = product;
        this.movementType = movementType;
        this.quantity = quantity;
        this.balanceAfter = balanceAfter;
        this.referenceType = referenceType;
        this.referenceId = referenceId;
        this.notes = notes;
        this.performedByUserId = performedByUserId;
    }

    public UUID getId() { return id; }
    public Tenant getTenant() { return tenant; }
    public Warehouse getWarehouse() { return warehouse; }
    public Product getProduct() { return product; }
    public MovementType getMovementType() { return movementType; }
    public BigDecimal getQuantity() { return quantity; }
    public BigDecimal getBalanceAfter() { return balanceAfter; }
    public String getReferenceType() { return referenceType; }
    public String getReferenceId() { return referenceId; }
    public String getNotes() { return notes; }
    public UUID getPerformedByUserId() { return performedByUserId; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
