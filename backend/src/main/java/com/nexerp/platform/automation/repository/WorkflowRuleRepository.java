package com.nexerp.platform.automation.repository;

import com.nexerp.platform.automation.entity.WorkflowRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkflowRuleRepository extends JpaRepository<WorkflowRule, UUID> {
    List<WorkflowRule> findAllByTenant_IdOrderByCreatedAtDesc(UUID tenantId);
    Optional<WorkflowRule> findByTenant_IdAndId(UUID tenantId, UUID id);
    List<WorkflowRule> findAllByTenant_IdAndTriggerEventIgnoreCaseAndActiveTrue(UUID tenantId, String triggerEvent);
}
