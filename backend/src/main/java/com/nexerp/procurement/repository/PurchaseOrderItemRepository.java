package com.nexerp.procurement.repository;

import com.nexerp.procurement.entity.PurchaseOrderItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PurchaseOrderItemRepository extends JpaRepository<PurchaseOrderItem, UUID> {
    List<PurchaseOrderItem> findAllByTenant_IdAndPurchaseOrder_Id(UUID tenantId, UUID purchaseOrderId);
}
