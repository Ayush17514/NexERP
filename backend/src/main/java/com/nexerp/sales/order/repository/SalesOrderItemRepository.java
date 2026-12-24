package com.nexerp.sales.order.repository;

import com.nexerp.sales.order.entity.SalesOrderItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SalesOrderItemRepository extends JpaRepository<SalesOrderItem, UUID> {
    List<SalesOrderItem> findAllByTenant_IdAndSalesOrder_Id(UUID tenantId, UUID salesOrderId);
}
