import { useEffect, useRef, useState, type FormEvent } from 'react';
import { Printer, X } from 'lucide-react';
import { apiFetchText, apiRequest } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { formatMoney } from '../utils/currency';
import type { Invoice } from '../types';

const inputCls =
  'mt-1.5 w-full rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 text-[13px] text-[#111315] placeholder:text-[#8E9399] focus:border-[#0F4C3A] focus:bg-white focus:outline-none focus:ring-2 focus:ring-[#0F4C3A]/15';

function statusBadge(status: string) {
  if (status === 'PAID') return 'border-[#C5DDD4] bg-[#ECF3F0] text-[#0F4C3A]';
  if (status === 'VOID') return 'border-[#E6C5C5] bg-[#F9ECEC] text-[#8C2323]';
  return 'border-[#E7D4B0] bg-[#FAF3E6] text-[#8A4B08]';
}

export function InvoicesPage() {
  const { hasPermission } = useAuth();
  const { notify } = useToast();
  const [invoices, setInvoices] = useState<Invoice[]>([]);
  const [activeInvoice, setActiveInvoice] = useState<Invoice | null>(null);
  const [amount, setAmount] = useState('');
  const [method, setMethod] = useState('BANK_TRANSFER');
  const [reference, setReference] = useState('');
  const [error, setError] = useState('');
  const [printHtml, setPrintHtml] = useState<string | null>(null);
  const iframeRef = useRef<HTMLIFrameElement>(null);

  const load = async () => {
    try {
      setInvoices(await apiRequest<Invoice[]>('/api/v1/invoices'));
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load invoices');
    }
  };

  useEffect(() => { load(); }, []);

  useEffect(() => {
    if (!activeInvoice) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setActiveInvoice(null);
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [activeInvoice]);

  const openPayment = (inv: Invoice) => {
    setActiveInvoice(inv);
    setAmount(String(inv.balanceDue));
    setMethod('BANK_TRANSFER');
    setReference('');
  };

  const submitPayment = async (e: FormEvent) => {
    e.preventDefault();
    if (!activeInvoice) return;
    setError('');
    try {
      await apiRequest(`/api/v1/invoices/${activeInvoice.id}/payments`, {
        method: 'POST',
        body: JSON.stringify({
          amount: Number(amount),
          paymentMethod: method,
          referenceNumber: reference || null,
        }),
      });
      notify('Payment recorded');
      setActiveInvoice(null);
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Payment failed');
    }
  };

  const voidInvoice = async (id: string) => {
    setError('');
    try {
      await apiRequest(`/api/v1/invoices/${id}/void`, { method: 'POST' });
      notify('Invoice voided');
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Void failed');
    }
  };

  const openPrintable = async (id: string) => {
    try {
      const html = await apiFetchText(`/api/v1/invoices/${id}/document`);
      setPrintHtml(html);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to open invoice document');
    }
  };

  return (
    <div className="space-y-6">
      <div className="border-b border-[#E5E2DC] pb-5">
        <p className="font-mono text-[10.5px] uppercase tracking-[0.14em] text-[#0F4C3A]">
          Receivables Ledger
        </p>
        <h1 className="mt-1.5 text-[1.75rem] font-semibold tracking-[-0.03em] text-[#111315]">
          Invoices &amp; Payments
        </h1>
      </div>

      {error && (
        <div className="rounded-md border border-[#E6C5C5] bg-[#F9ECEC] px-4 py-2.5 text-[13px] text-[#8C2323]">
          {error}
        </div>
      )}

      <div className="overflow-x-auto rounded-lg border border-[#E5E2DC] bg-white">
        {invoices.length === 0 ? (
          <div className="px-6 py-12 text-center">
            <p className="text-[14px] font-medium text-[#111315]">No invoices issued yet.</p>
            <p className="mt-1 text-[13px] text-[#6B7076]">
              Approve a sales order and click Generate Invoice to issue a sequential bill.
            </p>
          </div>
        ) : (
          <table className="w-full min-w-[740px] border-collapse text-left text-[13px]">
            <thead className="border-b border-[#E5E2DC] bg-[#F3F1EC]/70 font-mono text-[10.5px] uppercase tracking-[0.08em] text-[#6B7076]">
              <tr>
                <th className="px-4 py-3 font-medium">Invoice #</th>
                <th className="px-4 py-3 font-medium">Order #</th>
                <th className="px-4 py-3 font-medium">Customer</th>
                <th className="px-4 py-3 text-right font-medium">Total</th>
                <th className="px-4 py-3 text-right font-medium">Paid</th>
                <th className="px-4 py-3 text-right font-medium">Balance Due</th>
                <th className="px-4 py-3 font-medium">Status</th>
                <th className="px-4 py-3 text-right font-medium">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#ECEAE4]">
              {invoices.map((inv) => (
                <tr key={inv.id} className="transition-colors hover:bg-[#FAF9F6]">
                  <td className="px-4 py-3 font-mono text-[11.5px] font-medium text-[#111315]">{inv.invoiceNumber}</td>
                  <td className="px-4 py-3 font-mono text-[11px] text-[#6B7076]">{inv.orderNumber}</td>
                  <td className="px-4 py-3 font-medium text-[#111315]">{inv.customerName}</td>
                  <td className="px-4 py-3 text-right font-mono tabular-nums text-[#111315]">{formatMoney(inv.totalAmount)}</td>
                  <td className="px-4 py-3 text-right font-mono tabular-nums text-[#0F4C3A]">{formatMoney(inv.amountPaid)}</td>
                  <td className="px-4 py-3 text-right font-mono font-semibold tabular-nums text-[#111315]">{formatMoney(inv.balanceDue)}</td>
                  <td className="px-4 py-3">
                    <span className={`rounded border px-2 py-0.5 font-mono text-[10.5px] font-medium ${statusBadge(inv.status)}`}>
                      {inv.status}
                    </span>
                  </td>
                  <td className="px-4 py-3 text-right space-x-3">
                    <button onClick={() => openPrintable(inv.id)} className="text-[12px] font-medium text-[#1E3A5F] hover:underline">
                      PDF / Print
                    </button>
                    {(inv.status === 'ISSUED' || inv.status === 'PARTIALLY_PAID') && hasPermission('invoices.create') && (
                      <button onClick={() => openPayment(inv)} className="text-[12px] font-semibold text-[#0F4C3A] hover:underline">
                        Record Payment
                      </button>
                    )}
                    {inv.status === 'ISSUED' && Number(inv.amountPaid) === 0 && hasPermission('invoices.void') && (
                      <button onClick={() => voidInvoice(inv.id)} className="text-[12px] font-medium text-[#8C2323] hover:underline">
                        Void
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>

      {activeInvoice && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-[1px] transition-opacity duration-150 motion-reduce:transition-none"
          onClick={(e) => { if (e.target === e.currentTarget) setActiveInvoice(null); }}
        >
          <form
            role="dialog"
            aria-modal="true"
            aria-labelledby="record-payment-title"
            onSubmit={submitPayment}
            className="w-full max-w-md space-y-4 rounded-lg border border-[#D4D0C7] bg-white p-6 shadow-xl"
          >
            <div className="flex items-start justify-between border-b border-[#E5E2DC] pb-3">
              <div>
                <p className="font-mono text-[10.5px] uppercase tracking-[0.1em] text-[#0F4C3A]">
                  Settle Receivable
                </p>
                <h2 id="record-payment-title" className="mt-1 text-[1.15rem] font-semibold tracking-[-0.02em] text-[#111315]">
                  Record Payment — <span className="font-mono">{activeInvoice.invoiceNumber}</span>
                </h2>
                <p className="mt-1 text-[13px] text-[#6B7076]">
                  Balance due:{' '}
                  <strong className="font-mono text-[#111315] tabular-nums">
                    {formatMoney(activeInvoice.balanceDue)}
                  </strong>
                </p>
              </div>
              <button
                type="button"
                aria-label="Close modal"
                onClick={() => setActiveInvoice(null)}
                className="rounded p-1 text-[#6B7076] hover:bg-[#F3F1EC] hover:text-[#111315]"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
            <div>
              <label className="block text-[12.5px] font-medium text-[#373B40]">Amount</label>
              <input required type="number" step="0.01" min="0.01" max={activeInvoice.balanceDue} value={amount} onChange={(e) => setAmount(e.target.value)} className={`${inputCls} font-mono tabular-nums`} />
            </div>
            <div>
              <label className="block text-[12.5px] font-medium text-[#373B40]">Payment Method</label>
              <select value={method} onChange={(e) => setMethod(e.target.value)} className={`${inputCls} font-mono`}>
                <option value="BANK_TRANSFER">BANK_TRANSFER</option>
                <option value="UPI">UPI</option>
                <option value="CARD">CARD</option>
                <option value="CASH">CASH</option>
                <option value="CHECK">CHECK</option>
              </select>
            </div>
            <div>
              <label className="block text-[12.5px] font-medium text-[#373B40]">Reference #</label>
              <input value={reference} onChange={(e) => setReference(e.target.value)} placeholder="UTR / Receipt ID" className={`${inputCls} font-mono`} />
            </div>
            <div className="flex justify-end gap-2.5 border-t border-[#E5E2DC] pt-4">
              <button type="button" onClick={() => setActiveInvoice(null)} className="rounded-md border border-[#D4D0C7] bg-white px-4 py-2 text-[13px] font-medium text-[#111315] hover:bg-[#FAF9F6]">
                Cancel
              </button>
              <button type="submit" className="rounded-md bg-[#0F4C3A] px-4 py-2 text-[13px] font-medium text-white hover:bg-[#0B3A2C]">
                Save Payment
              </button>
            </div>
          </form>
        </div>
      )}
      {printHtml && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-[1px]"
          onClick={(e) => { if (e.target === e.currentTarget) setPrintHtml(null); }}
        >
          <div
            role="dialog"
            aria-modal="true"
            aria-label="Invoice Print Preview"
            className="flex h-[85vh] w-full max-w-4xl flex-col overflow-hidden rounded-lg border border-[#D4D0C7] bg-white shadow-xl"
          >
            <div className="flex items-center justify-between border-b border-[#E5E2DC] px-4 py-3">
              <span className="font-mono text-[11px] uppercase tracking-[0.12em] text-[#0F4C3A]">
                Invoice Print Preview (Sandboxed)
              </span>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => iframeRef.current?.contentWindow?.print()}
                  className="inline-flex items-center gap-1.5 rounded-md bg-[#0F4C3A] px-3 py-1.5 text-xs font-medium text-white hover:bg-[#0B3A2C]"
                >
                  <Printer className="h-3.5 w-3.5" /> Print / Save PDF
                </button>
                <button
                  type="button"
                  aria-label="Close preview"
                  onClick={() => setPrintHtml(null)}
                  className="rounded p-1 text-[#6B7076] hover:bg-[#F3F1EC] hover:text-[#111315]"
                >
                  <X className="h-4 w-4" />
                </button>
              </div>
            </div>
            <iframe
              ref={iframeRef}
              title="Invoice Document"
              sandbox="allow-modals"
              srcDoc={printHtml}
              className="h-full w-full flex-1 border-0 bg-white"
            />
          </div>
        </div>
      )}
    </div>
  );
}
