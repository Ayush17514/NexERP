package com.nexerp.sales.customer.repository;

import com.nexerp.sales.customer.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CustomerRepository extends JpaRepository<Customer, UUID> {
    List<Customer> findAllByTenant_IdOrderByNameAsc(UUID tenantId);
    Optional<Customer> findByTenant_IdAndId(UUID tenantId, UUID id);
    boolean existsByTenant_IdAndCodeIgnoreCase(UUID tenantId, String code);
    boolean existsByTenant_IdAndCodeIgnoreCaseAndIdNot(UUID tenantId, String code, UUID id);
}
