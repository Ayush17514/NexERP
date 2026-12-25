package com.nexerp.hr.repository;

import com.nexerp.hr.entity.HrLeaveRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HrLeaveRequestRepository extends JpaRepository<HrLeaveRequest, UUID> {

    @Query("""
        SELECT l FROM HrLeaveRequest l
        JOIN FETCH l.employee
        WHERE l.tenant.id = :tenantId
        ORDER BY l.createdAt DESC
    """)
    List<HrLeaveRequest> findAllByTenantIdWithEmployee(@Param("tenantId") UUID tenantId);

    @Query("""
        SELECT l FROM HrLeaveRequest l
        JOIN FETCH l.employee
        WHERE l.tenant.id = :tenantId
          AND l.id = :id
    """)
    Optional<HrLeaveRequest> findByTenantIdAndIdWithEmployee(@Param("tenantId") UUID tenantId, @Param("id") UUID id);
}
