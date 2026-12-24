package com.nexerp.inventory.stock.repository;

import com.nexerp.inventory.stock.entity.StockBalance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StockBalanceRepository extends JpaRepository<StockBalance, UUID> {

    Optional<StockBalance> findByTenant_IdAndWarehouse_IdAndProduct_Id(
        UUID tenantId,
        UUID warehouseId,
        UUID productId
    );

    List<StockBalance> findAllByTenant_Id(UUID tenantId);

    List<StockBalance> findAllByTenant_IdAndWarehouse_Id(UUID tenantId, UUID warehouseId);

    List<StockBalance> findAllByTenant_IdAndProduct_Id(UUID tenantId, UUID productId);

    @Query("""
        SELECT sb
        FROM StockBalance sb
        JOIN FETCH sb.product p
        JOIN FETCH sb.warehouse w
        WHERE sb.tenant.id = :tenantId
          AND p.status = com.nexerp.inventory.catalog.entity.Product.Status.ACTIVE
          AND w.status = com.nexerp.inventory.warehouse.entity.Warehouse.Status.ACTIVE
          AND (sb.quantity - sb.reservedQuantity) <= p.reorderLevel
        ORDER BY (sb.quantity - sb.reservedQuantity) ASC
    """)
    List<StockBalance> findLowStockBalances(@Param("tenantId") UUID tenantId);
}
