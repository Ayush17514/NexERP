package com.nexerp.inventory.stock.repository;

import com.nexerp.inventory.stock.entity.StockMovement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface StockMovementRepository extends JpaRepository<StockMovement, UUID> {

    Page<StockMovement> findAllByTenant_IdOrderByCreatedAtDesc(
        UUID tenantId,
        Pageable pageable
    );

    Page<StockMovement> findAllByTenant_IdAndWarehouse_IdOrderByCreatedAtDesc(
        UUID tenantId,
        UUID warehouseId,
        Pageable pageable
    );

    Page<StockMovement> findAllByTenant_IdAndProduct_IdOrderByCreatedAtDesc(
        UUID tenantId,
        UUID productId,
        Pageable pageable
    );
}
