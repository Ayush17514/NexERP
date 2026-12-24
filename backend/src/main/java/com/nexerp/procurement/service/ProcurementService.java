package com.nexerp.procurement.service;

import com.nexerp.common.exception.BadRequestException;
import com.nexerp.common.exception.ConflictException;
import com.nexerp.common.exception.ResourceNotFoundException;
import com.nexerp.common.sequence.DocumentSequenceService;
import com.nexerp.inventory.catalog.entity.Product;
import com.nexerp.inventory.catalog.repository.ProductRepository;
import com.nexerp.inventory.stock.entity.StockBalance;
import com.nexerp.inventory.stock.entity.StockMovement;
import com.nexerp.inventory.stock.repository.StockBalanceRepository;
import com.nexerp.inventory.stock.repository.StockMovementRepository;
import com.nexerp.inventory.warehouse.entity.Warehouse;
import com.nexerp.inventory.warehouse.repository.WarehouseRepository;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import com.nexerp.procurement.dto.ProcurementDtos.*;
import com.nexerp.procurement.entity.PurchaseOrder;
import com.nexerp.procurement.entity.PurchaseOrderItem;
import com.nexerp.procurement.entity.Supplier;
import com.nexerp.procurement.repository.PurchaseOrderItemRepository;
import com.nexerp.procurement.repository.PurchaseOrderRepository;
import com.nexerp.procurement.repository.SupplierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class ProcurementService {

    private final SupplierRepository supplierRepository;
    private final PurchaseOrderRepository poRepository;
    private final PurchaseOrderItemRepository poItemRepository;
    private final WarehouseRepository warehouseRepository;
    private final ProductRepository productRepository;
    private final StockBalanceRepository stockBalanceRepository;
    private final StockMovementRepository stockMovementRepository;
    private final TenantRepository tenantRepository;
    private final DocumentSequenceService sequenceService;
    private final AuditService auditService;

    public ProcurementService(
        SupplierRepository supplierRepository,
        PurchaseOrderRepository poRepository,
        PurchaseOrderItemRepository poItemRepository,
        WarehouseRepository warehouseRepository,
        ProductRepository productRepository,
        StockBalanceRepository stockBalanceRepository,
        StockMovementRepository stockMovementRepository,
        TenantRepository tenantRepository,
        DocumentSequenceService sequenceService,
        AuditService auditService
    ) {
        this.supplierRepository = supplierRepository;
        this.poRepository = poRepository;
        this.poItemRepository = poItemRepository;
        this.warehouseRepository = warehouseRepository;
        this.productRepository = productRepository;
        this.stockBalanceRepository = stockBalanceRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.tenantRepository = tenantRepository;
        this.sequenceService = sequenceService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<SupplierResponse> listSuppliers(UUID tenantId) {
        return supplierRepository.findAllByTenant_IdOrderByNameAsc(tenantId).stream()
            .map(SupplierResponse::from).toList();
    }

    @Transactional
    public SupplierResponse createSupplier(UUID tenantId, UUID actorId, SupplierRequest req, String ip) {
        String code = req.code().trim().toUpperCase();
        if (supplierRepository.existsByTenant_IdAndCodeIgnoreCase(tenantId, code)) {
            throw new ConflictException("Supplier code '" + code + "' already exists");
        }
        Tenant tenant = tenantRepository.findById(tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));
        Supplier supplier = supplierRepository.save(new Supplier(
            tenant, code, req.name().trim(), req.email(), req.phone(), req.address()
        ));
        auditService.record(tenant, actorId, "SUPPLIER_CREATED", "SUPPLIER",
            supplier.getId().toString(), "Created supplier " + supplier.getCode(), ip);
        return SupplierResponse.from(supplier);
    }

    @Transactional(readOnly = true)
    public List<PurchaseOrderResponse> listPurchaseOrders(UUID tenantId) {
        return poRepository.findAllByTenant_IdOrderByCreatedAtDesc(tenantId).stream()
            .map(po -> toResponse(po, poItemRepository.findAllByTenant_IdAndPurchaseOrder_Id(tenantId, po.getId())))
            .toList();
    }

    @Transactional
    public PurchaseOrderResponse createPurchaseOrder(UUID tenantId, UUID actorId, CreatePurchaseOrderRequest req, String ip) {
        Tenant tenant = tenantRepository.findById(tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));
        Supplier supplier = supplierRepository.findByTenant_IdAndId(tenantId, req.supplierId())
            .orElseThrow(() -> new ResourceNotFoundException("Supplier not found"));
        Warehouse warehouse = warehouseRepository.findByTenant_IdAndId(tenantId, req.warehouseId())
            .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found"));

        BigDecimal total = BigDecimal.ZERO;
        List<PurchaseOrderItem> pending = new ArrayList<>();
        for (CreatePurchaseOrderRequest.ItemRequest line : req.items()) {
            Product product = productRepository.findByTenant_IdAndId(tenantId, line.productId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
            total = total.add(line.quantity().multiply(line.unitCost()));
            pending.add(new PurchaseOrderItem(tenant, null, product, line.quantity(), line.unitCost()));
        }

        String poNumber = sequenceService.nextNumber(tenantId, "PO");
        PurchaseOrder po = poRepository.save(new PurchaseOrder(
            tenant, poNumber, supplier, warehouse, total, req.notes(), actorId
        ));

        List<PurchaseOrderItem> savedItems = new ArrayList<>();
        for (PurchaseOrderItem p : pending) {
            savedItems.add(poItemRepository.save(new PurchaseOrderItem(
                tenant, po, p.getProduct(), p.getQuantity(), p.getUnitCost()
            )));
        }
        auditService.record(tenant, actorId, "PURCHASE_ORDER_CREATED", "PURCHASE_ORDER",
            po.getId().toString(), "Created PO " + po.getPoNumber() + " total=" + total, ip);
        return toResponse(po, savedItems);
    }

    @Transactional
    public PurchaseOrderResponse approvePurchaseOrder(UUID tenantId, UUID actorId, UUID poId, String ip) {
        PurchaseOrder po = requirePo(tenantId, poId);
        if (po.getStatus() != PurchaseOrder.Status.DRAFT) {
            throw new BadRequestException("Only DRAFT purchase orders can be approved");
        }
        po.setStatus(PurchaseOrder.Status.APPROVED);
        po.setApprovedByUserId(actorId);
        po.setApprovedAt(OffsetDateTime.now());
        po = poRepository.save(po);
        auditService.record(po.getTenant(), actorId, "PURCHASE_ORDER_APPROVED", "PURCHASE_ORDER",
            po.getId().toString(), "Approved PO " + po.getPoNumber(), ip);
        return toResponse(po, poItemRepository.findAllByTenant_IdAndPurchaseOrder_Id(tenantId, poId));
    }

    @Transactional
    public PurchaseOrderResponse receivePurchaseOrder(UUID tenantId, UUID actorId, UUID poId, String ip) {
        PurchaseOrder po = requirePo(tenantId, poId);
        if (po.getStatus() != PurchaseOrder.Status.APPROVED) {
            throw new BadRequestException("Only APPROVED purchase orders can be received");
        }
        List<PurchaseOrderItem> items = poItemRepository.findAllByTenant_IdAndPurchaseOrder_Id(tenantId, poId);
        final PurchaseOrder currentPo = po;
        for (PurchaseOrderItem item : items) {
            StockBalance balance = stockBalanceRepository
                .findByTenant_IdAndWarehouse_IdAndProduct_Id(
                    tenantId, currentPo.getWarehouse().getId(), item.getProduct().getId()
                )
                .orElseGet(() -> new StockBalance(currentPo.getTenant(), currentPo.getWarehouse(), item.getProduct()));
            BigDecimal newQty = balance.getQuantity().add(item.getQuantity());
            balance.setQuantity(newQty);
            stockBalanceRepository.save(balance);

            stockMovementRepository.save(new StockMovement(
                po.getTenant(), po.getWarehouse(), item.getProduct(),
                StockMovement.MovementType.INBOUND, item.getQuantity(), newQty,
                "PURCHASE_ORDER", po.getId().toString(),
                "GRN received for " + po.getPoNumber(), actorId
            ));
        }
        po.setStatus(PurchaseOrder.Status.RECEIVED);
        po.setReceivedByUserId(actorId);
        po.setReceivedAt(OffsetDateTime.now());
        po = poRepository.save(po);
        auditService.record(po.getTenant(), actorId, "PURCHASE_ORDER_RECEIVED", "PURCHASE_ORDER",
            po.getId().toString(), "Received GRN for PO " + po.getPoNumber() + " into " + po.getWarehouse().getCode(), ip);
        return toResponse(po, items);
    }

    @Transactional
    public PurchaseOrderResponse cancelPurchaseOrder(UUID tenantId, UUID actorId, UUID poId, String ip) {
        PurchaseOrder po = requirePo(tenantId, poId);
        if (po.getStatus() == PurchaseOrder.Status.RECEIVED) {
            throw new BadRequestException("Cannot cancel a received purchase order");
        }
        po.setStatus(PurchaseOrder.Status.CANCELLED);
        po = poRepository.save(po);
        auditService.record(po.getTenant(), actorId, "PURCHASE_ORDER_CANCELLED", "PURCHASE_ORDER",
            po.getId().toString(), "Cancelled PO " + po.getPoNumber(), ip);
        return toResponse(po, poItemRepository.findAllByTenant_IdAndPurchaseOrder_Id(tenantId, poId));
    }

    private PurchaseOrder requirePo(UUID tenantId, UUID poId) {
        return poRepository.findByTenant_IdAndId(tenantId, poId)
            .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found"));
    }

    private PurchaseOrderResponse toResponse(PurchaseOrder po, List<PurchaseOrderItem> items) {
        return new PurchaseOrderResponse(
            po.getId(), po.getPoNumber(), po.getSupplier().getId(), po.getSupplier().getName(),
            po.getWarehouse().getId(), po.getWarehouse().getCode(), po.getStatus().name(),
            po.getTotalAmount(), po.getNotes(),
            items.stream().map(i -> new PurchaseOrderResponse.ItemResponse(
                i.getId(), i.getProduct().getId(), i.getProduct().getSku(), i.getProduct().getName(),
                i.getQuantity(), i.getUnitCost(), i.getLineTotal()
            )).toList()
        );
    }
}
