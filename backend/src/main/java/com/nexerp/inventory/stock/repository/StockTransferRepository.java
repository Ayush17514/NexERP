package com.nexerp.inventory.stock.repository;

import com.nexerp.inventory.stock.entity.StockTransfer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface StockTransferRepository extends JpaRepository<StockTransfer, UUID> {

    Page<StockTransfer> findAllByTenant_IdOrderByCreatedAtDesc(
        UUID tenantId,
        Pageable pageable
    );

    Optional<StockTransfer> findByTenant_IdAndId(UUID tenantId, UUID id);
}
