package com.nexerp.platform.billing.service;

import com.nexerp.common.exception.BadRequestException;
import com.nexerp.common.sequence.DocumentSequenceService;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.billing.dto.BillingDtos.CheckoutRequest;
import com.nexerp.platform.billing.dto.BillingDtos.SubscriptionDetailsResponse;
import com.nexerp.platform.billing.dto.BillingDtos.WebhookEventRequest;
import com.nexerp.platform.billing.entity.BillingInvoice;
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
import org.mockito.ArgumentCaptor;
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
    void checkout_annual_appliesTwentyPercentDiscountAndCreatesPaidInvoice() throws Exception {
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(moduleSubscriptionService.getSubscriptionSummary(tenantId))
            .thenReturn(new TenantSubscriptionSummary("USD", new BigDecimal("100.00"), 4, List.of()));
        when(subscriptionRepository.findByTenantIdForUpdate(tenantId)).thenReturn(Optional.empty());
        when(subscriptionRepository.findByTenant_Id(tenantId)).thenReturn(Optional.empty());
        when(invoiceRepository.findOpenByTenantIdForUpdate(tenantId)).thenReturn(Optional.empty());
        when(subscriptionRepository.save(any(TenantSubscription.class))).thenAnswer(inv -> {
            TenantSubscription s = inv.getArgument(0);
            try { setId(s, UUID.randomUUID()); } catch (Exception ex) { throw new RuntimeException(ex); }
            return s;
        });
        when(sequenceService.nextNumber(tenantId, "SAAS")).thenReturn("SAAS-2026-0001");
        when(invoiceRepository.save(any(BillingInvoice.class))).thenAnswer(inv -> inv.getArgument(0));
        when(invoiceRepository.findAllByTenant_IdOrderByIssuedAtDesc(tenantId)).thenReturn(List.of());

        SubscriptionDetailsResponse res = billingService.checkout(
            tenantId, userId, new CheckoutRequest(BillingCycle.ANNUAL, Provider.STRIPE), "127.0.0.1"
        );

        assertEquals(Status.ACTIVE, res.status());
        assertEquals(BillingCycle.ANNUAL, res.billingCycle());
        assertEquals(Provider.STRIPE, res.provider());
        assertEquals(0, new BigDecimal("960.00").compareTo(res.effectiveAnnualTotal()));

        ArgumentCaptor<BillingInvoice> invCaptor = ArgumentCaptor.forClass(BillingInvoice.class);
        verify(invoiceRepository).save(invCaptor.capture());
        assertEquals("SAAS-2026-0001", invCaptor.getValue().getInvoiceNumber());
        assertEquals(0, new BigDecimal("960.00").compareTo(invCaptor.getValue().getAmount()));
        assertEquals(BillingInvoice.Status.PAID, invCaptor.getValue().getStatus());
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
        sub.setExternalSubscriptionId("stripe_sub_abc");
        when(subscriptionRepository.findByExternalSubscriptionId("stripe_sub_abc")).thenReturn(Optional.of(sub));

        billingService.handleWebhook("stripe", new WebhookEventRequest("payment_failed", "stripe_sub_abc", "evt_1"));

        assertEquals(Status.PAST_DUE, sub.getStatus());
        verify(subscriptionRepository).save(sub);
    }

    private static void setId(Object target, UUID id) throws Exception {
        Field f = target.getClass().getDeclaredField("id");
        f.setAccessible(true);
        f.set(target, id);
    }
}
