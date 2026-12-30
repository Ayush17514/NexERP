import { useEffect, useMemo, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  AlertCircle,
  ArrowLeft,
  ArrowRight,
  Check,
  CreditCard,
  Eye,
  EyeOff,
  Lock,
  ShieldCheck,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { apiRequest } from '../api/client';
import { formatFxDisclosure, formatUsdInCurrency, loadLiveExchangeRates } from '../utils/currency';
import { PaymentCancelledError, openRazorpayCheckout } from '../utils/razorpay';
import { BrandMark } from '../components/BrandMark';
import type { ModuleCatalogItem } from '../types';

const STEPS = [
  { id: 1, title: 'Business' },
  { id: 2, title: 'Personal' },
  { id: 3, title: 'Contact' },
  { id: 4, title: 'Services' },
  { id: 5, title: 'Payment' },
] as const;

type SlugCheck = { status: 'idle' | 'checking' | 'available' | 'taken' | 'invalid'; message: string };
type PaymentMode = 'trial' | 'razorpay';

function slugify(value: string): string {
  return value
    .toLowerCase()
    .trim()
    .replace(/\s+/g, '-')
    .replace(/[^a-z0-9-]/g, '')
    .replace(/-+/g, '-');
}

export function RegisterPage() {
  const { register } = useAuth();
  const navigate = useNavigate();

  const [step, setStep] = useState(1);
  const [catalog, setCatalog] = useState<ModuleCatalogItem[]>([]);
  const [loadingCatalog, setLoadingCatalog] = useState(true);
  const [capabilities, setCapabilities] = useState({ razorpayLive: false });
  const [selected, setSelected] = useState<string[]>(['PLATFORM', 'INVENTORY']);
  const [slugTouched, setSlugTouched] = useState(false);
  const [slugCheck, setSlugCheck] = useState<SlugCheck>({ status: 'idle', message: '' });
  const [showPassword, setShowPassword] = useState(false);
  const [paymentMode, setPaymentMode] = useState<PaymentMode>('trial');
  const [consentAccepted, setConsentAccepted] = useState(false);

  const [form, setForm] = useState({
    organizationName: '',
    organizationSlug: '',
    industry: 'Distribution & Wholesale',
    gstin: '',
    ownerFirstName: '',
    ownerLastName: '',
    ownerEmail: '',
    phone: '',
    city: '',
    ownerPassword: '',
    currency: 'INR',
  });

  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [fxReady, setFxReady] = useState(0);

  useEffect(() => {
    loadLiveExchangeRates().then(() => setFxReady((n) => n + 1));
    apiRequest<ModuleCatalogItem[]>('/api/v1/modules/catalog')
      .then((items) => setCatalog(items))
      .catch(() => {})
      .finally(() => setLoadingCatalog(false));

    apiRequest<{ razorpayLive: boolean }>('/api/v1/billing/capabilities')
      .then((cap) => setCapabilities(cap))
      .catch(() => {});
  }, []);

  // Real debounced backend slug availability check against PostgreSQL
  useEffect(() => {
    const slug = form.organizationSlug.trim().toLowerCase();
    if (!slug) {
      setSlugCheck({ status: 'idle', message: '' });
      return;
    }
    if (slug.length < 3 || !/^[a-z0-9]+(?:-[a-z0-9]+)*$/.test(slug)) {
      setSlugCheck({ status: 'invalid', message: 'Use 3+ lowercase letters, numbers, or single hyphens.' });
      return;
    }
    setSlugCheck({ status: 'checking', message: 'Checking availability...' });
    const timer = window.setTimeout(() => {
      apiRequest<{ valid: boolean; available: boolean; message: string }>(
        `/api/v1/tenants/check-slug?slug=${encodeURIComponent(slug)}`
      )
        .then((res) => {
          if (!res.valid) setSlugCheck({ status: 'invalid', message: res.message });
          else if (res.available) setSlugCheck({ status: 'available', message: 'Workspace slug is available.' });
          else setSlugCheck({ status: 'taken', message: 'Already taken. Try another slug.' });
        })
        .catch(() => setSlugCheck({ status: 'idle', message: '' }));
    }, 350);
    return () => window.clearTimeout(timer);
  }, [form.organizationSlug]);

  const byCode = useMemo(() => {
    const map = new Map<string, ModuleCatalogItem>();
    catalog.forEach((m) => map.set(m.code, m));
    return map;
  }, [catalog]);

  const toggleModule = (mod: ModuleCatalogItem) => {
    if (mod.core) return;
    setSelected((prev) => {
      const next = new Set(prev);
      if (next.has(mod.code)) {
        const removeDeps = (code: string) => {
          next.delete(code);
          catalog.filter((m) => m.requiresModule === code && next.has(m.code)).forEach((c) => removeDeps(c.code));
        };
        removeDeps(mod.code);
      } else {
        const addDeps = (code: string) => {
          const item = byCode.get(code);
          if (!item) return;
          if (item.requiresModule) addDeps(item.requiresModule);
          next.add(code);
        };
        addDeps(mod.code);
      }
      return Array.from(next);
    });
  };

  const estimatedTotal = useMemo(
    () => catalog.filter((m) => m.core || selected.includes(m.code)).reduce((sum, m) => sum + Number(m.monthlyPrice), 0),
    [catalog, selected]
  );

  const passwordValid =
    form.ownerPassword.length >= 8 &&
    /[A-Z]/.test(form.ownerPassword) &&
    /[a-z]/.test(form.ownerPassword) &&
    /\d/.test(form.ownerPassword) &&
    /[^A-Za-z0-9]/.test(form.ownerPassword);

  const update = (key: keyof typeof form, value: string) => {
    setForm((prev) => ({ ...prev, [key]: value }));
    setError('');
  };

  const validateStep = (current: number): string | null => {
    if (current === 1) {
      if (!form.organizationName.trim()) return 'Please enter your organization name.';
      if (form.organizationSlug.length < 3) return 'Workspace slug must be at least 3 characters.';
      if (slugCheck.status === 'taken') return 'That workspace slug is already taken.';
      if (slugCheck.status === 'invalid') return slugCheck.message;
      if (form.gstin.trim() && !/^[0-9A-Z]{8,15}$/i.test(form.gstin.trim())) {
        return 'Tax ID / GSTIN should be 8–15 alphanumeric characters.';
      }
    }
    if (current === 2) {
      if (!form.ownerFirstName.trim()) return 'Please enter your first name.';
      if (!passwordValid) return 'Password must meet all security requirements below.';
    }
    if (current === 3) {
      if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.ownerEmail.trim())) return 'Please enter a valid work email.';
      if (form.phone.replace(/\D/g, '').length < 10) return 'Please enter a valid 10-digit phone number.';
    }
    return null;
  };

  const nextStep = () => {
    const msg = validateStep(step);
    if (msg) {
      setError(msg);
      return;
    }
    setError('');
    setStep((s) => Math.min(5, s + 1));
  };

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    for (let s = 1; s <= 3; s++) {
      const msg = validateStep(s);
      if (msg) {
        setStep(s);
        setError(msg);
        return;
      }
    }
    if (!consentAccepted) {
      setError('Please accept the Terms of Service, Privacy Policy, and Refund Policy to continue.');
      return;
    }
    if (paymentMode === 'razorpay' && !capabilities.razorpayLive) {
      setError('Razorpay is not configured on the server yet. Select 14-day free trial or configure Razorpay keys.');
      return;
    }

    setError('');
    setSubmitting(true);
    let workspaceCreated = false;
    try {
      await register({
        organizationName: form.organizationName.trim(),
        organizationSlug: form.organizationSlug.trim().toLowerCase(),
        ownerFirstName: form.ownerFirstName.trim(),
        ownerLastName: form.ownerLastName.trim(),
        ownerEmail: form.ownerEmail.trim(),
        ownerPassword: form.ownerPassword,
        selectedModules: selected,
        currency: form.currency,
        industry: form.industry.trim() || undefined,
        gstin: form.gstin.trim() || undefined,
        phone: form.phone.trim() || undefined,
        city: form.city.trim() || undefined,
        consentAccepted: true,
        policyVersion: '2026-12-27',
      } as Parameters<typeof register>[0]);
      workspaceCreated = true;

      if (paymentMode === 'razorpay') {
        const order = await apiRequest<{
          order_id: string;
          amount: number;
          currency: string;
          key_id: string;
        }>('/api/v1/billing/razorpay/create-order', {
          method: 'POST',
          body: JSON.stringify({ billingCycle: 'MONTHLY' }),
        });
        const rzpRes = await openRazorpayCheckout({
          keyId: order.key_id,
          orderId: order.order_id,
          amountPaise: order.amount,
          currency: order.currency,
          name: 'NexERP',
          description: `${form.organizationName.trim()} — Monthly Subscription`,
          prefillEmail: form.ownerEmail.trim(),
          prefillName: `${form.ownerFirstName} ${form.ownerLastName}`.trim(),
        });
        await apiRequest('/api/v1/billing/razorpay/verify-payment', {
          method: 'POST',
          body: JSON.stringify(rzpRes),
        });
      }

      navigate('/app');
    } catch (err) {
      if (workspaceCreated) {
        // HIGH-11: Do not trap user on Step 5 after workspace creation; send them to Modules & Billing to retry payment
        navigate('/app/modules', {
          state: {
            paymentNotice:
              err instanceof PaymentCancelledError
                ? 'Workspace created. Payment was cancelled — you can complete payment anytime below.'
                : 'Workspace created. Payment could not be completed yet — please retry below.',
          },
        });
        return;
      }
      setError(err instanceof Error ? err.message : 'Registration failed');
    } finally {
      setSubmitting(false);
    }
  };

  const inputClass =
    'mt-1.5 w-full rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2.5 text-[13.5px] text-[#0E0F10] placeholder:text-[#8E9399] transition focus:border-[#0F4C3A] focus:bg-white focus:outline-none focus:ring-2 focus:ring-[#0F4C3A]/15';
  const labelClass = 'block text-[12px] font-medium text-[#373B40]';

  return (
    <div
      className="flex min-h-screen flex-col bg-[#F5F2EB] text-[#0E0F10]"
      style={{
        backgroundImage:
          'linear-gradient(to right, rgba(14,15,16,0.05) 1px, transparent 1px), linear-gradient(to bottom, rgba(14,15,16,0.05) 1px, transparent 1px)',
        backgroundSize: '64px 64px',
      }}
    >
      <header className="border-b border-[#0E0F10]/10 bg-[#F5F2EB]/90 backdrop-blur-md">
        <div className="mx-auto flex h-16 max-w-6xl items-center justify-between px-6 sm:px-8">
          <Link to="/" className="inline-flex items-center gap-2.5 text-[15px] font-semibold tracking-[-0.025em]">
            <BrandMark size={20} />
            <span>NexERP</span>
          </Link>
          <Link to="/" className="inline-flex items-center gap-1.5 text-[13px] font-medium text-[#4B5056] hover:text-[#0E0F10]">
            <ArrowLeft className="h-3.5 w-3.5" /> Back to overview
          </Link>
        </div>
      </header>

      <main className="mx-auto flex w-full max-w-3xl flex-1 flex-col justify-center px-4 py-10 sm:px-6">
        {/* Clean 5-step progress indicator */}
        <ol className="mb-6 flex items-center justify-between gap-2">
          {STEPS.map((s) => {
            const done = step > s.id;
            const active = step === s.id;
            return (
              <li key={s.id} className="flex flex-1 items-center gap-2">
                <button
                  type="button"
                  onClick={() => s.id < step && setStep(s.id)}
                  className={`flex items-center gap-2 text-left transition ${s.id < step ? 'cursor-pointer' : 'cursor-default'}`}
                >
                  <span
                    className={`flex h-6 w-6 shrink-0 items-center justify-center rounded-full font-mono text-[11px] font-semibold transition ${
                      done
                        ? 'bg-[#0F4C3A] text-white'
                        : active
                          ? 'bg-[#0E0F10] text-white'
                          : 'bg-[#E5E2DC] text-[#6B7076]'
                    }`}
                  >
                    {done ? <Check className="h-3.5 w-3.5 stroke-[3]" /> : s.id}
                  </span>
                  <span
                    className={`hidden text-xs font-medium sm:inline ${
                      active ? 'text-[#0E0F10]' : done ? 'text-[#0F4C3A]' : 'text-[#6B7076]'
                    }`}
                  >
                    {s.title}
                  </span>
                </button>
                {s.id < STEPS.length && <span className={`h-[1px] flex-1 ${done ? 'bg-[#0F4C3A]' : 'bg-[#D4D0C7]'}`} />}
              </li>
            );
          })}
        </ol>

        <div className="overflow-hidden rounded-xl border border-[#D4D0C7] bg-white p-7 shadow-[0_18px_50px_-24px_rgba(14,15,16,0.12)] sm:p-9">
          <form onSubmit={handleSubmit}>
              {error && (
                <div className="mb-5 flex items-center gap-2 rounded-md border border-[#E6C5C5] bg-[#F9ECEC] px-3.5 py-2.5 text-[13px] text-[#8C2323]">
                  <AlertCircle className="h-4 w-4 shrink-0" />
                  <span>{error}</span>
                </div>
              )}

              {/* STEP 1: BUSINESS DETAILS */}
              {step === 1 && (
                <div className="space-y-5">
                  <div>
                    <p className="font-mono text-[10.5px] uppercase tracking-[0.14em] text-[#0F4C3A]">Step 1 of 5</p>
                    <h1 className="mt-1 font-display text-2xl font-semibold tracking-[-0.02em]">Business details</h1>
                    <p className="mt-1 text-sm text-[#6B7076]">Tell us about the organization you're setting up.</p>
                  </div>

                  <div>
                    <label className={labelClass}>Organization name</label>
                    <input
                      required
                      value={form.organizationName}
                      onChange={(e) => {
                        const val = e.target.value;
                        setForm((prev) => ({
                          ...prev,
                          organizationName: val,
                          organizationSlug: slugTouched ? prev.organizationSlug : slugify(val),
                        }));
                        setError('');
                      }}
                      placeholder="Acme Traders Pvt Ltd"
                      className={inputClass}
                    />
                  </div>

                  <div>
                    <label className={labelClass}>Workspace slug (verified live)</label>
                    <input
                      required
                      value={form.organizationSlug}
                      onChange={(e) => {
                        setSlugTouched(true);
                        update('organizationSlug', slugify(e.target.value));
                      }}
                      placeholder="acme-traders"
                      className={`${inputClass} font-mono`}
                    />
                    {slugCheck.status !== 'idle' && (
                      <p
                        className={`mt-1.5 font-mono text-[11px] ${
                          slugCheck.status === 'available'
                            ? 'text-[#0F4C3A]'
                            : slugCheck.status === 'checking'
                              ? 'text-[#6B7076]'
                              : 'text-[#9F2B23]'
                        }`}
                      >
                        {slugCheck.message}
                      </p>
                    )}
                  </div>

                  <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                    <div>
                      <label className={labelClass}>Industry</label>
                      <select value={form.industry} onChange={(e) => update('industry', e.target.value)} className={inputClass}>
                        <option>Distribution &amp; Wholesale</option>
                        <option>Retail &amp; E-commerce</option>
                        <option>Manufacturing</option>
                        <option>Logistics &amp; Warehousing</option>
                        <option>Services &amp; Agency</option>
                      </select>
                    </div>
                    <div>
                      <label className={labelClass}>GSTIN / Tax ID (optional)</label>
                      <input
                        value={form.gstin}
                        onChange={(e) => update('gstin', e.target.value.toUpperCase())}
                        placeholder="27AABCU9603R1ZM"
                        className={`${inputClass} font-mono`}
                      />
                    </div>
                  </div>
                </div>
              )}

              {/* STEP 2: PERSONAL DETAILS */}
              {step === 2 && (
                <div className="space-y-5">
                  <div>
                    <p className="font-mono text-[10.5px] uppercase tracking-[0.14em] text-[#0F4C3A]">Step 2 of 5</p>
                    <h1 className="mt-1 font-display text-2xl font-semibold tracking-[-0.02em]">Personal details</h1>
                    <p className="mt-1 text-sm text-[#6B7076]">Create the primary owner account for this workspace.</p>
                  </div>

                  <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                    <div>
                      <label className={labelClass}>First name</label>
                      <input required value={form.ownerFirstName} onChange={(e) => update('ownerFirstName', e.target.value)} className={inputClass} />
                    </div>
                    <div>
                      <label className={labelClass}>Last name</label>
                      <input value={form.ownerLastName} onChange={(e) => update('ownerLastName', e.target.value)} className={inputClass} />
                    </div>
                  </div>

                  <div>
                    <label className={labelClass}>Password</label>
                    <div className="relative">
                      <input
                        type={showPassword ? 'text' : 'password'}
                        required
                        value={form.ownerPassword}
                        onChange={(e) => update('ownerPassword', e.target.value)}
                        className={`${inputClass} pr-10`}
                      />
                      <button
                        type="button"
                        onClick={() => setShowPassword((v) => !v)}
                        aria-label="Toggle password visibility"
                        className="absolute right-3 top-[58%] -translate-y-1/2 text-[#6B7076] hover:text-[#0E0F10]"
                      >
                        {showPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                      </button>
                    </div>
                    <div className="mt-2.5 grid grid-cols-2 gap-1.5 text-[11px]">
                      {[
                        { label: '8+ characters', ok: form.ownerPassword.length >= 8 },
                        { label: 'Uppercase letter', ok: /[A-Z]/.test(form.ownerPassword) },
                        { label: 'Lowercase letter', ok: /[a-z]/.test(form.ownerPassword) },
                        { label: 'Number & symbol', ok: /\d/.test(form.ownerPassword) && /[^A-Za-z0-9]/.test(form.ownerPassword) },
                      ].map((r) => (
                        <span key={r.label} className={`inline-flex items-center gap-1.5 ${r.ok ? 'font-medium text-[#0F4C3A]' : 'text-[#6B7076]'}`}>
                          <span className={`h-1.5 w-1.5 rounded-full ${r.ok ? 'bg-[#0F4C3A]' : 'bg-[#D4D0C7]'}`} />
                          {r.label}
                        </span>
                      ))}
                    </div>
                  </div>
                </div>
              )}

              {/* STEP 3: CONTACT DETAILS */}
              {step === 3 && (
                <div className="space-y-5">
                  <div>
                    <p className="font-mono text-[10.5px] uppercase tracking-[0.14em] text-[#0F4C3A]">Step 3 of 5</p>
                    <h1 className="mt-1 font-display text-2xl font-semibold tracking-[-0.02em]">Contact details</h1>
                    <p className="mt-1 text-sm text-[#6B7076]">Used for sign-in, invoices, and Razorpay payment receipts.</p>
                  </div>

                  <div>
                    <label className={labelClass}>Work email</label>
                    <input type="email" required value={form.ownerEmail} onChange={(e) => update('ownerEmail', e.target.value)} placeholder="you@company.com" className={inputClass} />
                  </div>

                  <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                    <div>
                      <label className={labelClass}>Phone number</label>
                      <input type="tel" required value={form.phone} onChange={(e) => update('phone', e.target.value)} placeholder="+91 98765 43210" className={`${inputClass} font-mono`} />
                    </div>
                    <div>
                      <label className={labelClass}>Billing currency</label>
                      <select value={form.currency} onChange={(e) => update('currency', e.target.value)} className={`${inputClass} font-mono`}>
                        <option value="INR">INR (₹)</option>
                        <option value="USD">USD ($)</option>
                        <option value="EUR">EUR (€)</option>
                        <option value="GBP">GBP (£)</option>
                      </select>
                    </div>
                  </div>

                  <div>
                    <label className={labelClass}>City (optional)</label>
                    <input value={form.city} onChange={(e) => update('city', e.target.value)} placeholder="Mumbai" className={inputClass} />
                  </div>
                </div>
              )}

              {/* STEP 4: SELECT SERVICES */}
              {step === 4 && (
                <div className="space-y-4">
                  <div className="flex flex-wrap items-end justify-between gap-2">
                    <div>
                      <p className="font-mono text-[10.5px] uppercase tracking-[0.14em] text-[#0F4C3A]">Step 4 of 5</p>
                      <h1 className="mt-1 font-display text-2xl font-semibold tracking-[-0.02em]">Select services</h1>
                    </div>
                    <div className="text-right font-mono">
                      <span className="text-[10px] uppercase text-[#6B7076]">Estimated total</span>
                      <div className="text-xl font-semibold text-[#0F4C3A]">{formatUsdInCurrency(estimatedTotal, form.currency)}<span className="text-xs font-normal text-[#6B7076]">/mo</span></div>
                    </div>
                  </div>

                  <div className="flex flex-wrap gap-2">
                    {[
                      { label: 'Wholesale', codes: ['PLATFORM', 'INVENTORY', 'WAREHOUSES', 'PROCUREMENT', 'SALES', 'INVOICING'] },
                      { label: 'Retail', codes: ['PLATFORM', 'INVENTORY', 'SALES', 'INVOICING'] },
                      { label: 'Full Finance', codes: ['PLATFORM', 'INVENTORY', 'SALES', 'INVOICING', 'ACCOUNTING', 'AUDIT'] },
                    ].map((b) => (
                      <button
                        type="button"
                        key={b.label}
                        onClick={() => setSelected(b.codes.filter((c) => c === 'PLATFORM' || byCode.has(c)))}
                        className="rounded-md border border-[#D4D0C7] px-3 py-1 text-xs font-medium text-[#373B40] transition hover:border-[#0F4C3A] hover:text-[#0F4C3A]"
                      >
                        {b.label}
                      </button>
                    ))}
                  </div>

                  <div className="max-h-[300px] divide-y divide-[#EFECE6] overflow-y-auto border-y border-[#E5E2DC]">
                    {loadingCatalog ? (
                      <p className="py-6 text-center text-xs text-[#6B7076]">Loading live module catalog...</p>
                    ) : (
                      catalog.map((mod) => {
                        const checked = mod.core || selected.includes(mod.code);
                        return (
                          <button
                            type="button"
                            key={mod.code}
                            onClick={() => toggleModule(mod)}
                            disabled={mod.core}
                            className="flex w-full items-center justify-between gap-3 py-3 text-left transition hover:bg-[#FAF9F6]"
                          >
                            <div className="flex items-center gap-3">
                              <span
                                className={`flex h-4 w-4 shrink-0 items-center justify-center rounded border ${
                                  checked ? 'border-[#0F4C3A] bg-[#0F4C3A] text-white' : 'border-[#D4D0C7]'
                                }`}
                              >
                                {mod.core ? <Lock className="h-2.5 w-2.5" /> : checked ? <Check className="h-3 w-3 stroke-[3]" /> : null}
                              </span>
                              <div>
                                <div className="text-sm font-medium text-[#0E0F10]">{mod.name}</div>
                                {mod.requiresModule && (
                                  <div className="font-mono text-[10px] text-[#6B7076]">Requires {mod.requiresModule}</div>
                                )}
                              </div>
                            </div>
                            <span className="font-mono text-xs tabular-nums text-[#373B40]">
                              {mod.monthlyPrice === 0 ? 'Free' : `${formatUsdInCurrency(mod.monthlyPrice, form.currency)}/mo`}
                            </span>
                          </button>
                        );
                      })
                    )}
                  </div>
                </div>
              )}

              {/* STEP 5: PAYMENT METHOD (RAZORPAY ONLY) */}
              {step === 5 && (
                <div className="space-y-5">
                  <div>
                    <p className="font-mono text-[10.5px] uppercase tracking-[0.14em] text-[#0F4C3A]">Step 5 of 5</p>
                    <h1 className="mt-1 font-display text-2xl font-semibold tracking-[-0.02em]">Payment method</h1>
                    <p className="mt-1 text-sm text-[#6B7076]">Review your plan and choose how to activate your workspace.</p>
                  </div>

                  <div className="flex items-center justify-between border-y border-[#E5E2DC] py-3.5 text-sm">
                    <span className="text-[#4B5056]">{form.organizationName} · {selected.length} modules</span>
                    <div className="text-right">
                      <span className="font-mono font-semibold text-[#0E0F10]">{formatUsdInCurrency(estimatedTotal, form.currency)}/mo</span>
                      {fxReady >= 0 && formatFxDisclosure(form.currency) && (
                        <p className="font-mono text-[10px] text-[#8E9399]">{formatFxDisclosure(form.currency)}</p>
                      )}
                    </div>
                  </div>

                  <div className="space-y-2.5">
                    <label
                      className={`flex cursor-pointer items-start gap-3 rounded-lg border p-4 transition ${
                        paymentMode === 'trial' ? 'border-[#0F4C3A] bg-[#ECF3F0]/50' : 'border-[#E5E2DC] hover:border-[#D4D0C7]'
                      }`}
                    >
                      <input type="radio" checked={paymentMode === 'trial'} onChange={() => setPaymentMode('trial')} className="mt-1 accent-[#0F4C3A]" />
                      <div>
                        <div className="flex items-center gap-2 text-sm font-semibold text-[#0E0F10]">
                          <ShieldCheck className="h-4 w-4 text-[#0F4C3A]" />
                          Start 14-day free trial
                        </div>
                        <p className="mt-0.5 text-xs text-[#4B5056]">No card charged today. Creates your real workspace in PostgreSQL immediately.</p>
                      </div>
                    </label>

                    <label
                      className={`flex cursor-pointer items-start gap-3 rounded-lg border p-4 transition ${
                        paymentMode === 'razorpay' ? 'border-[#0F4C3A] bg-[#ECF3F0]/50' : 'border-[#E5E2DC] hover:border-[#D4D0C7]'
                      }`}
                    >
                      <input type="radio" checked={paymentMode === 'razorpay'} onChange={() => setPaymentMode('razorpay')} className="mt-1 accent-[#0F4C3A]" />
                      <div className="flex-1">
                        <div className="flex flex-wrap items-center justify-between gap-2">
                          <span className="flex items-center gap-2 text-sm font-semibold text-[#0E0F10]">
                            <CreditCard className="h-4 w-4 text-[#0F4C3A]" />
                            Razorpay (UPI · Cards · NetBanking)
                          </span>
                          <span
                            className={`rounded-full px-2 py-0.5 font-mono text-[10px] font-medium ${
                              capabilities.razorpayLive ? 'bg-[#E3F5EB] text-[#11643A]' : 'bg-[#FEF3E6] text-[#9A4A06]'
                            }`}
                          >
                            {capabilities.razorpayLive ? 'LIVE' : 'KEYS REQUIRED'}
                          </span>
                        </div>
                        <p className="mt-0.5 text-xs text-[#4B5056]">
                          {capabilities.razorpayLive
                            ? 'Opens Razorpay secure checkout immediately after registration and verifies payment server-side.'
                            : 'Online payments are temporarily unavailable. Please start a 14-day free trial.'}
                        </p>
                      </div>
                    </label>
                  </div>

                  <label className="flex cursor-pointer items-start gap-2.5 pt-1 text-xs leading-relaxed text-[#4B5056]">
                    <input
                      type="checkbox"
                      checked={consentAccepted}
                      onChange={(e) => { setConsentAccepted(e.target.checked); setError(''); }}
                      className="mt-0.5 accent-[#0F4C3A]"
                    />
                    <span>
                      I agree to the{' '}
                      <Link to="/terms" target="_blank" className="font-medium text-[#0F4C3A] underline underline-offset-2">
                        Terms of Service
                      </Link>
                      ,{' '}
                      <Link to="/privacy" target="_blank" className="font-medium text-[#0F4C3A] underline underline-offset-2">
                        Privacy Policy
                      </Link>
                      , and{' '}
                      <Link to="/refund" target="_blank" className="font-medium text-[#0F4C3A] underline underline-offset-2">
                        Refund &amp; Cancellation Policy
                      </Link>
                      .
                    </span>
                  </label>
                </div>
              )}

              {/* Navigation buttons */}
              <div className="mt-8 flex items-center justify-between border-t border-[#EFECE6] pt-5">
                {step > 1 ? (
                  <button
                    type="button"
                    onClick={() => { setError(''); setStep((s) => s - 1); }}
                    className="inline-flex items-center gap-1.5 rounded-md border border-[#D4D0C7] px-4 py-2.5 text-xs font-medium text-[#0E0F10] hover:bg-[#FAF9F6]"
                  >
                    <ArrowLeft className="h-3.5 w-3.5" /> Back
                  </button>
                ) : (
                  <Link to="/login" className="text-xs font-medium text-[#0F4C3A] hover:underline">
                    Already have an account?
                  </Link>
                )}

                {step < 5 ? (
                  <button
                    type="button"
                    onClick={nextStep}
                    className="inline-flex items-center gap-1.5 rounded-md bg-[#0F4C3A] px-5 py-2.5 text-xs font-semibold text-white transition hover:bg-[#0B3A2C]"
                  >
                    Continue <ArrowRight className="h-3.5 w-3.5" />
                  </button>
                ) : (
                  <button
                    type="submit"
                    disabled={submitting || !consentAccepted || (paymentMode === 'razorpay' && !capabilities.razorpayLive)}
                    className="inline-flex items-center gap-1.5 rounded-md bg-[#0F4C3A] px-5 py-2.5 text-xs font-semibold text-white transition hover:bg-[#0B3A2C] disabled:opacity-50"
                  >
                    {submitting
                      ? 'Creating workspace...'
                      : paymentMode === 'razorpay'
                        ? `Create & pay ${formatUsdInCurrency(estimatedTotal, form.currency)}`
                        : 'Start 14-day free trial'}
                    {!submitting && <ArrowRight className="h-3.5 w-3.5" />}
                  </button>
                )}
              </div>
            </form>
        </div>
      </main>
    </div>
  );
}
