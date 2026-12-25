package com.nexerp.hr.repository;

import com.nexerp.hr.entity.HrEmployee;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HrEmployeeRepository extends JpaRepository<HrEmployee, UUID> {
    List<HrEmployee> findAllByTenant_IdOrderByFullNameAsc(UUID tenantId);
    Optional<HrEmployee> findByTenant_IdAndId(UUID tenantId, UUID id);
    boolean existsByTenant_IdAndEmployeeCodeIgnoreCase(UUID tenantId, String employeeCode);
}
