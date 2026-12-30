package com.nexerp.accounting.service;

import com.nexerp.accounting.dto.AccountingDtos.*;
import com.nexerp.accounting.entity.CreditNote;
import com.nexerp.accounting.entity.GlAccount;
import com.nexerp.accounting.entity.GlAccount.AccountType;
import com.nexerp.accounting.entity.JournalEntry;
import com.nexerp.accounting.entity.JournalLine;
import com.nexerp.accounting.repository.CreditNoteRepository;
import com.nexerp.accounting.repository.GlAccountRepository;
import com.nexerp.accounting.repository.JournalEntryRepository;
import com.nexerp.accounting.repository.JournalLineRepository;
import com.nexerp.common.exception.BadRequestException;
import com.nexerp.common.exception.ConflictException;
import com.nexerp.common.exception.ResourceNotFoundException;
import com.nexerp.common.sequence.DocumentSequenceService;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import com.nexerp.sales.invoice.entity.Invoice;
import com.nexerp.sales.invoice.repository.InvoiceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Service
public class AccountingService {

    private record DefaultAccountSpec(String code, String name, AccountType type) {}

    private static final List<DefaultAccountSpec> DEFAULT_COA = List.of(
        new DefaultAccountSpec("1000", "Cash & Bank", AccountType.ASSET),
        new DefaultAccountSpec("1200", "Accounts Receivable", AccountType.ASSET),
        new DefaultAccountSpec("1400", "Inventory Asset", AccountType.ASSET),
        new DefaultAccountSpec("2000", "Accounts Payable", AccountType.LIABILITY),
        new DefaultAccountSpec("2100", "Sales Tax Payable", AccountType.LIABILITY),
        new DefaultAccountSpec("3000", "Owner's Equity", AccountType.EQUITY),
        new DefaultAccountSpec("4000", "Sales Revenue", AccountType.REVENUE),
        new DefaultAccountSpec("4100", "Sales Returns & Allowances", AccountType.REVENUE),
        new DefaultAccountSpec("5000", "Cost of Goods Sold", AccountType.EXPENSE),
        new DefaultAccountSpec("5100", "Operating Expenses", AccountType.EXPENSE)
    );

    private final GlAccountRepository accountRepository;
    private final JournalEntryRepository entryRepository;
    private final JournalLineRepository lineRepository;
    private final CreditNoteRepository creditNoteRepository;
    private final InvoiceRepository invoiceRepository;
    private final TenantRepository tenantRepository;
    private final DocumentSequenceService sequenceService;
    private final AuditService auditService;

    public AccountingService(
        GlAccountRepository accountRepository,
        JournalEntryRepository entryRepository,
        JournalLineRepository lineRepository,
        CreditNoteRepository creditNoteRepository,
        InvoiceRepository invoiceRepository,
        TenantRepository tenantRepository,
        DocumentSequenceService sequenceService,
        AuditService auditService
    ) {
        this.accountRepository = accountRepository;
        this.entryRepository = entryRepository;
        this.lineRepository = lineRepository;
        this.creditNoteRepository = creditNoteRepository;
        this.invoiceRepository = invoiceRepository;
        this.tenantRepository = tenantRepository;
        this.sequenceService = sequenceService;
        this.auditService = auditService;
    }

    @Transactional
    public List<AccountResponse> seedDefaultAccounts(UUID tenantId, UUID actorUserId, String ipAddress) {
        Tenant tenant = requireTenant(tenantId);
        List<GlAccount> created = provisionDefaultChartOfAccounts(tenant);
        if (!created.isEmpty()) {
            auditService.record(
                tenant, actorUserId, "COA_SEEDED", "GL_ACCOUNT", tenantId.toString(),
                "Provisioned " + created.size() + " standard chart-of-accounts entries", ipAddress
            );
        }
        return accountRepository.findAllByTenant_IdOrderByCodeAsc(tenantId).stream()
            .map(AccountResponse::from)
            .toList();
    }

