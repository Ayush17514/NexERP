import { useEffect, useMemo, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ArrowLeft, ArrowRight, Check, Lock } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { apiRequest } from '../api/client';
import { formatMoney } from '../utils/currency';
import { BrandMark } from '../components/BrandMark';
import type { ModuleCatalogItem } from '../types';

export function RegisterPage() {
  const { register } = useAuth();
  const navigate = useNavigate();
  const [catalog, setCatalog] = useState<ModuleCatalogItem[]>([]);
  const [selected, setSelected] = useState<string[]>(['PLATFORM', 'INVENTORY']);
  const [form, setForm] = useState({
    organizationName: '',
    organizationSlug: '',
    ownerFirstName: '',
    ownerLastName: '',
    ownerEmail: '',
    ownerPassword: '',
    currency: 'USD',
  });
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    apiRequest<ModuleCatalogItem[]>('/api/v1/modules/catalog')
      .then((items) => setCatalog(items))
      .catch(() => {
        // Fallback if backend isn't up yet
      });
  }, []);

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
        // Also remove any selected modules that depend on this one
        const removeDependents = (code: string) => {
          next.delete(code);
          catalog
            .filter((m) => m.requiresModule === code && next.has(m.code))
            .forEach((child) => removeDependents(child.code));
        };
        removeDependents(mod.code);
      } else {
        // Auto-include prerequisite modules
        const addWithDeps = (code: string) => {
          const item = byCode.get(code);
          if (!item) return;
          if (item.requiresModule) addWithDeps(item.requiresModule);
          next.add(code);
        };
        addWithDeps(mod.code);
      }
      return Array.from(next);
    });
  };

  const estimatedTotal = useMemo(() => {
    return catalog
      .filter((m) => m.core || selected.includes(m.code))
      .reduce((sum, m) => sum + Number(m.monthlyPrice), 0);
  }, [catalog, selected]);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      await register({ ...form, selectedModules: selected });
      navigate('/app');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Registration failed');
    } finally {
      setSubmitting(false);
    }
  };

  const update = (key: keyof typeof form, value: string) => {
    setForm((prev) => ({ ...prev, [key]: value }));
  };

  return (
    <div className="flex min-h-screen flex-col bg-[#F8F7F4] bg-architectural-grid text-[#111315]">
      <header className="px-6 py-5 sm:px-8">
        <div className="mx-auto flex max-w-6xl items-center justify-between">
          <Link
            to="/"
            className="inline-flex items-center gap-2.5 rounded text-[16px] font-semibold tracking-[-0.025em] text-[#111315] focus:outline-none focus-visible:ring-2 focus-visible:ring-[#0F4C3A] focus-visible:ring-offset-2"
          >
            <BrandMark />
            <span>NexERP</span>
          </Link>
          <Link
            to="/"
            className="inline-flex items-center gap-1.5 text-[13px] font-medium text-[#4B5056] transition-colors hover:text-[#111315]"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to overview
          </Link>
        </div>
      </header>

      <main className="flex flex-1 items-center justify-center px-4 py-8 sm:px-6">
        <div className="grid w-full max-w-5xl grid-cols-1 overflow-hidden rounded-xl border border-[#D4D0C7] bg-white shadow-[0_18px_50px_-24px_rgba(17,19,21,0.14)] lg:grid-cols-12">
          {/* Left: AWS-style Modular Pricing Picker */}
          <div className="flex flex-col justify-between border-b border-[#272A2E] bg-[#111315] p-7 text-[#F8F7F4] lg:col-span-5 lg:border-b-0 lg:border-r lg:p-8">
            <div>
              <p className="font-mono text-[10.5px] uppercase tracking-[0.14em] text-[#7EC4AC]">
                Pay-per-module
              </p>
              <h1 className="mt-2.5 text-[1.6rem] font-semibold leading-[1.15] tracking-[-0.03em] text-white">
                Choose only the modules you need.
              </h1>
              <p className="mt-2 text-[13px] leading-relaxed text-[#A8ADB3]">
                Add or remove apps anytime inside your workspace. Dependencies are selected automatically.
              </p>

              <div className="mt-5">
                <p className="font-mono text-[10px] uppercase tracking-[0.12em] text-[#8E9399]">
                  Starter bundles
                </p>
                <div className="mt-2 flex flex-wrap gap-1.5">
                  {[
                    { label: 'Wholesale', codes: ['PLATFORM', 'INVENTORY', 'WAREHOUSES', 'PROCUREMENT', 'SALES', 'INVOICING'] },
                    { label: 'Retail', codes: ['PLATFORM', 'INVENTORY', 'SALES', 'INVOICING'] },
                    { label: 'Full Finance', codes: ['PLATFORM', 'INVENTORY', 'SALES', 'INVOICING', 'ACCOUNTING', 'AUDIT'] },
                  ].map((bundle) => (
                    <button
                      type="button"
                      key={bundle.label}
                      onClick={() => setSelected(bundle.codes.filter((c) => c === 'PLATFORM' || byCode.has(c)))}
                      className="rounded-md border border-[#2F3439] bg-white/[0.04] px-2.5 py-1 text-[11.5px] font-medium text-[#D2D6DC] transition hover:border-[#7EC4AC]/60 hover:text-white"
                    >
                      {bundle.label}
                    </button>
                  ))}
                </div>
              </div>

              <div className="mt-4 space-y-2">
                {catalog.length === 0 ? (
                  <p className="text-xs text-[#8E9399]">All core modules will be enabled by default.</p>
                ) : (
                  catalog.map((mod) => {
                    const checked = mod.core || selected.includes(mod.code);
                    return (
                      <button
                        type="button"
                        key={mod.code}
                        onClick={() => toggleModule(mod)}
                        disabled={mod.core}
                        className={`flex w-full items-center justify-between gap-3 rounded-lg border px-3.5 py-2.5 text-left transition ${
                          checked
                            ? 'border-[#7EC4AC]/50 bg-[#0F4C3A]/35 text-white'
                            : 'border-[#272A2E] bg-white/[0.02] text-[#A8ADB3] hover:border-white/25 hover:text-white'
                        } ${mod.core ? 'cursor-default' : 'cursor-pointer'}`}
                      >
                        <div className="flex min-w-0 items-center gap-2.5">
                          <span
                            className={`flex h-4 w-4 shrink-0 items-center justify-center rounded border ${
                              checked
                                ? 'border-[#7EC4AC] bg-[#7EC4AC] text-[#111315]'
                                : 'border-[#4B5056]'
                            }`}
                          >
                            {mod.core ? (
                              <Lock className="h-2.5 w-2.5" />
                            ) : checked ? (
                              <Check className="h-3 w-3 stroke-[3]" />
                            ) : null}
                          </span>
                          <div className="min-w-0">
                            <div className="truncate text-[13px] font-medium leading-tight">
                              {mod.name}
                            </div>
                            {mod.requiresModule && (
                              <div className="font-mono text-[9.5px] text-[#8E9399]">
                                Requires {mod.requiresModule}
                              </div>
                            )}
                          </div>
                        </div>
                        <span className="shrink-0 font-mono text-[12px] tabular-nums text-[#E5E2DC]">
                          {mod.monthlyPrice === 0 ? 'Free' : `${formatMoney(mod.monthlyPrice)}/mo`}
                        </span>
                      </button>
                    );
                  })
                )}
              </div>
            </div>

            <div className="mt-6 flex items-baseline justify-between border-t border-[#272A2E] pt-5">
              <div>
                <div className="font-mono text-[10px] uppercase tracking-[0.12em] text-[#8E9399]">
                  Estimated Monthly
                </div>
                <div className="text-[11px] text-[#A8ADB3]">
                  {selected.length} module{selected.length === 1 ? '' : 's'} selected
                </div>
              </div>
              <div className="font-mono text-2xl font-semibold tabular-nums text-[#7EC4AC]">
                {formatMoney(estimatedTotal)}
                <span className="text-xs font-normal text-[#8E9399]">/mo</span>
              </div>
            </div>
          </div>

          {/* Right: Organization & Owner Form */}
          <div className="p-7 lg:col-span-7 lg:p-9">
            <h2 className="text-[1.4rem] font-semibold tracking-[-0.025em] text-[#111315]">
              Create your organization
            </h2>
            <p className="mt-1 text-[13.5px] text-[#6B7076]">
              Set up your isolated NexERP workspace and owner account.
            </p>

            {error && (
              <div className="mt-5 rounded-md border border-[#E6C5C5] bg-[#F9ECEC] px-3.5 py-2.5 text-[13px] text-[#8C2323]">
                {error}
              </div>
            )}

            <form onSubmit={handleSubmit} className="mt-6 space-y-4">
              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                <div>
                  <label className="block text-[12.5px] font-medium text-[#373B40]">
                    Organization name
                  </label>
                  <input
                    required
                    value={form.organizationName}
                    onChange={(e) => update('organizationName', e.target.value)}
                    placeholder="Acme Corp"
                    className="mt-1.5 w-full rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 text-[13.5px] text-[#111315] placeholder:text-[#8E9399] transition-colors focus:border-[#0F4C3A] focus:bg-white focus:outline-none focus:ring-2 focus:ring-[#0F4C3A]/20"
                  />
                </div>
                <div>
                  <label className="block text-[12.5px] font-medium text-[#373B40]">
                    Organization slug
                  </label>
                  <input
                    required
                    value={form.organizationSlug}
                    onChange={(e) =>
                      update(
                        'organizationSlug',
                        e.target.value.toLowerCase().replace(/\s+/g, '-').replace(/[^a-z0-9-]/g, '')
                      )
                    }
                    placeholder="acme-corp"
                    className="mt-1.5 w-full rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 font-mono text-[13px] text-[#111315] placeholder:text-[#8E9399] transition-colors focus:border-[#0F4C3A] focus:bg-white focus:outline-none focus:ring-2 focus:ring-[#0F4C3A]/20"
                  />
                  <p className="mt-1 font-mono text-[10.5px] text-[#6B7076]">
                    Lowercase letters, numbers, hyphens only.
                  </p>
                </div>
              </div>

              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                <div>
                  <label className="block text-[12.5px] font-medium text-[#373B40]">
                    First name
                  </label>
                  <input
                    required
                    value={form.ownerFirstName}
                    onChange={(e) => update('ownerFirstName', e.target.value)}
                    className="mt-1.5 w-full rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 text-[13.5px] text-[#111315] transition-colors focus:border-[#0F4C3A] focus:bg-white focus:outline-none focus:ring-2 focus:ring-[#0F4C3A]/20"
                  />
                </div>
                <div>
                  <label className="block text-[12.5px] font-medium text-[#373B40]">
                    Last name
                  </label>
                  <input
                    value={form.ownerLastName}
                    onChange={(e) => update('ownerLastName', e.target.value)}
                    className="mt-1.5 w-full rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 text-[13.5px] text-[#111315] transition-colors focus:border-[#0F4C3A] focus:bg-white focus:outline-none focus:ring-2 focus:ring-[#0F4C3A]/20"
                  />
                </div>
              </div>

              <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
                <div className="sm:col-span-2">
                  <label className="block text-[12.5px] font-medium text-[#373B40]">
                    Owner email
                  </label>
                  <input
                    type="email"
                    required
                    value={form.ownerEmail}
                    onChange={(e) => update('ownerEmail', e.target.value)}
                    className="mt-1.5 w-full rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 text-[13.5px] text-[#111315] transition-colors focus:border-[#0F4C3A] focus:bg-white focus:outline-none focus:ring-2 focus:ring-[#0F4C3A]/20"
                  />
                </div>
                <div>
                  <label className="block text-[12.5px] font-medium text-[#373B40]">
                    Default currency
                  </label>
                  <select
                    value={form.currency}
                    onChange={(e) => update('currency', e.target.value)}
                    className="mt-1.5 w-full rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 font-mono text-[13px] text-[#111315] transition-colors focus:border-[#0F4C3A] focus:bg-white focus:outline-none focus:ring-2 focus:ring-[#0F4C3A]/20"
                  >
                    <option value="USD">USD ($)</option>
                    <option value="INR">INR (₹)</option>
                    <option value="EUR">EUR (€)</option>
                    <option value="GBP">GBP (£)</option>
                  </select>
                </div>
              </div>

              <div>
                <label className="block text-[12.5px] font-medium text-[#373B40]">
                  Password
                </label>
                <input
                  type="password"
                  required
                  minLength={8}
                  value={form.ownerPassword}
                  onChange={(e) => update('ownerPassword', e.target.value)}
                  className="mt-1.5 w-full rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 text-[13.5px] text-[#111315] transition-colors focus:border-[#0F4C3A] focus:bg-white focus:outline-none focus:ring-2 focus:ring-[#0F4C3A]/20"
                />
                <div className="mt-2 grid grid-cols-2 gap-x-3 gap-y-1 text-[11px]">
                  {[
                    { label: '8+ characters', ok: form.ownerPassword.length >= 8 },
                    { label: 'Uppercase letter', ok: /[A-Z]/.test(form.ownerPassword) },
                    { label: 'Lowercase letter', ok: /[a-z]/.test(form.ownerPassword) },
                    { label: 'Number & symbol', ok: /\d/.test(form.ownerPassword) && /[^A-Za-z0-9]/.test(form.ownerPassword) },
                  ].map((rule) => (
                    <span
                      key={rule.label}
                      className={`inline-flex items-center gap-1.5 transition-colors ${
                        rule.ok ? 'font-medium text-[#0F4C3A]' : 'text-[#6B7076]'
                      }`}
                    >
                      <span
                        className={`h-1.5 w-1.5 rounded-full ${
                          rule.ok ? 'bg-[#0F4C3A]' : 'bg-[#D4D0C7]'
                        }`}
                      />
                      {rule.label}
                    </span>
                  ))}
                </div>
              </div>

              <button
                type="submit"
                disabled={submitting}
                className="inline-flex w-full items-center justify-center gap-2 rounded-md bg-[#0F4C3A] px-4 py-2.5 text-[13.5px] font-semibold text-white transition active:scale-[0.98] hover:bg-[#0B3A2C] disabled:opacity-50"
              >
                {submitting
                  ? 'Provisioning workspace...'
                  : `Create workspace (${formatMoney(estimatedTotal)}/mo)`}
                {!submitting && <ArrowRight className="h-4 w-4" />}
              </button>
            </form>

            <p className="mt-6 text-center text-[13px] text-[#6B7076]">
              Already have an account?{' '}
              <Link to="/login" className="font-semibold text-[#0F4C3A] hover:underline">
                Sign in
              </Link>
            </p>
          </div>
        </div>
      </main>
    </div>
  );
}
