package com.nexerp.inventory.stock.service;

import com.nexerp.common.exception.BadRequestException;
import com.nexerp.inventory.catalog.entity.Product;
import com.nexerp.inventory.catalog.repository.ProductRepository;
import com.nexerp.inventory.stock.dto.LowStockAlertResponse;
import com.nexerp.inventory.stock.dto.StockMovementRequest;
import com.nexerp.inventory.stock.dto.StockMovementResponse;
import com.nexerp.inventory.stock.dto.StockTransferRequest;
import com.nexerp.inventory.stock.dto.StockTransferResponse;
import com.nexerp.inventory.stock.entity.StockBalance;
import com.nexerp.inventory.stock.entity.StockMovement;
import com.nexerp.inventory.stock.entity.StockTransfer;
import com.nexerp.inventory.stock.repository.StockBalanceRepository;
import com.nexerp.inventory.stock.repository.StockMovementRepository;
import com.nexerp.inventory.stock.repository.StockTransferRepository;
import com.nexerp.inventory.warehouse.entity.Warehouse;
import com.nexerp.inventory.warehouse.repository.WarehouseRepository;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.tenant.entity.Tenant;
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
class StockServiceTest {

    @Mock
    private StockBalanceRepository stockBalanceRepository;
    @Mock
    private StockMovementRepository stockMovementRepository;
    @Mock
    private StockTransferRepository stockTransferRepository;
    @Mock
    private WarehouseRepository warehouseRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private AuditService auditService;

    private StockService stockService;
    private Tenant tenant;
    private Warehouse whA;
    private Warehouse whB;
    private Product product;
    private UUID actorId;

    @BeforeEach
    void setUp() {
        stockService = new StockService(
            stockBalanceRepository,
            stockMovementRepository,
            stockTransferRepository,
            warehouseRepository,
            productRepository,
            auditService
        );
        tenant = new Tenant("Acme Corp", "acme-corp");
        ReflectionTestUtils.setField(tenant, "id", UUID.randomUUID());

        whA = new Warehouse(tenant, "WH-A", "Warehouse A", "Mumbai");
        ReflectionTestUtils.setField(whA, "id", UUID.randomUUID());
        whB = new Warehouse(tenant, "WH-B", "Warehouse B", "Pune");
        ReflectionTestUtils.setField(whB, "id", UUID.randomUUID());

        product = new Product(
            tenant, null, "SKU-100", "Widget", "Test widget",
            "UNIT", new BigDecimal("25.00"), new BigDecimal("15")
        );
        ReflectionTestUtils.setField(product, "id", UUID.randomUUID());
        actorId = UUID.randomUUID();
    }

    @Test
    void shouldRecordInboundStockMovementAndUpdateBalance() {
        StockBalance balance = new StockBalance(tenant, whA, product);
        balance.setQuantity(new BigDecimal("10"));

        when(warehouseRepository.findByTenant_IdAndId(tenant.getId(), whA.getId()))
            .thenReturn(Optional.of(whA));
        when(productRepository.findByTenant_IdAndId(tenant.getId(), product.getId()))
            .thenReturn(Optional.of(product));
        when(stockBalanceRepository.findByTenant_IdAndWarehouse_IdAndProduct_Id(
            tenant.getId(), whA.getId(), product.getId()
        )).thenReturn(Optional.of(balance));
        when(stockMovementRepository.save(any(StockMovement.class))).thenAnswer(inv -> {
            StockMovement m = inv.getArgument(0);
            ReflectionTestUtils.setField(m, "id", UUID.randomUUID());
            return m;
        });

        StockMovementResponse res = stockService.recordMovement(
            tenant.getId(), actorId,
            new StockMovementRequest(
                whA.getId(), product.getId(), StockMovement.MovementType.INBOUND,
                new BigDecimal("25"), "PO", "PO-101", "Initial receipt"
            ),
            "127.0.0.1"
        );

        assertEquals(new BigDecimal("35"), res.balanceAfter());
        assertEquals(new BigDecimal("35"), balance.getQuantity());
        verify(auditService).record(
            eq(tenant), eq(actorId), eq("STOCK_MOVEMENT_RECORDED"),
            eq("STOCK_MOVEMENT"), anyString(), anyString(), eq("127.0.0.1")
        );
    }

