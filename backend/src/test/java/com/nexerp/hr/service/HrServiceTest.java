package com.nexerp.hr.service;

import com.nexerp.common.exception.BadRequestException;
import com.nexerp.hr.entity.HrEmployee;
import com.nexerp.hr.entity.HrLeaveRequest;
import com.nexerp.hr.entity.HrLeaveRequest.LeaveType;
import com.nexerp.hr.entity.HrLeaveRequest.Status;
import com.nexerp.hr.repository.HrEmployeeRepository;
import com.nexerp.hr.repository.HrLeaveRequestRepository;
import com.nexerp.hr.service.HrService.CreateLeaveRequest;
import com.nexerp.hr.service.HrService.LeaveResponse;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HrServiceTest {

    @Mock HrEmployeeRepository employeeRepository;
    @Mock HrLeaveRequestRepository leaveRepository;
    @Mock TenantRepository tenantRepository;
    @Mock AuditService auditService;

    @InjectMocks HrService hrService;

    @Test
    void createLeave_invalidDates_throwsBadRequest() {
        assertThrows(
            BadRequestException.class,
            () -> hrService.createLeave(
                UUID.randomUUID(), UUID.randomUUID(),
                new CreateLeaveRequest(UUID.randomUUID(), LeaveType.ANNUAL, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 5), "Trip"),
                "127.0.0.1"
            )
        );
    }

    @Test
    void reviewLeave_pending_approvesAndSetsTimestamp() throws Exception {
        UUID tenantId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID leaveId = UUID.randomUUID();
        Tenant tenant = new Tenant("Acme", "acme");
        HrEmployee emp = new HrEmployee(tenant, "EMP-01", "Asha Rao", "asha@acme.local", "Ops", "Manager", LocalDate.now());
        HrLeaveRequest leave = new HrLeaveRequest(tenant, emp, LeaveType.SICK, LocalDate.now(), LocalDate.now().plusDays(1), "Flu");
        Field f = HrLeaveRequest.class.getDeclaredField("id");
        f.setAccessible(true);
        f.set(leave, leaveId);

        when(leaveRepository.findByTenantIdAndIdWithEmployee(tenantId, leaveId)).thenReturn(Optional.of(leave));
        when(leaveRepository.save(any(HrLeaveRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));

        LeaveResponse res = hrService.reviewLeave(tenantId, userId, leaveId, true, "127.0.0.1");
        assertEquals(Status.APPROVED, res.status());
        assertNotNull(res.reviewedAt());
    }
}
