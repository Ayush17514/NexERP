package com.nexerp.inventory.catalog.service;

import com.nexerp.common.exception.ConflictException;
import com.nexerp.common.exception.ResourceNotFoundException;
import com.nexerp.inventory.catalog.dto.CreateProductRequest;
import com.nexerp.inventory.catalog.dto.ProductResponse;
import com.nexerp.inventory.catalog.dto.UpdateProductRequest;
import com.nexerp.inventory.catalog.entity.Product;
import com.nexerp.inventory.catalog.entity.ProductCategory;
import com.nexerp.inventory.catalog.repository.ProductCategoryRepository;
import com.nexerp.inventory.catalog.repository.ProductRepository;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final ProductCategoryRepository categoryRepository;
    private final TenantRepository tenantRepository;
    private final AuditService auditService;

    public ProductService(
        ProductRepository productRepository,
        ProductCategoryRepository categoryRepository,
        TenantRepository tenantRepository,
        AuditService auditService
    ) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.tenantRepository = tenantRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> list(UUID tenantId, UUID categoryId) {
        List<Product> products = categoryId == null
            ? productRepository.findAllByTenant_IdOrderByNameAsc(tenantId)
            : productRepository.findAllByTenant_IdAndCategory_IdOrderByNameAsc(tenantId, categoryId);
        return products.stream().map(ProductResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse get(UUID tenantId, UUID productId) {
        return ProductResponse.from(requireProduct(tenantId, productId));
    }

    @Transactional
    public ProductResponse create(
        UUID tenantId,
        UUID actorUserId,
        CreateProductRequest request,
        String ipAddress
    ) {
        String sku = request.sku().trim().toUpperCase();
        if (productRepository.existsByTenant_IdAndSkuIgnoreCase(tenantId, sku)) {
            throw new ConflictException("Product with SKU '" + sku + "' already exists in this organization");
        }

        Tenant tenant = tenantRepository.findById(tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));
        ProductCategory category = resolveCategory(tenantId, request.categoryId());

        String uom = request.unitOfMeasure() == null || request.unitOfMeasure().isBlank()
            ? "UNIT"
            : request.unitOfMeasure().trim().toUpperCase();
        BigDecimal reorderLevel = request.reorderLevel() == null
            ? BigDecimal.ZERO
            : request.reorderLevel();

        Product product = productRepository.save(
            new Product(
                tenant,
                category,
                sku,
                request.name().trim(),
                trimOrNull(request.description()),
                uom,
                request.unitPrice(),
                reorderLevel
            )
        );

        auditService.record(
            tenant, actorUserId, "PRODUCT_CREATED", "PRODUCT",
            product.getId().toString(), "Created product " + product.getSku() + " (" + product.getName() + ")", ipAddress
        );
        return ProductResponse.from(product);
    }

    @Transactional
    public ProductResponse update(
        UUID tenantId,
        UUID actorUserId,
        UUID productId,
        UpdateProductRequest request,
        String ipAddress
    ) {
        Product product = requireProduct(tenantId, productId);
        String sku = request.sku().trim().toUpperCase();
        if (productRepository.existsByTenant_IdAndSkuIgnoreCaseAndIdNot(tenantId, sku, productId)) {
            throw new ConflictException("Product with SKU '" + sku + "' already exists in this organization");
        }

        product.setCategory(resolveCategory(tenantId, request.categoryId()));
        product.setSku(sku);
        product.setName(request.name().trim());
        product.setDescription(trimOrNull(request.description()));
        if (request.unitOfMeasure() != null && !request.unitOfMeasure().isBlank()) {
            product.setUnitOfMeasure(request.unitOfMeasure().trim().toUpperCase());
        }
        product.setUnitPrice(request.unitPrice());
        if (request.reorderLevel() != null) {
            product.setReorderLevel(request.reorderLevel());
        }
        if (request.status() != null) {
            product.setStatus(request.status());
        }
        product = productRepository.save(product);

        auditService.record(
            product.getTenant(), actorUserId, "PRODUCT_UPDATED", "PRODUCT",
            product.getId().toString(), "Updated product " + product.getSku(), ipAddress
        );
        return ProductResponse.from(product);
    }

    @Transactional
    public ProductResponse deactivate(
        UUID tenantId,
        UUID actorUserId,
        UUID productId,
        String ipAddress
    ) {
        Product product = requireProduct(tenantId, productId);
        product.setStatus(Product.Status.INACTIVE);
        product = productRepository.save(product);

        auditService.record(
            product.getTenant(), actorUserId, "PRODUCT_DEACTIVATED", "PRODUCT",
            product.getId().toString(), "Deactivated product " + product.getSku(), ipAddress
        );
        return ProductResponse.from(product);
    }

    private Product requireProduct(UUID tenantId, UUID productId) {
        return productRepository.findByTenant_IdAndId(tenantId, productId)
            .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
    }

    private ProductCategory resolveCategory(UUID tenantId, UUID categoryId) {
        if (categoryId == null) {
            return null;
        }
        return categoryRepository.findByTenant_IdAndId(tenantId, categoryId)
            .orElseThrow(() -> new ResourceNotFoundException("Product category not found"));
    }

    private static String trimOrNull(String value) {
        return value == null ? null : value.trim();
    }
}