    @Transactional
    public List<GlAccount> provisionDefaultChartOfAccounts(Tenant tenant) {
        List<GlAccount> created = new ArrayList<>();
        for (DefaultAccountSpec spec : DEFAULT_COA) {
            if (!accountRepository.existsByTenant_IdAndCodeIgnoreCase(tenant.getId(), spec.code())) {
                created.add(accountRepository.save(new GlAccount(tenant, spec.code(), spec.name(), spec.type(), true)));
            }
        }
        return created;
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> listAccounts(UUID tenantId) {
        return accountRepository.findAllByTenant_IdOrderByCodeAsc(tenantId).stream()
            .map(AccountResponse::from)
            .toList();
    }

    @Transactional
    public AccountResponse createAccount(UUID tenantId, UUID actorUserId, CreateAccountRequest request, String ipAddress) {
        Tenant tenant = requireTenant(tenantId);
        String code = request.code().trim().toUpperCase();
        String name = request.name().trim();

        if (accountRepository.existsByTenant_IdAndCodeIgnoreCase(tenantId, code)) {
            throw new ConflictException("Account code '" + code + "' already exists");
        }

        GlAccount saved = accountRepository.save(new GlAccount(tenant, code, name, request.accountType(), false));
        auditService.record(
            tenant, actorUserId, "GL_ACCOUNT_CREATED", "GL_ACCOUNT", saved.getId().toString(),
            "Created account " + code + " - " + name + " (" + request.accountType() + ")", ipAddress
        );
        return AccountResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<JournalResponse> listJournalEntries(UUID tenantId) {
        return entryRepository.findAllByTenant_IdOrderByEntryDateDescCreatedAtDesc(tenantId).stream()
            .map(e -> JournalResponse.from(e, lineRepository.findAllByTenantIdAndEntryIdWithAccount(tenantId, e.getId())))
            .toList();
    }

    @Transactional
    public JournalResponse createAndPostJournalEntry(
        UUID tenantId, UUID actorUserId, CreateJournalRequest request, String ipAddress
    ) {
        if (request.lines() == null || request.lines().size() < 2) {
            throw new BadRequestException("A journal entry requires at least 2 lines");
        }

        BigDecimal totalDebit = BigDecimal.ZERO;
        BigDecimal totalCredit = BigDecimal.ZERO;

        List<JournalLineSpec> resolvedLines = new ArrayList<>();
        for (JournalLineRequest line : request.lines()) {
            BigDecimal debit = line.debit() != null ? line.debit() : BigDecimal.ZERO;
            BigDecimal credit = line.credit() != null ? line.credit() : BigDecimal.ZERO;

            boolean hasDebit = debit.compareTo(BigDecimal.ZERO) > 0;
            boolean hasCredit = credit.compareTo(BigDecimal.ZERO) > 0;
            if (hasDebit == hasCredit) {
                throw new BadRequestException("Each journal line must have either a positive debit or a positive credit, not both or neither");
            }

            GlAccount account = accountRepository.findByTenant_IdAndId(tenantId, line.accountId())
                .orElseThrow(() -> new ResourceNotFoundException("GL account not found: " + line.accountId()));

            totalDebit = totalDebit.add(debit);
            totalCredit = totalCredit.add(credit);
            resolvedLines.add(new JournalLineSpec(account, debit, credit, line.memo()));
        }

        if (totalDebit.compareTo(BigDecimal.ZERO) <= 0 || totalDebit.compareTo(totalCredit) != 0) {
            throw new BadRequestException(
                "Journal entry is unbalanced: total debits (" + totalDebit.toPlainString()
                    + ") must equal total credits (" + totalCredit.toPlainString() + ")"
            );
        }

        Tenant tenant = requireTenant(tenantId);
        String entryNumber = sequenceService.nextNumber(tenantId, "JE");
        JournalEntry entry = entryRepository.save(new JournalEntry(
            tenant,
            entryNumber,
            request.entryDate(),
            request.description().trim(),
            blankToNull(request.referenceType()),
            blankToNull(request.referenceId()),
            actorUserId
        ));

        List<JournalLine> savedLines = new ArrayList<>();
        for (JournalLineSpec spec : resolvedLines) {
            savedLines.add(lineRepository.save(new JournalLine(
                tenant, entry, spec.account(), spec.debit(), spec.credit(), blankToNull(spec.memo())
            )));
        }

        auditService.record(
            tenant, actorUserId, "JOURNAL_ENTRY_POSTED", "JOURNAL_ENTRY", entry.getId().toString(),
            "Posted " + entryNumber + " totaling " + totalDebit.toPlainString() + ": " + entry.getDescription(),
            ipAddress
        );
        return JournalResponse.from(entry, savedLines);
    }

    @Transactional(readOnly = true)
    public TrialBalanceResponse getTrialBalance(UUID tenantId) {
        Map<UUID, AccountAccumulator> map = aggregatePostedLines(tenantId);
        List<TrialBalanceLine> lines = new ArrayList<>();
        BigDecimal totalDebits = BigDecimal.ZERO;
        BigDecimal totalCredits = BigDecimal.ZERO;

        for (AccountAccumulator acc : map.values()) {
            lines.add(new TrialBalanceLine(
                acc.account.getId(),
                acc.account.getCode(),
                acc.account.getName(),
                acc.account.getAccountType(),
                acc.debit,
                acc.credit
            ));
            totalDebits = totalDebits.add(acc.debit);
            totalCredits = totalCredits.add(acc.credit);
        }

        lines.sort(Comparator.comparing(TrialBalanceLine::accountCode));
        boolean balanced = totalDebits.compareTo(totalCredits) == 0;
        return new TrialBalanceResponse(lines, totalDebits, totalCredits, balanced);
    }

    @Transactional(readOnly = true)
    public ProfitAndLossResponse getProfitAndLoss(UUID tenantId) {
        Map<UUID, AccountAccumulator> map = aggregatePostedLines(tenantId);
        List<TrialBalanceLine> revenueLines = new ArrayList<>();
        List<TrialBalanceLine> expenseLines = new ArrayList<>();
        BigDecimal totalRevenue = BigDecimal.ZERO;
        BigDecimal totalExpense = BigDecimal.ZERO;

        for (AccountAccumulator acc : map.values()) {
            AccountType type = acc.account.getAccountType();
            if (type == AccountType.REVENUE) {
                BigDecimal net = acc.credit.subtract(acc.debit);
                totalRevenue = totalRevenue.add(net);
                revenueLines.add(new TrialBalanceLine(
                    acc.account.getId(), acc.account.getCode(), acc.account.getName(), type, acc.debit, acc.credit
                ));
            } else if (type == AccountType.EXPENSE) {
                BigDecimal net = acc.debit.subtract(acc.credit);
                totalExpense = totalExpense.add(net);
                expenseLines.add(new TrialBalanceLine(
                    acc.account.getId(), acc.account.getCode(), acc.account.getName(), type, acc.debit, acc.credit
                ));
            }
        }

        revenueLines.sort(Comparator.comparing(TrialBalanceLine::accountCode));
        expenseLines.sort(Comparator.comparing(TrialBalanceLine::accountCode));
        return new ProfitAndLossResponse(totalRevenue, totalExpense, totalRevenue.subtract(totalExpense), revenueLines, expenseLines);
    }

    @Transactional(readOnly = true)
    public List<CreditNoteResponse> listCreditNotes(UUID tenantId) {
        return creditNoteRepository.findAllByTenant_IdOrderByCreatedAtDesc(tenantId).stream()
            .map(CreditNoteResponse::from)
            .toList();
    }

    @Transactional
    public CreditNoteResponse issueCreditNote(
        UUID tenantId, UUID actorUserId, CreateCreditNoteRequest request, String ipAddress
    ) {
        // Lock invoice row to prevent concurrent over-crediting (FIN-07)
        Invoice invoice = invoiceRepository.findForUpdateByTenantIdAndId(tenantId, request.invoiceId())
            .orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));

        if (invoice.getStatus() == Invoice.Status.VOID) {
            throw new BadRequestException("Cannot issue a credit note against a VOID invoice");
        }
        BigDecimal alreadyCredited = creditNoteRepository.sumAmountByTenantIdAndInvoiceId(tenantId, invoice.getId());
        if (alreadyCredited == null) {
            alreadyCredited = BigDecimal.ZERO;
        }
        BigDecimal remaining = invoice.getTotalAmount().subtract(alreadyCredited);
        if (request.amount().compareTo(remaining) > 0) {
            throw new BadRequestException(
                "Credit note amount (" + request.amount().toPlainString()
                    + ") exceeds remaining creditable balance (" + remaining.toPlainString() + ")"
            );
        }

        Tenant tenant = requireTenant(tenantId);
        // Ensure standard revenue return and AR accounts exist for automatic reversal posting
        GlAccount returnsAccount = accountRepository.findByTenant_IdAndCodeIgnoreCase(tenantId, "4100")
            .orElseGet(() -> {
                provisionDefaultChartOfAccounts(tenant);
                return accountRepository.findByTenant_IdAndCodeIgnoreCase(tenantId, "4100")
                    .orElseThrow(() -> new ResourceNotFoundException("Sales Returns account (4100) missing"));
            });
        GlAccount arAccount = accountRepository.findByTenant_IdAndCodeIgnoreCase(tenantId, "1200")
            .orElseThrow(() -> new ResourceNotFoundException("Accounts Receivable account (1200) missing"));

        String cnNumber = sequenceService.nextNumber(tenantId, "CN");
        CreditNote creditNote = creditNoteRepository.save(new CreditNote(
            tenant,
            cnNumber,
            invoice,
            invoice.getCustomer(),
            request.amount(),
            request.reason().trim(),
            actorUserId
        ));

        // Auto-post balanced reversal journal entry: DR 4100 Sales Returns / CR 1200 Accounts Receivable
        String jeNumber = sequenceService.nextNumber(tenantId, "JE");
        JournalEntry je = entryRepository.save(new JournalEntry(
            tenant,
            jeNumber,
            LocalDate.now(),
            "Credit Note " + cnNumber + " for Invoice " + invoice.getInvoiceNumber(),
            "CREDIT_NOTE",
            creditNote.getId().toString(),
            actorUserId
        ));
        lineRepository.save(new JournalLine(
            tenant, je, returnsAccount, request.amount(), BigDecimal.ZERO, "Sales return - " + request.reason().trim()
        ));
        lineRepository.save(new JournalLine(
            tenant, je, arAccount, BigDecimal.ZERO, request.amount(), "AR reversal - " + invoice.getInvoiceNumber()
        ));

        auditService.record(
            tenant, actorUserId, "CREDIT_NOTE_ISSUED", "CREDIT_NOTE", creditNote.getId().toString(),
            "Issued " + cnNumber + " for " + invoice.getInvoiceNumber() + " amount " + request.amount().toPlainString()
                + " (auto-posted " + jeNumber + ")",
            ipAddress
        );
        return CreditNoteResponse.from(creditNote);
    }

