package com.nexerp.inventory.stock.controller;

import com.nexerp.inventory.stock.dto.*;
import com.nexerp.inventory.stock.service.StockService;
import com.nexerp.platform.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/inventory/stock")
public class StockController {

    private final StockService stockService;

    public StockController(StockService stockService) {
        this.stockService = stockService;
    }

    @GetMapping("/balances")
    @PreAuthorize("hasAuthority('PERM_inventory.view')")
    public List<StockBalanceResponse> listBalances(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @RequestParam(required = false) UUID warehouseId,
        @RequestParam(required = false) UUID productId
    ) {
        return stockService.listBalances(currentUser.tenantId(), warehouseId, productId);
    }

    @GetMapping("/movements")
    @PreAuthorize("hasAuthority('PERM_inventory.view')")
    public Page<StockMovementResponse> listMovements(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @RequestParam(required = false) UUID warehouseId,
        @RequestParam(required = false) UUID productId,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "25") int size
    ) {
        int boundedSize = Math.min(Math.max(size, 1), 100);
        int boundedPage = Math.max(page, 0);
        return stockService.listMovements(
            currentUser.tenantId(),
            warehouseId,
            productId,
            PageRequest.of(boundedPage, boundedSize)
        );
    }

    @PostMapping("/movements")
    @PreAuthorize("hasAuthority('PERM_inventory.update')")
    public ResponseEntity<StockMovementResponse> recordMovement(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @Valid @RequestBody StockMovementRequest request,
        HttpServletRequest httpRequest
    ) {
        StockMovementResponse response = stockService.recordMovement(
            currentUser.tenantId(),
            currentUser.userId(),
            request,
            httpRequest.getRemoteAddr()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/transfers")
    @PreAuthorize("hasAuthority('PERM_inventory.view')")
    public Page<StockTransferResponse> listTransfers(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "25") int size
    ) {
        int boundedSize = Math.min(Math.max(size, 1), 100);
        int boundedPage = Math.max(page, 0);
        return stockService.listTransfers(
            currentUser.tenantId(),
            PageRequest.of(boundedPage, boundedSize)
        );
    }

    @PostMapping("/transfers")
    @PreAuthorize("hasAuthority('PERM_inventory.update')")
    public ResponseEntity<StockTransferResponse> transferStock(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @Valid @RequestBody StockTransferRequest request,
        HttpServletRequest httpRequest
    ) {
        StockTransferResponse response = stockService.transferStock(
            currentUser.tenantId(),
            currentUser.userId(),
            request,
            httpRequest.getRemoteAddr()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/alerts/low-stock")
    @PreAuthorize("hasAuthority('PERM_inventory.view')")
    public List<LowStockAlertResponse> getLowStockAlerts(
        @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return stockService.getLowStockAlerts(currentUser.tenantId());
    }
}
