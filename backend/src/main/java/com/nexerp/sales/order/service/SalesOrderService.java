package com.nexerp.sales.order.service;

import com.nexerp.common.exception.BadRequestException;
import com.nexerp.common.exception.ResourceNotFoundException;
import com.nexerp.common.sequence.DocumentSequenceService;
import org.springframework.beans.factory.annotation.Autowired;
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
import com.nexerp.sales.order.dto.CreateSalesOrderRequest;
import com.nexerp.sales.order.dto.SalesOrderResponse;
import com.nexerp.sales.order.entity.SalesOrder;
import com.nexerp.sales.order.entity.SalesOrderItem;
import com.nexerp.sales.order.repository.SalesOrderItemRepository;
import com.nexerp.sales.order.repository.SalesOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class SalesOrderService {

    private final SalesOrderRepository orderRepository;
    private final SalesOrderItemRepository itemRepository;
    private final CustomerRepository customerRepository;
    private final WarehouseRepository warehouseRepository;
    private final ProductRepository productRepository;
    private final StockBalanceRepository stockBalanceRepository;
    private final TenantRepository tenantRepository;
    private final AuditService auditService;
    private final DocumentSequenceService sequenceService;

    @Autowired
    public SalesOrderService(
        SalesOrderRepository orderRepository,
        SalesOrderItemRepository itemRepository,
        CustomerRepository customerRepository,
        WarehouseRepository warehouseRepository,
        ProductRepository productRepository,
        StockBalanceRepository stockBalanceRepository,
        TenantRepository tenantRepository,
        AuditService auditService,
        DocumentSequenceService sequenceService
    ) {
        this.orderRepository = orderRepository;
        this.itemRepository = itemRepository;
        this.customerRepository = customerRepository;
        this.warehouseRepository = warehouseRepository;
        this.productRepository = productRepository;
        this.stockBalanceRepository = stockBalanceRepository;
        this.tenantRepository = tenantRepository;
        this.auditService = auditService;
        this.sequenceService = sequenceService;
    }

    public SalesOrderService(
        SalesOrderRepository orderRepository,
        SalesOrderItemRepository itemRepository,
        CustomerRepository customerRepository,
        WarehouseRepository warehouseRepository,
        ProductRepository productRepository,
        StockBalanceRepository stockBalanceRepository,
        TenantRepository tenantRepository,
        AuditService auditService
    ) {
        this(orderRepository, itemRepository, customerRepository, warehouseRepository,
            productRepository, stockBalanceRepository, tenantRepository, auditService, null);
    }

    @Transactional(readOnly = true)
    public List<SalesOrderResponse> list(UUID tenantId) {
        return orderRepository.findAllByTenant_IdOrderByCreatedAtDesc(tenantId).stream()
            .map(order -> SalesOrderResponse.from(
                order,
                itemRepository.findAllByTenant_IdAndSalesOrder_Id(tenantId, order.getId())
            ))
            .toList();
    }

    @Transactional(readOnly = true)
    public SalesOrderResponse get(UUID tenantId, UUID orderId) {
        SalesOrder order = requireOrder(tenantId, orderId);
        List<SalesOrderItem> items = itemRepository.findAllByTenant_IdAndSalesOrder_Id(tenantId, orderId);
        return SalesOrderResponse.from(order, items);
    }

    @Transactional
    public SalesOrderResponse create(
        UUID tenantId,
        UUID actorUserId,
        CreateSalesOrderRequest request,
        String ipAddress
    ) {
        Tenant tenant = tenantRepository.findById(tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));
        Customer customer = customerRepository.findByTenant_IdAndId(tenantId, request.customerId())
            .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
        if (customer.getStatus() != Customer.Status.ACTIVE) {
            throw new BadRequestException("Customer '" + customer.getCode() + "' is not active");
        }
        Warehouse warehouse = warehouseRepository.findByTenant_IdAndId(tenantId, request.warehouseId())
            .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found"));
        if (warehouse.getStatus() != Warehouse.Status.ACTIVE) {
            throw new BadRequestException("Warehouse '" + warehouse.getCode() + "' is not active");
        }

        BigDecimal subtotal = BigDecimal.ZERO;
        List<PreparedLine> lines = new ArrayList<>();
        for (CreateSalesOrderRequest.OrderItemRequest lineReq : request.items()) {
            Product product = productRepository.findByTenant_IdAndId(tenantId, lineReq.productId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
            if (product.getStatus() != Product.Status.ACTIVE) {
                throw new BadRequestException("Product '" + product.getSku() + "' is not active");
            }
            BigDecimal unitPrice = lineReq.unitPrice() != null ? lineReq.unitPrice() : product.getUnitPrice();
            subtotal = subtotal.add(lineReq.quantity().multiply(unitPrice));
            lines.add(new PreparedLine(product, lineReq.quantity(), unitPrice));
        }

        BigDecimal discount = request.discountAmount() != null ? request.discountAmount() : BigDecimal.ZERO;
        if (discount.compareTo(subtotal) > 0) {
            throw new BadRequestException("Discount cannot exceed order subtotal");
        }
        BigDecimal taxableAmount = subtotal.subtract(discount);
        BigDecimal taxRate = request.taxRate() != null ? request.taxRate() : BigDecimal.ZERO;
        BigDecimal taxAmount = taxableAmount.multiply(taxRate)
            .divide(BigDecimal.valueOf(100), 4, java.math.RoundingMode.HALF_UP);
        BigDecimal total = taxableAmount.add(taxAmount);

        String orderNumber = sequenceService != null
            ? sequenceService.nextNumber(tenantId, "SO")
            : "SO-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        SalesOrder newOrder = new SalesOrder(
            tenant,
            orderNumber,
            customer,
            warehouse,
            total,
            request.notes() == null ? null : request.notes().trim(),
            actorUserId
        );
        newOrder.setSubtotalAmount(subtotal);
        newOrder.setDiscountAmount(discount);
        newOrder.setTaxRate(taxRate);
        newOrder.setTaxAmount(taxAmount);
        SalesOrder order = orderRepository.save(newOrder);

        List<SalesOrderItem> savedItems = new ArrayList<>();
        for (PreparedLine line : lines) {
            savedItems.add(itemRepository.save(new SalesOrderItem(
                tenant, order, line.product(), line.quantity(), line.unitPrice()
            )));
        }

        auditService.record(tenant, actorUserId, "SALES_ORDER_CREATED", "SALES_ORDER",
            order.getId().toString(), "Created sales order " + order.getOrderNumber() + " total=" + total, ipAddress);
        return SalesOrderResponse.from(order, savedItems);
    }

    @Transactional
    public SalesOrderResponse submitForApproval(
        UUID tenantId,
        UUID actorUserId,
        UUID orderId,
        String ipAddress
    ) {
        SalesOrder order = requireOrder(tenantId, orderId);
        if (order.getStatus() != SalesOrder.Status.DRAFT) {
            throw new BadRequestException("Only DRAFT orders can be submitted for approval");
        }
        order.setStatus(SalesOrder.Status.PENDING_APPROVAL);
        order = orderRepository.save(order);
        List<SalesOrderItem> items = itemRepository.findAllByTenant_IdAndSalesOrder_Id(tenantId, orderId);

        auditService.record(order.getTenant(), actorUserId, "SALES_ORDER_SUBMITTED", "SALES_ORDER",
            order.getId().toString(), "Submitted order " + order.getOrderNumber() + " for approval", ipAddress);
        return SalesOrderResponse.from(order, items);
    }

    @Transactional
    public SalesOrderResponse approve(
        UUID tenantId,
        UUID actorUserId,
        UUID orderId,
        String ipAddress
    ) {
        SalesOrder order = requireOrder(tenantId, orderId);
        if (order.getStatus() != SalesOrder.Status.PENDING_APPROVAL
            && order.getStatus() != SalesOrder.Status.DRAFT) {
            throw new BadRequestException("Order cannot be approved in status " + order.getStatus());
        }

        List<SalesOrderItem> items = itemRepository.findAllByTenant_IdAndSalesOrder_Id(tenantId, orderId);

        // C4: Validate and reserve stock in the order's warehouse
        final SalesOrder currentOrder = order;
        for (SalesOrderItem item : items) {
            StockBalance balance = stockBalanceRepository
                .findByTenant_IdAndWarehouse_IdAndProduct_Id(
                    tenantId, currentOrder.getWarehouse().getId(), item.getProduct().getId()
                )
                .orElseThrow(() -> new BadRequestException(
                    "No stock available for SKU '" + item.getProduct().getSku()
                        + "' in warehouse '" + currentOrder.getWarehouse().getCode() + "'"
                ));

            BigDecimal available = balance.getAvailableQuantity();
            if (available.compareTo(item.getQuantity()) < 0) {
                throw new BadRequestException(
                    "Insufficient stock to reserve SKU '" + item.getProduct().getSku()
                        + "' (available=" + available + ", required=" + item.getQuantity() + ")"
                );
            }
            balance.setReservedQuantity(balance.getReservedQuantity().add(item.getQuantity()));
            stockBalanceRepository.save(balance);
        }

        order.setStatus(SalesOrder.Status.APPROVED);
        order.setApprovedByUserId(actorUserId);
        order.setApprovedAt(OffsetDateTime.now());
        order = orderRepository.save(order);

        auditService.record(order.getTenant(), actorUserId, "SALES_ORDER_APPROVED", "SALES_ORDER",
            order.getId().toString(), "Approved order " + order.getOrderNumber() + " and reserved stock", ipAddress);
        return SalesOrderResponse.from(order, items);
    }

    @Transactional
    public SalesOrderResponse cancel(
        UUID tenantId,
        UUID actorUserId,
        UUID orderId,
        String ipAddress
    ) {
        SalesOrder order = requireOrder(tenantId, orderId);
        if (order.getStatus() == SalesOrder.Status.INVOICED) {
            throw new BadRequestException("Cannot cancel an order that has already been invoiced");
        }
        if (order.getStatus() == SalesOrder.Status.CANCELLED) {
            throw new BadRequestException("Order is already cancelled");
        }

        List<SalesOrderItem> items = itemRepository.findAllByTenant_IdAndSalesOrder_Id(tenantId, orderId);

        // Release reserved stock if previously approved
        if (order.getStatus() == SalesOrder.Status.APPROVED) {
            for (SalesOrderItem item : items) {
                stockBalanceRepository
                    .findByTenant_IdAndWarehouse_IdAndProduct_Id(
                        tenantId, order.getWarehouse().getId(), item.getProduct().getId()
                    )
                    .ifPresent(balance -> {
                        BigDecimal updated = balance.getReservedQuantity().subtract(item.getQuantity()).max(BigDecimal.ZERO);
                        balance.setReservedQuantity(updated);
                        stockBalanceRepository.save(balance);
                    });
            }
        }

        order.setStatus(SalesOrder.Status.CANCELLED);
        order = orderRepository.save(order);

        auditService.record(order.getTenant(), actorUserId, "SALES_ORDER_CANCELLED", "SALES_ORDER",
            order.getId().toString(), "Cancelled order " + order.getOrderNumber(), ipAddress);
        return SalesOrderResponse.from(order, items);
    }

    private SalesOrder requireOrder(UUID tenantId, UUID orderId) {
        return orderRepository.findByTenant_IdAndId(tenantId, orderId)
            .orElseThrow(() -> new ResourceNotFoundException("Sales order not found"));
    }

    private record PreparedLine(Product product, BigDecimal quantity, BigDecimal unitPrice) {}
}