    @Transactional
    public void tryAutoPostInvoice(Tenant tenant, UUID actorUserId, Invoice invoice) {
        if (invoice == null || invoice.getTotalAmount() == null || invoice.getTotalAmount().compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        UUID tenantId = tenant.getId();
        Optional<GlAccount> ar = accountRepository.findByTenant_IdAndCodeIgnoreCase(tenantId, "1200");
        Optional<GlAccount> revenue = accountRepository.findByTenant_IdAndCodeIgnoreCase(tenantId, "4000");
        if (ar.isEmpty() || revenue.isEmpty()) {
            return;
        }
        String jeNumber = sequenceService.nextNumber(tenantId, "JE");
        JournalEntry je = entryRepository.save(new JournalEntry(
            tenant, jeNumber, LocalDate.now(),
            "Auto-posted Invoice " + invoice.getInvoiceNumber(),
            "INVOICE", invoice.getId().toString(), actorUserId
        ));
        lineRepository.save(new JournalLine(tenant, je, ar.get(), invoice.getTotalAmount(), BigDecimal.ZERO, "AR - " + invoice.getInvoiceNumber()));
        BigDecimal tax = invoice.getTaxAmount() != null ? invoice.getTaxAmount() : BigDecimal.ZERO;
        Optional<GlAccount> taxPayable = tax.compareTo(BigDecimal.ZERO) > 0
            ? accountRepository.findByTenant_IdAndCodeIgnoreCase(tenantId, "2100")
            : Optional.empty();
        if (taxPayable.isPresent()) {
            BigDecimal netRevenue = invoice.getTotalAmount().subtract(tax);
            lineRepository.save(new JournalLine(tenant, je, revenue.get(), BigDecimal.ZERO, netRevenue, "Revenue - " + invoice.getInvoiceNumber()));
            lineRepository.save(new JournalLine(tenant, je, taxPayable.get(), BigDecimal.ZERO, tax, "Sales Tax - " + invoice.getInvoiceNumber()));
        } else {
            lineRepository.save(new JournalLine(tenant, je, revenue.get(), BigDecimal.ZERO, invoice.getTotalAmount(), "Revenue - " + invoice.getInvoiceNumber()));
        }
    }

    @Transactional
    public void tryAutoPostPayment(Tenant tenant, UUID actorUserId, Invoice invoice, BigDecimal amount, String paymentId) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        UUID tenantId = tenant.getId();
        Optional<GlAccount> cash = accountRepository.findByTenant_IdAndCodeIgnoreCase(tenantId, "1000");
        Optional<GlAccount> ar = accountRepository.findByTenant_IdAndCodeIgnoreCase(tenantId, "1200");
        if (cash.isEmpty() || ar.isEmpty()) {
            return;
        }
        String jeNumber = sequenceService.nextNumber(tenantId, "JE");
        JournalEntry je = entryRepository.save(new JournalEntry(
            tenant, jeNumber, LocalDate.now(),
            "Auto-posted Payment for " + invoice.getInvoiceNumber(),
            "PAYMENT", paymentId, actorUserId
        ));
        lineRepository.save(new JournalLine(tenant, je, cash.get(), amount, BigDecimal.ZERO, "Cash received - " + invoice.getInvoiceNumber()));
        lineRepository.save(new JournalLine(tenant, je, ar.get(), BigDecimal.ZERO, amount, "AR settled - " + invoice.getInvoiceNumber()));
    }

    private Map<UUID, AccountAccumulator> aggregatePostedLines(UUID tenantId) {
        List<JournalLine> postedLines = lineRepository.findAllPostedByTenantIdWithAccount(tenantId);
        Map<UUID, AccountAccumulator> map = new LinkedHashMap<>();
        for (JournalLine line : postedLines) {
            GlAccount account = line.getAccount();
            AccountAccumulator acc = map.computeIfAbsent(account.getId(), id -> new AccountAccumulator(account));
            acc.debit = acc.debit.add(line.getDebit());
            acc.credit = acc.credit.add(line.getCredit());
        }
        return map;
    }

    private Tenant requireTenant(UUID tenantId) {
        return tenantRepository.findById(tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Tenant not found"));
    }

    private static String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    private record JournalLineSpec(GlAccount account, BigDecimal debit, BigDecimal credit, String memo) {}

    private static final class AccountAccumulator {
        final GlAccount account;
        BigDecimal debit = BigDecimal.ZERO;
        BigDecimal credit = BigDecimal.ZERO;

        AccountAccumulator(GlAccount account) {
            this.account = account;
        }
    }
}
