package com.nexerp.accounting.controller;

import com.nexerp.accounting.dto.AccountingDtos.*;
import com.nexerp.accounting.service.AccountingService;
import com.nexerp.platform.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/accounting")
public class AccountingController {

    private final AccountingService accountingService;

    public AccountingController(AccountingService accountingService) {
        this.accountingService = accountingService;
    }

    @GetMapping("/accounts")
    @PreAuthorize("hasAuthority('PERM_accounting.view')")
    public List<AccountResponse> listAccounts(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return accountingService.listAccounts(currentUser.tenantId());
    }

    @PostMapping("/accounts")
    @PreAuthorize("hasAuthority('PERM_accounting.create')")
    public ResponseEntity<AccountResponse> createAccount(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @Valid @RequestBody CreateAccountRequest request,
        HttpServletRequest httpRequest
    ) {
        AccountResponse created = accountingService.createAccount(
            currentUser.tenantId(), currentUser.userId(), request, httpRequest.getRemoteAddr()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/accounts/seed-defaults")
    @PreAuthorize("hasAuthority('PERM_accounting.create')")
    public List<AccountResponse> seedDefaultAccounts(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        HttpServletRequest httpRequest
    ) {
        return accountingService.seedDefaultAccounts(
            currentUser.tenantId(), currentUser.userId(), httpRequest.getRemoteAddr()
        );
    }

    @GetMapping("/journals")
    @PreAuthorize("hasAuthority('PERM_accounting.view')")
    public List<JournalResponse> listJournalEntries(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return accountingService.listJournalEntries(currentUser.tenantId());
    }

    @PostMapping("/journals")
    @PreAuthorize("hasAuthority('PERM_accounting.post')")
    public ResponseEntity<JournalResponse> createAndPostJournalEntry(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @Valid @RequestBody CreateJournalRequest request,
        HttpServletRequest httpRequest
    ) {
        JournalResponse created = accountingService.createAndPostJournalEntry(
            currentUser.tenantId(), currentUser.userId(), request, httpRequest.getRemoteAddr()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/reports/trial-balance")
    @PreAuthorize("hasAuthority('PERM_accounting.view')")
    public TrialBalanceResponse getTrialBalance(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return accountingService.getTrialBalance(currentUser.tenantId());
    }

    @GetMapping("/reports/profit-and-loss")
    @PreAuthorize("hasAuthority('PERM_accounting.view')")
    public ProfitAndLossResponse getProfitAndLoss(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return accountingService.getProfitAndLoss(currentUser.tenantId());
    }

    @GetMapping("/credit-notes")
    @PreAuthorize("hasAuthority('PERM_accounting.view')")
    public List<CreditNoteResponse> listCreditNotes(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return accountingService.listCreditNotes(currentUser.tenantId());
    }

    @PostMapping("/credit-notes")
    @PreAuthorize("hasAuthority('PERM_accounting.post')")
    public ResponseEntity<CreditNoteResponse> issueCreditNote(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @Valid @RequestBody CreateCreditNoteRequest request,
        HttpServletRequest httpRequest
    ) {
        CreditNoteResponse created = accountingService.issueCreditNote(
            currentUser.tenantId(), currentUser.userId(), request, httpRequest.getRemoteAddr()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }
}
