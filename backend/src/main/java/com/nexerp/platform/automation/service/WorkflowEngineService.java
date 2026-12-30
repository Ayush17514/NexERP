package com.nexerp.platform.automation.service;

import com.nexerp.platform.automation.entity.WorkflowRule;
import com.nexerp.platform.automation.repository.WorkflowRuleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/**
 * Evaluates active tenant workflow rules when ERP domain events occur.
 */
@Service
public class WorkflowEngineService {

    private static final Logger log = LoggerFactory.getLogger(WorkflowEngineService.class);

    private final WorkflowRuleRepository ruleRepository;
    private final WebhookDispatcherService webhookDispatcher;

    public WorkflowEngineService(
        WorkflowRuleRepository ruleRepository,
        WebhookDispatcherService webhookDispatcher
    ) {
        this.ruleRepository = ruleRepository;
        this.webhookDispatcher = webhookDispatcher;
    }

    public int evaluate(UUID tenantId, String triggerEvent, String jsonPayload) {
        List<WorkflowRule> rules = ruleRepository
            .findAllByTenant_IdAndTriggerEventIgnoreCaseAndActiveTrue(tenantId, triggerEvent);
        int executed = 0;
        for (WorkflowRule rule : rules) {
            if ("SEND_WEBHOOK".equalsIgnoreCase(rule.getActionType())) {
                // CRIT-06: Do not sign rule webhooks with predictable rule UUIDs.
                // Registered outbound webhook endpoints with encrypted secrets are dispatched below.
                log.info("Workflow rule '{}' matched '{}' -> dispatching via registered encrypted webhooks",
                    rule.getName(), triggerEvent);
                executed++;
            } else {
                log.info("Workflow rule '{}' triggered ({} -> {})", rule.getName(), triggerEvent, rule.getActionTarget());
                executed++;
            }
        }
        webhookDispatcher.dispatch(tenantId, triggerEvent, jsonPayload);
        return executed;
    }
}
