import { useCallback, useEffect, useState } from 'react';
import {
  BookOpen,
  CheckCircle2,
  FileMinus,
  Landmark,
  Plus,
  Scale,
  Sparkles,
  Trash2,
} from 'lucide-react';
import { apiRequest } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { Modal } from '../components/Modal';
import { formatMoney } from '../utils/currency';

type AccountType = 'ASSET' | 'LIABILITY' | 'EQUITY' | 'REVENUE' | 'EXPENSE';

interface GlAccount {
  id: string;
  code: string;
  name: string;
  accountType: AccountType;
  system: boolean;
  status: 'ACTIVE' | 'INACTIVE';
  createdAt: string;
}

interface JournalLine {
  id: string;
  accountId: string;
  accountCode: string;
  accountName: string;
  accountType: AccountType;
  debit: number;
  credit: number;
  memo: string | null;
}

interface JournalEntry {
  id: string;
  entryNumber: string;
  entryDate: string;
  description: string;
  referenceType: string | null;
  referenceId: string | null;
  status: 'DRAFT' | 'POSTED' | 'REVERSED';
  postedAt: string;
  totalDebit: number;
  totalCredit: number;
  lines: JournalLine[];
}

interface TrialBalanceLine {
  accountId: string;
  accountCode: string;
  accountName: string;
  accountType: AccountType;
  debit: number;
  credit: number;
}

interface TrialBalanceResponse {
  lines: TrialBalanceLine[];
  totalDebits: number;
  totalCredits: number;
  balanced: boolean;
}

interface ProfitAndLossResponse {
  totalRevenue: number;
  totalExpense: number;
  netIncome: number;
  revenueAccounts: TrialBalanceLine[];
  expenseAccounts: TrialBalanceLine[];
}

interface CreditNote {
  id: string;
  creditNoteNumber: string;
  invoiceId: string;
  invoiceNumber: string;
  customerId: string;
  customerName: string;
  amount: number;
  reason: string;
  status: 'ISSUED' | 'VOID';
  createdAt: string;
}

interface InvoiceOption {
  id: string;
  invoiceNumber: string;
  customerName: string;
  totalAmount: number;
  status: string;
}

interface DraftLine {
  accountId: string;
  debit: string;
  credit: string;
  memo: string;
}

type TabKey = 'coa' | 'journals' | 'reports' | 'credits';

const TYPE_BADGE: Record<AccountType, string> = {
  ASSET: 'bg-[#E6F2EE] text-[#0F4C3A]',
  LIABILITY: 'bg-[#FEF3E6] text-[#9A4A06]',
  EQUITY: 'bg-[#ECEEF8] text-[#2F3E7A]',
  REVENUE: 'bg-[#E3F5EB] text-[#11643A]',
  EXPENSE: 'bg-[#FCECEB] text-[#9F2B23]',
};

