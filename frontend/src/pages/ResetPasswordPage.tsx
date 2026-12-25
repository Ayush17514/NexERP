import { useState, type FormEvent } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { ArrowLeft, CheckCircle2 } from 'lucide-react';
import { apiRequest } from '../api/client';
import { BrandMark } from '../components/BrandMark';

export function ResetPasswordPage() {
  const [searchParams] = useSearchParams();
  const [token, setToken] = useState(searchParams.get('token') ?? '');
  const [newPassword, setNewPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [done, setDone] = useState(false);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      await apiRequest('/api/v1/auth/reset-password', {
        method: 'POST',
        body: JSON.stringify({ token: token.trim(), newPassword }),
      });
      setDone(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to reset password');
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
            Security
          </p>
          <h1 className="mt-2 font-display text-2xl font-semibold tracking-[-0.02em] text-[#111315]">
            Choose a new password
          </h1>

          {done ? (
            <div className="mt-6 rounded-lg border border-[#7EC4AC]/60 bg-[#ECF3F0] p-4 text-sm text-[#0F4C3A]">
              <div className="flex items-start gap-2.5">
                <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
                <p className="font-medium">Your password has been updated and your account is unlocked.</p>
              </div>
              <Link to="/login" className="mt-4 inline-block rounded-md bg-[#0F4C3A] px-4 py-2 text-xs font-semibold text-white hover:bg-[#0B3A2C]">
                Sign in now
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
                <label className="block text-xs font-medium text-[#373B40]">Reset token</label>
                <input
                  required
                  value={token}
                  onChange={(e) => setToken(e.target.value)}
                  placeholder="Paste token from email"
                  className="mt-1.5 w-full rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 font-mono text-xs focus:border-[#0F4C3A] focus:bg-white focus:outline-none focus:ring-2 focus:ring-[#0F4C3A]/20"
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-[#373B40]">New password</label>
                <input
                  type="password"
                  required
                  minLength={8}
                  value={newPassword}
                  onChange={(e) => setNewPassword(e.target.value)}
                  placeholder="Upper, lower, number, and symbol"
                  className="mt-1.5 w-full rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 text-sm focus:border-[#0F4C3A] focus:bg-white focus:outline-none focus:ring-2 focus:ring-[#0F4C3A]/20"
                />
              </div>
              <button
                type="submit"
                disabled={submitting}
                className="w-full rounded-md bg-[#0F4C3A] px-4 py-2.5 text-sm font-semibold text-white transition-colors hover:bg-[#0B3A2C] disabled:opacity-60"
              >
                {submitting ? 'Updating...' : 'Update password'}
              </button>
            </form>
          )}
        </div>
      </main>
    </div>
  );
}
