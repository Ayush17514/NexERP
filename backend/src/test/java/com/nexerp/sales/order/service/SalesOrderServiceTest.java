package com.nexerp.sales.order.service;

import com.nexerp.common.exception.BadRequestException;
import com.nexerp.inventory.catalog.entity.Product;
import com.nexerp.inventory.catalog.repository.ProductRepository;
import com.nexerp.inventory.stock.entity.StockBalance;
import com.nexerp.inventory.stock.repository.StockBalanceRepository;
import com.nexerp.inventory.warehouse.entity.Warehouse;
import com.nexerp.inventory.warehouse.repository.WarehouseRepository;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import com.nexerp.sales.customer.entity.Customer;
import com.nexerp.sales.customer.repository.CustomerRepository;
import com.nexerp.sales.order.dto.SalesOrderResponse;
import com.nexerp.sales.order.entity.SalesOrder;
import com.nexerp.sales.order.entity.SalesOrderItem;
import com.nexerp.sales.order.repository.SalesOrderItemRepository;
import com.nexerp.sales.order.repository.SalesOrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SalesOrderServiceTest {

    @Mock private SalesOrderRepository orderRepository;
    @Mock private SalesOrderItemRepository itemRepository;
    @Mock private CustomerRepository customerRepository;
    @Mock private WarehouseRepository warehouseRepository;
    @Mock private ProductRepository productRepository;
    @Mock private StockBalanceRepository stockBalanceRepository;
    @Mock private TenantRepository tenantRepository;
    @Mock private AuditService auditService;

    private SalesOrderService service;
    private Tenant tenant;
    private Warehouse warehouse;
    private Product product;
    private Customer customer;
    private UUID actorId;

    @BeforeEach
    void setUp() {
        service = new SalesOrderService(
            orderRepository, itemRepository, customerRepository, warehouseRepository,
            productRepository, stockBalanceRepository, tenantRepository, auditService
        );
        tenant = new Tenant("Acme Corp", "acme-corp");
        ReflectionTestUtils.setField(tenant, "id", UUID.randomUUID());
        warehouse = new Warehouse(tenant, "WH-1", "Main WH", "Mumbai");
        ReflectionTestUtils.setField(warehouse, "id", UUID.randomUUID());
        product = new Product(tenant, null, "SKU-1", "Widget", null, "UNIT", new BigDecimal("100"), BigDecimal.ZERO);
        ReflectionTestUtils.setField(product, "id", UUID.randomUUID());
        customer = new Customer(tenant, "CUST-1", "Global Retail", "buy@global.local", null, null);
        ReflectionTestUtils.setField(customer, "id", UUID.randomUUID());
        actorId = UUID.randomUUID();
    }

    @Test
    void shouldApproveOrderAndReserveStock() {
        SalesOrder order = new SalesOrder(tenant, "SO-1001", customer, warehouse, new BigDecimal("500"), null, actorId);
        UUID orderId = UUID.randomUUID();
        ReflectionTestUtils.setField(order, "id", orderId);
        order.setStatus(SalesOrder.Status.PENDING_APPROVAL);

        SalesOrderItem item = new SalesOrderItem(tenant, order, product, new BigDecimal("5"), new BigDecimal("100"));
        StockBalance balance = new StockBalance(tenant, warehouse, product);
        balance.setQuantity(new BigDecimal("10"));

        when(orderRepository.findByTenant_IdAndId(tenant.getId(), orderId)).thenReturn(Optional.of(order));
        when(itemRepository.findAllByTenant_IdAndSalesOrder_Id(tenant.getId(), orderId)).thenReturn(List.of(item));
        when(stockBalanceRepository.findByTenant_IdAndWarehouse_IdAndProduct_Id(
            tenant.getId(), warehouse.getId(), product.getId()
        )).thenReturn(Optional.of(balance));
        when(orderRepository.save(any(SalesOrder.class))).thenAnswer(inv -> inv.getArgument(0));

        SalesOrderResponse res = service.approve(tenant.getId(), actorId, orderId, "127.0.0.1");

        assertEquals(SalesOrder.Status.APPROVED, res.status());
        assertEquals(new BigDecimal("5"), balance.getReservedQuantity());
        assertEquals(new BigDecimal("5"), balance.getAvailableQuantity());
    }

    @Test
    void shouldReleaseReservedStockOnCancel() {
        SalesOrder order = new SalesOrder(tenant, "SO-1002", customer, warehouse, new BigDecimal("500"), null, actorId);
        UUID orderId = UUID.randomUUID();
        ReflectionTestUtils.setField(order, "id", orderId);
        order.setStatus(SalesOrder.Status.APPROVED);

        SalesOrderItem item = new SalesOrderItem(tenant, order, product, new BigDecimal("5"), new BigDecimal("100"));
        StockBalance balance = new StockBalance(tenant, warehouse, product);
        balance.setQuantity(new BigDecimal("10"));
        balance.setReservedQuantity(new BigDecimal("5"));

        when(orderRepository.findByTenant_IdAndId(tenant.getId(), orderId)).thenReturn(Optional.of(order));
        when(itemRepository.findAllByTenant_IdAndSalesOrder_Id(tenant.getId(), orderId)).thenReturn(List.of(item));
        when(stockBalanceRepository.findByTenant_IdAndWarehouse_IdAndProduct_Id(
            tenant.getId(), warehouse.getId(), product.getId()
        )).thenReturn(Optional.of(balance));
        when(orderRepository.save(any(SalesOrder.class))).thenAnswer(inv -> inv.getArgument(0));

        SalesOrderResponse res = service.cancel(tenant.getId(), actorId, orderId, "127.0.0.1");

        assertEquals(SalesOrder.Status.CANCELLED, res.status());
        assertEquals(BigDecimal.ZERO, balance.getReservedQuantity());
    }

    @Test
    void shouldRejectApprovalWhenStockInsufficient() {
        SalesOrder order = new SalesOrder(tenant, "SO-1003", customer, warehouse, new BigDecimal("500"), null, actorId);
        UUID orderId = UUID.randomUUID();
        ReflectionTestUtils.setField(order, "id", orderId);

        SalesOrderItem item = new SalesOrderItem(tenant, order, product, new BigDecimal("8"), new BigDecimal("100"));
        StockBalance balance = new StockBalance(tenant, warehouse, product);
        balance.setQuantity(new BigDecimal("5"));

        when(orderRepository.findByTenant_IdAndId(tenant.getId(), orderId)).thenReturn(Optional.of(order));
        when(itemRepository.findAllByTenant_IdAndSalesOrder_Id(tenant.getId(), orderId)).thenReturn(List.of(item));
        when(stockBalanceRepository.findByTenant_IdAndWarehouse_IdAndProduct_Id(
            tenant.getId(), warehouse.getId(), product.getId()
        )).thenReturn(Optional.of(balance));

        assertThrows(BadRequestException.class, () ->
            service.approve(tenant.getId(), actorId, orderId, "127.0.0.1")
        );
    }
}
