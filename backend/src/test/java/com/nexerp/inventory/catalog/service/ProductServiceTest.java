package com.nexerp.inventory.catalog.service;

import com.nexerp.common.exception.ConflictException;
import com.nexerp.common.exception.ResourceNotFoundException;
import com.nexerp.inventory.catalog.dto.CreateProductRequest;
import com.nexerp.inventory.catalog.dto.ProductResponse;
import com.nexerp.inventory.catalog.entity.Product;
import com.nexerp.inventory.catalog.entity.ProductCategory;
import com.nexerp.inventory.catalog.repository.ProductCategoryRepository;
import com.nexerp.inventory.catalog.repository.ProductRepository;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;
    @Mock
    private ProductCategoryRepository categoryRepository;
    @Mock
    private TenantRepository tenantRepository;
    @Mock
    private AuditService auditService;

    private ProductService productService;
    private Tenant tenant;
    private UUID actorId;

    @BeforeEach
    void setUp() {
        productService = new ProductService(
            productRepository, categoryRepository, tenantRepository, auditService
        );
        tenant = new Tenant("Acme Corp", "acme-corp");
        ReflectionTestUtils.setField(tenant, "id", UUID.randomUUID());
        actorId = UUID.randomUUID();
    }

    @Test
    void shouldCreateProductWithNormalizedSkuAndAudit() {
        ProductCategory category = new ProductCategory(tenant, "Hardware", "Hardware items");
        UUID categoryId = UUID.randomUUID();
        ReflectionTestUtils.setField(category, "id", categoryId);

        when(productRepository.existsByTenant_IdAndSkuIgnoreCase(tenant.getId(), "SKU-001"))
            .thenReturn(false);
        when(tenantRepository.findById(tenant.getId())).thenReturn(Optional.of(tenant));
        when(categoryRepository.findByTenant_IdAndId(tenant.getId(), categoryId))
            .thenReturn(Optional.of(category));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> {
            Product p = inv.getArgument(0);
            ReflectionTestUtils.setField(p, "id", UUID.randomUUID());
            return p;
        });

        ProductResponse res = productService.create(
            tenant.getId(), actorId,
            new CreateProductRequest(
                categoryId, "sku-001", "Laptop Stand", "Aluminum stand",
                "pcs", new BigDecimal("49.99"), new BigDecimal("10")
            ),
            "127.0.0.1"
        );

        assertEquals("SKU-001", res.sku());
        assertEquals("PCS", res.unitOfMeasure());
        assertEquals("Hardware", res.categoryName());
        assertEquals(Product.Status.ACTIVE, res.status());
        verify(auditService).record(
            eq(tenant), eq(actorId), eq("PRODUCT_CREATED"),
            eq("PRODUCT"), anyString(), anyString(), eq("127.0.0.1")
        );
    }

    @Test
    void shouldRejectDuplicateSkuInSameTenant() {
        when(productRepository.existsByTenant_IdAndSkuIgnoreCase(tenant.getId(), "SKU-001"))
            .thenReturn(true);

        assertThrows(ConflictException.class, () ->
            productService.create(
                tenant.getId(), actorId,
                new CreateProductRequest(null, "sku-001", "Item", null, "UNIT", BigDecimal.TEN, BigDecimal.ZERO),
                "127.0.0.1"
            )
        );
    }

    @Test
    void shouldRejectCategoryFromAnotherTenant() {
        UUID foreignCategoryId = UUID.randomUUID();
        when(productRepository.existsByTenant_IdAndSkuIgnoreCase(tenant.getId(), "SKU-002"))
            .thenReturn(false);
        when(tenantRepository.findById(tenant.getId())).thenReturn(Optional.of(tenant));
        when(categoryRepository.findByTenant_IdAndId(tenant.getId(), foreignCategoryId))
            .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
            productService.create(
                tenant.getId(), actorId,
                new CreateProductRequest(foreignCategoryId, "sku-002", "Item", null, "UNIT", BigDecimal.TEN, BigDecimal.ZERO),
                "127.0.0.1"
            )
        );
    }
}
