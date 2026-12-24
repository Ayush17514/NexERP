package com.nexerp.inventory.warehouse.controller;

import com.nexerp.inventory.warehouse.dto.WarehouseRequest;
import com.nexerp.inventory.warehouse.dto.WarehouseResponse;
import com.nexerp.inventory.warehouse.service.WarehouseService;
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
@RequestMapping("/api/v1/warehouses")
public class WarehouseController {

    private final WarehouseService warehouseService;

    public WarehouseController(WarehouseService warehouseService) {
        this.warehouseService = warehouseService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_warehouses.view')")
    public List<WarehouseResponse> list(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return warehouseService.list(currentUser.tenantId());
    }

    @GetMapping("/{warehouseId}")
    @PreAuthorize("hasAuthority('PERM_warehouses.view')")
    public WarehouseResponse get(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID warehouseId
    ) {
        return warehouseService.get(currentUser.tenantId(), warehouseId);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PERM_warehouses.create')")
    public ResponseEntity<WarehouseResponse> create(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @Valid @RequestBody WarehouseRequest request,
        HttpServletRequest httpRequest
    ) {
        WarehouseResponse created = warehouseService.create(
            currentUser.tenantId(), currentUser.userId(), request, httpRequest.getRemoteAddr()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{warehouseId}")
    @PreAuthorize("hasAuthority('PERM_warehouses.update')")
    public WarehouseResponse update(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID warehouseId,
        @Valid @RequestBody WarehouseRequest request,
        HttpServletRequest httpRequest
    ) {
        return warehouseService.update(
            currentUser.tenantId(), currentUser.userId(), warehouseId, request, httpRequest.getRemoteAddr()
        );
    }

    @DeleteMapping("/{warehouseId}")
    @PreAuthorize("hasAuthority('PERM_warehouses.delete')")
    public WarehouseResponse deactivate(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID warehouseId,
        HttpServletRequest httpRequest
    ) {
        return warehouseService.deactivate(
            currentUser.tenantId(), currentUser.userId(), warehouseId, httpRequest.getRemoteAddr()
        );
    }
}
