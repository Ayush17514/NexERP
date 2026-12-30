package com.nexerp.platform.automation.service;

import com.nexerp.common.exception.ResourceNotFoundException;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.automation.entity.ApiKey;
import com.nexerp.platform.automation.entity.WebhookEndpoint;
import com.nexerp.platform.automation.entity.WorkflowRule;
import com.nexerp.platform.automation.repository.ApiKeyRepository;
import com.nexerp.platform.automation.repository.WebhookEndpointRepository;
import com.nexerp.platform.automation.repository.WorkflowRuleRepository;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Service
public class AutomationService {

    private static final SecureRandom RANDOM = new SecureRandom();

    public record CreateApiKeyRequest(
        @NotBlank String name,
        @NotBlank @Pattern(regexp = "^(READ|READ_WRITE)$", message = "Scope must be READ or READ_WRITE") String scope
    ) {}
    public record ApiKeyResponse(UUID id, String name, String keyPrefix, String scope, boolean active, OffsetDateTime createdAt) {
        public static ApiKeyResponse from(ApiKey k) {
            return new ApiKeyResponse(k.getId(), k.getName(), k.getKeyPrefix(), k.getScope(), k.isActive(), k.getCreatedAt());
        }
    }
    public record CreatedApiKeyResponse(ApiKeyResponse key, String secretKey) {}

    public record CreateWebhookRequest(
        @NotBlank String name,
        @NotBlank @Pattern(regexp = "^https://.+", message = "Target URL must start with https://") String targetUrl,
        @NotBlank String eventType
    ) {}
    public record WebhookResponse(UUID id, String name, String targetUrl, String eventType, String secretPrefix, boolean active, OffsetDateTime createdAt) {
        public static WebhookResponse from(WebhookEndpoint w) {
            return new WebhookResponse(w.getId(), w.getName(), w.getTargetUrl(), w.getEventType(), w.getSecretPrefix(), w.isActive(), w.getCreatedAt());
        }
    }
    public record CreatedWebhookResponse(WebhookResponse webhook, String signingSecret) {}

    public record CreateRuleRequest(
        @NotBlank String name,
        @NotBlank String triggerEvent,
        String conditionExpr,
        @NotBlank String actionType,
        @NotBlank String actionTarget
    ) {}
    public record RuleResponse(
        UUID id, String name, String triggerEvent, String conditionExpr,
        String actionType, String actionTarget, boolean active, OffsetDateTime createdAt
    ) {
        public static RuleResponse from(WorkflowRule r) {
            return new RuleResponse(
                r.getId(), r.getName(), r.getTriggerEvent(), r.getConditionExpr(),
                r.getActionType(), r.getActionTarget(), r.isActive(), r.getCreatedAt()
            );
        }
    }

    private final ApiKeyRepository apiKeyRepository;
    private final WebhookEndpointRepository webhookRepository;
    private final WorkflowRuleRepository ruleRepository;
    private final TenantRepository tenantRepository;
    private final AuditService auditService;
    private WebhookSecretCipher webhookSecretCipher;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setWebhookSecretCipher(WebhookSecretCipher webhookSecretCipher) {
        this.webhookSecretCipher = webhookSecretCipher;
    }

