package com.nexerp.procurement.controller;

import com.nexerp.platform.security.AuthenticatedUser;
import com.nexerp.procurement.dto.ProcurementDtos.*;
import com.nexerp.procurement.service.ProcurementService;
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
@RequestMapping("/api/v1/procurement")
public class ProcurementController {

    private final ProcurementService procurementService;

    public ProcurementController(ProcurementService procurementService) {
        this.procurementService = procurementService;
    }

    @GetMapping("/suppliers")
    @PreAuthorize("hasAuthority('PERM_procurement.view')")
    public List<SupplierResponse> listSuppliers(@AuthenticationPrincipal AuthenticatedUser user) {
        return procurementService.listSuppliers(user.tenantId());
    }

    @PostMapping("/suppliers")
    @PreAuthorize("hasAuthority('PERM_procurement.create')")
    public ResponseEntity<SupplierResponse> createSupplier(
        @AuthenticationPrincipal AuthenticatedUser user,
        @Valid @RequestBody SupplierRequest request,
        HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(procurementService.createSupplier(user.tenantId(), user.userId(), request, httpRequest.getRemoteAddr()));
    }

    @GetMapping("/orders")
    @PreAuthorize("hasAuthority('PERM_procurement.view')")
    public List<PurchaseOrderResponse> listOrders(@AuthenticationPrincipal AuthenticatedUser user) {
        return procurementService.listPurchaseOrders(user.tenantId());
    }

    @PostMapping("/orders")
    @PreAuthorize("hasAuthority('PERM_procurement.create')")
    public ResponseEntity<PurchaseOrderResponse> createOrder(
        @AuthenticationPrincipal AuthenticatedUser user,
        @Valid @RequestBody CreatePurchaseOrderRequest request,
        HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(procurementService.createPurchaseOrder(user.tenantId(), user.userId(), request, httpRequest.getRemoteAddr()));
    }

    @PostMapping("/orders/{poId}/approve")
    @PreAuthorize("hasAuthority('PERM_procurement.approve')")
    public PurchaseOrderResponse approveOrder(
        @AuthenticationPrincipal AuthenticatedUser user,
        @PathVariable UUID poId,
        HttpServletRequest httpRequest
    ) {
        return procurementService.approvePurchaseOrder(user.tenantId(), user.userId(), poId, httpRequest.getRemoteAddr());
    }

    @PostMapping("/orders/{poId}/receive")
    @PreAuthorize("hasAuthority('PERM_procurement.receive')")
    public PurchaseOrderResponse receiveOrder(
        @AuthenticationPrincipal AuthenticatedUser user,
        @PathVariable UUID poId,
        HttpServletRequest httpRequest
    ) {
        return procurementService.receivePurchaseOrder(user.tenantId(), user.userId(), poId, httpRequest.getRemoteAddr());
    }

    @PostMapping("/orders/{poId}/cancel")
    @PreAuthorize("hasAuthority('PERM_procurement.cancel')")
    public PurchaseOrderResponse cancelOrder(
        @AuthenticationPrincipal AuthenticatedUser user,
        @PathVariable UUID poId,
        HttpServletRequest httpRequest
    ) {
        return procurementService.cancelPurchaseOrder(user.tenantId(), user.userId(), poId, httpRequest.getRemoteAddr());
    }
}
