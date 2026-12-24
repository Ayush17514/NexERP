package com.nexerp.inventory.stock.service;

import com.nexerp.common.exception.BadRequestException;
import com.nexerp.common.exception.ResourceNotFoundException;
import com.nexerp.inventory.catalog.entity.Product;
import com.nexerp.inventory.catalog.repository.ProductRepository;
import com.nexerp.inventory.stock.dto.*;
import com.nexerp.inventory.stock.entity.StockBalance;
import com.nexerp.inventory.stock.entity.StockMovement;
import com.nexerp.inventory.stock.entity.StockTransfer;
import com.nexerp.inventory.stock.repository.StockBalanceRepository;
import com.nexerp.inventory.stock.repository.StockMovementRepository;
import com.nexerp.inventory.stock.repository.StockTransferRepository;
import com.nexerp.inventory.warehouse.entity.Warehouse;
import com.nexerp.inventory.warehouse.repository.WarehouseRepository;
import com.nexerp.platform.audit.service.AuditService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
public class StockService {

    private final StockBalanceRepository stockBalanceRepository;
    private final StockMovementRepository stockMovementRepository;
    private final StockTransferRepository stockTransferRepository;
    private final WarehouseRepository warehouseRepository;
    private final ProductRepository productRepository;
    private final AuditService auditService;

