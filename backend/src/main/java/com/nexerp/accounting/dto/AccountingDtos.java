package com.nexerp.accounting.dto;

import com.nexerp.accounting.entity.CreditNote;
import com.nexerp.accounting.entity.GlAccount;
import com.nexerp.accounting.entity.JournalEntry;
import com.nexerp.accounting.entity.JournalLine;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class AccountingDtos {

    private AccountingDtos() {}

    public record CreateAccountRequest(
        @NotBlank @Size(max = 20) String code,
        @NotBlank @Size(max = 120) String name,
        @NotNull GlAccount.AccountType accountType
    ) {}

    public record AccountResponse(
        UUID id,
        String code,
        String name,
        GlAccount.AccountType accountType,
        boolean system,
        GlAccount.Status status,
        OffsetDateTime createdAt
    ) {
        public static AccountResponse from(GlAccount a) {
            return new AccountResponse(
                a.getId(), a.getCode(), a.getName(), a.getAccountType(),
                a.isSystem(), a.getStatus(), a.getCreatedAt()
            );
        }
    }

    public record JournalLineRequest(
        @NotNull UUID accountId,
        @NotNull @DecimalMin("0.00") BigDecimal debit,
        @NotNull @DecimalMin("0.00") BigDecimal credit,
        @Size(max = 255) String memo
    ) {}

    public record CreateJournalRequest(
        @NotNull LocalDate entryDate,
        @NotBlank @Size(max = 255) String description,
        @Size(max = 50) String referenceType,
        @Size(max = 100) String referenceId,
        @NotEmpty @Size(min = 2) @Valid List<JournalLineRequest> lines
    ) {}

    public record JournalLineResponse(
        UUID id,
        UUID accountId,
        String accountCode,
        String accountName,
        GlAccount.AccountType accountType,
        BigDecimal debit,
        BigDecimal credit,
        String memo
    ) {
        public static JournalLineResponse from(JournalLine l) {
            return new JournalLineResponse(
                l.getId(),
                l.getAccount().getId(),
                l.getAccount().getCode(),
                l.getAccount().getName(),
                l.getAccount().getAccountType(),
                l.getDebit(),
                l.getCredit(),
                l.getMemo()
            );
        }
    }

    public record JournalResponse(
        UUID id,
        String entryNumber,
        LocalDate entryDate,
        String description,
        String referenceType,
        String referenceId,
        JournalEntry.Status status,
        OffsetDateTime postedAt,
        BigDecimal totalDebit,
        BigDecimal totalCredit,
        List<JournalLineResponse> lines
    ) {
        public static JournalResponse from(JournalEntry e, List<JournalLine> lines) {
            List<JournalLineResponse> mapped = lines.stream().map(JournalLineResponse::from).toList();
            BigDecimal totalDebit = mapped.stream().map(JournalLineResponse::debit).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal totalCredit = mapped.stream().map(JournalLineResponse::credit).reduce(BigDecimal.ZERO, BigDecimal::add);
            return new JournalResponse(
                e.getId(), e.getEntryNumber(), e.getEntryDate(), e.getDescription(),
                e.getReferenceType(), e.getReferenceId(), e.getStatus(), e.getPostedAt(),
                totalDebit, totalCredit, mapped
            );
        }
    }

    public record TrialBalanceLine(
        UUID accountId,
        String accountCode,
        String accountName,
        GlAccount.AccountType accountType,
        BigDecimal debit,
        BigDecimal credit
    ) {}

    public record TrialBalanceResponse(
        List<TrialBalanceLine> lines,
        BigDecimal totalDebits,
        BigDecimal totalCredits,
        boolean balanced
    ) {}

    public record ProfitAndLossResponse(
        BigDecimal totalRevenue,
        BigDecimal totalExpense,
        BigDecimal netIncome,
        List<TrialBalanceLine> revenueAccounts,
        List<TrialBalanceLine> expenseAccounts
    ) {}

    public record CreateCreditNoteRequest(
        @NotNull UUID invoiceId,
        @NotNull @DecimalMin(value = "0.01") BigDecimal amount,
        @NotBlank @Size(max = 255) String reason
    ) {}

    public record CreditNoteResponse(
        UUID id,
        String creditNoteNumber,
        UUID invoiceId,
        String invoiceNumber,
        UUID customerId,
        String customerName,
        BigDecimal amount,
        String reason,
        CreditNote.Status status,
        OffsetDateTime createdAt
    ) {
        public static CreditNoteResponse from(CreditNote cn) {
            return new CreditNoteResponse(
                cn.getId(),
                cn.getCreditNoteNumber(),
                cn.getInvoice().getId(),
                cn.getInvoice().getInvoiceNumber(),
                cn.getCustomer().getId(),
                cn.getCustomer().getName(),
                cn.getAmount(),
                cn.getReason(),
                cn.getStatus(),
                cn.getCreatedAt()
            );
        }
    }
}
