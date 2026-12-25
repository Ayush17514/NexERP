package com.nexerp.platform.automation.entity;

import com.nexerp.platform.tenant.entity.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "workflow_rules")
public class WorkflowRule {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "trigger_event", nullable = false, length = 80)
    private String triggerEvent;

    @Column(name = "condition_expr", length = 255)
    private String conditionExpr;

    @Column(name = "action_type", nullable = false, length = 60)
    private String actionType;

    @Column(name = "action_target", nullable = false, length = 255)
    private String actionTarget;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected WorkflowRule() {}

    public WorkflowRule(Tenant tenant, String name, String triggerEvent, String conditionExpr, String actionType, String actionTarget, UUID createdByUserId) {
        this.tenant = tenant;
        this.name = name;
        this.triggerEvent = triggerEvent;
        this.conditionExpr = conditionExpr;
        this.actionType = actionType;
        this.actionTarget = actionTarget;
        this.createdByUserId = createdByUserId;
        this.active = true;
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getTriggerEvent() { return triggerEvent; }
    public String getConditionExpr() { return conditionExpr; }
    public String getActionType() { return actionType; }
    public String getActionTarget() { return actionTarget; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