    public StockService(
        StockBalanceRepository stockBalanceRepository,
        StockMovementRepository stockMovementRepository,
        StockTransferRepository stockTransferRepository,
        WarehouseRepository warehouseRepository,
        ProductRepository productRepository,
        AuditService auditService
    ) {
        this.stockBalanceRepository = stockBalanceRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.stockTransferRepository = stockTransferRepository;
        this.warehouseRepository = warehouseRepository;
        this.productRepository = productRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<StockBalanceResponse> listBalances(UUID tenantId, UUID warehouseId, UUID productId) {
        List<StockBalance> balances;
        if (warehouseId != null && productId != null) {
            balances = stockBalanceRepository
                .findByTenant_IdAndWarehouse_IdAndProduct_Id(tenantId, warehouseId, productId)
                .map(List::of)
                .orElse(List.of());
        } else if (warehouseId != null) {
            balances = stockBalanceRepository.findAllByTenant_IdAndWarehouse_Id(tenantId, warehouseId);
        } else if (productId != null) {
            balances = stockBalanceRepository.findAllByTenant_IdAndProduct_Id(tenantId, productId);
        } else {
            balances = stockBalanceRepository.findAllByTenant_Id(tenantId);
        }
        return balances.stream().map(StockBalanceResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public Page<StockMovementResponse> listMovements(
        UUID tenantId,
        UUID warehouseId,
        UUID productId,
        Pageable pageable
    ) {
        Page<StockMovement> page;
        if (warehouseId != null) {
            page = stockMovementRepository.findAllByTenant_IdAndWarehouse_IdOrderByCreatedAtDesc(
                tenantId, warehouseId, pageable
            );
        } else if (productId != null) {
            page = stockMovementRepository.findAllByTenant_IdAndProduct_IdOrderByCreatedAtDesc(
                tenantId, productId, pageable
            );
        } else {
            page = stockMovementRepository.findAllByTenant_IdOrderByCreatedAtDesc(tenantId, pageable);
        }
        return page.map(StockMovementResponse::from);
    }

    @Transactional(readOnly = true)
    public Page<StockTransferResponse> listTransfers(UUID tenantId, Pageable pageable) {
        return stockTransferRepository.findAllByTenant_IdOrderByCreatedAtDesc(tenantId, pageable)
            .map(StockTransferResponse::from);
    }

    @Transactional(readOnly = true)
    public List<LowStockAlertResponse> getLowStockAlerts(UUID tenantId) {
        return stockBalanceRepository.findLowStockBalances(tenantId).stream()
            .map(LowStockAlertResponse::from)
            .toList();
    }

    @Transactional
    public StockMovementResponse recordMovement(
        UUID tenantId,
        UUID actorUserId,
        StockMovementRequest request,
        String ipAddress
    ) {
        if (request.movementType() == StockMovement.MovementType.TRANSFER_IN
            || request.movementType() == StockMovement.MovementType.TRANSFER_OUT) {
            throw new BadRequestException(
                "Use the stock transfer endpoint to record inter-warehouse transfers"
            );
        }

        Warehouse warehouse = requireActiveWarehouse(tenantId, request.warehouseId());
        Product product = requireActiveProduct(tenantId, request.productId());
        StockBalance balance = getOrCreateBalance(warehouse, product);

        BigDecimal newQuantity = applyQuantityChange(
            balance,
            request.quantity(),
            request.movementType().isInbound()
        );
        balance.setQuantity(newQuantity);
        stockBalanceRepository.save(balance);

        StockMovement movement = stockMovementRepository.save(
            new StockMovement(
                warehouse.getTenant(),
                warehouse,
                product,
                request.movementType(),
                request.quantity(),
                newQuantity,
                trimOrNull(request.referenceType()),
                trimOrNull(request.referenceId()),
                trimOrNull(request.notes()),
                actorUserId
            )
        );

        auditService.record(
            warehouse.getTenant(),
            actorUserId,
            "STOCK_MOVEMENT_RECORDED",
            "STOCK_MOVEMENT",
            movement.getId().toString(),
            request.movementType() + " qty=" + request.quantity() + " sku=" + product.getSku()
                + " warehouse=" + warehouse.getCode() + " balanceAfter=" + newQuantity,
            ipAddress
        );

        return StockMovementResponse.from(movement);
    }

    @Transactional
    public StockTransferResponse transferStock(
        UUID tenantId,
        UUID actorUserId,
        StockTransferRequest request,
        String ipAddress
    ) {
        if (request.sourceWarehouseId().equals(request.destinationWarehouseId())) {
            throw new BadRequestException("Source and destination warehouses must be different");
        }

        Warehouse source = requireActiveWarehouse(tenantId, request.sourceWarehouseId());
        Warehouse destination = requireActiveWarehouse(tenantId, request.destinationWarehouseId());
        Product product = requireActiveProduct(tenantId, request.productId());

        StockBalance sourceBalance = getOrCreateBalance(source, product);
        BigDecimal newSourceQty = applyQuantityChange(sourceBalance, request.quantity(), false);
        sourceBalance.setQuantity(newSourceQty);
        stockBalanceRepository.save(sourceBalance);

        StockBalance destBalance = getOrCreateBalance(destination, product);
        BigDecimal newDestQty = applyQuantityChange(destBalance, request.quantity(), true);
        destBalance.setQuantity(newDestQty);
        stockBalanceRepository.save(destBalance);

        StockTransfer transfer = stockTransferRepository.save(
            new StockTransfer(
                source.getTenant(),
                source,
                destination,
                product,
                request.quantity(),
                trimOrNull(request.notes()),
                actorUserId
            )
        );

        String transferId = transfer.getId().toString();
        stockMovementRepository.save(
            new StockMovement(
                source.getTenant(),
                source,
                product,
                StockMovement.MovementType.TRANSFER_OUT,
                request.quantity(),
                newSourceQty,
                "STOCK_TRANSFER",
                transferId,
                trimOrNull(request.notes()),
                actorUserId
            )
        );
        stockMovementRepository.save(
            new StockMovement(
                destination.getTenant(),
                destination,
                product,
                StockMovement.MovementType.TRANSFER_IN,
                request.quantity(),
                newDestQty,
                "STOCK_TRANSFER",
                transferId,
                trimOrNull(request.notes()),
                actorUserId
            )
        );

        auditService.record(
            source.getTenant(),
            actorUserId,
            "STOCK_TRANSFERRED",
            "STOCK_TRANSFER",
            transferId,
            "Transferred qty=" + request.quantity() + " sku=" + product.getSku()
                + " from " + source.getCode() + " to " + destination.getCode(),
            ipAddress
        );

        return StockTransferResponse.from(transfer);
    }

    private BigDecimal applyQuantityChange(StockBalance balance, BigDecimal qty, boolean inbound) {
        if (qty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Quantity must be greater than zero");
        }
        if (inbound) {
            return balance.getQuantity().add(qty);
        }
        BigDecimal available = balance.getAvailableQuantity();
        if (available.compareTo(qty) < 0) {
            throw new BadRequestException(
                "Insufficient available stock for SKU '" + balance.getProduct().getSku()
                    + "' in warehouse '" + balance.getWarehouse().getCode()
                    + "' (available=" + available + ", requested=" + qty + ")"
            );
        }
        return balance.getQuantity().subtract(qty);
    }

    private StockBalance getOrCreateBalance(Warehouse warehouse, Product product) {
        return stockBalanceRepository
            .findByTenant_IdAndWarehouse_IdAndProduct_Id(
                warehouse.getTenant().getId(),
                warehouse.getId(),
                product.getId()
            )
            .orElseGet(() -> new StockBalance(warehouse.getTenant(), warehouse, product));
    }

    private Warehouse requireActiveWarehouse(UUID tenantId, UUID warehouseId) {
        Warehouse warehouse = warehouseRepository.findByTenant_IdAndId(tenantId, warehouseId)
            .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found"));
        if (warehouse.getStatus() != Warehouse.Status.ACTIVE) {
            throw new BadRequestException("Warehouse '" + warehouse.getCode() + "' is not active");
        }
        return warehouse;
    }

    private Product requireActiveProduct(UUID tenantId, UUID productId) {
        Product product = productRepository.findByTenant_IdAndId(tenantId, productId)
            .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        if (product.getStatus() != Product.Status.ACTIVE) {
            throw new BadRequestException("Product '" + product.getSku() + "' is not active");
        }
        return product;
    }

    private static String trimOrNull(String value) {
        return value == null ? null : value.trim();
    }
}
