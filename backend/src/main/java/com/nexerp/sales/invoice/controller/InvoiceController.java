package com.nexerp.sales.invoice.controller;

import com.nexerp.platform.security.AuthenticatedUser;
import com.nexerp.sales.invoice.dto.GenerateInvoiceRequest;
import com.nexerp.sales.invoice.dto.InvoiceResponse;
import com.nexerp.sales.invoice.dto.RecordPaymentRequest;
import com.nexerp.sales.invoice.service.InvoiceService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/invoices")
public class InvoiceController {

    private final InvoiceService invoiceService;

    public InvoiceController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_invoices.view')")
    public List<InvoiceResponse> list(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return invoiceService.list(currentUser.tenantId());
    }

    @GetMapping("/{invoiceId}")
    @PreAuthorize("hasAuthority('PERM_invoices.view')")
    public InvoiceResponse get(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID invoiceId
    ) {
        return invoiceService.get(currentUser.tenantId(), invoiceId);
    }

    @PostMapping("/from-order/{orderId}")
    @PreAuthorize("hasAuthority('PERM_invoices.create')")
    public ResponseEntity<InvoiceResponse> generateFromOrder(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID orderId,
        @RequestBody(required = false) GenerateInvoiceRequest request,
        HttpServletRequest httpRequest
    ) {
        InvoiceResponse created = invoiceService.generateFromOrder(
            currentUser.tenantId(), currentUser.userId(), orderId, request, httpRequest.getRemoteAddr()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/{invoiceId}/payments")
    @PreAuthorize("hasAuthority('PERM_invoices.create')")
    public InvoiceResponse recordPayment(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID invoiceId,
        @Valid @RequestBody RecordPaymentRequest request,
        HttpServletRequest httpRequest
    ) {
        return invoiceService.recordPayment(
            currentUser.tenantId(), currentUser.userId(), invoiceId, request, httpRequest.getRemoteAddr()
        );
    }

    @PostMapping("/{invoiceId}/void")
    @PreAuthorize("hasAuthority('PERM_invoices.void')")
    public InvoiceResponse voidInvoice(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID invoiceId,
        HttpServletRequest httpRequest
    ) {
        return invoiceService.voidInvoice(
            currentUser.tenantId(), currentUser.userId(), invoiceId, httpRequest.getRemoteAddr()
        );
    }

    @GetMapping(value = "/{invoiceId}/document", produces = "text/html")
    @PreAuthorize("hasAuthority('PERM_invoices.view')")
    public ResponseEntity<String> printableDocument(
        @AuthenticationPrincipal AuthenticatedUser currentUser,
        @PathVariable UUID invoiceId
    ) {
        return ResponseEntity.ok(
            invoiceService.renderPrintableHtml(currentUser.tenantId(), invoiceId)
        );
    }
}
