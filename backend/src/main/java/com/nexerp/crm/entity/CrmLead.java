package com.nexerp.crm.entity;

import com.nexerp.platform.tenant.entity.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "crm_leads")
public class CrmLead {

    public enum Stage { NEW, CONTACTED, QUALIFIED, PROPOSAL, WON, LOST }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(name = "lead_number", nullable = false, length = 50)
    private String leadNumber;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(name = "contact_name", nullable = false, length = 120)
    private String contactName;

    @Column(name = "company_name", length = 120)
    private String companyName;

    @Column(length = 255)
    private String email;

    @Column(length = 50)
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private Stage stage = Stage.NEW;

    @Column(name = "estimated_value", nullable = false, precision = 19, scale = 2)
    private BigDecimal estimatedValue = BigDecimal.ZERO;

    @Column(length = 60)
    private String source;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "owner_user_id")
    private UUID ownerUserId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected CrmLead() {}

    public CrmLead(
        Tenant tenant, String leadNumber, String title, String contactName,
        String companyName, String email, String phone, BigDecimal estimatedValue,
        String source, String notes, UUID ownerUserId
    ) {
        this.tenant = tenant;
        this.leadNumber = leadNumber;
        this.title = title;
        this.contactName = contactName;
        this.companyName = companyName;
        this.email = email;
        this.phone = phone;
        this.estimatedValue = estimatedValue != null ? estimatedValue : BigDecimal.ZERO;
        this.source = source;
        this.notes = notes;
        this.ownerUserId = ownerUserId;
        this.stage = Stage.NEW;
    }

    public UUID getId() { return id; }
    public String getLeadNumber() { return leadNumber; }
    public String getTitle() { return title; }
    public String getContactName() { return contactName; }
    public String getCompanyName() { return companyName; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public Stage getStage() { return stage; }
    public void setStage(Stage stage) { this.stage = stage; }
    public BigDecimal getEstimatedValue() { return estimatedValue; }
    public String getSource() { return source; }
    public String getNotes() { return notes; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
