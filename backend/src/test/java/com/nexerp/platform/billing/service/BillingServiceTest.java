package com.nexerp.platform.billing.service;

import com.nexerp.common.exception.BadRequestException;
import com.nexerp.common.exception.ConflictException;
import com.nexerp.common.exception.UnauthorizedException;
import com.nexerp.common.sequence.DocumentSequenceService;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.billing.dto.BillingDtos.SubscriptionDetailsResponse;
import com.nexerp.platform.billing.dto.BillingDtos.WebhookEventRequest;
import com.nexerp.platform.billing.entity.BillingInvoice;
import com.nexerp.platform.billing.entity.PaymentTransaction;
import com.nexerp.platform.billing.entity.TenantSubscription;
import com.nexerp.platform.billing.entity.TenantSubscription.BillingCycle;
import com.nexerp.platform.billing.entity.TenantSubscription.Provider;
import com.nexerp.platform.billing.entity.TenantSubscription.Status;
import com.nexerp.platform.billing.repository.BillingInvoiceRepository;
import com.nexerp.platform.billing.repository.PaymentTransactionRepository;
import com.nexerp.platform.billing.repository.TenantSubscriptionRepository;
import com.nexerp.platform.module.dto.ModuleDtos.TenantSubscriptionSummary;
import com.nexerp.platform.module.service.ModuleSubscriptionService;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BillingServiceTest {

    @Mock TenantSubscriptionRepository subscriptionRepository;
    @Mock BillingInvoiceRepository invoiceRepository;
    @Mock PaymentTransactionRepository paymentTransactionRepository;
    @Mock TenantRepository tenantRepository;
    @Mock ModuleSubscriptionService moduleSubscriptionService;
    @Mock DocumentSequenceService sequenceService;
    @Mock AuditService auditService;

    @InjectMocks BillingService billingService;

    private UUID tenantId;
    private UUID userId;
    private Tenant tenant;

    @BeforeEach
    void setUp() throws Exception {
        tenantId = UUID.randomUUID();
        userId = UUID.randomUUID();
        tenant = new Tenant("Acme Corp", "acme-corp");
        setId(tenant, tenantId);
    }

    @Test
    void prepareRazorpayOrder_annual_computesServerSideDiscountedAmount() throws Exception {
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(moduleSubscriptionService.getSubscriptionSummary(tenantId))
            .thenReturn(new TenantSubscriptionSummary("USD", new BigDecimal("100.00"), 4, List.of()));
        when(subscriptionRepository.findByTenantIdForUpdate(tenantId)).thenReturn(Optional.empty());
        when(subscriptionRepository.save(any(TenantSubscription.class))).thenAnswer(inv -> {
            TenantSubscription s = inv.getArgument(0);
            try { setId(s, UUID.randomUUID()); } catch (Exception ex) { throw new RuntimeException(ex); }
            return s;
        });
        when(invoiceRepository.findOpenByTenantIdForUpdate(tenantId)).thenReturn(Optional.empty());
        when(sequenceService.nextNumber(tenantId, "SAAS")).thenReturn("SAAS-2026-0001");
        when(invoiceRepository.save(any(BillingInvoice.class))).thenAnswer(inv -> inv.getArgument(0));

        var prepared = billingService.prepareRazorpayOrder(tenantId, BillingCycle.ANNUAL);

        assertEquals(BillingCycle.ANNUAL, prepared.billingCycle());
        assertEquals(0, new BigDecimal("960.00").compareTo(prepared.invoice().getAmount()));
        assertEquals(96000L, prepared.amountPaise());
        assertEquals("SAAS-2026-0001", prepared.invoice().getInvoiceNumber());
        assertEquals(BillingInvoice.Status.OPEN, prepared.invoice().getStatus());
    }

    @Test
    void settleVerifiedRazorpayOrder_marksInvoicePaidAndClearsPendingBill() throws Exception {
        TenantSubscription sub = new TenantSubscription(tenant, "USD", new BigDecimal("19.00"), null);
        setId(sub, UUID.randomUUID());

        BillingInvoice bill = new BillingInvoice(
            tenant, "SAAS-2026-0002", "NexERP bill", BillingCycle.MONTHLY, Provider.RAZORPAY,
            "USD", new BigDecimal("19.00"), BillingInvoice.Status.OPEN, null, null
        );
        PaymentTransaction tx = new PaymentTransaction(
            tenant, bill, Provider.RAZORPAY, "order_ok", new BigDecimal("19.00"), "USD"
        );

        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(subscriptionRepository.findByTenantIdForUpdate(tenantId)).thenReturn(Optional.of(sub));
        when(paymentTransactionRepository.findForUpdateByProviderAndOrderId(Provider.RAZORPAY, "order_ok"))
            .thenReturn(Optional.of(tx));
        when(invoiceRepository.existsByExternalReference("pay_ok")).thenReturn(false);
        when(moduleSubscriptionService.getSubscriptionSummary(tenantId))
            .thenReturn(new TenantSubscriptionSummary("USD", new BigDecimal("19.00"), 2, List.of()));
        when(invoiceRepository.save(any(BillingInvoice.class))).thenAnswer(inv -> inv.getArgument(0));
        when(invoiceRepository.findAllByTenant_IdOrderByIssuedAtDesc(tenantId)).thenReturn(List.of(bill));

        SubscriptionDetailsResponse res = billingService.settleVerifiedRazorpayOrder(
            tenantId, userId, "order_ok", "pay_ok", 1900L, "USD", "127.0.0.1"
        );

        assertEquals(Status.ACTIVE, res.status());
        assertEquals(Provider.RAZORPAY, res.provider());
        assertNull(res.pendingBill());
        assertEquals(BillingInvoice.Status.PAID, bill.getStatus());
        assertNotNull(bill.getPaidAt());
        assertEquals(PaymentTransaction.Status.PAID, tx.getStatus());
    }

    @Test
    void prepareRazorpayOrder_blocksDoublePaymentWhenAlreadyActive() {
        TenantSubscription sub = new TenantSubscription(tenant, "INR", new BigDecimal("19.00"), null);
        sub.setStatus(Status.ACTIVE);
        sub.setCurrentPeriodEnd(OffsetDateTime.now().plusDays(25));

        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(moduleSubscriptionService.getSubscriptionSummary(tenantId))
            .thenReturn(new TenantSubscriptionSummary("INR", new BigDecimal("19.00"), 2, List.of()));
        when(subscriptionRepository.findByTenantIdForUpdate(tenantId)).thenReturn(Optional.of(sub));

        assertThrows(ConflictException.class, () -> billingService.prepareRazorpayOrder(tenantId, BillingCycle.MONTHLY));
        verify(invoiceRepository, never()).save(any());
    }

    @Test
    void settleVerifiedRazorpayOrder_rejectsCrossTenantClaim() throws Exception {
        Tenant otherTenant = new Tenant("Other Co", "other-co");
        setId(otherTenant, UUID.randomUUID());

        TenantSubscription sub = new TenantSubscription(tenant, "INR", new BigDecimal("19.00"), null);
        setId(sub, UUID.randomUUID());

        BillingInvoice bill = new BillingInvoice(
            otherTenant, "SAAS-1", "desc", BillingCycle.MONTHLY, Provider.RAZORPAY,
            "INR", new BigDecimal("19.00"), BillingInvoice.Status.OPEN, null, null
        );
        PaymentTransaction tx = new PaymentTransaction(
            otherTenant, bill, Provider.RAZORPAY, "order_other", new BigDecimal("1615.00"), "INR"
        );

        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(subscriptionRepository.findByTenantIdForUpdate(tenantId)).thenReturn(Optional.of(sub));
        when(paymentTransactionRepository.findForUpdateByProviderAndOrderId(Provider.RAZORPAY, "order_other"))
            .thenReturn(Optional.of(tx));

        assertThrows(UnauthorizedException.class, () -> billingService.settleVerifiedRazorpayOrder(
            tenantId, userId, "order_other", "pay_123", 161500L, "INR", "127.0.0.1"
        ));
    }

    @Test
    void cancel_alreadyCanceled_throwsBadRequest() {
        TenantSubscription sub = new TenantSubscription(tenant, "USD", new BigDecimal("50.00"), OffsetDateTime.now());
        sub.setStatus(Status.CANCELED);
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(subscriptionRepository.findByTenant_Id(tenantId)).thenReturn(Optional.of(sub));

        assertThrows(BadRequestException.class, () -> billingService.cancel(tenantId, userId, "127.0.0.1"));
    }

    @Test
    void handleWebhook_paymentFailed_marksPastDue() {
        TenantSubscription sub = new TenantSubscription(tenant, "USD", new BigDecimal("50.00"), OffsetDateTime.now());
        sub.setStatus(Status.ACTIVE);
        sub.setExternalSubscriptionId("order_abc");
        when(subscriptionRepository.findByExternalSubscriptionId("order_abc")).thenReturn(Optional.of(sub));

        billingService.handleWebhook("razorpay", new WebhookEventRequest("payment_failed", "order_abc", "evt_1"));

        assertEquals(Status.PAST_DUE, sub.getStatus());
        verify(subscriptionRepository).save(sub);
    }

    private static void setId(Object target, UUID id) throws Exception {
        Field f = target.getClass().getDeclaredField("id");
        f.setAccessible(true);
        f.set(target, id);
    }
}
