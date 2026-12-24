package com.nexerp.sales.customer.controller;

import com.nexerp.platform.security.AuthenticatedUser;
import com.nexerp.sales.customer.dto.CustomerRequest;
import com.nexerp.sales.customer.dto.CustomerResponse;
import com.nexerp.sales.customer.service.CustomerService;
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
@RequestMapping("/api/v1/sales/customers")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_sales.view')")
    public List<CustomerResponse> list(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return customerService.list(currentUser.tenantId());
    }

    @GetMapping("/{customerId}")
    @PreAuthorize("hasAuthority('PERM_sales.view')")
    public CustomerResponse get(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID customerId
    ) {
        return customerService.get(currentUser.tenantId(), customerId);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PERM_sales.create')")
    public ResponseEntity<CustomerResponse> create(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @Valid @RequestBody CustomerRequest request,
        HttpServletRequest httpRequest
    ) {
        CustomerResponse created = customerService.create(
            currentUser.tenantId(), currentUser.userId(), request, httpRequest.getRemoteAddr()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{customerId}")
    @PreAuthorize("hasAuthority('PERM_sales.update')")
    public CustomerResponse update(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID customerId,
        @Valid @RequestBody CustomerRequest request,
        HttpServletRequest httpRequest
    ) {
        return customerService.update(
            currentUser.tenantId(), currentUser.userId(), customerId, request, httpRequest.getRemoteAddr()
        );
    }

    @DeleteMapping("/{customerId}")
    @PreAuthorize("hasAuthority('PERM_sales.cancel')")
    public CustomerResponse deactivate(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID customerId,
        HttpServletRequest httpRequest
    ) {
        return customerService.deactivate(
            currentUser.tenantId(), currentUser.userId(), customerId, httpRequest.getRemoteAddr()
        );
    }
}
