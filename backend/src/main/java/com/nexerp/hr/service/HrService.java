package com.nexerp.hr.service;

import com.nexerp.common.exception.BadRequestException;
import com.nexerp.common.exception.ConflictException;
import com.nexerp.common.exception.ResourceNotFoundException;
import com.nexerp.hr.entity.HrEmployee;
import com.nexerp.hr.entity.HrLeaveRequest;
import com.nexerp.hr.entity.HrLeaveRequest.LeaveType;
import com.nexerp.hr.entity.HrLeaveRequest.Status;
import com.nexerp.hr.repository.HrEmployeeRepository;
import com.nexerp.hr.repository.HrLeaveRequestRepository;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class HrService {

    public record CreateEmployeeRequest(
        @NotBlank String employeeCode,
        @NotBlank String fullName,
        @Email String email,
        @NotBlank String department,
        @NotBlank String designation,
        LocalDate hireDate
    ) {}

    public record EmployeeResponse(
        UUID id,
        String employeeCode,
        String fullName,
        String email,
        String department,
        String designation,
        LocalDate hireDate,
        HrEmployee.Status status
    ) {
        public static EmployeeResponse from(HrEmployee e) {
            return new EmployeeResponse(
                e.getId(), e.getEmployeeCode(), e.getFullName(), e.getEmail(),
                e.getDepartment(), e.getDesignation(), e.getHireDate(), e.getStatus()
            );
        }
    }

    public record CreateLeaveRequest(
        @NotNull UUID employeeId,
        @NotNull LeaveType leaveType,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        @NotBlank String reason
    ) {}

    public record LeaveResponse(
        UUID id,
        UUID employeeId,
        String employeeCode,
        String employeeName,
        String department,
        LeaveType leaveType,
        LocalDate startDate,
        LocalDate endDate,
        String reason,
        Status status,
        OffsetDateTime reviewedAt,
        OffsetDateTime createdAt
    ) {
        public static LeaveResponse from(HrLeaveRequest l) {
            return new LeaveResponse(
                l.getId(), l.getEmployee().getId(), l.getEmployee().getEmployeeCode(),
                l.getEmployee().getFullName(), l.getEmployee().getDepartment(),
                l.getLeaveType(), l.getStartDate(), l.getEndDate(), l.getReason(),
                l.getStatus(), l.getReviewedAt(), l.getCreatedAt()
            );
        }
    }

    private final HrEmployeeRepository employeeRepository;
    private final HrLeaveRequestRepository leaveRepository;
    private final TenantRepository tenantRepository;
    private final AuditService auditService;

    public HrService(
        HrEmployeeRepository employeeRepository,
        HrLeaveRequestRepository leaveRepository,
        TenantRepository tenantRepository,
        AuditService auditService
    ) {
        this.employeeRepository = employeeRepository;
        this.leaveRepository = leaveRepository;
        this.tenantRepository = tenantRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<EmployeeResponse> listEmployees(UUID tenantId) {
        return employeeRepository.findAllByTenant_IdOrderByFullNameAsc(tenantId).stream()
            .map(EmployeeResponse::from)
            .toList();
    }

    @Transactional
    public EmployeeResponse createEmployee(UUID tenantId, UUID actorUserId, CreateEmployeeRequest req, String ipAddress) {
        String code = req.employeeCode().trim().toUpperCase();
        if (employeeRepository.existsByTenant_IdAndEmployeeCodeIgnoreCase(tenantId, code)) {
            throw new ConflictException("Employee code '" + code + "' already exists");
        }
        Tenant tenant = requireTenant(tenantId);
        HrEmployee saved = employeeRepository.save(new HrEmployee(
            tenant, code, req.fullName().trim(),
            req.email() == null || req.email().isBlank() ? null : req.email().trim(),
            req.department().trim(), req.designation().trim(), req.hireDate()
        ));
        auditService.record(tenant, actorUserId, "HR_EMPLOYEE_CREATED", "HR_EMPLOYEE", saved.getId().toString(),
            "Added employee " + code + " - " + saved.getFullName(), ipAddress);
        return EmployeeResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<LeaveResponse> listLeaves(UUID tenantId) {
        return leaveRepository.findAllByTenantIdWithEmployee(tenantId).stream()
            .map(LeaveResponse::from)
            .toList();
    }

    @Transactional
    public LeaveResponse createLeave(UUID tenantId, UUID actorUserId, CreateLeaveRequest req, String ipAddress) {
        if (req.endDate().isBefore(req.startDate())) {
            throw new BadRequestException("End date cannot be before start date");
        }
        HrEmployee emp = employeeRepository.findByTenant_IdAndId(tenantId, req.employeeId())
            .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        if (emp.getStatus() == HrEmployee.Status.EXITED) {
            throw new BadRequestException("Cannot submit leave request for an EXITED employee");
        }
        Tenant tenant = requireTenant(tenantId);
        HrLeaveRequest saved = leaveRepository.save(new HrLeaveRequest(
            tenant, emp, req.leaveType(), req.startDate(), req.endDate(), req.reason().trim()
        ));
        auditService.record(tenant, actorUserId, "HR_LEAVE_REQUESTED", "HR_LEAVE", saved.getId().toString(),
            emp.getEmployeeCode() + " requested " + req.leaveType() + " leave", ipAddress);
        return LeaveResponse.from(saved);
    }

    @Transactional
    public LeaveResponse reviewLeave(UUID tenantId, UUID actorUserId, UUID leaveId, boolean approve, String ipAddress) {
        HrLeaveRequest leave = leaveRepository.findByTenantIdAndIdWithEmployee(tenantId, leaveId)
            .orElseThrow(() -> new ResourceNotFoundException("Leave request not found"));
        if (leave.getStatus() != Status.PENDING) {
            throw new BadRequestException("Only PENDING leave requests can be reviewed");
        }
        leave.setStatus(approve ? Status.APPROVED : Status.REJECTED);
        leave.setReviewedByUserId(actorUserId);
        leave.setReviewedAt(OffsetDateTime.now());
        HrLeaveRequest saved = leaveRepository.save(leave);
        Tenant tenant = requireTenant(tenantId);
        auditService.record(tenant, actorUserId, approve ? "HR_LEAVE_APPROVED" : "HR_LEAVE_REJECTED", "HR_LEAVE",
            saved.getId().toString(),
            leave.getEmployee().getEmployeeCode() + " leave " + saved.getStatus(), ipAddress);
        return LeaveResponse.from(saved);
    }

    private Tenant requireTenant(UUID tenantId) {
        return tenantRepository.findById(tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Tenant not found"));
    }
}
