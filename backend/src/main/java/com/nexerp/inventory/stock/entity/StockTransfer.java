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
@Table(name = "stock_transfers")
public class StockTransfer {

    public enum Status {
        COMPLETED,
        CANCELLED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_warehouse_id", nullable = false)
    private Warehouse sourceWarehouse;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "destination_warehouse_id", nullable = false)
    private Warehouse destinationWarehouse;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal quantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.COMPLETED;

    @Column(length = 500)
    private String notes;

    @Column(name = "performed_by_user_id")
    private UUID performedByUserId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected StockTransfer() {
    }

    public StockTransfer(
        Tenant tenant,
        Warehouse sourceWarehouse,
        Warehouse destinationWarehouse,
        Product product,
        BigDecimal quantity,
        String notes,
        UUID performedByUserId
    ) {
        this.tenant = tenant;
        this.sourceWarehouse = sourceWarehouse;
        this.destinationWarehouse = destinationWarehouse;
        this.product = product;
        this.quantity = quantity;
        this.status = Status.COMPLETED;
        this.notes = notes;
        this.performedByUserId = performedByUserId;
    }

    public UUID getId() { return id; }
    public Tenant getTenant() { return tenant; }
    public Warehouse getSourceWarehouse() { return sourceWarehouse; }
    public Warehouse getDestinationWarehouse() { return destinationWarehouse; }
    public Product getProduct() { return product; }
    public BigDecimal getQuantity() { return quantity; }
    public Status getStatus() { return status; }
    public String getNotes() { return notes; }
    public UUID getPerformedByUserId() { return performedByUserId; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