    @Test
    void shouldRejectOutboundMovementWhenStockInsufficient() {
        StockBalance balance = new StockBalance(tenant, whA, product);
        balance.setQuantity(new BigDecimal("5"));

        when(warehouseRepository.findByTenant_IdAndId(tenant.getId(), whA.getId()))
            .thenReturn(Optional.of(whA));
        when(productRepository.findByTenant_IdAndId(tenant.getId(), product.getId()))
            .thenReturn(Optional.of(product));
        when(stockBalanceRepository.findByTenant_IdAndWarehouse_IdAndProduct_Id(
            tenant.getId(), whA.getId(), product.getId()
        )).thenReturn(Optional.of(balance));

        assertThrows(BadRequestException.class, () ->
            stockService.recordMovement(
                tenant.getId(), actorId,
                new StockMovementRequest(
                    whA.getId(), product.getId(), StockMovement.MovementType.OUTBOUND,
                    new BigDecimal("10"), null, null, "Sale"
                ),
                "127.0.0.1"
            )
        );
    }

    @Test
    void shouldTransferStockBetweenWarehousesAtomically() {
        StockBalance sourceBalance = new StockBalance(tenant, whA, product);
        sourceBalance.setQuantity(new BigDecimal("40"));
        StockBalance destBalance = new StockBalance(tenant, whB, product);
        destBalance.setQuantity(new BigDecimal("5"));

        when(warehouseRepository.findByTenant_IdAndId(tenant.getId(), whA.getId()))
            .thenReturn(Optional.of(whA));
        when(warehouseRepository.findByTenant_IdAndId(tenant.getId(), whB.getId()))
            .thenReturn(Optional.of(whB));
        when(productRepository.findByTenant_IdAndId(tenant.getId(), product.getId()))
            .thenReturn(Optional.of(product));
        when(stockBalanceRepository.findByTenant_IdAndWarehouse_IdAndProduct_Id(
            tenant.getId(), whA.getId(), product.getId()
        )).thenReturn(Optional.of(sourceBalance));
        when(stockBalanceRepository.findByTenant_IdAndWarehouse_IdAndProduct_Id(
            tenant.getId(), whB.getId(), product.getId()
        )).thenReturn(Optional.of(destBalance));
        when(stockTransferRepository.save(any(StockTransfer.class))).thenAnswer(inv -> {
            StockTransfer t = inv.getArgument(0);
            ReflectionTestUtils.setField(t, "id", UUID.randomUUID());
            return t;
        });

        StockTransferResponse res = stockService.transferStock(
            tenant.getId(), actorId,
            new StockTransferRequest(whA.getId(), whB.getId(), product.getId(), new BigDecimal("12"), "Rebalance"),
            "127.0.0.1"
        );

        assertEquals(new BigDecimal("28"), sourceBalance.getQuantity());
        assertEquals(new BigDecimal("17"), destBalance.getQuantity());
        assertEquals(StockTransfer.Status.COMPLETED, res.status());
        verify(stockMovementRepository, times(2)).save(any(StockMovement.class));
        verify(auditService).record(
            eq(tenant), eq(actorId), eq("STOCK_TRANSFERRED"),
            eq("STOCK_TRANSFER"), anyString(), anyString(), eq("127.0.0.1")
        );
    }

    @Test
    void shouldRejectTransferToSameWarehouse() {
        assertThrows(BadRequestException.class, () ->
            stockService.transferStock(
                tenant.getId(), actorId,
                new StockTransferRequest(whA.getId(), whA.getId(), product.getId(), BigDecimal.ONE, null),
                "127.0.0.1"
            )
        );
    }

    @Test
    void shouldComputeLowStockAlertShortfall() {
        StockBalance lowBalance = new StockBalance(tenant, whA, product);
        lowBalance.setQuantity(new BigDecimal("8"));
        lowBalance.setReservedQuantity(new BigDecimal("2")); // available = 6, reorderLevel = 15, shortfall = 9

        when(stockBalanceRepository.findLowStockBalances(tenant.getId()))
            .thenReturn(List.of(lowBalance));

        List<LowStockAlertResponse> alerts = stockService.getLowStockAlerts(tenant.getId());

        assertEquals(1, alerts.size());
        assertEquals(new BigDecimal("6"), alerts.get(0).availableQuantity());
        assertEquals(new BigDecimal("15"), alerts.get(0).reorderLevel());
        assertEquals(new BigDecimal("9"), alerts.get(0).shortfall());
    }
}
