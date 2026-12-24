import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ArrowLeft, ArrowRight, Check } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { BrandMark } from '../components/BrandMark';

export function RegisterPage() {
  const { register } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState({
    organizationName: '',
    organizationSlug: '',
    ownerFirstName: '',
    ownerLastName: '',
    ownerEmail: '',
    ownerPassword: '',
  });
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      await register(form);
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
        <div className="mx-auto flex max-w-5xl items-center justify-between">
          <Link
            to="/"
            className="inline-flex items-center gap-2.5 text-[16px] font-semibold tracking-[-0.025em] text-[#111315] rounded focus:outline-none focus-visible:ring-2 focus-visible:ring-[#0F4C3A] focus-visible:ring-offset-2"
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

      <main className="flex flex-1 items-center justify-center px-4 py-10 sm:px-6">
        <div className="grid w-full max-w-4xl grid-cols-1 overflow-hidden rounded-lg border border-[#D4D0C7] bg-white shadow-[0_18px_50px_-24px_rgba(17,19,21,0.14)] md:grid-cols-12">
          {/* Left editorial column */}
          <div className="flex flex-col justify-between border-b border-[#E5E2DC] bg-[#111315] p-8 text-[#F8F7F4] md:col-span-5 md:border-b-0 md:border-r md:p-9">
            <div>
              <p className="font-mono text-[10.5px] uppercase tracking-[0.14em] text-[#7EC4AC]">
                New Organization
              </p>
              <h1 className="mt-4 text-[1.75rem] font-semibold leading-[1.15] tracking-[-0.03em] text-white">
                Provision a dedicated tenant workspace.
              </h1>
              <p className="mt-3 text-[13.5px] leading-[1.6] text-[#A8ADB3]">
                Start with isolated PostgreSQL records, default roles, and gapless document sequences ready from your first order.
              </p>

              <ul className="mt-7 space-y-2.5 text-[13px] text-[#D1D5DB]">
                {[
                  'OWNER, ADMIN, MANAGER & EMPLOYEE roles',
                  'Multi-warehouse stock & movement ledger',
                  'Approval workflows & audit trail enabled',
                ].map((item) => (
                  <li key={item} className="flex items-start gap-2.5">
                    <Check className="mt-0.5 h-3.5 w-3.5 shrink-0 text-[#7EC4AC]" />
                    <span>{item}</span>
                  </li>
                ))}
              </ul>
            </div>

            <div className="mt-8 border-t border-[#272A2E] pt-5 font-mono text-[11px] text-[#8E9399]">
              Already have a workspace? Sign in with your organization slug.
            </div>
          </div>

          {/* Right form column */}
          <div className="p-8 md:col-span-7 md:p-9">
            <h2 className="text-[1.4rem] font-semibold tracking-[-0.025em] text-[#111315]">
              Create your organization
            </h2>
            <p className="mt-1 text-[13.5px] text-[#6B7076]">
              Set up your multi-tenant NexERP workspace and owner account.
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

              <div>
                <label className="block text-[12.5px] font-medium text-[#373B40]">
                  Owner email
                </label>
                <input
                  type="email"
                  required
                  value={form.ownerEmail}
                  onChange={(e) => update('ownerEmail', e.target.value)}
                  placeholder="owner@company.com"
                  className="mt-1.5 w-full rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 text-[13.5px] text-[#111315] placeholder:text-[#8E9399] transition-colors focus:border-[#0F4C3A] focus:bg-white focus:outline-none focus:ring-2 focus:ring-[#0F4C3A]/20"
                />
              </div>

              <div>
                <label className="block text-[12.5px] font-medium text-[#373B40]">
                  Password (min 8 chars)
                </label>
                <input
                  type="password"
                  required
                  minLength={8}
                  value={form.ownerPassword}
                  onChange={(e) => update('ownerPassword', e.target.value)}
                  placeholder="••••••••"
                  className="mt-1.5 w-full rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 text-[13.5px] text-[#111315] placeholder:text-[#8E9399] transition-colors focus:border-[#0F4C3A] focus:bg-white focus:outline-none focus:ring-2 focus:ring-[#0F4C3A]/20"
                />
              </div>

              <button
                type="submit"
                disabled={submitting}
                className="mt-2 inline-flex w-full items-center justify-center gap-2 rounded-md bg-[#0F4C3A] px-4 py-2.5 text-[14px] font-medium text-white transition-colors hover:bg-[#0B3A2C] focus:outline-none focus-visible:ring-2 focus-visible:ring-[#0F4C3A] focus-visible:ring-offset-2 disabled:opacity-50"
              >
                {submitting ? 'Creating workspace...' : 'Register organization'}
                {!submitting && <ArrowRight className="h-4 w-4" />}
              </button>
            </form>

            <p className="mt-6 border-t border-[#ECEAE4] pt-5 text-center text-[13px] text-[#6B7076]">
              Already have an account?{' '}
              <Link
                to="/login"
                className="font-medium text-[#0F4C3A] underline-offset-4 hover:underline"
              >
                Sign in
              </Link>
            </p>
          </div>
        </div>
      </main>
    </div>
  );
}
