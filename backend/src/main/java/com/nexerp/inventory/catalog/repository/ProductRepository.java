package com.nexerp.inventory.catalog.repository;

import com.nexerp.inventory.catalog.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductRepository extends JpaRepository<Product, UUID> {

    List<Product> findAllByTenant_IdOrderByNameAsc(UUID tenantId);

    List<Product> findAllByTenant_IdAndCategory_IdOrderByNameAsc(UUID tenantId, UUID categoryId);

    Optional<Product> findByTenant_IdAndId(UUID tenantId, UUID id);

    Optional<Product> findByTenant_IdAndSkuIgnoreCase(UUID tenantId, String sku);

    boolean existsByTenant_IdAndSkuIgnoreCase(UUID tenantId, String sku);

    boolean existsByTenant_IdAndSkuIgnoreCaseAndIdNot(UUID tenantId, String sku, UUID id);
}
