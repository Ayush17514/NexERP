package com.nexerp.accounting.entity;

import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.sales.customer.entity.Customer;
import com.nexerp.sales.invoice.entity.Invoice;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "credit_notes")
public class CreditNote {

    public enum Status { ISSUED, VOID }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(name = "credit_note_number", nullable = false, length = 50)
    private String creditNoteNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false)
    private Invoice invoice;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(nullable = false, length = 255)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.ISSUED;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected CreditNote() {}

    public CreditNote(Tenant tenant, String creditNoteNumber, Invoice invoice, Customer customer, BigDecimal amount, String reason, UUID createdByUserId) {
        this.tenant = tenant;
        this.creditNoteNumber = creditNoteNumber;
        this.invoice = invoice;
        this.customer = customer;
        this.amount = amount;
        this.reason = reason;
        this.createdByUserId = createdByUserId;
        this.status = Status.ISSUED;
    }

    public UUID getId() { return id; }
    public String getCreditNoteNumber() { return creditNoteNumber; }
    public Invoice getInvoice() { return invoice; }
    public Customer getCustomer() { return customer; }
    public BigDecimal getAmount() { return amount; }
    public String getReason() { return reason; }
    public Status getStatus() { return status; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
