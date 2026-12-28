import { useEffect, useState } from 'react';
import { Blocks, Check, CreditCard, Lock, Receipt } from 'lucide-react';
import { apiRequest } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { formatUsdInCurrency } from '../utils/currency';
import { openCashfreeCheckout } from '../utils/cashfree';
import { openRazorpayCheckout } from '../utils/razorpay';
import type { TenantSubscriptionSummary } from '../types';

type BillingCycle = 'MONTHLY' | 'ANNUAL';
type Provider = 'CASHFREE' | 'STRIPE' | 'RAZORPAY';

interface BillingCapabilities {
  stripeLive: boolean;
  cashfreeLive: boolean;
  cashfreeEnv: string;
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

export function ModulesPage() {
  const { user, refreshMe } = useAuth();
  const { notify } = useToast();
  const [summary, setSummary] = useState<TenantSubscriptionSummary | null>(null);
  const [subscription, setSubscription] = useState<SubscriptionDetails | null>(null);
  const [cycle, setCycle] = useState<BillingCycle>('ANNUAL');
  const [provider, setProvider] = useState<Provider>('STRIPE');
  const [capabilities, setCapabilities] = useState<BillingCapabilities>({
    stripeLive: false,
    cashfreeLive: false,
    cashfreeEnv: 'sandbox',
    razorpayLive: false,
    emailLive: false,
  });
  const [busyCode, setBusyCode] = useState<string | null>(null);
  const [billingBusy, setBillingBusy] = useState(false);
  const [verifyingPayment, setVerifyingPayment] = useState(false);
  const [error, setError] = useState('');

  const canManage = user?.roles.some((r) => r === 'OWNER' || r === 'ADMIN') ?? false;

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
        setCycle(subRes.billingCycle);
      }
      if (capRes) {
        setCapabilities(capRes);
        if (capRes.razorpayLive) {
          setProvider('RAZORPAY');
        } else if (capRes.cashfreeLive) {
          setProvider('CASHFREE');
        } else if (capRes.stripeLive) {
          setProvider('STRIPE');
        }
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load modules');
    }
  };

  useEffect(() => {
    load();

    // Automatically verify Cashfree payment when redirected back from Cashfree checkout
    const params = new URLSearchParams(window.location.search);
    const cashfreeOrderId = params.get('cashfree_order_id');
    if (cashfreeOrderId) {
      window.history.replaceState({}, '', window.location.pathname);
      setVerifyingPayment(true);
      setError('');
      apiRequest<{
        verified: boolean;
        orderId: string;
        orderStatus?: string;
        message?: string;
        subscription?: SubscriptionDetails;
      }>(`/api/v1/billing/cashfree/verify-order?orderId=${encodeURIComponent(cashfreeOrderId)}`)
        .then(async (res) => {
          if (res.verified) {
            if (res.subscription) setSubscription(res.subscription);
            await refreshMe();
            await load();
            notify(`Cashfree payment verified (${res.orderId})`);
          } else {
            setError(res.message || `Payment not completed (status: ${res.orderStatus ?? 'PENDING'}).`);
          }
        })
        .catch((err) => {
          setError(err instanceof Error ? err.message : 'Could not verify Cashfree payment.');
        })
        .finally(() => setVerifyingPayment(false));
    }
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

  const handleCheckout = async () => {
    setBillingBusy(true);
    setError('');
    try {
      if (provider === 'RAZORPAY' && capabilities.razorpayLive) {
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
          description: `NexERP ${cycle} Subscription`,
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
          body: JSON.stringify({
            ...rzpRes,
            billingCycle: cycle,
          }),
        });

        if (!verified.verified) {
          setError(verified.message || 'Payment verification failed.');
          return;
        }
        if (verified.subscription) setSubscription(verified.subscription);
        await refreshMe();
        await load();
        notify(`Razorpay payment verified (${verified.paymentId})`);
        return;
      }
      if (provider === 'CASHFREE' && capabilities.cashfreeLive) {
        const order = await apiRequest<{
          configured: boolean;
          orderId: string;
          paymentSessionId: string;
          environment: string;
        }>('/api/v1/billing/cashfree/create-order', {
          method: 'POST',
          body: JSON.stringify({
            billingCycle: cycle,
            customerName: user?.email ?? 'NexERP Owner',
          }),
        });
        await openCashfreeCheckout(order.paymentSessionId, order.environment);
        return;
      }
      if (provider === 'STRIPE' && capabilities.stripeLive) {
        const session = await apiRequest<{ mode: string; checkoutUrl: string }>('/api/v1/billing/checkout-session', {
          method: 'POST',
          body: JSON.stringify({ billingCycle: cycle, provider }),
        });
        if (session.checkoutUrl) {
          window.location.href = session.checkoutUrl;
          return;
        }
      }
      const updated = await apiRequest<SubscriptionDetails>('/api/v1/billing/checkout', {
        method: 'POST',
        body: JSON.stringify({ billingCycle: cycle, provider }),
      });
      setSubscription(updated);
      notify(`Sandbox subscription activated (${cycle} via ${provider})`);
    } catch (err) {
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
      notify('Subscription canceled');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not cancel subscription');
    } finally {
      setBillingBusy(false);
    }
  };

  const STATUS_STYLE: Record<SubscriptionDetails['status'], string> = {
    TRIALING: 'bg-[#ECEEF8] text-[#2F3E7A]',
    ACTIVE: 'bg-[#ECF3F0] text-[#0F4C3A]',
    PAST_DUE: 'bg-[#FEF3E6] text-[#9A4A06]',
    CANCELED: 'bg-[#FCECEB] text-[#9F2B23]',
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
          <div className="rounded-xl border border-[#D4D0C7] bg-white px-5 py-3 text-right">
            <div className="font-mono text-[10px] uppercase tracking-[0.12em] text-[#6B7076]">
              Estimated Monthly ({summary.activeCount} active)
            </div>
            <div className="mt-0.5 font-mono text-2xl font-semibold tabular-nums text-[#0F4C3A]">
              {formatUsdInCurrency(summary.estimatedMonthlyTotal, summary.currency)}
              <span className="text-xs font-normal text-[#6B7076]">/mo</span>
            </div>
          </div>
        )}
      </div>

      {verifyingPayment && (
        <div className="rounded-lg border border-[#0F4C3A]/30 bg-[#ECF3F0] px-4 py-3 text-sm font-medium text-[#0F4C3A]">
          Verifying your Cashfree payment with the gateway...
        </div>
      )}

      {error && (
        <div className="rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          {error}
        </div>
      )}

      {/* SaaS Subscription & Checkout Card */}
      {subscription && (
        <div className="rounded-xl border border-[#D4D0C7] bg-white p-5">
          <div className="flex flex-col gap-4 lg:flex-row lg:items-center lg:justify-between">
            <div className="space-y-1">
              <div className="flex items-center gap-2.5">
                <CreditCard className="h-4 w-4 text-[#0F4C3A]" />
                <h2 className="font-display text-base font-semibold text-[#111315]">Subscription Plan</h2>
                <span className={`rounded-full px-2.5 py-0.5 font-mono text-[10.5px] font-medium ${STATUS_STYLE[subscription.status]}`}>
                  {subscription.status}
                </span>
                <span
                  className={`rounded-full px-2 py-0.5 font-mono text-[10px] font-medium ${
                    capabilities.razorpayLive || capabilities.cashfreeLive || capabilities.stripeLive
                      ? 'bg-[#E3F5EB] text-[#11643A]'
                      : 'bg-[#FEF3E6] text-[#9A4A06]'
                  }`}
                >
                  {capabilities.razorpayLive
                    ? 'LIVE · RAZORPAY'
                    : capabilities.cashfreeLive
                      ? `LIVE · CASHFREE (${capabilities.cashfreeEnv.toUpperCase()})`
                      : capabilities.stripeLive
                        ? 'LIVE · STRIPE'
                        : 'SANDBOX MODE'}
                </span>
              </div>
              <p className="text-xs text-[#6B7076]">
                {subscription.status === 'TRIALING' && subscription.trialEndsAt
                  ? `Free trial ends ${new Date(subscription.trialEndsAt).toLocaleDateString()}.`
                  : subscription.currentPeriodEnd
                    ? `Current period through ${new Date(subscription.currentPeriodEnd).toLocaleDateString()}.`
                    : 'Activate billing to lock in your modular plan.'}
                {subscription.externalSubscriptionId && (
                  <span className="ml-2 font-mono text-[11px] text-[#8E9399]">
                    Ref: {subscription.externalSubscriptionId}
                  </span>
                )}
              </p>
            </div>

            {canManage && (
              <div className="flex flex-wrap items-center gap-2">
                <div className="inline-flex rounded-lg border border-[#D4D0C7] bg-[#FAF9F6] p-0.5 text-xs">
                  <button
                    type="button"
                    onClick={() => setCycle('MONTHLY')}
                    className={`rounded-md px-3 py-1.5 font-medium transition ${
                      cycle === 'MONTHLY' ? 'bg-white text-[#111315] shadow-sm' : 'text-[#6B7076]'
                    }`}
                  >
                    Monthly
                  </button>
                  <button
                    type="button"
                    onClick={() => setCycle('ANNUAL')}
                    className={`rounded-md px-3 py-1.5 font-medium transition ${
                      cycle === 'ANNUAL' ? 'bg-[#0F4C3A] text-white shadow-sm' : 'text-[#6B7076]'
                    }`}
                  >
                    Annual (-20%)
                  </button>
                </div>

                <select
                  value={provider}
                  onChange={(e) => setProvider(e.target.value as Provider)}
                  className="rounded-lg border border-[#D4D0C7] bg-white px-2.5 py-1.5 text-xs font-medium text-[#111315] focus:border-[#0F4C3A] focus:outline-none"
                >
                  <option value="CASHFREE">Cashfree</option>
                  <option value="STRIPE">Stripe</option>
                  <option value="RAZORPAY">Razorpay</option>
                </select>

                <button
                  type="button"
                  disabled={billingBusy}
                  onClick={handleCheckout}
                  className="rounded-lg bg-[#0F4C3A] px-4 py-1.5 text-xs font-semibold text-white transition hover:bg-[#0B3A2C] disabled:opacity-50"
                >
                  {billingBusy
                    ? 'Processing...'
                    : `${(provider === 'RAZORPAY' && capabilities.razorpayLive) || (provider === 'CASHFREE' && capabilities.cashfreeLive) || (provider === 'STRIPE' && capabilities.stripeLive) ? 'Pay' : 'Simulate'} ${formatUsdInCurrency(
                        cycle === 'ANNUAL' ? subscription.effectiveAnnualTotal : subscription.monthlyTotal,
                        subscription.currency
                      )}`}
                </button>

                {subscription.status === 'ACTIVE' && (
                  <button
                    type="button"
                    disabled={billingBusy}
                    onClick={handleCancel}
                    className="rounded-lg border border-[#D4D0C7] bg-white px-3 py-1.5 text-xs font-medium text-[#9F2B23] hover:bg-[#FCECEB] disabled:opacity-50"
                  >
                    Cancel
                  </button>
                )}
              </div>
            )}
          </div>
        </div>
      )}

      {/* Pending Monthly Bill — automatically cleared once payment is received & server-verified */}
      {subscription && subscription.pendingBill && (
        <div className="rounded-xl border border-[#E6C59C] bg-[#FFFBF5] p-5">
          <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
            <div className="space-y-1">
              <div className="flex flex-wrap items-center gap-2">
                <Receipt className="h-4 w-4 text-[#9A4A06]" />
                <h2 className="font-display text-base font-semibold text-[#111315]">
                  Pending Monthly Bill
                </h2>
                <span className="rounded-full bg-[#FEF3E6] px-2.5 py-0.5 font-mono text-[10.5px] font-medium text-[#9A4A06]">
                  PAYMENT DUE
                </span>
                <span className="font-mono text-[11px] text-[#6B7076]">
                  {subscription.pendingBill.invoiceNumber}
                </span>
              </div>
              <p className="text-xs text-[#4B5056]">
                {subscription.pendingBill.description}
                {subscription.pendingBill.dueDate && (
                  <span className="ml-2 text-[#9A4A06]">
                    · Due {new Date(subscription.pendingBill.dueDate).toLocaleDateString()}
                  </span>
                )}
              </p>
            </div>

            <div className="flex items-center gap-4">
              <div className="text-right">
                <div className="font-mono text-[10px] uppercase tracking-[0.12em] text-[#6B7076]">
                  Amount Due
                </div>
                <div className="font-mono text-xl font-semibold tabular-nums text-[#111315]">
                  {formatUsdInCurrency(subscription.pendingBill.amount, subscription.pendingBill.currency)}
                </div>
              </div>
              {canManage && (
                <button
                  type="button"
                  disabled={billingBusy}
                  onClick={handleCheckout}
                  className="rounded-lg bg-[#0F4C3A] px-4 py-2 text-xs font-semibold text-white transition hover:bg-[#0B3A2C] disabled:opacity-50"
                >
                  {billingBusy ? 'Processing...' : 'Pay bill now'}
                </button>
              )}
            </div>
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
                    onClick={() => toggle(mod.code, !mod.enabled)}
                    className={`rounded-lg px-3 py-1.5 text-xs font-semibold transition active:scale-[0.98] disabled:opacity-50 ${
                      mod.enabled
                        ? 'border border-[#D4D0C7] bg-white text-[#111315] hover:bg-[#F3F1EC]'
                        : 'bg-[#0F4C3A] text-white hover:bg-[#0B3A2C]'
                    }`}
                  >
                    {busyCode === mod.code
                      ? 'Saving...'
                      : mod.enabled
                        ? 'Disable'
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
          <table className="w-full text-left text-xs">
            <thead className="border-b border-[#EFECE6] font-mono text-[10.5px] uppercase tracking-[0.08em] text-[#6B7076]">
              <tr>
                <th className="px-5 py-2.5">Invoice</th>
                <th className="px-5 py-2.5">Description</th>
                <th className="px-5 py-2.5">Provider</th>
                <th className="px-5 py-2.5 text-right">Amount</th>
                <th className="px-5 py-2.5">Status</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#F4F2EE]">
              {subscription.invoices.map((inv) => (
                <tr key={inv.id}>
                  <td className="px-5 py-2.5 font-mono font-medium text-[#111315]">{inv.invoiceNumber}</td>
                  <td className="px-5 py-2.5 text-[#4B5056]">{inv.description}</td>
                  <td className="px-5 py-2.5 font-mono text-[#6B7076]">{inv.provider}</td>
                  <td className="px-5 py-2.5 text-right font-mono font-medium text-[#111315]">
                    {formatUsdInCurrency(inv.amount, inv.currency)}
                  </td>
                  <td className="px-5 py-2.5">
                    <span className="rounded bg-[#ECF3F0] px-2 py-0.5 font-mono text-[10px] text-[#0F4C3A]">
                      {inv.status}
                    </span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
