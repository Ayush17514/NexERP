package com.nexerp.accounting.entity;

import com.nexerp.platform.tenant.entity.Tenant;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "journal_lines")
public class JournalLine {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "journal_entry_id", nullable = false)
    private JournalEntry journalEntry;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private GlAccount account;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal debit = BigDecimal.ZERO;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal credit = BigDecimal.ZERO;

    @Column(length = 255)
    private String memo;

    protected JournalLine() {}

    public JournalLine(Tenant tenant, JournalEntry journalEntry, GlAccount account, BigDecimal debit, BigDecimal credit, String memo) {
        this.tenant = tenant;
        this.journalEntry = journalEntry;
        this.account = account;
        this.debit = debit;
        this.credit = credit;
        this.memo = memo;
    }

    public UUID getId() { return id; }
    public JournalEntry getJournalEntry() { return journalEntry; }
    public GlAccount getAccount() { return account; }
    public BigDecimal getDebit() { return debit; }
    public BigDecimal getCredit() { return credit; }
    public String getMemo() { return memo; }
}
