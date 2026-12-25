package com.nexerp.hr.controller;

import com.nexerp.hr.service.HrService;
import com.nexerp.hr.service.HrService.*;
import com.nexerp.platform.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/hr")
public class HrController {

    private final HrService hrService;

    public HrController(HrService hrService) {
        this.hrService = hrService;
    }

    @GetMapping("/employees")
    @PreAuthorize("hasAuthority('PERM_hr.view')")
    public List<EmployeeResponse> listEmployees(@AuthenticationPrincipal AuthenticatedUser user) {
        return hrService.listEmployees(user.tenantId());
    }

    @PostMapping("/employees")
    @PreAuthorize("hasAuthority('PERM_hr.manage')")
    public ResponseEntity<EmployeeResponse> createEmployee(
        @AuthenticationPrincipal AuthenticatedUser user,
        @Valid @RequestBody CreateEmployeeRequest request,
        HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
            hrService.createEmployee(user.tenantId(), user.userId(), request, httpRequest.getRemoteAddr())
        );
    }

    @GetMapping("/leaves")
    @PreAuthorize("hasAuthority('PERM_hr.view')")
    public List<LeaveResponse> listLeaves(@AuthenticationPrincipal AuthenticatedUser user) {
        return hrService.listLeaves(user.tenantId());
    }

    @PostMapping("/leaves")
    @PreAuthorize("hasAuthority('PERM_hr.manage')")
    public ResponseEntity<LeaveResponse> createLeave(
        @AuthenticationPrincipal AuthenticatedUser user,
        @Valid @RequestBody CreateLeaveRequest request,
        HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
            hrService.createLeave(user.tenantId(), user.userId(), request, httpRequest.getRemoteAddr())
        );
    }

    @PostMapping("/leaves/{leaveId}/approve")
    @PreAuthorize("hasAuthority('PERM_hr.manage')")
    public LeaveResponse approveLeave(
        @AuthenticationPrincipal AuthenticatedUser user,
        @PathVariable UUID leaveId,
        HttpServletRequest httpRequest
    ) {
        return hrService.reviewLeave(user.tenantId(), user.userId(), leaveId, true, httpRequest.getRemoteAddr());
    }

    @PostMapping("/leaves/{leaveId}/reject")
    @PreAuthorize("hasAuthority('PERM_hr.manage')")
    public LeaveResponse rejectLeave(
        @AuthenticationPrincipal AuthenticatedUser user,
        @PathVariable UUID leaveId,
        HttpServletRequest httpRequest
    ) {
        return hrService.reviewLeave(user.tenantId(), user.userId(), leaveId, false, httpRequest.getRemoteAddr());
    }
}
