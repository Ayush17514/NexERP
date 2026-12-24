package com.nexerp.sales.invoice.service;

import com.nexerp.common.exception.BadRequestException;
import com.nexerp.common.exception.ConflictException;
import com.nexerp.common.exception.ResourceNotFoundException;
import com.nexerp.common.sequence.DocumentSequenceService;
import org.springframework.beans.factory.annotation.Autowired;
import com.nexerp.inventory.stock.entity.StockBalance;
import com.nexerp.inventory.stock.entity.StockMovement;
import com.nexerp.inventory.stock.repository.StockBalanceRepository;
import com.nexerp.inventory.stock.repository.StockMovementRepository;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.sales.invoice.dto.GenerateInvoiceRequest;
import com.nexerp.sales.invoice.dto.InvoiceResponse;
import com.nexerp.sales.invoice.dto.RecordPaymentRequest;
import com.nexerp.sales.invoice.entity.Invoice;
import com.nexerp.sales.invoice.entity.Payment;
import com.nexerp.sales.invoice.repository.InvoiceRepository;
import com.nexerp.sales.invoice.repository.PaymentRepository;
import com.nexerp.sales.order.entity.SalesOrder;
import com.nexerp.sales.order.entity.SalesOrderItem;
import com.nexerp.sales.order.repository.SalesOrderItemRepository;
import com.nexerp.sales.order.repository.SalesOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final SalesOrderRepository orderRepository;
    private final SalesOrderItemRepository itemRepository;
    private final StockBalanceRepository stockBalanceRepository;
    private final StockMovementRepository stockMovementRepository;
    private final AuditService auditService;
    private final DocumentSequenceService sequenceService;

    @Autowired
    public InvoiceService(
        InvoiceRepository invoiceRepository,
        PaymentRepository paymentRepository,
        SalesOrderRepository orderRepository,
        SalesOrderItemRepository itemRepository,
        StockBalanceRepository stockBalanceRepository,
        StockMovementRepository stockMovementRepository,
        AuditService auditService,
        DocumentSequenceService sequenceService
    ) {
        this.invoiceRepository = invoiceRepository;
        this.paymentRepository = paymentRepository;
        this.orderRepository = orderRepository;
        this.itemRepository = itemRepository;
        this.stockBalanceRepository = stockBalanceRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.auditService = auditService;
        this.sequenceService = sequenceService;
    }

    public InvoiceService(
        InvoiceRepository invoiceRepository,
        PaymentRepository paymentRepository,
        SalesOrderRepository orderRepository,
        SalesOrderItemRepository itemRepository,
        StockBalanceRepository stockBalanceRepository,
        StockMovementRepository stockMovementRepository,
        AuditService auditService
    ) {
        this(invoiceRepository, paymentRepository, orderRepository, itemRepository,
            stockBalanceRepository, stockMovementRepository, auditService, null);
    }

    @Transactional(readOnly = true)
    public List<InvoiceResponse> list(UUID tenantId) {
        return invoiceRepository.findAllByTenant_IdOrderByIssuedAtDesc(tenantId).stream()
            .map(inv -> InvoiceResponse.from(
                inv,
                paymentRepository.findAllByTenant_IdAndInvoice_IdOrderByPaidAtDesc(tenantId, inv.getId())
            ))
            .toList();
    }

    @Transactional(readOnly = true)
    public InvoiceResponse get(UUID tenantId, UUID invoiceId) {
        Invoice invoice = requireInvoice(tenantId, invoiceId);
        List<Payment> payments = paymentRepository.findAllByTenant_IdAndInvoice_IdOrderByPaidAtDesc(tenantId, invoiceId);
        return InvoiceResponse.from(invoice, payments);
    }

    @Transactional
    public InvoiceResponse generateFromOrder(
        UUID tenantId,
        UUID actorUserId,
        UUID orderId,
        GenerateInvoiceRequest request,
        String ipAddress
    ) {
        SalesOrder order = orderRepository.findByTenant_IdAndId(tenantId, orderId)
            .orElseThrow(() -> new ResourceNotFoundException("Sales order not found"));

        if (order.getStatus() != SalesOrder.Status.APPROVED) {
            throw new BadRequestException("Only APPROVED sales orders can be invoiced");
        }
        if (invoiceRepository.existsByTenant_IdAndSalesOrder_Id(tenantId, orderId)) {
            throw new ConflictException("An invoice has already been generated for order " + order.getOrderNumber());
        }

        List<SalesOrderItem> items = itemRepository.findAllByTenant_IdAndSalesOrder_Id(tenantId, orderId);

        // Consume reserved stock and record OUTBOUND movements
        for (SalesOrderItem item : items) {
            StockBalance balance = stockBalanceRepository
                .findByTenant_IdAndWarehouse_IdAndProduct_Id(
                    tenantId, order.getWarehouse().getId(), item.getProduct().getId()
                )
                .orElseThrow(() -> new BadRequestException(
                    "Stock balance not found for SKU '" + item.getProduct().getSku() + "'"
                ));

            BigDecimal newQty = balance.getQuantity().subtract(item.getQuantity());
            if (newQty.compareTo(BigDecimal.ZERO) < 0) {
                throw new BadRequestException(
                    "Insufficient physical stock for SKU '" + item.getProduct().getSku() + "'"
                );
            }
            BigDecimal newReserved = balance.getReservedQuantity().subtract(item.getQuantity()).max(BigDecimal.ZERO);
            balance.setQuantity(newQty);
            balance.setReservedQuantity(newReserved);
            stockBalanceRepository.save(balance);

            stockMovementRepository.save(new StockMovement(
                order.getTenant(),
                order.getWarehouse(),
                item.getProduct(),
                StockMovement.MovementType.OUTBOUND,
                item.getQuantity(),
                newQty,
                "SALES_ORDER",
                order.getId().toString(),
                "Shipped for invoice of " + order.getOrderNumber(),
                actorUserId
            ));
        }

        String invoiceNumber = sequenceService != null
            ? sequenceService.nextNumber(tenantId, "INV")
            : "INV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        LocalDate dueDate = request != null && request.dueDate() != null
            ? request.dueDate()
            : LocalDate.now().plusDays(30);

        Invoice newInvoice = new Invoice(
            order.getTenant(),
            invoiceNumber,
            order,
            order.getCustomer(),
            order.getTotalAmount(),
            dueDate,
            actorUserId
        );
        newInvoice.setSubtotalAmount(order.getSubtotalAmount());
        newInvoice.setDiscountAmount(order.getDiscountAmount());
        newInvoice.setTaxRate(order.getTaxRate());
        newInvoice.setTaxAmount(order.getTaxAmount());
        Invoice invoice = invoiceRepository.save(newInvoice);

        order.setStatus(SalesOrder.Status.INVOICED);
        orderRepository.save(order);

        auditService.record(order.getTenant(), actorUserId, "INVOICE_GENERATED", "INVOICE",
            invoice.getId().toString(), "Generated invoice " + invoice.getInvoiceNumber() + " for " + order.getOrderNumber(), ipAddress);

        return InvoiceResponse.from(invoice, List.of());
    }

    @Transactional
    public InvoiceResponse recordPayment(
        UUID tenantId,
        UUID actorUserId,
        UUID invoiceId,
        RecordPaymentRequest request,
        String ipAddress
    ) {
        Invoice invoice = requireInvoice(tenantId, invoiceId);
        if (invoice.getStatus() == Invoice.Status.VOID) {
            throw new BadRequestException("Cannot record payment for a voided invoice");
        }
        if (invoice.getStatus() == Invoice.Status.PAID) {
            throw new BadRequestException("Invoice is already fully paid");
        }

        BigDecimal balanceDue = invoice.getBalanceDue();
        if (request.amount().compareTo(balanceDue) > 0) {
            throw new BadRequestException(
                "Payment amount (" + request.amount() + ") exceeds balance due (" + balanceDue + ")"
            );
        }

        Payment payment = paymentRepository.save(new Payment(
            invoice.getTenant(),
            invoice,
            request.amount(),
            request.paymentMethod(),
            request.referenceNumber() == null ? null : request.referenceNumber().trim(),
            request.notes() == null ? null : request.notes().trim(),
            actorUserId
        ));

        BigDecimal newPaid = invoice.getAmountPaid().add(request.amount());
        invoice.setAmountPaid(newPaid);
        invoice.setStatus(newPaid.compareTo(invoice.getTotalAmount()) >= 0
            ? Invoice.Status.PAID
            : Invoice.Status.PARTIALLY_PAID);
        invoice = invoiceRepository.save(invoice);

        auditService.record(invoice.getTenant(), actorUserId, "PAYMENT_RECORDED", "PAYMENT",
            payment.getId().toString(),
            "Recorded payment of " + request.amount() + " on invoice " + invoice.getInvoiceNumber()
                + " (status=" + invoice.getStatus() + ")",
            ipAddress);

        List<Payment> payments = paymentRepository.findAllByTenant_IdAndInvoice_IdOrderByPaidAtDesc(tenantId, invoiceId);
        return InvoiceResponse.from(invoice, payments);
    }

    @Transactional
    public InvoiceResponse voidInvoice(
        UUID tenantId,
        UUID actorUserId,
        UUID invoiceId,
        String ipAddress
    ) {
        Invoice invoice = requireInvoice(tenantId, invoiceId);
        if (invoice.getStatus() == Invoice.Status.VOID) {
            throw new BadRequestException("Invoice is already void");
        }
        if (invoice.getAmountPaid().compareTo(BigDecimal.ZERO) > 0) {
            throw new BadRequestException("Cannot void an invoice that has recorded payments");
        }

        invoice.setStatus(Invoice.Status.VOID);
        invoice = invoiceRepository.save(invoice);

        auditService.record(invoice.getTenant(), actorUserId, "INVOICE_VOIDED", "INVOICE",
            invoice.getId().toString(), "Voided invoice " + invoice.getInvoiceNumber(), ipAddress);

        return InvoiceResponse.from(invoice, List.of());
    }

    @Transactional(readOnly = true)
    public String renderPrintableHtml(UUID tenantId, UUID invoiceId) {
        Invoice invoice = requireInvoice(tenantId, invoiceId);
        List<SalesOrderItem> items = itemRepository.findAllByTenant_IdAndSalesOrder_Id(
            tenantId, invoice.getSalesOrder().getId()
        );
        String currency = invoice.getTenant().getCurrency() != null ? invoice.getTenant().getCurrency() : "USD";
        StringBuilder rows = new StringBuilder();
        for (SalesOrderItem item : items) {
            rows.append("<tr><td>").append(escape(item.getProduct().getSku()))
                .append("</td><td>").append(escape(item.getProduct().getName()))
                .append("</td><td style='text-align:right'>").append(item.getQuantity())
                .append("</td><td style='text-align:right'>").append(currency).append(" ").append(item.getUnitPrice())
                .append("</td><td style='text-align:right'>").append(currency).append(" ").append(item.getLineTotal())
                .append("</td></tr>");
        }
        return """
            <!doctype html><html><head><meta charset='utf-8'><title>Invoice %s</title>
            <style>body{font-family:system-ui,sans-serif;max-width:800px;margin:40px auto;color:#0f172a}
            table{width:100%%;border-collapse:collapse;margin-top:24px}th,td{padding:10px;border-bottom:1px solid #e2e8f0;text-align:left}
            .totals{margin-top:24px;width:320px;margin-left:auto}.totals div{display:flex;justify-content:space-between;padding:4px 0}
            @media print{.no-print{display:none}}</style></head><body>
            <div style='display:flex;justify-content:space-between;align-items:start'>
              <div><h1 style='margin:0'>%s</h1><p style='color:#64748b'>Invoice %s</p></div>
              <button class='no-print' onclick='window.print()' style='padding:8px 14px;background:#4f46e5;color:#fff;border:0;border-radius:6px;cursor:pointer'>Print / Save PDF</button>
            </div>
            <p><strong>Bill To:</strong> %s<br><strong>Order:</strong> %s<br><strong>Status:</strong> %s<br><strong>Due Date:</strong> %s</p>
            <table><thead><tr><th>SKU</th><th>Item</th><th style='text-align:right'>Qty</th><th style='text-align:right'>Unit Price</th><th style='text-align:right'>Total</th></tr></thead>
            <tbody>%s</tbody></table>
            <div class='totals'>
              <div><span>Subtotal</span><span>%s %s</span></div>
              <div><span>Discount</span><span>- %s %s</span></div>
              <div><span>Tax (%s%%)</span><span>%s %s</span></div>
              <div style='font-weight:700;border-top:2px solid #0f172a;padding-top:8px'><span>Total</span><span>%s %s</span></div>
              <div><span>Amount Paid</span><span>%s %s</span></div>
              <div style='font-weight:700'><span>Balance Due</span><span>%s %s</span></div>
            </div></body></html>
            """.formatted(
                escape(invoice.getInvoiceNumber()),
                escape(invoice.getTenant().getName()),
                escape(invoice.getInvoiceNumber()),
                escape(invoice.getCustomer().getName()),
                escape(invoice.getSalesOrder().getOrderNumber()),
                invoice.getStatus(),
                invoice.getDueDate(),
                rows,
                currency, invoice.getSubtotalAmount(),
                currency, invoice.getDiscountAmount(),
                invoice.getTaxRate(), currency, invoice.getTaxAmount(),
                currency, invoice.getTotalAmount(),
                currency, invoice.getAmountPaid(),
                currency, invoice.getBalanceDue()
            );
    }

    private static String escape(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private Invoice requireInvoice(UUID tenantId, UUID invoiceId) {
        return invoiceRepository.findByTenant_IdAndId(tenantId, invoiceId)
            .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
    }
}
