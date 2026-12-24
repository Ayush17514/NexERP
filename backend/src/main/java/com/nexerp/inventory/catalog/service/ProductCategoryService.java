package com.nexerp.inventory.catalog.service;

import com.nexerp.common.exception.ConflictException;
import com.nexerp.common.exception.ResourceNotFoundException;
import com.nexerp.inventory.catalog.dto.ProductCategoryRequest;
import com.nexerp.inventory.catalog.dto.ProductCategoryResponse;
import com.nexerp.inventory.catalog.entity.ProductCategory;
import com.nexerp.inventory.catalog.repository.ProductCategoryRepository;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class ProductCategoryService {

    private final ProductCategoryRepository categoryRepository;
    private final TenantRepository tenantRepository;
    private final AuditService auditService;

    public ProductCategoryService(
        ProductCategoryRepository categoryRepository,
        TenantRepository tenantRepository,
        AuditService auditService
    ) {
        this.categoryRepository = categoryRepository;
        this.tenantRepository = tenantRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<ProductCategoryResponse> list(UUID tenantId) {
        return categoryRepository.findAllByTenant_IdOrderByNameAsc(tenantId).stream()
            .map(ProductCategoryResponse::from)
            .toList();
    }

    @Transactional(readOnly = true)
    public ProductCategoryResponse get(UUID tenantId, UUID categoryId) {
        return ProductCategoryResponse.from(requireCategory(tenantId, categoryId));
    }

    @Transactional
    public ProductCategoryResponse create(
        UUID tenantId,
        UUID actorUserId,
        ProductCategoryRequest request,
        String ipAddress
    ) {
        String name = request.name().trim();
        if (categoryRepository.existsByTenant_IdAndNameIgnoreCase(tenantId, name)) {
            throw new ConflictException("Category '" + name + "' already exists in this organization");
        }

        Tenant tenant = tenantRepository.findById(tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));

        ProductCategory category = categoryRepository.save(
            new ProductCategory(tenant, name, trimOrNull(request.description()))
        );

        auditService.record(
            tenant, actorUserId, "PRODUCT_CATEGORY_CREATED", "PRODUCT_CATEGORY",
            category.getId().toString(), "Created category '" + category.getName() + "'", ipAddress
        );
        return ProductCategoryResponse.from(category);
    }

    @Transactional
    public ProductCategoryResponse update(
        UUID tenantId,
        UUID actorUserId,
        UUID categoryId,
        ProductCategoryRequest request,
        String ipAddress
    ) {
        ProductCategory category = requireCategory(tenantId, categoryId);
        String name = request.name().trim();
        if (categoryRepository.existsByTenant_IdAndNameIgnoreCaseAndIdNot(tenantId, name, categoryId)) {
            throw new ConflictException("Category '" + name + "' already exists in this organization");
        }

        category.setName(name);
        category.setDescription(trimOrNull(request.description()));
        if (request.status() != null) {
            category.setStatus(request.status());
        }
        category = categoryRepository.save(category);

        auditService.record(
            category.getTenant(), actorUserId, "PRODUCT_CATEGORY_UPDATED", "PRODUCT_CATEGORY",
            category.getId().toString(), "Updated category '" + category.getName() + "'", ipAddress
        );
        return ProductCategoryResponse.from(category);
    }

    @Transactional
    public ProductCategoryResponse deactivate(
        UUID tenantId,
        UUID actorUserId,
        UUID categoryId,
        String ipAddress
    ) {
        ProductCategory category = requireCategory(tenantId, categoryId);
        category.setStatus(ProductCategory.Status.INACTIVE);
        category = categoryRepository.save(category);

        auditService.record(
            category.getTenant(), actorUserId, "PRODUCT_CATEGORY_DEACTIVATED", "PRODUCT_CATEGORY",
            category.getId().toString(), "Deactivated category '" + category.getName() + "'", ipAddress
        );
        return ProductCategoryResponse.from(category);
    }

    private ProductCategory requireCategory(UUID tenantId, UUID categoryId) {
        return categoryRepository.findByTenant_IdAndId(tenantId, categoryId)
            .orElseThrow(() -> new ResourceNotFoundException("Product category not found"));
    }

    private static String trimOrNull(String value) {
        return value == null ? null : value.trim();
    }
}
