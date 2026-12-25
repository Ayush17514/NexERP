package com.nexerp.platform.automation.service;

import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.automation.entity.ApiKey;
import com.nexerp.platform.automation.entity.WebhookEndpoint;
import com.nexerp.platform.automation.repository.ApiKeyRepository;
import com.nexerp.platform.automation.repository.WebhookEndpointRepository;
import com.nexerp.platform.automation.repository.WorkflowRuleRepository;
import com.nexerp.platform.automation.service.AutomationService.CreateApiKeyRequest;
import com.nexerp.platform.automation.service.AutomationService.CreateWebhookRequest;
import com.nexerp.platform.automation.service.AutomationService.CreatedApiKeyResponse;
import com.nexerp.platform.automation.service.AutomationService.CreatedWebhookResponse;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AutomationServiceTest {

    @Mock ApiKeyRepository apiKeyRepository;
    @Mock WebhookEndpointRepository webhookRepository;
    @Mock WorkflowRuleRepository ruleRepository;
    @Mock TenantRepository tenantRepository;
    @Mock AuditService auditService;

    @InjectMocks AutomationService automationService;

    @Test
    void createApiKey_returnsPrefixedOneTimeSecret() throws Exception {
        UUID tenantId = UUID.randomUUID();
        Tenant tenant = new Tenant("Acme", "acme");
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(apiKeyRepository.save(any(ApiKey.class))).thenAnswer(inv -> {
            ApiKey k = inv.getArgument(0);
            Field f = ApiKey.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(k, UUID.randomUUID());
            return k;
        });

        CreatedApiKeyResponse res = automationService.createApiKey(
            tenantId, UUID.randomUUID(), new CreateApiKeyRequest("BI Sync", "read"), "127.0.0.1"
        );
        assertTrue(res.secretKey().startsWith("nxk_"));
        assertTrue(res.key().keyPrefix().startsWith("nxk_"));
        assertEquals("READ", res.key().scope());
        assertTrue(res.key().active());
    }

    @Test
    void createWebhook_returnsSigningSecret() throws Exception {
        UUID tenantId = UUID.randomUUID();
        Tenant tenant = new Tenant("Acme", "acme");
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(webhookRepository.save(any(WebhookEndpoint.class))).thenAnswer(inv -> {
            WebhookEndpoint w = inv.getArgument(0);
            Field f = WebhookEndpoint.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(w, UUID.randomUUID());
            return w;
        });

        CreatedWebhookResponse res = automationService.createWebhook(
            tenantId, UUID.randomUUID(), new CreateWebhookRequest("Slack Alerts", "https://hooks.example.com/nex", "invoice.paid"), "127.0.0.1"
        );
        assertTrue(res.signingSecret().startsWith("whsec_"));
        assertEquals("invoice.paid", res.webhook().eventType());
    }
}
