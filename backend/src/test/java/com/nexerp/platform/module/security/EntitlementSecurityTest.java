package com.nexerp.platform.module.security;

import com.nexerp.common.exception.ForbiddenException;
import com.nexerp.common.exception.UnauthorizedException;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.billing.controller.BillingController;
import com.nexerp.platform.billing.entity.TenantSubscription;
import com.nexerp.platform.billing.entity.TenantSubscription.Status;
import com.nexerp.platform.billing.repository.TenantSubscriptionRepository;
import com.nexerp.platform.billing.service.BillingService;
import com.nexerp.platform.module.entity.ErpModule;
import com.nexerp.platform.module.repository.ErpModuleRepository;
import com.nexerp.platform.module.repository.TenantModuleRepository;
import com.nexerp.platform.module.service.ModuleSubscriptionService;
import com.nexerp.platform.security.AuthenticatedUser;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class EntitlementSecurityTest {

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void interceptor_blocksDoubleSlashMatrixAndCaseBypass() throws Exception {
        ModuleAccessInterceptor interceptor = new ModuleAccessInterceptor(new ObjectMapper());
        AuthenticatedUser user = new AuthenticatedUser(
            UUID.randomUUID(), UUID.randomUUID(), "acme", "a@acme.local",
            List.of("OWNER"), List.of("crm.view"), List.of("PLATFORM")
        );
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities())
        );

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "//api/v1/CRM;v=1/pipeline");
        MockHttpServletResponse res = new MockHttpServletResponse();

        boolean allowed = interceptor.preHandle(req, res, new Object());
        assertFalse(allowed);
        assertEquals(403, res.getStatus());
        assertTrue(res.getContentAsString().contains("CRM"));
    }

    @Test
    void provisionModules_nullSelection_onlyProvisionsFreeCore() {
        ErpModuleRepository moduleRepo = mock(ErpModuleRepository.class);
        TenantModuleRepository tenantModuleRepo = mock(TenantModuleRepository.class);
        TenantRepository tenantRepo = mock(TenantRepository.class);
        AuditService auditService = mock(AuditService.class);
        TenantSubscriptionRepository subRepo = mock(TenantSubscriptionRepository.class);

        ErpModule platform = new ErpModule("PLATFORM", "Platform Core", "Core", BigDecimal.ZERO, true, null, 1);
        ErpModule crm = new ErpModule("CRM", "CRM", "CRM", new BigDecimal("19.00"), false, null, 9);
        when(moduleRepo.findAllByOrderBySortOrderAsc()).thenReturn(List.of(platform, crm));
        when(tenantModuleRepo.findByTenant_IdAndModuleCode(any(), any())).thenReturn(Optional.empty());

        Tenant tenant = new Tenant("Acme", "acme");
        ReflectionTestUtils.setField(tenant, "id", UUID.randomUUID());

        ModuleSubscriptionService service = new ModuleSubscriptionService(moduleRepo, tenantModuleRepo, tenantRepo, auditService, subRepo);
        List<String> provisioned = service.provisionModules(tenant, null);

        assertEquals(List.of("PLATFORM"), provisioned);
    }

    @Test
    void toggleModule_paidModuleWithCanceledSubscription_throwsForbidden() {
        ErpModuleRepository moduleRepo = mock(ErpModuleRepository.class);
        TenantModuleRepository tenantModuleRepo = mock(TenantModuleRepository.class);
        TenantRepository tenantRepo = mock(TenantRepository.class);
        AuditService auditService = mock(AuditService.class);
        TenantSubscriptionRepository subRepo = mock(TenantSubscriptionRepository.class);

        Tenant tenant = new Tenant("Acme", "acme");
        UUID tenantId = UUID.randomUUID();
        ReflectionTestUtils.setField(tenant, "id", tenantId);

        ErpModule crm = new ErpModule("CRM", "CRM", "CRM", new BigDecimal("19.00"), false, null, 9);
        TenantSubscription canceled = new TenantSubscription(tenant, "USD", new BigDecimal("19.00"), OffsetDateTime.now().minusDays(1));
        canceled.setStatus(Status.CANCELED);

        when(moduleRepo.findById("CRM")).thenReturn(Optional.of(crm));
        when(moduleRepo.findAllByOrderBySortOrderAsc()).thenReturn(List.of(crm));
        when(tenantRepo.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(subRepo.findByTenant_Id(tenantId)).thenReturn(Optional.of(canceled));

        ModuleSubscriptionService service = new ModuleSubscriptionService(moduleRepo, tenantModuleRepo, tenantRepo, auditService, subRepo);
        assertThrows(ForbiddenException.class, () -> service.toggleModule(tenantId, UUID.randomUUID(), "CRM", true, "127.0.0.1"));
    }

    @Test
    void tenantSubscription_isEntitled_checksStatusAndExpiry() {
        Tenant tenant = new Tenant("Acme", "acme");
        OffsetDateTime now = OffsetDateTime.now();

        TenantSubscription active = new TenantSubscription(tenant, "USD", new BigDecimal("19.00"), null);
        active.setStatus(Status.ACTIVE);
        active.setCurrentPeriodEnd(now.plusDays(10));
        assertTrue(active.isEntitled(now));

        TenantSubscription expiredTrial = new TenantSubscription(tenant, "USD", new BigDecimal("19.00"), now.minusHours(1));
        assertFalse(expiredTrial.isEntitled(now));

        TenantSubscription pastDue = new TenantSubscription(tenant, "USD", new BigDecimal("19.00"), now.plusDays(5));
        pastDue.setStatus(Status.PAST_DUE);
        assertFalse(pastDue.isEntitled(now));
    }

    @Test
    void billingWebhook_enforcesHmacSignature() throws Exception {
        BillingService billingService = mock(BillingService.class);
        String secret = "super-secret-webhook-key";
        String body = "{\"eventType\":\"payment_succeeded\",\"externalSubscriptionId\":\"stripe_sub_1\"}";

        BillingController disabledController = new BillingController(billingService, new ObjectMapper(), "");
        assertThrows(UnauthorizedException.class, () -> disabledController.webhook("stripe", "deadbeef", body));

        BillingController controller = new BillingController(billingService, new ObjectMapper(), secret);
        assertThrows(UnauthorizedException.class, () -> controller.webhook("stripe", null, body));
        assertThrows(UnauthorizedException.class, () -> controller.webhook("stripe", "bad-sig", body));

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String validSig = HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));

        // Valid signature without event ID must be rejected for replay protection (CRIT-05)
        assertThrows(UnauthorizedException.class, () -> controller.webhook("stripe", validSig, body));

        // Valid signature with X-Razorpay-Event-Id header succeeds
        assertEquals(200, controller.webhook("stripe", validSig, null, "evt_test_1", body).getStatusCode().value());
        verify(billingService).handleWebhook(eq("stripe"), any());
    }
}