export function AccountingPage() {
  const { user, hasPermission } = useAuth();
  const { notify } = useToast();
  const currency = user?.currency || 'USD';
  const canCreate = hasPermission('accounting.create');
  const canPost = hasPermission('accounting.post');

  const [tab, setTab] = useState<TabKey>('coa');
  const [loading, setLoading] = useState(true);
  const [accounts, setAccounts] = useState<GlAccount[]>([]);
  const [journals, setJournals] = useState<JournalEntry[]>([]);
  const [trialBalance, setTrialBalance] = useState<TrialBalanceResponse | null>(null);
  const [pnl, setPnl] = useState<ProfitAndLossResponse | null>(null);
  const [creditNotes, setCreditNotes] = useState<CreditNote[]>([]);
  const [invoices, setInvoices] = useState<InvoiceOption[]>([]);

  // Account modal
  const [accountModalOpen, setAccountModalOpen] = useState(false);
  const [acctCode, setAcctCode] = useState('');
  const [acctName, setAcctName] = useState('');
  const [acctType, setAcctType] = useState<AccountType>('ASSET');
  const [savingAccount, setSavingAccount] = useState(false);

  // Journal modal
  const [journalModalOpen, setJournalModalOpen] = useState(false);
  const [entryDate, setEntryDate] = useState(() => new Date().toISOString().slice(0, 10));
  const [entryDesc, setEntryDesc] = useState('');
  const [draftLines, setDraftLines] = useState<DraftLine[]>([
    { accountId: '', debit: '', credit: '', memo: '' },
    { accountId: '', debit: '', credit: '', memo: '' },
  ]);
  const [postingJournal, setPostingJournal] = useState(false);

  // Credit note modal
  const [creditModalOpen, setCreditModalOpen] = useState(false);
  const [cnInvoiceId, setCnInvoiceId] = useState('');
  const [cnAmount, setCnAmount] = useState('');
  const [cnReason, setCnReason] = useState('');
  const [issuingCredit, setIssuingCredit] = useState(false);

  const loadAll = useCallback(async () => {
    setLoading(true);
    try {
      const [acctRes, jrRes, tbRes, pnlRes, cnRes] = await Promise.all([
        apiRequest<GlAccount[]>('/api/v1/accounting/accounts'),
        apiRequest<JournalEntry[]>('/api/v1/accounting/journals'),
        apiRequest<TrialBalanceResponse>('/api/v1/accounting/reports/trial-balance'),
        apiRequest<ProfitAndLossResponse>('/api/v1/accounting/reports/profit-and-loss'),
        apiRequest<CreditNote[]>('/api/v1/accounting/credit-notes'),
      ]);
      setAccounts(acctRes);
      setJournals(jrRes);
      setTrialBalance(tbRes);
      setPnl(pnlRes);
      setCreditNotes(cnRes);
      try {
        const invRes = await apiRequest<InvoiceOption[]>('/api/v1/invoices');
        setInvoices(invRes.filter((i) => i.status !== 'VOID'));
      } catch {
        setInvoices([]);
      }
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Failed to load accounting data', 'error');
    } finally {
      setLoading(false);
    }
  }, [notify]);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  const handleSeedDefaults = async () => {
    try {
      const updated = await apiRequest<GlAccount[]>('/api/v1/accounting/accounts/seed-defaults', {
        method: 'POST',
      });
      setAccounts(updated);
      notify('Standard Chart of Accounts loaded.', 'success');
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Could not seed accounts', 'error');
    }
  };

  const handleCreateAccount = async (e: React.FormEvent) => {
    e.preventDefault();
    setSavingAccount(true);
    try {
      await apiRequest('/api/v1/accounting/accounts', {
        method: 'POST',
        body: JSON.stringify({
          code: acctCode.trim(),
          name: acctName.trim(),
          accountType: acctType,
        }),
      });
      notify('GL Account created.', 'success');
      setAccountModalOpen(false);
      setAcctCode('');
      setAcctName('');
      await loadAll();
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Failed to create account', 'error');
    } finally {
      setSavingAccount(false);
    }
  };

  const totalDraftDebit = draftLines.reduce((sum, l) => sum + (Number(l.debit) || 0), 0);
  const totalDraftCredit = draftLines.reduce((sum, l) => sum + (Number(l.credit) || 0), 0);
  const draftBalanced = totalDraftDebit > 0 && Math.abs(totalDraftDebit - totalDraftCredit) < 0.005;

  const updateLine = (idx: number, patch: Partial<DraftLine>) => {
    setDraftLines((prev) => prev.map((line, i) => (i === idx ? { ...line, ...patch } : line)));
  };

  const handlePostJournal = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!draftBalanced) {
      notify('Debits and credits must match and be greater than zero.', 'error');
      return;
    }
    setPostingJournal(true);
    try {
      await apiRequest('/api/v1/accounting/journals', {
        method: 'POST',
        body: JSON.stringify({
          entryDate,
          description: entryDesc.trim(),
          referenceType: 'MANUAL',
          lines: draftLines.map((l) => ({
            accountId: l.accountId,
            debit: Number(l.debit) || 0,
            credit: Number(l.credit) || 0,
            memo: l.memo.trim() || null,
          })),
        }),
      });
      notify('Journal entry posted.', 'success');
      setJournalModalOpen(false);
      setEntryDesc('');
      setDraftLines([
        { accountId: '', debit: '', credit: '', memo: '' },
        { accountId: '', debit: '', credit: '', memo: '' },
      ]);
      await loadAll();
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Failed to post journal entry', 'error');
    } finally {
      setPostingJournal(false);
    }
  };

  const handleIssueCreditNote = async (e: React.FormEvent) => {
    e.preventDefault();
    setIssuingCredit(true);
    try {
      await apiRequest('/api/v1/accounting/credit-notes', {
        method: 'POST',
        body: JSON.stringify({
          invoiceId: cnInvoiceId,
          amount: Number(cnAmount),
          reason: cnReason.trim(),
        }),
      });
      notify('Credit note issued and reversal journal posted.', 'success');
      setCreditModalOpen(false);
      setCnInvoiceId('');
      setCnAmount('');
      setCnReason('');
      await loadAll();
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Failed to issue credit note', 'error');
    } finally {
      setIssuingCredit(false);
    }
  };

  const tabs: { key: TabKey; label: string; icon: typeof Landmark; count?: number }[] = [
    { key: 'coa', label: 'Chart of Accounts', icon: Landmark, count: accounts.length },
    { key: 'journals', label: 'Journal Entries', icon: BookOpen, count: journals.length },
    { key: 'reports', label: 'Trial Balance & P&L', icon: Scale },
    { key: 'credits', label: 'Credit Notes', icon: FileMinus, count: creditNotes.length },
  ];

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <p className="font-mono text-[11px] uppercase tracking-[0.12em] text-[#0F4C3A]">
            Finance &amp; General Ledger
          </p>
          <h1 className="mt-1 font-display text-2xl font-semibold tracking-[-0.02em] text-[#111315]">
            Accounting
          </h1>
          <p className="mt-1 text-sm text-[#6B7076]">
            Double-entry general ledger, balanced journal posting, live financial statements, and customer credit notes.
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          {canCreate && (
            <>
              <button
                type="button"
                onClick={handleSeedDefaults}
                className="inline-flex items-center gap-1.5 rounded-lg border border-[#D4D0C7] bg-white px-3.5 py-2 text-xs font-medium text-[#111315] transition-colors hover:bg-[#F3F1EC]"
              >
                <Sparkles className="h-3.5 w-3.5 text-[#0F4C3A]" />
                Load Standard CoA
              </button>
              <button
                type="button"
                onClick={() => setAccountModalOpen(true)}
                className="inline-flex items-center gap-1.5 rounded-lg border border-[#D4D0C7] bg-white px-3.5 py-2 text-xs font-medium text-[#111315] transition-colors hover:bg-[#F3F1EC]"
              >
                <Plus className="h-3.5 w-3.5" />
                New Account
              </button>
            </>
          )}
          {canPost && (
            <button
              type="button"
              onClick={() => setJournalModalOpen(true)}
              className="inline-flex items-center gap-1.5 rounded-lg bg-[#0F4C3A] px-4 py-2 text-xs font-medium text-white transition-colors hover:bg-[#0B3B2D]"
            >
              <Plus className="h-3.5 w-3.5" />
              New Journal Entry
            </button>
          )}
        </div>
      </div>

      {/* KPI Strip */}
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <div className="rounded-xl border border-[#E5E2DC] bg-white p-5">
          <p className="font-mono text-[10.5px] uppercase tracking-[0.1em] text-[#6B7076]">Total Revenue</p>
          <p className="mt-2 font-mono text-2xl font-semibold text-[#111315]">
            {formatMoney(pnl?.totalRevenue ?? 0, currency)}
          </p>
        </div>
        <div className="rounded-xl border border-[#E5E2DC] bg-white p-5">
          <p className="font-mono text-[10.5px] uppercase tracking-[0.1em] text-[#6B7076]">Total Expenses</p>
          <p className="mt-2 font-mono text-2xl font-semibold text-[#111315]">
            {formatMoney(pnl?.totalExpense ?? 0, currency)}
          </p>
        </div>
        <div className="rounded-xl border border-[#E5E2DC] bg-white p-5">
          <p className="font-mono text-[10.5px] uppercase tracking-[0.1em] text-[#6B7076]">Net Income</p>
          <p
            className={`mt-2 font-mono text-2xl font-semibold ${
              (pnl?.netIncome ?? 0) >= 0 ? 'text-[#0F4C3A]' : 'text-[#9F2B23]'
            }`}
          >
            {formatMoney(pnl?.netIncome ?? 0, currency)}
          </p>
        </div>
      </div>

      {/* Tabs */}
      <div className="flex flex-wrap gap-1 border-b border-[#E5E2DC]">
        {tabs.map(({ key, label, icon: Icon, count }) => (
          <button
            key={key}
            type="button"
            onClick={() => setTab(key)}
            className={`inline-flex items-center gap-2 border-b-2 px-4 py-2.5 text-sm font-medium transition-colors ${
              tab === key
                ? 'border-[#0F4C3A] text-[#0F4C3A]'
                : 'border-transparent text-[#6B7076] hover:text-[#111315]'
            }`}
          >
            <Icon className="h-4 w-4" />
            {label}
            {typeof count === 'number' && (
              <span className="rounded-full bg-[#EFECE6] px-2 py-0.5 font-mono text-[11px] text-[#4B5056]">
                {count}
              </span>
            )}
          </button>
        ))}
      </div>

      {loading ? (
        <div className="rounded-xl border border-[#E5E2DC] bg-white p-12 text-center text-sm text-[#6B7076]">
          Loading ledger...
        </div>
      ) : tab === 'coa' ? (
        <div className="overflow-hidden rounded-xl border border-[#E5E2DC] bg-white">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-[#E5E2DC] bg-[#FAF9F6] font-mono text-[11px] uppercase tracking-[0.08em] text-[#6B7076]">
              <tr>
                <th className="px-4 py-3">Code</th>
                <th className="px-4 py-3">Account Name</th>
                <th className="px-4 py-3">Type</th>
                <th className="px-4 py-3">Origin</th>
                <th className="px-4 py-3">Status</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#EFECE6]">
              {accounts.length === 0 ? (
                <tr>
                  <td colSpan={5} className="px-4 py-10 text-center text-[#6B7076]">
                    No accounts yet. Click <strong>Load Standard CoA</strong> to provision the 10-account template.
                  </td>
                </tr>
              ) : (
                accounts.map((acct) => (
                  <tr key={acct.id} className="hover:bg-[#FAF9F6]">
                    <td className="px-4 py-3 font-mono font-medium text-[#111315]">{acct.code}</td>
                    <td className="px-4 py-3 font-medium text-[#111315]">{acct.name}</td>
                    <td className="px-4 py-3">
                      <span className={`rounded px-2 py-0.5 font-mono text-[11px] font-medium ${TYPE_BADGE[acct.accountType]}`}>
                        {acct.accountType}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-xs text-[#6B7076]">{acct.system ? 'Standard' : 'Custom'}</td>
                    <td className="px-4 py-3 text-xs text-[#0F4C3A]">{acct.status}</td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      ) : tab === 'journals' ? (
        <div className="space-y-4">
          {journals.length === 0 ? (
            <div className="rounded-xl border border-[#E5E2DC] bg-white p-10 text-center text-sm text-[#6B7076]">
              No posted journal entries yet.
            </div>
          ) : (
            journals.map((je) => (
              <div key={je.id} className="overflow-hidden rounded-xl border border-[#E5E2DC] bg-white">
                <div className="flex flex-wrap items-center justify-between gap-2 border-b border-[#EFECE6] bg-[#FAF9F6] px-5 py-3">
                  <div className="flex items-center gap-3">
                    <span className="font-mono text-sm font-semibold text-[#111315]">{je.entryNumber}</span>
                    <span className="text-sm text-[#111315]">{je.description}</span>
                    {je.referenceType && (
                      <span className="rounded bg-[#EFECE6] px-2 py-0.5 font-mono text-[10px] uppercase text-[#4B5056]">
                        {je.referenceType}
                      </span>
                    )}
                  </div>
                  <div className="flex items-center gap-3 font-mono text-xs text-[#6B7076]">
                    <span>{je.entryDate}</span>
                    <span className="rounded bg-[#E6F2EE] px-2 py-0.5 text-[#0F4C3A]">{je.status}</span>
                  </div>
                </div>
                <table className="w-full text-left text-xs">
                  <thead className="border-b border-[#EFECE6] text-[#6B7076]">
                    <tr>
                      <th className="px-5 py-2 font-medium">Account</th>
                      <th className="px-5 py-2 font-medium">Memo</th>
                      <th className="px-5 py-2 text-right font-medium">Debit</th>
                      <th className="px-5 py-2 text-right font-medium">Credit</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-[#F4F2EE]">
                    {je.lines.map((line) => (
                      <tr key={line.id}>
                        <td className="px-5 py-2 font-medium text-[#111315]">
                          <span className="mr-2 font-mono text-[#6B7076]">{line.accountCode}</span>
                          {line.accountName}
                        </td>
                        <td className="px-5 py-2 text-[#6B7076]">{line.memo || '—'}</td>
                        <td className="px-5 py-2 text-right font-mono text-[#111315]">
                          {line.debit > 0 ? formatMoney(line.debit, currency) : '—'}
                        </td>
                        <td className="px-5 py-2 text-right font-mono text-[#111315]">
                          {line.credit > 0 ? formatMoney(line.credit, currency) : '—'}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            ))
          )}
        </div>
      ) : tab === 'reports' ? (
        <div className="space-y-6">
          <div className="flex items-center justify-between rounded-xl border border-[#E5E2DC] bg-white px-5 py-3.5">
            <div>
              <h2 className="text-sm font-semibold text-[#111315]">Trial Balance Integrity Check</h2>
              <p className="text-xs text-[#6B7076]">Aggregate of all posted double-entry journal lines.</p>
            </div>
            <span
              className={`inline-flex items-center gap-1.5 rounded-full px-3 py-1 font-mono text-xs font-medium ${
                trialBalance?.balanced
                  ? 'bg-[#E6F2EE] text-[#0F4C3A]'
                  : 'bg-[#FCECEB] text-[#9F2B23]'
              }`}
            >
              <CheckCircle2 className="h-3.5 w-3.5" />
              {trialBalance?.balanced ? 'BALANCED' : 'OUT OF BALANCE'}
            </span>
          </div>

          <div className="overflow-hidden rounded-xl border border-[#E5E2DC] bg-white">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-[#E5E2DC] bg-[#FAF9F6] font-mono text-[11px] uppercase tracking-[0.08em] text-[#6B7076]">
                <tr>
                  <th className="px-4 py-3">Code</th>
                  <th className="px-4 py-3">Account</th>
                  <th className="px-4 py-3">Type</th>
                  <th className="px-4 py-3 text-right">Total Debit</th>
                  <th className="px-4 py-3 text-right">Total Credit</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#EFECE6]">
                {!trialBalance || trialBalance.lines.length === 0 ? (
                  <tr>
                    <td colSpan={5} className="px-4 py-8 text-center text-[#6B7076]">
                      No posted ledger activity yet.
                    </td>
                  </tr>
                ) : (
                  trialBalance.lines.map((line) => (
                    <tr key={line.accountId}>
                      <td className="px-4 py-2.5 font-mono text-[#111315]">{line.accountCode}</td>
                      <td className="px-4 py-2.5 font-medium text-[#111315]">{line.accountName}</td>
                      <td className="px-4 py-2.5">
                        <span className={`rounded px-2 py-0.5 font-mono text-[10px] ${TYPE_BADGE[line.accountType]}`}>
                          {line.accountType}
                        </span>
                      </td>
                      <td className="px-4 py-2.5 text-right font-mono text-[#111315]">
                        {formatMoney(line.debit, currency)}
                      </td>
                      <td className="px-4 py-2.5 text-right font-mono text-[#111315]">
                        {formatMoney(line.credit, currency)}
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
              {trialBalance && trialBalance.lines.length > 0 && (
                <tfoot className="border-t-2 border-[#D4D0C7] bg-[#FAF9F6] font-mono text-sm font-semibold text-[#111315]">
                  <tr>
                    <td colSpan={3} className="px-4 py-3">Totals</td>
                    <td className="px-4 py-3 text-right">{formatMoney(trialBalance.totalDebits, currency)}</td>
                    <td className="px-4 py-3 text-right">{formatMoney(trialBalance.totalCredits, currency)}</td>
                  </tr>
                </tfoot>
              )}
            </table>
          </div>
        </div>
      ) : (
        <div className="space-y-4">
          {canPost && (
            <div className="flex justify-end">
              <button
                type="button"
                onClick={() => setCreditModalOpen(true)}
                className="inline-flex items-center gap-1.5 rounded-lg bg-[#0F4C3A] px-4 py-2 text-xs font-medium text-white hover:bg-[#0B3B2D]"
              >
                <Plus className="h-3.5 w-3.5" />
                Issue Credit Note
              </button>
            </div>
          )}
          <div className="overflow-hidden rounded-xl border border-[#E5E2DC] bg-white">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-[#E5E2DC] bg-[#FAF9F6] font-mono text-[11px] uppercase tracking-[0.08em] text-[#6B7076]">
                <tr>
                  <th className="px-4 py-3">Credit Note</th>
                  <th className="px-4 py-3">Invoice</th>
                  <th className="px-4 py-3">Customer</th>
                  <th className="px-4 py-3">Reason</th>
                  <th className="px-4 py-3 text-right">Amount</th>
                  <th className="px-4 py-3">Status</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#EFECE6]">
                {creditNotes.length === 0 ? (
                  <tr>
                    <td colSpan={6} className="px-4 py-10 text-center text-[#6B7076]">
                      No credit notes issued yet.
                    </td>
                  </tr>
                ) : (
                  creditNotes.map((cn) => (
                    <tr key={cn.id} className="hover:bg-[#FAF9F6]">
                      <td className="px-4 py-3 font-mono font-medium text-[#111315]">{cn.creditNoteNumber}</td>
                      <td className="px-4 py-3 font-mono text-xs text-[#6B7076]">{cn.invoiceNumber}</td>
                      <td className="px-4 py-3 text-[#111315]">{cn.customerName}</td>
                      <td className="px-4 py-3 text-[#6B7076]">{cn.reason}</td>
                      <td className="px-4 py-3 text-right font-mono font-medium text-[#9F2B23]">
                        -{formatMoney(cn.amount, currency)}
                      </td>
                      <td className="px-4 py-3">
                        <span className="rounded bg-[#E6F2EE] px-2 py-0.5 font-mono text-[11px] text-[#0F4C3A]">
                          {cn.status}
                        </span>
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* New GL Account Modal */}
      <Modal
        open={accountModalOpen}
        onClose={() => setAccountModalOpen(false)}
        title="New GL Account"
        subtitle="Add a custom account to your Chart of Accounts."
      >
        <form onSubmit={handleCreateAccount} className="space-y-4">
          <div>
            <label className="mb-1 block text-xs font-medium text-[#4B5056]">Account Code</label>
            <input
              required
              value={acctCode}
              onChange={(e) => setAcctCode(e.target.value)}
              placeholder="e.g. 5200"
              className="w-full rounded-lg border border-[#D4D0C7] px-3 py-2 text-sm focus:border-[#0F4C3A] focus:outline-none"
            />
          </div>
          <div>
            <label className="mb-1 block text-xs font-medium text-[#4B5056]">Account Name</label>
            <input
              required
              value={acctName}
              onChange={(e) => setAcctName(e.target.value)}
              placeholder="e.g. Warehouse Rent"
              className="w-full rounded-lg border border-[#D4D0C7] px-3 py-2 text-sm focus:border-[#0F4C3A] focus:outline-none"
            />
          </div>
          <div>
            <label className="mb-1 block text-xs font-medium text-[#4B5056]">Account Type</label>
            <select
              value={acctType}
              onChange={(e) => setAcctType(e.target.value as AccountType)}
              className="w-full rounded-lg border border-[#D4D0C7] px-3 py-2 text-sm focus:border-[#0F4C3A] focus:outline-none"
            >
              <option value="ASSET">Asset</option>
              <option value="LIABILITY">Liability</option>
              <option value="EQUITY">Equity</option>
              <option value="REVENUE">Revenue</option>
              <option value="EXPENSE">Expense</option>
            </select>
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button
              type="button"
              onClick={() => setAccountModalOpen(false)}
              className="rounded-lg border border-[#D4D0C7] px-4 py-2 text-xs font-medium text-[#111315]"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={savingAccount}
              className="rounded-lg bg-[#0F4C3A] px-4 py-2 text-xs font-medium text-white hover:bg-[#0B3B2D] disabled:opacity-60"
            >
              {savingAccount ? 'Saving...' : 'Create Account'}
            </button>
          </div>
        </form>
      </Modal>

      {/* New Journal Entry Modal */}
      <Modal
        open={journalModalOpen}
        onClose={() => setJournalModalOpen(false)}
        title="Post Journal Entry"
        subtitle="Total debits must equal total credits before posting."
        maxWidth="xl"
      >
        <form onSubmit={handlePostJournal} className="space-y-4">
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
            <div>
              <label className="mb-1 block text-xs font-medium text-[#4B5056]">Entry Date</label>
              <input
                type="date"
                required
                value={entryDate}
                onChange={(e) => setEntryDate(e.target.value)}
                className="w-full rounded-lg border border-[#D4D0C7] px-3 py-2 text-sm focus:border-[#0F4C3A] focus:outline-none"
              />
            </div>
            <div className="sm:col-span-2">
              <label className="mb-1 block text-xs font-medium text-[#4B5056]">Description</label>
              <input
                required
                value={entryDesc}
                onChange={(e) => setEntryDesc(e.target.value)}
                placeholder="e.g. Monthly office rent payment"
                className="w-full rounded-lg border border-[#D4D0C7] px-3 py-2 text-sm focus:border-[#0F4C3A] focus:outline-none"
              />
            </div>
          </div>

          <div className="space-y-2">
            {draftLines.map((line, idx) => (
              <div key={idx} className="grid grid-cols-12 items-center gap-2">
                <select
                  required
                  value={line.accountId}
                  onChange={(e) => updateLine(idx, { accountId: e.target.value })}
                  className="col-span-5 rounded-lg border border-[#D4D0C7] px-2.5 py-2 text-xs focus:border-[#0F4C3A] focus:outline-none"
                >
                  <option value="">Select account...</option>
                  {accounts.map((a) => (
                    <option key={a.id} value={a.id}>
                      {a.code} — {a.name}
                    </option>
                  ))}
                </select>
                <input
                  type="number"
                  min="0"
                  step="0.01"
                  placeholder="Debit"
                  value={line.debit}
                  onChange={(e) => updateLine(idx, { debit: e.target.value, credit: e.target.value ? '' : line.credit })}
                  className="col-span-2 rounded-lg border border-[#D4D0C7] px-2.5 py-2 text-right font-mono text-xs focus:border-[#0F4C3A] focus:outline-none"
                />
                <input
                  type="number"
                  min="0"
                  step="0.01"
                  placeholder="Credit"
                  value={line.credit}
                  onChange={(e) => updateLine(idx, { credit: e.target.value, debit: e.target.value ? '' : line.debit })}
                  className="col-span-2 rounded-lg border border-[#D4D0C7] px-2.5 py-2 text-right font-mono text-xs focus:border-[#0F4C3A] focus:outline-none"
                />
                <input
                  placeholder="Memo"
                  value={line.memo}
                  onChange={(e) => updateLine(idx, { memo: e.target.value })}
                  className="col-span-2 rounded-lg border border-[#D4D0C7] px-2.5 py-2 text-xs focus:border-[#0F4C3A] focus:outline-none"
                />
                <button
                  type="button"
                  disabled={draftLines.length <= 2}
                  onClick={() => setDraftLines((prev) => prev.filter((_, i) => i !== idx))}
                  className="col-span-1 flex justify-center text-[#6B7076] hover:text-[#9F2B23] disabled:opacity-30"
                  aria-label="Remove line"
                >
                  <Trash2 className="h-4 w-4" />
                </button>
              </div>
            ))}
          </div>

          <div className="flex flex-wrap items-center justify-between gap-2 rounded-lg bg-[#FAF9F6] px-4 py-2.5 text-xs">
            <button
              type="button"
              onClick={() =>
                setDraftLines((prev) => [...prev, { accountId: '', debit: '', credit: '', memo: '' }])
              }
              className="font-medium text-[#0F4C3A] hover:underline"
            >
              + Add line
            </button>
            <div className="flex items-center gap-4 font-mono">
              <span>DR: {formatMoney(totalDraftDebit, currency)}</span>
              <span>CR: {formatMoney(totalDraftCredit, currency)}</span>
              <span className={draftBalanced ? 'text-[#0F4C3A]' : 'text-[#9F2B23]'}>
                {draftBalanced ? 'BALANCED' : 'UNBALANCED'}
              </span>
            </div>
          </div>

          <div className="flex justify-end gap-2 pt-1">
            <button
              type="button"
              onClick={() => setJournalModalOpen(false)}
              className="rounded-lg border border-[#D4D0C7] px-4 py-2 text-xs font-medium text-[#111315]"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={!draftBalanced || postingJournal}
              className="rounded-lg bg-[#0F4C3A] px-4 py-2 text-xs font-medium text-white hover:bg-[#0B3B2D] disabled:opacity-50"
            >
              {postingJournal ? 'Posting...' : 'Post Entry'}
            </button>
          </div>
        </form>
      </Modal>

      {/* Issue Credit Note Modal */}
      <Modal
        open={creditModalOpen}
        onClose={() => setCreditModalOpen(false)}
        title="Issue Credit Note"
        subtitle="Automatically posts DR 4100 Sales Returns / CR 1200 Accounts Receivable."
      >
        <form onSubmit={handleIssueCreditNote} className="space-y-4">
          <div>
            <label className="mb-1 block text-xs font-medium text-[#4B5056]">Invoice</label>
            <select
              required
              value={cnInvoiceId}
              onChange={(e) => setCnInvoiceId(e.target.value)}
              className="w-full rounded-lg border border-[#D4D0C7] px-3 py-2 text-sm focus:border-[#0F4C3A] focus:outline-none"
            >
              <option value="">Select invoice...</option>
              {invoices.map((inv) => (
                <option key={inv.id} value={inv.id}>
                  {inv.invoiceNumber} — {inv.customerName} ({formatMoney(inv.totalAmount, currency)})
                </option>
              ))}
            </select>
          </div>
          <div>
            <label className="mb-1 block text-xs font-medium text-[#4B5056]">Credit Amount</label>
            <input
              type="number"
              required
              min="0.01"
              step="0.01"
              value={cnAmount}
              onChange={(e) => setCnAmount(e.target.value)}
              placeholder="0.00"
              className="w-full rounded-lg border border-[#D4D0C7] px-3 py-2 font-mono text-sm focus:border-[#0F4C3A] focus:outline-none"
            />
          </div>
          <div>
            <label className="mb-1 block text-xs font-medium text-[#4B5056]">Reason</label>
            <input
              required
              value={cnReason}
              onChange={(e) => setCnReason(e.target.value)}
              placeholder="e.g. Damaged goods returned"
              className="w-full rounded-lg border border-[#D4D0C7] px-3 py-2 text-sm focus:border-[#0F4C3A] focus:outline-none"
            />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button
              type="button"
              onClick={() => setCreditModalOpen(false)}
              className="rounded-lg border border-[#D4D0C7] px-4 py-2 text-xs font-medium text-[#111315]"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={issuingCredit}
              className="rounded-lg bg-[#0F4C3A] px-4 py-2 text-xs font-medium text-white hover:bg-[#0B3B2D] disabled:opacity-60"
            >
              {issuingCredit ? 'Issuing...' : 'Issue Credit Note'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
