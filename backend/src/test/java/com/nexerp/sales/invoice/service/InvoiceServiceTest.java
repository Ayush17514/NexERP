package com.nexerp.sales.invoice.service;

import com.nexerp.common.exception.BadRequestException;
import com.nexerp.inventory.catalog.entity.Product;
import com.nexerp.inventory.stock.entity.StockBalance;
import com.nexerp.inventory.stock.entity.StockMovement;
import com.nexerp.inventory.stock.repository.StockBalanceRepository;
import com.nexerp.inventory.stock.repository.StockMovementRepository;
import com.nexerp.inventory.warehouse.entity.Warehouse;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.sales.customer.entity.Customer;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InvoiceServiceTest {

    @Mock private InvoiceRepository invoiceRepository;
    @Mock private PaymentRepository paymentRepository;
    @Mock private SalesOrderRepository orderRepository;
    @Mock private SalesOrderItemRepository itemRepository;
    @Mock private StockBalanceRepository stockBalanceRepository;
    @Mock private StockMovementRepository stockMovementRepository;
    @Mock private AuditService auditService;

    private InvoiceService service;
    private Tenant tenant;
    private Warehouse warehouse;
    private Product product;
    private Customer customer;
    private SalesOrder order;
    private UUID actorId;

    @BeforeEach
    void setUp() {
        service = new InvoiceService(
            invoiceRepository, paymentRepository, orderRepository, itemRepository,
            stockBalanceRepository, stockMovementRepository, auditService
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
        order = new SalesOrder(tenant, "SO-2001", customer, warehouse, new BigDecimal("500"), null, actorId);
        ReflectionTestUtils.setField(order, "id", UUID.randomUUID());
        order.setStatus(SalesOrder.Status.APPROVED);
    }

    @Test
    void shouldGenerateInvoiceAndConsumeReservedStock() {
        SalesOrderItem item = new SalesOrderItem(tenant, order, product, new BigDecimal("5"), new BigDecimal("100"));
        StockBalance balance = new StockBalance(tenant, warehouse, product);
        balance.setQuantity(new BigDecimal("10"));
        balance.setReservedQuantity(new BigDecimal("5"));

        when(orderRepository.findByTenant_IdAndId(tenant.getId(), order.getId())).thenReturn(Optional.of(order));
        when(invoiceRepository.existsByTenant_IdAndSalesOrder_Id(tenant.getId(), order.getId())).thenReturn(false);
        when(itemRepository.findAllByTenant_IdAndSalesOrder_Id(tenant.getId(), order.getId())).thenReturn(List.of(item));
        when(stockBalanceRepository.findByTenant_IdAndWarehouse_IdAndProduct_Id(
            tenant.getId(), warehouse.getId(), product.getId()
        )).thenReturn(Optional.of(balance));
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> {
            Invoice invObj = inv.getArgument(0);
            ReflectionTestUtils.setField(invObj, "id", UUID.randomUUID());
            return invObj;
        });

        InvoiceResponse res = service.generateFromOrder(tenant.getId(), actorId, order.getId(), null, "127.0.0.1");

        assertEquals(Invoice.Status.ISSUED, res.status());
        assertEquals(SalesOrder.Status.INVOICED, order.getStatus());
        assertEquals(new BigDecimal("5"), balance.getQuantity());
        assertEquals(BigDecimal.ZERO, balance.getReservedQuantity());
        verify(stockMovementRepository).save(any(StockMovement.class));
    }

    @Test
    void shouldTrackPartialAndFullPayments() {
        Invoice invoice = new Invoice(tenant, "INV-1001", order, customer, new BigDecimal("500"), LocalDate.now().plusDays(15), actorId);
        UUID invoiceId = UUID.randomUUID();
        ReflectionTestUtils.setField(invoice, "id", invoiceId);

        when(invoiceRepository.findForUpdateByTenantIdAndId(tenant.getId(), invoiceId)).thenReturn(Optional.of(invoice));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            ReflectionTestUtils.setField(p, "id", UUID.randomUUID());
            return p;
        });
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));
        when(paymentRepository.findAllByTenant_IdAndInvoice_IdOrderByPaidAtDesc(tenant.getId(), invoiceId))
            .thenReturn(List.of());

        InvoiceResponse partial = service.recordPayment(
            tenant.getId(), actorId, invoiceId,
            new RecordPaymentRequest(new BigDecimal("200"), Payment.PaymentMethod.BANK_TRANSFER, "UTR1", null),
            "127.0.0.1"
        );
        assertEquals(Invoice.Status.PARTIALLY_PAID, partial.status());
        assertEquals(new BigDecimal("300"), partial.balanceDue());

        InvoiceResponse paid = service.recordPayment(
            tenant.getId(), actorId, invoiceId,
            new RecordPaymentRequest(new BigDecimal("300"), Payment.PaymentMethod.UPI, "UPI2", null),
            "127.0.0.1"
        );
        assertEquals(Invoice.Status.PAID, paid.status());
        assertEquals(BigDecimal.ZERO, paid.balanceDue());
    }

    @Test
    void shouldRejectOverpaymentAndVoidingPaidInvoice() {
        Invoice invoice = new Invoice(tenant, "INV-1002", order, customer, new BigDecimal("500"), LocalDate.now().plusDays(15), actorId);
        invoice.setAmountPaid(new BigDecimal("200"));
        UUID invoiceId = UUID.randomUUID();
        ReflectionTestUtils.setField(invoice, "id", invoiceId);

        when(invoiceRepository.findForUpdateByTenantIdAndId(tenant.getId(), invoiceId)).thenReturn(Optional.of(invoice));

        assertThrows(BadRequestException.class, () ->
            service.recordPayment(
                tenant.getId(), actorId, invoiceId,
                new RecordPaymentRequest(new BigDecimal("400"), Payment.PaymentMethod.CASH, null, null),
                "127.0.0.1"
            )
        );
        assertThrows(BadRequestException.class, () ->
            service.voidInvoice(tenant.getId(), actorId, invoiceId, "127.0.0.1")
        );
    }
}
