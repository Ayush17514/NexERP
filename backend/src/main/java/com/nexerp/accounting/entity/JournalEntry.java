package com.nexerp.accounting.entity;

import com.nexerp.platform.tenant.entity.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "journal_entries")
public class JournalEntry {

    public enum Status { DRAFT, POSTED, REVERSED }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(name = "entry_number", nullable = false, length = 50)
    private String entryNumber;

    @Column(name = "entry_date", nullable = false)
    private LocalDate entryDate;

    @Column(nullable = false, length = 255)
    private String description;

    @Column(name = "reference_type", length = 50)
    private String referenceType;

    @Column(name = "reference_id", length = 100)
    private String referenceId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.POSTED;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @CreationTimestamp
    @Column(name = "posted_at", nullable = false, updatable = false)
    private OffsetDateTime postedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected JournalEntry() {}

    public JournalEntry(
        Tenant tenant, String entryNumber, LocalDate entryDate, String description,
        String referenceType, String referenceId, UUID createdByUserId
    ) {
        this.tenant = tenant;
        this.entryNumber = entryNumber;
        this.entryDate = entryDate;
        this.description = description;
        this.referenceType = referenceType;
        this.referenceId = referenceId;
        this.createdByUserId = createdByUserId;
        this.status = Status.POSTED;
    }

    public UUID getId() { return id; }
    public Tenant getTenant() { return tenant; }
    public String getEntryNumber() { return entryNumber; }
    public LocalDate getEntryDate() { return entryDate; }
    public String getDescription() { return description; }
    public String getReferenceType() { return referenceType; }
    public String getReferenceId() { return referenceId; }
    public Status getStatus() { return status; }
    public OffsetDateTime getPostedAt() { return postedAt; }
}
