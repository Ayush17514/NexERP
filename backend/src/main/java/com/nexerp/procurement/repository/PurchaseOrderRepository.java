package com.nexerp.procurement.repository;

import com.nexerp.procurement.entity.PurchaseOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, UUID> {
    List<PurchaseOrder> findAllByTenant_IdOrderByCreatedAtDesc(UUID tenantId);
    Optional<PurchaseOrder> findByTenant_IdAndId(UUID tenantId, UUID id);
}
