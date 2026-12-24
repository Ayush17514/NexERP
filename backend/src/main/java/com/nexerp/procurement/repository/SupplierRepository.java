package com.nexerp.procurement.repository;

import com.nexerp.procurement.entity.Supplier;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SupplierRepository extends JpaRepository<Supplier, UUID> {
    List<Supplier> findAllByTenant_IdOrderByNameAsc(UUID tenantId);
    Optional<Supplier> findByTenant_IdAndId(UUID tenantId, UUID id);
    boolean existsByTenant_IdAndCodeIgnoreCase(UUID tenantId, String code);
}
