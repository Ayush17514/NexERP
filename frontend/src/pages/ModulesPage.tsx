import { useEffect, useState } from 'react';
import { Blocks, Check, CreditCard, Lock, Receipt, X } from 'lucide-react';
import { apiRequest } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { formatFxDisclosure, formatMoney, formatUsdInCurrency, loadLiveExchangeRates } from '../utils/currency';
import { PaymentCancelledError, openRazorpayCheckout } from '../utils/razorpay';
import type { TenantSubscriptionSummary } from '../types';

type BillingCycle = 'MONTHLY' | 'ANNUAL';

interface BillingCapabilities {
  razorpayLive: boolean;
  emailLive: boolean;
}

interface BillingInvoiceItem {
  id: string;
  invoiceNumber: string;
  description: string;
  billingCycle: BillingCycle;
  provider: string;
  currency: string;
  amount: number;
  status: string;
  issuedAt: string;
  paidAt: string | null;
  dueDate: string | null;
  periodStart: string | null;
  periodEnd: string | null;
}

interface SubscriptionDetails {
  status: 'TRIALING' | 'ACTIVE' | 'PAST_DUE' | 'CANCELED';
  billingCycle: BillingCycle;
  provider: string;
  currency: string;
  monthlyTotal: number;
  effectiveAnnualTotal: number;
  trialEndsAt: string | null;
  currentPeriodEnd: string | null;
  externalSubscriptionId: string | null;
  pendingBill: BillingInvoiceItem | null;
  invoices: BillingInvoiceItem[];
}

function formatDate(iso: string): string {
  return new Intl.DateTimeFormat('en-IN', {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
  }).format(new Date(iso));
}

const INVOICE_STATUS_STYLE: Record<string, string> = {
  PAID: 'bg-[#ECF3F0] text-[#0F4C3A]',
  OPEN: 'bg-[#FEF3E6] text-[#9A4A06]',
  VOID: 'bg-[#F3F1EC] text-[#6B7076]',
  FAILED: 'bg-[#FCECEB] text-[#9F2B23]',
};

