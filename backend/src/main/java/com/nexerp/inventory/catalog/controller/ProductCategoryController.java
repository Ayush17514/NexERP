package com.nexerp.inventory.catalog.controller;

import com.nexerp.inventory.catalog.dto.ProductCategoryRequest;
import com.nexerp.inventory.catalog.dto.ProductCategoryResponse;
import com.nexerp.inventory.catalog.service.ProductCategoryService;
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
@RequestMapping("/api/v1/inventory/categories")
public class ProductCategoryController {

    private final ProductCategoryService categoryService;

    public ProductCategoryController(ProductCategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_inventory.view')")
    public List<ProductCategoryResponse> list(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return categoryService.list(currentUser.tenantId());
    }

    @GetMapping("/{categoryId}")
    @PreAuthorize("hasAuthority('PERM_inventory.view')")
    public ProductCategoryResponse get(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID categoryId
    ) {
        return categoryService.get(currentUser.tenantId(), categoryId);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PERM_inventory.create')")
    public ResponseEntity<ProductCategoryResponse> create(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @Valid @RequestBody ProductCategoryRequest request,
        HttpServletRequest httpRequest
    ) {
        ProductCategoryResponse created = categoryService.create(
            currentUser.tenantId(), currentUser.userId(), request, httpRequest.getRemoteAddr()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{categoryId}")
    @PreAuthorize("hasAuthority('PERM_inventory.update')")
    public ProductCategoryResponse update(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID categoryId,
        @Valid @RequestBody ProductCategoryRequest request,
        HttpServletRequest httpRequest
    ) {
        return categoryService.update(
            currentUser.tenantId(), currentUser.userId(), categoryId, request, httpRequest.getRemoteAddr()
        );
    }

    @DeleteMapping("/{categoryId}")
    @PreAuthorize("hasAuthority('PERM_inventory.delete')")
    public ProductCategoryResponse deactivate(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID categoryId,
        HttpServletRequest httpRequest
    ) {
        return categoryService.deactivate(
            currentUser.tenantId(), currentUser.userId(), categoryId, httpRequest.getRemoteAddr()
        );
    }
}
