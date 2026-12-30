import { useEffect, useState } from 'react';
import { Blocks, Check, Lock, Receipt, X } from 'lucide-react';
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
  const [upgradeCart, setUpgradeCart] = useState<string[]>([]);
  const [fxMetaTick, setFxMetaTick] = useState(0);
  const [error, setError] = useState('');

  const canManage = user?.roles.some((r) => r === 'OWNER' || r === 'ADMIN') ?? false;
  const isPaidThroughCurrentPeriod = Boolean(
    subscription &&
      subscription.status === 'ACTIVE' &&
      subscription.currentPeriodEnd &&
      new Date(subscription.currentPeriodEnd).getTime() > Date.now()
  );
  const requiresPaidCheckout = Boolean(
    isPaidThroughCurrentPeriod ||
      subscription?.status === 'CANCELED' ||
      subscription?.status === 'PAST_DUE'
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

  const toggleUpgradeSelection = (code: string) => {
    if (!summary) return;
    setError('');
    setUpgradeCart((prev) => {
      const next = new Set(prev);
      const byCode = new Map(summary.modules.map((m) => [m.code, m]));
      if (next.has(code)) {
        next.delete(code);
        // Remove selected dependents that require this module
        summary.modules.forEach((m) => {
          if (m.requiresModule === code) next.delete(m.code);
        });
      } else {
        const addWithDeps = (c: string) => {
          const mod = byCode.get(c);
          if (!mod || mod.core || mod.enabled || Number(mod.monthlyPrice) <= 0) return;
          if (mod.requiresModule) addWithDeps(mod.requiresModule);
          next.add(c);
        };
        addWithDeps(code);
      }
      return Array.from(next);
    });
  };

  const selectedUpgradeUsd = summary
    ? summary.modules
        .filter((m) => upgradeCart.includes(m.code) && !m.enabled)
        .reduce((sum, m) => sum + Number(m.monthlyPrice), 0)
    : 0;

  const handleUpgradeCheckout = async () => {
    if (upgradeCart.length === 0) return;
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
      }>('/api/v1/billing/razorpay/upgrade-module-order', {
        method: 'POST',
        body: JSON.stringify({ moduleCodes: upgradeCart }),
      });

      const rzpRes = await openRazorpayCheckout({
        keyId: order.key_id,
        orderId: order.order_id,
        amountPaise: order.amount,
        currency: order.currency,
        name: 'NexERP',
        description: `Upgrade: ${upgradeCart.length} module${upgradeCart.length > 1 ? 's' : ''}`,
        prefillEmail: user?.email ?? '',
        prefillName: user?.email ?? '',
      });

      await apiRequest('/api/v1/billing/razorpay/verify-payment', {
        method: 'POST',
        body: JSON.stringify(rzpRes),
      });

      setUpgradeCart([]);
      await load();
      await refreshMe();
      notify('Selected modules enabled');
    } catch (err) {
      if (err instanceof PaymentCancelledError) {
        notify('Payment cancelled');
      } else {
        setError(err instanceof Error ? err.message : 'Unable to complete module upgrade');
      }
    } finally {
      setBillingBusy(false);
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

  // Separate base plan status from an optional unpaid mid-cycle module upgrade
  const pendingBill = subscription?.pendingBill ?? null;
  const isUpgradePending = Boolean(
    isPaidThroughCurrentPeriod && pendingBill?.description?.toLowerCase().includes('module upgrade')
  );
  const displayStatus = (() => {
    if (!subscription) return null;
    if (isPaidThroughCurrentPeriod) return { label: 'PAID', style: 'border border-[#0F4C3A]/20 bg-[#ECF3F0] text-[#0F4C3A]' };
    if (pendingBill) return { label: 'DUE', style: 'border border-[#EDD0AF] bg-[#FDF2E6] text-[#9A4A06]' };
    switch (subscription.status) {
      case 'ACTIVE':
        return { label: 'PAID', style: 'border border-[#0F4C3A]/20 bg-[#ECF3F0] text-[#0F4C3A]' };
      case 'TRIALING':
        return { label: 'TRIAL', style: 'border border-[#D4D8EE] bg-[#ECEEF8] text-[#2F3E7A]' };
      case 'PAST_DUE':
        return { label: 'DUE', style: 'border border-[#EDD0AF] bg-[#FDF2E6] text-[#9A4A06]' };
      case 'CANCELED':
        return { label: 'CANCELLED', style: 'border border-[#E6C5C5] bg-[#FCECEB] text-[#9F2B23]' };
    }
  })();

  const statusSentence = (() => {
    if (!subscription) return '';
    if (isPaidThroughCurrentPeriod && subscription.currentPeriodEnd) {
      return `Renews ${formatDate(subscription.currentPeriodEnd)}`;
    }
    if (pendingBill) {
      const duePart = pendingBill.dueDate ? ` · Due ${formatDate(pendingBill.dueDate)}` : '';
      return `Invoice ${pendingBill.invoiceNumber}${duePart}`;
    }
    if (subscription.status === 'CANCELED') {
      return subscription.currentPeriodEnd
        ? `Access ends ${formatDate(subscription.currentPeriodEnd)}`
        : 'Reactivate anytime to continue using paid modules.';
    }
    if (subscription.status === 'TRIALING' && subscription.trialEndsAt) {
      return `Free trial ends ${formatDate(subscription.trialEndsAt)}`;
    }
    if (subscription.currentPeriodEnd) {
      return `Renews ${formatDate(subscription.currentPeriodEnd)}`;
    }
    return 'Activate billing to lock in your modular plan.';
  })();

  const payableUsd = subscription
    ? cycle === 'ANNUAL'
      ? subscription.effectiveAnnualTotal
      : subscription.monthlyTotal
    : 0;

  const scrollToCatalog = () => {
    document.getElementById('module-catalog')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  };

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

      {/* Option 05 — Stripe Big Metric Subscription Card */}
      {subscription && displayStatus && (
        <div className="rounded-[14px] border border-[#E5E2DC] bg-white px-6 py-5 shadow-[0_2px_12px_rgba(0,0,0,0.03)]">
          <div className="flex flex-col gap-5 sm:flex-row sm:items-center sm:justify-between">
            <div>
              <div className="font-mono text-[10px] uppercase tracking-[0.12em] text-[#6B7076]">
                Current {subscription.billingCycle === 'ANNUAL' ? 'Annual' : 'Monthly'} Plan
              </div>
              <div className="mt-1 flex flex-wrap items-baseline gap-2.5">
                <span className="font-display text-[2rem] font-bold leading-none tracking-[-0.03em] tabular-nums text-[#111315]">
                  {formatUsdInCurrency(
                    isPaidThroughCurrentPeriod ? subscription.monthlyTotal : payableUsd,
                    subscription.currency
                  )}
                </span>
                <span className="text-[13px] text-[#6B7076]">
                  / {isPaidThroughCurrentPeriod || cycle === 'MONTHLY' ? 'month' : 'year'}
                </span>
                <span className={`rounded-full px-2.5 py-0.5 font-mono text-[10px] font-semibold tracking-[0.04em] ${displayStatus.style}`}>
                  {displayStatus.label}
                </span>
              </div>
              <p className="mt-1.5 text-[12.5px] text-[#4B5056]">{statusSentence}</p>
            </div>

            {canManage && (
              <div className="flex flex-wrap items-center gap-2.5">
                {upgradeCart.length > 0 ? (
                  <>
                    <button
                      type="button"
                      disabled={billingBusy}
                      onClick={() => setUpgradeCart([])}
                      className="rounded-lg border border-[#D4D0C7] bg-white px-3 py-2 text-xs font-medium text-[#6B7076] transition hover:bg-[#FAF9F6] disabled:opacity-50"
                    >
                      Clear
                    </button>
                    <button
                      type="button"
                      disabled={billingBusy || !capabilities.razorpayLive}
                      onClick={handleUpgradeCheckout}
                      className="rounded-lg bg-[#0F4C3A] px-4 py-2 text-xs font-semibold text-white transition hover:bg-[#0B3A2C] disabled:opacity-50"
                    >
                      {billingBusy
                        ? 'Processing...'
                        : `Pay ${formatUsdInCurrency(selectedUpgradeUsd, subscription.currency)} (${upgradeCart.length})`}
                    </button>
                  </>
                ) : isPaidThroughCurrentPeriod ? (
                  <>
                    {isUpgradePending && pendingBill ? (
                      <button
                        type="button"
                        disabled={billingBusy}
                        onClick={scrollToCatalog}
                        className="rounded-lg bg-[#9A4A06] px-4 py-2 text-xs font-semibold text-white transition hover:bg-[#7F3D05] disabled:opacity-50"
                      >
                        Finish Upgrade ({formatMoney(pendingBill.amount, pendingBill.currency)})
                      </button>
                    ) : (
                      <button
                        type="button"
                        disabled={billingBusy}
                        onClick={scrollToCatalog}
                        className="rounded-lg bg-[#0F4C3A] px-4 py-2 text-xs font-semibold text-white transition hover:bg-[#0B3A2C] disabled:opacity-50"
                      >
                        Upgrade now
                      </button>
                    )}
                    <button
                      type="button"
                      disabled={billingBusy}
                      onClick={handleCancel}
                      className="rounded-lg border border-[#D4D0C7] bg-white px-4 py-2 text-xs font-semibold text-[#9F2B23] transition hover:bg-[#FCECEB] disabled:opacity-50"
                    >
                      Cancel plan
                    </button>
                  </>
                ) : payableUsd <= 0 ? (
                  <button
                    type="button"
                    onClick={scrollToCatalog}
                    className="rounded-lg bg-[#0F4C3A] px-4 py-2 text-xs font-semibold text-white transition hover:bg-[#0B3A2C]"
                  >
                    Choose a module
                  </button>
                ) : (
                  <>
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
                    <button
                      type="button"
                      disabled={billingBusy || !capabilities.razorpayLive}
                      onClick={handleCheckout}
                      className="rounded-lg bg-[#0F4C3A] px-4 py-2 text-xs font-semibold text-white transition hover:bg-[#0B3A2C] disabled:opacity-50"
                    >
                      {billingBusy
                        ? 'Processing...'
                        : subscription.status === 'CANCELED'
                          ? `Resume & Pay ${formatUsdInCurrency(payableUsd, subscription.currency)}`
                          : `Pay ${formatUsdInCurrency(payableUsd, subscription.currency)}`}
                    </button>
                    {fxMetaTick >= 0 && formatFxDisclosure(subscription.currency) && (
                      <span className="w-full text-left font-mono text-[10px] text-[#8E9399] sm:text-right">
                        {formatFxDisclosure(subscription.currency)}
                      </span>
                    )}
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
        <div id="module-catalog" className="grid grid-cols-1 gap-4 md:grid-cols-2 xl:grid-cols-3">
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
                      if (!mod.enabled && requiresPaidCheckout && Number(mod.monthlyPrice) > 0) {
                        toggleUpgradeSelection(mod.code);
                      } else {
                        toggle(mod.code, !mod.enabled);
                      }
                    }}
                    className={`rounded-lg px-3 py-1.5 text-xs font-semibold transition active:scale-[0.98] disabled:opacity-50 ${
                      mod.enabled
                        ? 'border border-[#D4D0C7] bg-white text-[#111315] hover:bg-[#F3F1EC]'
                        : upgradeCart.includes(mod.code)
                          ? 'border border-[#0F4C3A] bg-[#ECF3F0] text-[#0F4C3A] hover:bg-[#DFECE6]'
                          : 'bg-[#0F4C3A] text-white hover:bg-[#0B3A2C]'
                    }`}
                  >
                    {busyCode === mod.code
                      ? 'Saving...'
                      : mod.enabled
                        ? 'Disable'
                        : requiresPaidCheckout && Number(mod.monthlyPrice) > 0
                          ? upgradeCart.includes(mod.code)
                            ? 'Selected ✓'
                            : 'Select'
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
