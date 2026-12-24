package com.nexerp.inventory.warehouse.repository;

import com.nexerp.inventory.warehouse.entity.Warehouse;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WarehouseRepository extends JpaRepository<Warehouse, UUID> {

    List<Warehouse> findAllByTenant_IdOrderByNameAsc(UUID tenantId);

    Optional<Warehouse> findByTenant_IdAndId(UUID tenantId, UUID id);

    boolean existsByTenant_IdAndCodeIgnoreCase(UUID tenantId, String code);

    boolean existsByTenant_IdAndCodeIgnoreCaseAndIdNot(UUID tenantId, String code, UUID id);
}