    public AutomationService(
        ApiKeyRepository apiKeyRepository,
        WebhookEndpointRepository webhookRepository,
        WorkflowRuleRepository ruleRepository,
        TenantRepository tenantRepository,
        AuditService auditService
    ) {
        this.apiKeyRepository = apiKeyRepository;
        this.webhookRepository = webhookRepository;
        this.ruleRepository = ruleRepository;
        this.tenantRepository = tenantRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<ApiKeyResponse> listApiKeys(UUID tenantId) {
        return apiKeyRepository.findAllByTenant_IdOrderByCreatedAtDesc(tenantId).stream().map(ApiKeyResponse::from).toList();
    }

    @Transactional
    public CreatedApiKeyResponse createApiKey(UUID tenantId, UUID actorUserId, CreateApiKeyRequest req, String ipAddress) {
        Tenant tenant = requireTenant(tenantId);
        String rawSecret = "nxk_" + randomToken(24);
        String prefix = rawSecret.substring(0, 12) + "...";
        ApiKey saved = apiKeyRepository.save(new ApiKey(
            tenant, req.name().trim(), prefix, sha256Hex(rawSecret), req.scope().trim().toUpperCase(), actorUserId
        ));
        auditService.record(tenant, actorUserId, "API_KEY_CREATED", "API_KEY", saved.getId().toString(),
            "Created API key " + saved.getName() + " (" + prefix + ")", ipAddress);
        return new CreatedApiKeyResponse(ApiKeyResponse.from(saved), rawSecret);
    }

    @Transactional
    public ApiKeyResponse revokeApiKey(UUID tenantId, UUID actorUserId, UUID keyId, String ipAddress) {
        ApiKey key = apiKeyRepository.findByTenant_IdAndId(tenantId, keyId)
            .orElseThrow(() -> new ResourceNotFoundException("API key not found"));
        key.setActive(false);
        ApiKey saved = apiKeyRepository.save(key);
        auditService.record(requireTenant(tenantId), actorUserId, "API_KEY_REVOKED", "API_KEY", saved.getId().toString(),
            "Revoked API key " + saved.getName(), ipAddress);
        return ApiKeyResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<WebhookResponse> listWebhooks(UUID tenantId) {
        return webhookRepository.findAllByTenant_IdOrderByCreatedAtDesc(tenantId).stream().map(WebhookResponse::from).toList();
    }

    @Transactional
    public CreatedWebhookResponse createWebhook(UUID tenantId, UUID actorUserId, CreateWebhookRequest req, String ipAddress) {
        Tenant tenant = requireTenant(tenantId);
        String rawSecret = "whsec_" + randomToken(20);
        String prefix = rawSecret.substring(0, 12) + "...";
        String encrypted = webhookSecretCipher != null
            ? webhookSecretCipher.encrypt(rawSecret).orElse(null)
            : null;
        WebhookEndpoint saved = webhookRepository.save(new WebhookEndpoint(
            tenant, req.name().trim(), req.targetUrl().trim(), req.eventType().trim(), prefix, sha256Hex(rawSecret), encrypted, actorUserId
        ));
        auditService.record(tenant, actorUserId, "WEBHOOK_CREATED", "WEBHOOK", saved.getId().toString(),
            "Registered webhook " + saved.getName() + " for " + saved.getEventType(), ipAddress);
        return new CreatedWebhookResponse(WebhookResponse.from(saved), rawSecret);
    }

    @Transactional
    public WebhookResponse toggleWebhook(UUID tenantId, UUID actorUserId, UUID webhookId, boolean active, String ipAddress) {
        WebhookEndpoint wh = webhookRepository.findByTenant_IdAndId(tenantId, webhookId)
            .orElseThrow(() -> new ResourceNotFoundException("Webhook not found"));
        wh.setActive(active);
        WebhookEndpoint saved = webhookRepository.save(wh);
        auditService.record(requireTenant(tenantId), actorUserId,
            active ? "WEBHOOK_ENABLED" : "WEBHOOK_DISABLED", "WEBHOOK", saved.getId().toString(),
            (active ? "Enabled" : "Disabled") + " webhook " + saved.getName(), ipAddress);
        return WebhookResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<RuleResponse> listRules(UUID tenantId) {
        return ruleRepository.findAllByTenant_IdOrderByCreatedAtDesc(tenantId).stream().map(RuleResponse::from).toList();
    }

    @Transactional
    public RuleResponse createRule(UUID tenantId, UUID actorUserId, CreateRuleRequest req, String ipAddress) {
        Tenant tenant = requireTenant(tenantId);
        WorkflowRule saved = ruleRepository.save(new WorkflowRule(
            tenant, req.name().trim(), req.triggerEvent().trim(),
            req.conditionExpr() == null || req.conditionExpr().isBlank() ? null : req.conditionExpr().trim(),
            req.actionType().trim(), req.actionTarget().trim(), actorUserId
        ));
        auditService.record(tenant, actorUserId, "WORKFLOW_RULE_CREATED", "WORKFLOW_RULE", saved.getId().toString(),
            "Created rule " + saved.getName() + " on " + saved.getTriggerEvent(), ipAddress);
        return RuleResponse.from(saved);
    }

    @Transactional
    public RuleResponse toggleRule(UUID tenantId, UUID actorUserId, UUID ruleId, boolean active, String ipAddress) {
        WorkflowRule rule = ruleRepository.findByTenant_IdAndId(tenantId, ruleId)
            .orElseThrow(() -> new ResourceNotFoundException("Workflow rule not found"));
        rule.setActive(active);
        WorkflowRule saved = ruleRepository.save(rule);
        auditService.record(requireTenant(tenantId), actorUserId,
            active ? "WORKFLOW_RULE_ENABLED" : "WORKFLOW_RULE_DISABLED", "WORKFLOW_RULE", saved.getId().toString(),
            (active ? "Enabled" : "Disabled") + " workflow rule " + saved.getName(), ipAddress);
        return RuleResponse.from(saved);
    }

    private Tenant requireTenant(UUID tenantId) {
        return tenantRepository.findById(tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Tenant not found"));
    }

    private static String randomToken(int byteCount) {
        byte[] bytes = new byte[byteCount];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }
}
