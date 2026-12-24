package com.nexerp.sales.order.controller;

import com.nexerp.platform.security.AuthenticatedUser;
import com.nexerp.sales.order.dto.CreateSalesOrderRequest;
import com.nexerp.sales.order.dto.SalesOrderResponse;
import com.nexerp.sales.order.service.SalesOrderService;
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
@RequestMapping("/api/v1/sales/orders")
public class SalesOrderController {

    private final SalesOrderService orderService;

    public SalesOrderController(SalesOrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_sales.view')")
    public List<SalesOrderResponse> list(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return orderService.list(currentUser.tenantId());
    }

    @GetMapping("/{orderId}")
    @PreAuthorize("hasAuthority('PERM_sales.view')")
    public SalesOrderResponse get(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID orderId
    ) {
        return orderService.get(currentUser.tenantId(), orderId);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PERM_sales.create')")
    public ResponseEntity<SalesOrderResponse> create(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @Valid @RequestBody CreateSalesOrderRequest request,
        HttpServletRequest httpRequest
    ) {
        SalesOrderResponse created = orderService.create(
            currentUser.tenantId(), currentUser.userId(), request, httpRequest.getRemoteAddr()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/{orderId}/submit")
    @PreAuthorize("hasAuthority('PERM_sales.update')")
    public SalesOrderResponse submit(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID orderId,
        HttpServletRequest httpRequest
    ) {
        return orderService.submitForApproval(
            currentUser.tenantId(), currentUser.userId(), orderId, httpRequest.getRemoteAddr()
        );
    }

    @PostMapping("/{orderId}/approve")
    @PreAuthorize("hasAuthority('PERM_sales.approve')")
    public SalesOrderResponse approve(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID orderId,
        HttpServletRequest httpRequest
    ) {
        return orderService.approve(
            currentUser.tenantId(), currentUser.userId(), orderId, httpRequest.getRemoteAddr()
        );
    }

    @PostMapping("/{orderId}/cancel")
    @PreAuthorize("hasAuthority('PERM_sales.cancel')")
    public SalesOrderResponse cancel(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID orderId,
        HttpServletRequest httpRequest
    ) {
        return orderService.cancel(
            currentUser.tenantId(), currentUser.userId(), orderId, httpRequest.getRemoteAddr()
        );
    }
}
