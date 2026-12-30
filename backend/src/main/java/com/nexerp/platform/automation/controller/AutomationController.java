package com.nexerp.platform.automation.controller;

import com.nexerp.platform.automation.service.AutomationService;
import com.nexerp.platform.automation.service.AutomationService.*;
import com.nexerp.platform.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/automation")
public class AutomationController {

    private final AutomationService automationService;

    public AutomationController(AutomationService automationService) {
        this.automationService = automationService;
    }

    @GetMapping("/api-keys")
    @PreAuthorize("hasAuthority('PERM_automation.view')")
    public List<ApiKeyResponse> listApiKeys(@AuthenticationPrincipal AuthenticatedUser user) {
        return automationService.listApiKeys(user.tenantId());
    }

    @PostMapping("/api-keys")
    @PreAuthorize("hasAuthority('PERM_automation.manage')")
    public ResponseEntity<CreatedApiKeyResponse> createApiKey(
        @AuthenticationPrincipal AuthenticatedUser user,
        @Valid @RequestBody CreateApiKeyRequest request,
        HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
            automationService.createApiKey(user.tenantId(), user.userId(), request, httpRequest.getRemoteAddr())
        );
    }

    @PostMapping("/api-keys/{keyId}/revoke")
    @PreAuthorize("hasAuthority('PERM_automation.manage')")
    public ApiKeyResponse revokeApiKey(
        @AuthenticationPrincipal AuthenticatedUser user,
        @PathVariable UUID keyId,
        HttpServletRequest httpRequest
    ) {
        return automationService.revokeApiKey(user.tenantId(), user.userId(), keyId, httpRequest.getRemoteAddr());
    }

    @GetMapping("/webhooks")
    @PreAuthorize("hasAuthority('PERM_automation.view')")
    public List<WebhookResponse> listWebhooks(@AuthenticationPrincipal AuthenticatedUser user) {
        return automationService.listWebhooks(user.tenantId());
    }

    @PostMapping("/webhooks")
    @PreAuthorize("hasAuthority('PERM_automation.manage')")
    public ResponseEntity<CreatedWebhookResponse> createWebhook(
        @AuthenticationPrincipal AuthenticatedUser user,
        @Valid @RequestBody CreateWebhookRequest request,
        HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
            automationService.createWebhook(user.tenantId(), user.userId(), request, httpRequest.getRemoteAddr())
        );
    }

    @PatchMapping("/webhooks/{webhookId}")
    @PreAuthorize("hasAuthority('PERM_automation.manage')")
    public WebhookResponse toggleWebhook(
        @AuthenticationPrincipal AuthenticatedUser user,
        @PathVariable UUID webhookId,
        @RequestBody Map<String, Boolean> body,
        HttpServletRequest httpRequest
    ) {
        return automationService.toggleWebhook(
            user.tenantId(), user.userId(), webhookId, Boolean.TRUE.equals(body.get("active")), httpRequest.getRemoteAddr()
        );
    }

    @GetMapping("/rules")
    @PreAuthorize("hasAuthority('PERM_automation.view')")
    public List<RuleResponse> listRules(@AuthenticationPrincipal AuthenticatedUser user) {
        return automationService.listRules(user.tenantId());
    }

    @PostMapping("/rules")
    @PreAuthorize("hasAuthority('PERM_automation.manage')")
    public ResponseEntity<RuleResponse> createRule(
        @AuthenticationPrincipal AuthenticatedUser user,
        @Valid @RequestBody CreateRuleRequest request,
        HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
            automationService.createRule(user.tenantId(), user.userId(), request, httpRequest.getRemoteAddr())
        );
    }

    @PatchMapping("/rules/{ruleId}")
    @PreAuthorize("hasAuthority('PERM_automation.manage')")
    public RuleResponse toggleRule(
        @AuthenticationPrincipal AuthenticatedUser user,
        @PathVariable UUID ruleId,
        @RequestBody Map<String, Boolean> body,
        HttpServletRequest httpRequest
    ) {
        return automationService.toggleRule(
            user.tenantId(), user.userId(), ruleId, Boolean.TRUE.equals(body.get("active")), httpRequest.getRemoteAddr()
        );
    }
}