export function ModulesPage() {
  const { user, refreshMe } = useAuth();
  const { notify } = useToast();
  const [summary, setSummary] = useState<TenantSubscriptionSummary | null>(null);
  const [subscription, setSubscription] = useState<SubscriptionDetails | null>(null);
  const [cycle, setCycle] = useState<BillingCycle>('MONTHLY');
  const [capabilities, setCapabilities] = useState<BillingCapabilities>({
    razorpayLive: false,
    emailLive: false,
  });
  const [busyCode, setBusyCode] = useState<string | null>(null);
  const [billingBusy, setBillingBusy] = useState(false);
  const [fxMetaTick, setFxMetaTick] = useState(0);
  const [error, setError] = useState('');

  const canManage = user?.roles.some((r) => r === 'OWNER' || r === 'ADMIN') ?? false;
  const isPaidThroughCurrentPeriod = Boolean(
    subscription &&
      subscription.status === 'ACTIVE' &&
      subscription.currentPeriodEnd &&
      new Date(subscription.currentPeriodEnd).getTime() > Date.now()
  );

  const load = async () => {
    try {
      const [modRes, subRes, capRes] = await Promise.all([
        apiRequest<TenantSubscriptionSummary>('/api/v1/modules'),
        apiRequest<SubscriptionDetails>('/api/v1/billing/subscription').catch(() => null),
        apiRequest<BillingCapabilities>('/api/v1/billing/capabilities').catch(() => null),
      ]);
      setSummary(modRes);
      if (subRes) {
        setSubscription(subRes);
        setCycle(subRes.pendingBill?.billingCycle ?? subRes.billingCycle);
      }
      if (capRes) setCapabilities(capRes);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load modules');
    }
  };

  useEffect(() => {
    load();
    loadLiveExchangeRates().then(() => setFxMetaTick((n) => n + 1));
  }, []);

  const toggle = async (code: string, enabled: boolean) => {
    setBusyCode(code);
    setError('');
    try {
      const updated = await apiRequest<TenantSubscriptionSummary>(`/api/v1/modules/${code}`, {
        method: 'PUT',
        body: JSON.stringify({ enabled }),
      });
      setSummary(updated);
      await refreshMe();
      const subRes = await apiRequest<SubscriptionDetails>('/api/v1/billing/subscription').catch(() => null);
      if (subRes) setSubscription(subRes);
      notify(`${code} ${enabled ? 'enabled' : 'disabled'}`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to update module');
    } finally {
      setBusyCode(null);
    }
  };

  const handleUpgradeModule = async (code: string, name: string) => {
    if (!capabilities.razorpayLive) {
      setError('Online payments are currently unavailable. Please try again shortly.');
      return;
    }
    setBusyCode(code);
    setError('');
    try {
      const order = await apiRequest<{
        order_id: string;
        amount: number;
        currency: string;
        key_id: string;
      }>('/api/v1/billing/razorpay/upgrade-module-order', {
        method: 'POST',
        body: JSON.stringify({ moduleCode: code }),
      });

      const rzpRes = await openRazorpayCheckout({
        keyId: order.key_id,
        orderId: order.order_id,
        amountPaise: order.amount,
        currency: order.currency,
        name: 'NexERP',
        description: `Add module: ${name}`,
        prefillEmail: user?.email ?? '',
        prefillName: user?.email ?? '',
      });

      await apiRequest('/api/v1/billing/razorpay/verify-payment', {
        method: 'POST',
        body: JSON.stringify(rzpRes),
      });

      await load();
      await refreshMe();
      notify(`${name} enabled`);
    } catch (err) {
      if (err instanceof PaymentCancelledError) {
        notify('Payment cancelled');
      } else {
        setError(err instanceof Error ? err.message : 'Unable to complete module upgrade');
      }
    } finally {
      setBusyCode(null);
    }
  };

  const handleCheckout = async () => {
    if (isPaidThroughCurrentPeriod) return;
    if (!capabilities.razorpayLive) {
      setError('Online payments are currently unavailable. Please try again shortly.');
      return;
    }
    setBillingBusy(true);
    setError('');
    try {
      const order = await apiRequest<{
        order_id: string;
        amount: number;
        currency: string;
        key_id: string;
      }>('/api/v1/billing/razorpay/create-order', {
        method: 'POST',
        body: JSON.stringify({ billingCycle: cycle }),
      });

      const rzpRes = await openRazorpayCheckout({
        keyId: order.key_id,
        orderId: order.order_id,
        amountPaise: order.amount,
        currency: order.currency,
        name: 'NexERP',
        description: `NexERP ${cycle === 'ANNUAL' ? 'Annual' : 'Monthly'} Subscription`,
        prefillEmail: user?.email ?? '',
        prefillName: user?.email ?? '',
      });

      const verified = await apiRequest<{
        verified: boolean;
        orderId: string;
        paymentId: string;
        message?: string;
        subscription?: SubscriptionDetails;
      }>('/api/v1/billing/razorpay/verify-payment', {
        method: 'POST',
        body: JSON.stringify(rzpRes),
      });

      if (!verified.verified) {
        setError(verified.message || 'Payment verification failed.');
        return;
      }
      if (verified.subscription) setSubscription(verified.subscription);
      await refreshMe();
      await load();
      notify(`Payment verified (${verified.paymentId})`);
    } catch (err) {
      if (err instanceof PaymentCancelledError) {
        notify('Checkout closed — no charge was made.');
        return;
      }
      setError(err instanceof Error ? err.message : 'Checkout failed');
    } finally {
      setBillingBusy(false);
    }
  };

  const handleCancel = async () => {
    setBillingBusy(true);
    setError('');
    try {
      const updated = await apiRequest<SubscriptionDetails>('/api/v1/billing/cancel', {
        method: 'POST',
      });
      setSubscription(updated);
      notify('Subscription cancelled');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not cancel subscription');
    } finally {
      setBillingBusy(false);
    }
  };

  // Derive a single authoritative status badge and plain-language summary (no contradictions)
  const pendingBill = subscription?.pendingBill ?? null;
  const displayStatus = (() => {
    if (!subscription) return null;
    if (pendingBill) return { label: 'PAYMENT DUE', style: 'bg-[#FEF3E6] text-[#9A4A06]' };
    switch (subscription.status) {
      case 'ACTIVE':
        return { label: 'ACTIVE', style: 'bg-[#ECF3F0] text-[#0F4C3A]' };
      case 'TRIALING':
        return { label: 'TRIALING', style: 'bg-[#ECEEF8] text-[#2F3E7A]' };
      case 'PAST_DUE':
        return { label: 'PAST DUE', style: 'bg-[#FEF3E6] text-[#9A4A06]' };
      case 'CANCELED':
        return { label: 'CANCELLED', style: 'bg-[#FCECEB] text-[#9F2B23]' };
    }
  })();

  const statusSentence = (() => {
    if (!subscription) return '';
    if (pendingBill) {
      const duePart = pendingBill.dueDate ? ` · Due ${formatDate(pendingBill.dueDate)}` : '';
      return `Invoice ${pendingBill.invoiceNumber} · ${pendingBill.description}${duePart}`;
    }
    if (subscription.status === 'CANCELED') {
      return subscription.currentPeriodEnd
        ? `Plan cancelled · Access ends ${formatDate(subscription.currentPeriodEnd)}.`
        : 'Plan cancelled. Reactivate anytime to continue using paid modules.';
    }
    if (subscription.status === 'TRIALING' && subscription.trialEndsAt) {
      return `Free trial ends ${formatDate(subscription.trialEndsAt)}.`;
    }
    if (subscription.currentPeriodEnd) {
      return `Active through ${formatDate(subscription.currentPeriodEnd)}.`;
    }
    return 'Activate billing to lock in your modular plan.';
  })();

  const payableUsd = subscription
    ? cycle === 'ANNUAL'
      ? subscription.effectiveAnnualTotal
      : subscription.monthlyTotal
    : 0;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-4 border-b border-[#E5E2DC] pb-5">
        <div>
          <p className="font-mono text-[11px] uppercase tracking-[0.14em] text-[#0F4C3A]">
            Modular App Store
          </p>
          <h1 className="mt-1 font-display text-2xl font-semibold tracking-[-0.02em] text-[#111315]">
            Modules &amp; Billing
          </h1>
          <p className="mt-1 text-sm text-[#6B7076]">
            Pay only for the modules your organization activates. Changes take effect immediately.
          </p>
        </div>

        {summary && (
          <div className="font-mono text-[11px] uppercase tracking-[0.12em] text-[#6B7076]">
            {summary.activeCount} active {summary.activeCount === 1 ? 'module' : 'modules'}
            {!subscription && ` · ${formatUsdInCurrency(summary.estimatedMonthlyTotal, summary.currency)}/mo`}
          </div>
        )}
      </div>

      {error && (
        <div className="flex items-start justify-between gap-3 rounded-lg border border-[#E6C5C5] bg-[#FCECEB] px-4 py-3 text-sm text-[#9F2B23]">
          <span>{error}</span>
          <button
            type="button"
            onClick={() => setError('')}
            aria-label="Dismiss error"
            className="shrink-0 rounded p-0.5 text-[#9F2B23]/70 transition hover:bg-[#9F2B23]/10 hover:text-[#9F2B23]"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
      )}

      {/* Unified Subscription & Pending Bill Card */}
      {subscription && displayStatus && (
        <div
          className={`rounded-xl border border-[#D4D0C7] bg-white p-5 ${
            pendingBill ? 'border-l-[3px] border-l-[#9A4A06]' : ''
          }`}
        >
          <div className="flex flex-col gap-5 lg:flex-row lg:items-center lg:justify-between">
            <div className="space-y-1.5">
              <div className="flex flex-wrap items-center gap-2.5">
                <CreditCard className="h-4 w-4 text-[#0F4C3A]" />
                <h2 className="font-display text-base font-semibold text-[#111315]">Subscription Plan</h2>
                <span className={`rounded-full px-2.5 py-0.5 font-mono text-[10.5px] font-medium ${displayStatus.style}`}>
                  {displayStatus.label}
                </span>
              </div>
              <p className="text-[13px] text-[#4B5056]">{statusSentence}</p>
            </div>

            {canManage && (
              <div className="flex flex-col items-start gap-3 sm:flex-row sm:items-center lg:gap-5">
                {isPaidThroughCurrentPeriod ? (
                  <div className="flex flex-wrap items-center gap-3">
                    <span className="inline-flex items-center gap-1.5 rounded-lg border border-[#0F4C3A]/25 bg-[#ECF3F0] px-3 py-1.5 font-mono text-[11px] font-semibold text-[#0F4C3A]">
                      <Check className="h-3.5 w-3.5" /> PAID · Next bill {formatDate(subscription.currentPeriodEnd!)}
                    </span>
                    <button
                      type="button"
                      disabled={billingBusy}
                      onClick={handleCancel}
                      className="text-xs font-medium text-[#9F2B23] underline-offset-4 hover:underline disabled:opacity-50"
                    >
                      Cancel plan
                    </button>
                  </div>
                ) : (
                  <>
                    <div className="flex items-center gap-4">
                      <div className="text-left sm:text-right">
                        <div className="font-mono text-[10px] uppercase tracking-[0.12em] text-[#6B7076]">
                          {pendingBill ? 'Amount due' : 'Est. total'}
                        </div>
                        <div className="font-mono text-xl font-semibold tabular-nums text-[#111315]">
                          {formatUsdInCurrency(payableUsd, subscription.currency)}
                        </div>
                      </div>

                      <div className="inline-flex rounded-lg border border-[#D4D0C7] bg-[#FAF9F6] p-0.5 text-xs">
                        <button
                          type="button"
                          onClick={() => setCycle('MONTHLY')}
                          className={`rounded-md px-2.5 py-1.5 font-medium transition ${
                            cycle === 'MONTHLY' ? 'bg-white text-[#111315] shadow-sm' : 'text-[#6B7076]'
                          }`}
                        >
                          Monthly
                        </button>
                        <button
                          type="button"
                          onClick={() => setCycle('ANNUAL')}
                          className={`rounded-md px-2.5 py-1.5 font-medium transition ${
                            cycle === 'ANNUAL' ? 'bg-[#0F4C3A] text-white shadow-sm' : 'text-[#6B7076]'
                          }`}
                        >
                          Annual (−20%)
                        </button>
                      </div>
                    </div>

                    <div className="flex flex-col items-start sm:items-end">
                      <button
                        type="button"
                        disabled={billingBusy || !capabilities.razorpayLive}
                        onClick={handleCheckout}
                        className="rounded-lg bg-[#0F4C3A] px-5 py-2 text-xs font-semibold text-white transition hover:bg-[#0B3A2C] disabled:opacity-50"
                      >
                        {billingBusy
                          ? 'Processing...'
                          : subscription.status === 'CANCELED'
                            ? `Resume & Pay ${formatUsdInCurrency(payableUsd, subscription.currency)}`
                            : `Pay ${formatUsdInCurrency(payableUsd, subscription.currency)}`}
                      </button>
                      <span className="mt-1.5 font-mono text-[10px] text-[#6B7076]">
                        {capabilities.razorpayLive
                          ? 'Secured by Razorpay · UPI, Card, NetBanking'
                          : 'Payments temporarily unavailable'}
                      </span>
                      {fxMetaTick >= 0 && formatFxDisclosure(subscription.currency) && (
                        <span className="mt-0.5 font-mono text-[10px] text-[#8E9399]">
                          {formatFxDisclosure(subscription.currency)}
                        </span>
                      )}
                    </div>
                  </>
                )}
              </div>
            )}
          </div>
        </div>
      )}

      {/* Module Catalog Grid */}
      {!summary ? (
        <div className="py-12 text-center text-sm text-[#6B7076]">Loading module catalog...</div>
      ) : (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2 xl:grid-cols-3">
          {summary.modules.map((mod) => (
            <div
              key={mod.code}
              className={`flex flex-col justify-between rounded-xl border bg-white p-5 transition ${
                mod.enabled ? 'border-[#0F4C3A]/40 shadow-sm' : 'border-[#E5E2DC]'
              }`}
            >
              <div>
                <div className="flex items-start justify-between gap-3">
                  <div className="inline-flex h-9 w-9 items-center justify-center rounded-lg bg-[#ECF3F0] text-[#0F4C3A]">
                    <Blocks className="h-4 w-4" />
                  </div>
                  <div className="text-right">
                    <div className="font-mono text-base font-semibold tabular-nums text-[#111315]">
                      {mod.monthlyPrice === 0 ? 'Free' : formatUsdInCurrency(mod.monthlyPrice, summary.currency)}
                    </div>
                    {mod.monthlyPrice > 0 && (
                      <div className="font-mono text-[10px] text-[#6B7076]">per month</div>
                    )}
                  </div>
                </div>

                <h2 className="mt-4 font-display text-base font-semibold text-[#111315]">
                  {mod.name}
                </h2>
                <p className="mt-1 text-sm leading-relaxed text-[#4B5056]">{mod.description}</p>

                {mod.requiresModule && (
                  <p className="mt-3 font-mono text-[10px] uppercase tracking-[0.08em] text-[#6B7076]">
                    Requires: <span className="text-[#111315]">{mod.requiresModule}</span>
                  </p>
                )}
              </div>

              <div className="mt-5 flex items-center justify-between border-t border-[#E5E2DC] pt-4">
                <span
                  className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-0.5 font-mono text-[11px] font-medium ${
                    mod.enabled
                      ? 'bg-[#ECF3F0] text-[#0F4C3A]'
                      : 'bg-[#F3F1EC] text-[#6B7076]'
                  }`}
                >
                  {mod.core ? (
                    <>
                      <Lock className="h-3 w-3" /> Core Included
                    </>
                  ) : mod.enabled ? (
                    <>
                      <Check className="h-3 w-3" /> Active
                    </>
                  ) : (
                    'Available'
                  )}
                </span>

                {canManage && !mod.core && (
                  <button
                    disabled={busyCode === mod.code}
                    onClick={() => {
                      if (!mod.enabled && isPaidThroughCurrentPeriod && Number(mod.monthlyPrice) > 0) {
                        handleUpgradeModule(mod.code, mod.name);
                      } else {
                        toggle(mod.code, !mod.enabled);
                      }
                    }}
                    className={`rounded-lg px-3 py-1.5 text-xs font-semibold transition active:scale-[0.98] disabled:opacity-50 ${
                      mod.enabled
                        ? 'border border-[#D4D0C7] bg-white text-[#111315] hover:bg-[#F3F1EC]'
                        : 'bg-[#0F4C3A] text-white hover:bg-[#0B3A2C]'
                    }`}
                  >
                    {busyCode === mod.code
                      ? 'Processing...'
                      : mod.enabled
                        ? 'Disable'
                        : isPaidThroughCurrentPeriod && Number(mod.monthlyPrice) > 0
                          ? `Add & Pay ${formatUsdInCurrency(mod.monthlyPrice, summary.currency)}`
                          : 'Enable module'}
                  </button>
                )}
              </div>
            </div>
          ))}
        </div>
      )}

      {/* Billing History */}
      {subscription && subscription.invoices.length > 0 && (
        <div className="overflow-hidden rounded-xl border border-[#E5E2DC] bg-white">
          <div className="flex items-center gap-2 border-b border-[#E5E2DC] bg-[#FAF9F6] px-5 py-3">
            <Receipt className="h-4 w-4 text-[#0F4C3A]" />
            <h3 className="text-sm font-semibold text-[#111315]">Billing History</h3>
          </div>
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="border-b border-[#EFECE6] font-mono text-[10.5px] uppercase tracking-[0.08em] text-[#6B7076]">
                <tr>
                  <th className="px-5 py-2.5">Invoice</th>
                  <th className="px-5 py-2.5">Date</th>
                  <th className="px-5 py-2.5">Description</th>
                  <th className="px-5 py-2.5">Method</th>
                  <th className="px-5 py-2.5 text-right">Amount</th>
                  <th className="px-5 py-2.5">Status</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#F4F2EE]">
                {subscription.invoices.map((inv) => (
                  <tr key={inv.id}>
                    <td className="px-5 py-2.5 font-mono font-medium text-[#111315]">{inv.invoiceNumber}</td>
                    <td className="px-5 py-2.5 font-mono text-[#6B7076]">{formatDate(inv.paidAt ?? inv.issuedAt)}</td>
                    <td className="px-5 py-2.5 text-[#4B5056]">{inv.description}</td>
                    <td className="px-5 py-2.5 font-mono text-[#6B7076]">{inv.provider}</td>
                    <td className="px-5 py-2.5 text-right font-mono font-medium text-[#111315]">
                      {formatMoney(inv.amount, inv.currency)}
                    </td>
                    <td className="px-5 py-2.5">
                      <span
                        className={`rounded px-2 py-0.5 font-mono text-[10px] font-medium ${
                          INVOICE_STATUS_STYLE[inv.status] ?? 'bg-[#F3F1EC] text-[#6B7076]'
                        }`}
                      >
                        {inv.status}
                      </span>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </div>
  );
}
