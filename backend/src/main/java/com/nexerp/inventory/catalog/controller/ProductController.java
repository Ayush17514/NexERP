package com.nexerp.inventory.catalog.controller;

import com.nexerp.inventory.catalog.dto.CreateProductRequest;
import com.nexerp.inventory.catalog.dto.ProductResponse;
import com.nexerp.inventory.catalog.dto.UpdateProductRequest;
import com.nexerp.inventory.catalog.service.ProductService;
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
@RequestMapping("/api/v1/inventory/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_inventory.view')")
    public List<ProductResponse> list(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @RequestParam(required = false) UUID categoryId
    ) {
        return productService.list(currentUser.tenantId(), categoryId);
    }

    @GetMapping("/{productId}")
    @PreAuthorize("hasAuthority('PERM_inventory.view')")
    public ProductResponse get(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID productId
    ) {
        return productService.get(currentUser.tenantId(), productId);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PERM_inventory.create')")
    public ResponseEntity<ProductResponse> create(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @Valid @RequestBody CreateProductRequest request,
        HttpServletRequest httpRequest
    ) {
        ProductResponse created = productService.create(
            currentUser.tenantId(), currentUser.userId(), request, httpRequest.getRemoteAddr()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{productId}")
    @PreAuthorize("hasAuthority('PERM_inventory.update')")
    public ProductResponse update(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID productId,
        @Valid @RequestBody UpdateProductRequest request,
        HttpServletRequest httpRequest
    ) {
        return productService.update(
            currentUser.tenantId(), currentUser.userId(), productId, request, httpRequest.getRemoteAddr()
        );
    }

    @DeleteMapping("/{productId}")
    @PreAuthorize("hasAuthority('PERM_inventory.delete')")
    public ProductResponse deactivate(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID productId,
        HttpServletRequest httpRequest
    ) {
        return productService.deactivate(
            currentUser.tenantId(), currentUser.userId(), productId, httpRequest.getRemoteAddr()
        );
    }
}
