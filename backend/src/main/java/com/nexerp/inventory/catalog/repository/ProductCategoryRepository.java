package com.nexerp.inventory.catalog.repository;

import com.nexerp.inventory.catalog.entity.ProductCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductCategoryRepository extends JpaRepository<ProductCategory, UUID> {

    List<ProductCategory> findAllByTenant_IdOrderByNameAsc(UUID tenantId);

    Optional<ProductCategory> findByTenant_IdAndId(UUID tenantId, UUID id);

    boolean existsByTenant_IdAndNameIgnoreCase(UUID tenantId, String name);

    boolean existsByTenant_IdAndNameIgnoreCaseAndIdNot(UUID tenantId, String name, UUID id);
}
