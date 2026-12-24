package com.nexerp.sales.order.repository;

import com.nexerp.sales.order.entity.SalesOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SalesOrderRepository extends JpaRepository<SalesOrder, UUID> {
    List<SalesOrder> findAllByTenant_IdOrderByCreatedAtDesc(UUID tenantId);
    Optional<SalesOrder> findByTenant_IdAndId(UUID tenantId, UUID id);
    boolean existsByTenant_IdAndOrderNumberIgnoreCase(UUID tenantId, String orderNumber);
}
