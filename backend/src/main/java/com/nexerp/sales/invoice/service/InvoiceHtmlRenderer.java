package com.nexerp.sales.invoice.service;

import com.nexerp.sales.invoice.entity.Invoice;
import com.nexerp.sales.order.entity.SalesOrderItem;

import java.util.List;

public final class InvoiceHtmlRenderer {

    private InvoiceHtmlRenderer() {
    }

    public static String render(Invoice invoice, List<SalesOrderItem> items) {
        String currency = invoice.getTenant().getCurrency() != null
            ? invoice.getTenant().getCurrency()
            : "USD";

        StringBuilder rows = new StringBuilder();
        for (SalesOrderItem item : items) {
            rows.append("<tr><td>").append(escape(item.getProduct().getSku()))
                .append("</td><td>").append(escape(item.getProduct().getName()))
                .append("</td><td style='text-align:right'>").append(item.getQuantity())
                .append("</td><td style='text-align:right'>").append(currency).append(" ").append(item.getUnitPrice())
                .append("</td><td style='text-align:right'>").append(currency).append(" ").append(item.getLineTotal())
                .append("</td></tr>");
        }

        return """
            <!doctype html><html><head><meta charset='utf-8'><title>Invoice %s</title>
            <style>body{font-family:system-ui,sans-serif;max-width:800px;margin:40px auto;color:#0f172a}
            table{width:100%%;border-collapse:collapse;margin-top:24px}th,td{padding:10px;border-bottom:1px solid #e2e8f0;text-align:left}
            .totals{margin-top:24px;width:320px;margin-left:auto}.totals div{display:flex;justify-content:space-between;padding:4px 0}
            @media print{.no-print{display:none}}</style></head><body>
            <div style='display:flex;justify-content:space-between;align-items:start'>
              <div><h1 style='margin:0'>%s</h1><p style='color:#64748b'>Invoice %s</p></div>
              <button class='no-print' onclick='window.print()' style='padding:8px 14px;background:#0F4C3A;color:#fff;border:0;border-radius:6px;cursor:pointer'>Print / Save PDF</button>
            </div>
            <p><strong>Bill To:</strong> %s<br><strong>Order:</strong> %s<br><strong>Status:</strong> %s<br><strong>Due Date:</strong> %s</p>
            <table><thead><tr><th>SKU</th><th>Item</th><th style='text-align:right'>Qty</th><th style='text-align:right'>Unit Price</th><th style='text-align:right'>Total</th></tr></thead>
            <tbody>%s</tbody></table>
            <div class='totals'>
              <div><span>Subtotal</span><span>%s %s</span></div>
              <div><span>Discount</span><span>- %s %s</span></div>
              <div><span>Tax (%s%%)</span><span>%s %s</span></div>
              <div style='font-weight:700;border-top:2px solid #0f172a;padding-top:8px'><span>Total</span><span>%s %s</span></div>
              <div><span>Amount Paid</span><span>%s %s</span></div>
              <div style='font-weight:700'><span>Balance Due</span><span>%s %s</span></div>
            </div></body></html>
            """.formatted(
                escape(invoice.getInvoiceNumber()),
                escape(invoice.getTenant().getName()),
                escape(invoice.getInvoiceNumber()),
                escape(invoice.getCustomer().getName()),
                escape(invoice.getSalesOrder().getOrderNumber()),
                invoice.getStatus(),
                invoice.getDueDate(),
                rows,
                currency, invoice.getSubtotalAmount(),
                currency, invoice.getDiscountAmount(),
                invoice.getTaxRate(), currency, invoice.getTaxAmount(),
                currency, invoice.getTotalAmount(),
                currency, invoice.getAmountPaid(),
                currency, invoice.getBalanceDue()
            );
    }

    private static String escape(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;");
    }
}
