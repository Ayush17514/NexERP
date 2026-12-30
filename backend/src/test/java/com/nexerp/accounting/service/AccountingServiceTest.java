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
import com.nexerp.common.sequence.DocumentSequenceService;
import com.nexerp.platform.audit.service.AuditService;
import com.nexerp.platform.tenant.entity.Tenant;
import com.nexerp.platform.tenant.repository.TenantRepository;
import com.nexerp.sales.customer.entity.Customer;
import com.nexerp.sales.invoice.entity.Invoice;
import com.nexerp.sales.invoice.repository.InvoiceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountingServiceTest {

    @Mock GlAccountRepository accountRepository;
    @Mock JournalEntryRepository entryRepository;
    @Mock JournalLineRepository lineRepository;
    @Mock CreditNoteRepository creditNoteRepository;
    @Mock InvoiceRepository invoiceRepository;
    @Mock TenantRepository tenantRepository;
    @Mock DocumentSequenceService sequenceService;
    @Mock AuditService auditService;

    @InjectMocks AccountingService accountingService;

    private UUID tenantId;
    private UUID userId;
    private Tenant tenant;
    private GlAccount cashAccount;
    private GlAccount arAccount;
    private GlAccount revenueAccount;
    private GlAccount returnsAccount;
    private GlAccount expenseAccount;

    @BeforeEach
    void setUp() throws Exception {
        tenantId = UUID.randomUUID();
        userId = UUID.randomUUID();
        tenant = new Tenant("Acme Corp", "acme-corp");
        setId(tenant, tenantId);

        cashAccount = account("1000", "Cash & Bank", AccountType.ASSET);
        arAccount = account("1200", "Accounts Receivable", AccountType.ASSET);
        revenueAccount = account("4000", "Sales Revenue", AccountType.REVENUE);
        returnsAccount = account("4100", "Sales Returns & Allowances", AccountType.REVENUE);
        expenseAccount = account("5000", "Cost of Goods Sold", AccountType.EXPENSE);
    }

    @Test
    void createAndPostJournalEntry_balancedEntry_succeeds() {
        when(accountRepository.findByTenant_IdAndId(tenantId, cashAccount.getId())).thenReturn(Optional.of(cashAccount));
        when(accountRepository.findByTenant_IdAndId(tenantId, revenueAccount.getId())).thenReturn(Optional.of(revenueAccount));
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(sequenceService.nextNumber(tenantId, "JE")).thenReturn("JE-2026-0001");
        when(entryRepository.save(any(JournalEntry.class))).thenAnswer(inv -> {
            JournalEntry e = inv.getArgument(0);
            try { setId(e, UUID.randomUUID()); } catch (Exception ex) { throw new RuntimeException(ex); }
            return e;
        });
        when(lineRepository.save(any(JournalLine.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateJournalRequest request = new CreateJournalRequest(
            LocalDate.of(2026, 12, 25),
            "Cash sale",
            "MANUAL",
            "REF-1",
            List.of(
                new JournalLineRequest(cashAccount.getId(), new BigDecimal("500.00"), BigDecimal.ZERO, "Cash in"),
                new JournalLineRequest(revenueAccount.getId(), BigDecimal.ZERO, new BigDecimal("500.00"), "Sale")
            )
        );

        JournalResponse response = accountingService.createAndPostJournalEntry(tenantId, userId, request, "127.0.0.1");

        assertEquals("JE-2026-0001", response.entryNumber());
        assertEquals(0, new BigDecimal("500.00").compareTo(response.totalDebit()));
        assertEquals(0, new BigDecimal("500.00").compareTo(response.totalCredit()));
        assertEquals(2, response.lines().size());
        verify(auditService).record(eq(tenant), eq(userId), eq("JOURNAL_ENTRY_POSTED"), eq("JOURNAL_ENTRY"), anyString(), anyString(), eq("127.0.0.1"));
    }

    @Test
    void createAndPostJournalEntry_unbalanced_throwsBadRequest() {
        when(accountRepository.findByTenant_IdAndId(tenantId, cashAccount.getId())).thenReturn(Optional.of(cashAccount));
        when(accountRepository.findByTenant_IdAndId(tenantId, revenueAccount.getId())).thenReturn(Optional.of(revenueAccount));

        CreateJournalRequest request = new CreateJournalRequest(
            LocalDate.of(2026, 12, 25),
            "Bad entry",
            null,
            null,
            List.of(
                new JournalLineRequest(cashAccount.getId(), new BigDecimal("500.00"), BigDecimal.ZERO, null),
                new JournalLineRequest(revenueAccount.getId(), BigDecimal.ZERO, new BigDecimal("450.00"), null)
            )
        );

        BadRequestException ex = assertThrows(
            BadRequestException.class,
            () -> accountingService.createAndPostJournalEntry(tenantId, userId, request, "127.0.0.1")
        );
        assertTrue(ex.getMessage().contains("unbalanced"));
        verifyNoInteractions(entryRepository, sequenceService);
    }

    @Test
    void getTrialBalance_andProfitAndLoss_computeCorrectly() {
        JournalEntry je = new JournalEntry(tenant, "JE-2026-0001", LocalDate.now(), "Ops", null, null, userId);
        List<JournalLine> posted = List.of(
            new JournalLine(tenant, je, cashAccount, new BigDecimal("1000.00"), BigDecimal.ZERO, null),
            new JournalLine(tenant, je, revenueAccount, BigDecimal.ZERO, new BigDecimal("1000.00"), null),
            new JournalLine(tenant, je, expenseAccount, new BigDecimal("350.00"), BigDecimal.ZERO, null),
            new JournalLine(tenant, je, cashAccount, BigDecimal.ZERO, new BigDecimal("350.00"), null)
        );
        when(lineRepository.findAllPostedByTenantIdWithAccount(tenantId)).thenReturn(posted);

        TrialBalanceResponse tb = accountingService.getTrialBalance(tenantId);
        assertTrue(tb.balanced());
        assertEquals(0, new BigDecimal("1350.00").compareTo(tb.totalDebits()));
        assertEquals(0, new BigDecimal("1350.00").compareTo(tb.totalCredits()));

        ProfitAndLossResponse pl = accountingService.getProfitAndLoss(tenantId);
        assertEquals(0, new BigDecimal("1000.00").compareTo(pl.totalRevenue()));
        assertEquals(0, new BigDecimal("350.00").compareTo(pl.totalExpense()));
        assertEquals(0, new BigDecimal("650.00").compareTo(pl.netIncome()));
    }

    @Test
    void issueCreditNote_autoPostsBalancedReversal() throws Exception {
        Customer customer = new Customer(tenant, "CUST-1", "Globex", null, null, null);
        setId(customer, UUID.randomUUID());
        Invoice invoice = new Invoice(tenant, "INV-2026-0001", null, customer, new BigDecimal("1000.00"), LocalDate.now().plusDays(30), userId);
        setId(invoice, UUID.randomUUID());

        when(invoiceRepository.findForUpdateByTenantIdAndId(tenantId, invoice.getId())).thenReturn(Optional.of(invoice));
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(accountRepository.findByTenant_IdAndCodeIgnoreCase(tenantId, "4100")).thenReturn(Optional.of(returnsAccount));
        when(accountRepository.findByTenant_IdAndCodeIgnoreCase(tenantId, "1200")).thenReturn(Optional.of(arAccount));
        when(sequenceService.nextNumber(tenantId, "CN")).thenReturn("CN-2026-0001");
        when(sequenceService.nextNumber(tenantId, "JE")).thenReturn("JE-2026-0002");
        when(creditNoteRepository.save(any(CreditNote.class))).thenAnswer(inv -> {
            CreditNote cn = inv.getArgument(0);
            try { setId(cn, UUID.randomUUID()); } catch (Exception ex) { throw new RuntimeException(ex); }
            return cn;
        });
        when(entryRepository.save(any(JournalEntry.class))).thenAnswer(inv -> {
            JournalEntry e = inv.getArgument(0);
            try { setId(e, UUID.randomUUID()); } catch (Exception ex) { throw new RuntimeException(ex); }
            return e;
        });
        when(lineRepository.save(any(JournalLine.class))).thenAnswer(inv -> inv.getArgument(0));

        CreditNoteResponse response = accountingService.issueCreditNote(
            tenantId,
            userId,
            new CreateCreditNoteRequest(invoice.getId(), new BigDecimal("200.00"), "Damaged unit"),
            "127.0.0.1"
        );

        assertEquals("CN-2026-0001", response.creditNoteNumber());
        assertEquals(0, new BigDecimal("200.00").compareTo(response.amount()));

        ArgumentCaptor<JournalLine> lineCaptor = ArgumentCaptor.forClass(JournalLine.class);
        verify(lineRepository, times(2)).save(lineCaptor.capture());
        List<JournalLine> saved = lineCaptor.getAllValues();
        assertEquals("4100", saved.get(0).getAccount().getCode());
        assertEquals(0, new BigDecimal("200.00").compareTo(saved.get(0).getDebit()));
        assertEquals("1200", saved.get(1).getAccount().getCode());
        assertEquals(0, new BigDecimal("200.00").compareTo(saved.get(1).getCredit()));
    }

    @Test
    void issueCreditNote_exceedingInvoiceTotal_throwsBadRequest() throws Exception {
        Customer customer = new Customer(tenant, "CUST-1", "Globex", null, null, null);
        setId(customer, UUID.randomUUID());
        Invoice invoice = new Invoice(tenant, "INV-2026-0001", null, customer, new BigDecimal("100.00"), LocalDate.now(), userId);
        setId(invoice, UUID.randomUUID());
        when(invoiceRepository.findForUpdateByTenantIdAndId(tenantId, invoice.getId())).thenReturn(Optional.of(invoice));

        assertThrows(
            BadRequestException.class,
            () -> accountingService.issueCreditNote(
                tenantId,
                userId,
                new CreateCreditNoteRequest(invoice.getId(), new BigDecimal("150.00"), "Too much"),
                "127.0.0.1"
            )
        );
    }

    @Test
    void issueCreditNote_cumulativeExceedingInvoiceTotal_throwsBadRequest() throws Exception {
        Customer customer = new Customer(tenant, "CUST-2", "Globex", null, null, null);
        setId(customer, UUID.randomUUID());
        Invoice invoice = new Invoice(tenant, "INV-2026-0002", null, customer, new BigDecimal("100.00"), LocalDate.now(), userId);
        setId(invoice, UUID.randomUUID());
        when(invoiceRepository.findForUpdateByTenantIdAndId(tenantId, invoice.getId())).thenReturn(Optional.of(invoice));
        when(creditNoteRepository.sumAmountByTenantIdAndInvoiceId(tenantId, invoice.getId()))
            .thenReturn(new BigDecimal("60.00"));

        assertThrows(
            BadRequestException.class,
            () -> accountingService.issueCreditNote(
                tenantId,
                userId,
                new CreateCreditNoteRequest(invoice.getId(), new BigDecimal("50.00"), "Over cumulative total"),
                "127.0.0.1"
            )
        );
    }

    private GlAccount account(String code, String name, AccountType type) throws Exception {
        GlAccount a = new GlAccount(tenant, code, name, type, true);
        setId(a, UUID.randomUUID());
        return a;
    }

    private static void setId(Object target, UUID id) throws Exception {
        Field f = target.getClass().getDeclaredField("id");
        f.setAccessible(true);
        f.set(target, id);
    }
}
