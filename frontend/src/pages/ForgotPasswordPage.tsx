import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { ArrowLeft, MailCheck } from 'lucide-react';
import { apiRequest } from '../api/client';
import { BrandMark } from '../components/BrandMark';

export function ForgotPasswordPage() {
  const [tenantSlug, setTenantSlug] = useState('');
  const [email, setEmail] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [sentMessage, setSentMessage] = useState('');

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      const res = await apiRequest<{ message: string }>('/api/v1/auth/forgot-password', {
        method: 'POST',
        body: JSON.stringify({ tenantSlug: tenantSlug.trim(), email: email.trim() }),
      });
      setSentMessage(res.message);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to send reset link');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="flex min-h-screen flex-col bg-[#F8F7F4] bg-architectural-grid text-[#111315]">
      <header className="px-6 py-5 sm:px-8">
        <div className="mx-auto flex max-w-5xl items-center justify-between">
          <Link to="/" className="inline-flex items-center gap-2.5 text-[16px] font-semibold tracking-[-0.025em] text-[#111315]">
            <BrandMark />
            <span>NexERP</span>
          </Link>
          <Link to="/login" className="inline-flex items-center gap-1.5 text-[13px] font-medium text-[#4B5056] hover:text-[#111315]">
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to sign in
          </Link>
        </div>
      </header>

      <main className="flex flex-1 items-center justify-center px-4 py-10">
        <div className="w-full max-w-md rounded-xl border border-[#D4D0C7] bg-white p-8 shadow-[0_18px_50px_-24px_rgba(17,19,21,0.14)]">
          <p className="font-mono text-[10.5px] uppercase tracking-[0.14em] text-[#0F4C3A]">
            Account Recovery
          </p>
          <h1 className="mt-2 font-display text-2xl font-semibold tracking-[-0.02em] text-[#111315]">
            Reset your password
          </h1>
          <p className="mt-1.5 text-sm text-[#6B7076]">
            Enter your organization slug and email. We will issue a single-use 30-minute reset link.
          </p>

          {sentMessage ? (
            <div className="mt-6 rounded-lg border border-[#7EC4AC]/60 bg-[#ECF3F0] p-4 text-sm text-[#0F4C3A]">
              <div className="flex items-start gap-2.5">
                <MailCheck className="mt-0.5 h-4 w-4 shrink-0" />
                <div>
                  <p className="font-medium">{sentMessage}</p>
                  <p className="mt-1 text-xs text-[#2B6251]">
                    In local development, check the backend console log for the generated <span className="font-mono">/reset-password?token=...</span> link.
                  </p>
                </div>
              </div>
              <Link to="/login" className="mt-4 inline-block text-xs font-semibold text-[#0F4C3A] hover:underline">
                Return to sign in
              </Link>
            </div>
          ) : (
            <form onSubmit={handleSubmit} className="mt-6 space-y-4">
              {error && (
                <div className="rounded-md border border-[#E6C5C5] bg-[#F9ECEC] px-3.5 py-2.5 text-sm text-[#8C2323]">
                  {error}
                </div>
              )}
              <div>
                <label className="block text-xs font-medium text-[#373B40]">Organization slug</label>
                <input
                  required
                  value={tenantSlug}
                  onChange={(e) => setTenantSlug(e.target.value)}
                  placeholder="acme-corp"
                  className="mt-1.5 w-full rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 font-mono text-sm focus:border-[#0F4C3A] focus:bg-white focus:outline-none focus:ring-2 focus:ring-[#0F4C3A]/20"
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-[#373B40]">Email address</label>
                <input
                  type="email"
                  required
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  placeholder="you@company.com"
                  className="mt-1.5 w-full rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 text-sm focus:border-[#0F4C3A] focus:bg-white focus:outline-none focus:ring-2 focus:ring-[#0F4C3A]/20"
                />
              </div>
              <button
                type="submit"
                disabled={submitting}
                className="w-full rounded-md bg-[#0F4C3A] px-4 py-2.5 text-sm font-semibold text-white transition-colors hover:bg-[#0B3A2C] disabled:opacity-60"
              >
                {submitting ? 'Sending...' : 'Send reset link'}
              </button>
            </form>
          )}
        </div>
      </main>
    </div>
  );
}
