import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { ArrowLeft, CheckCircle2, Loader2, XCircle } from 'lucide-react';
import { apiRequest } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { BrandLogo } from '../components/BrandMark';

type VerifyStatus = 'idle' | 'verifying' | 'verified' | 'error';

export function VerifyEmailPage() {
  const [searchParams] = useSearchParams();
  const initialToken = searchParams.get('token')?.trim() ?? '';
  const { user, refreshMe } = useAuth();

  const [token, setToken] = useState(initialToken);
  const [status, setStatus] = useState<VerifyStatus>(initialToken ? 'verifying' : 'idle');
  const [error, setError] = useState('');
  const attemptedRef = useRef(false);

  const verifyToken = useCallback(async (rawToken: string) => {
    const cleaned = rawToken.trim();
    if (!cleaned) return;
    setError('');
    setStatus('verifying');
    try {
      const isOtp = Boolean(user) && /^\d{6}$/.test(cleaned);
      await apiRequest(
        isOtp ? '/api/v1/auth/verify-email-otp' : '/api/v1/auth/verify-email',
        {
          method: 'POST',
          body: JSON.stringify(isOtp ? { code: cleaned } : { token: cleaned }),
        }
      );
      setStatus('verified');
      if (user) {
        refreshMe().catch(() => {});
      }
    } catch (err) {
      setStatus('error');
      setError(err instanceof Error ? err.message : 'Unable to verify email address');
    }
  }, [user, refreshMe]);

  useEffect(() => {
    if (initialToken && !attemptedRef.current) {
      attemptedRef.current = true;
      void verifyToken(initialToken);
    }
  }, [initialToken, verifyToken]);

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    void verifyToken(token);
  };

  return (
    <div className="flex min-h-screen flex-col bg-[#F8F7F4] bg-architectural-grid text-[#111315]">
      <header className="px-6 py-5 sm:px-8">
        <div className="mx-auto flex max-w-5xl items-center justify-between">
          <Link to="/" className="inline-flex items-center focus:outline-none">
            <BrandLogo height={24} />
          </Link>
          <Link
            to={user ? '/app' : '/login'}
            className="inline-flex items-center gap-1.5 text-[13px] font-medium text-[#4B5056] hover:text-[#111315]"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            {user ? 'Back to workspace' : 'Back to sign in'}
          </Link>
        </div>
      </header>

      <main className="flex flex-1 items-center justify-center px-4 py-10">
        <div className="w-full max-w-md rounded-xl border border-[#D4D0C7] bg-white p-8 shadow-[0_18px_50px_-24px_rgba(17,19,21,0.14)]">
          <p className="font-mono text-[10.5px] uppercase tracking-[0.14em] text-[#0F4C3A]">
            Security
          </p>
          <h1 className="mt-2 font-display text-2xl font-semibold tracking-[-0.02em] text-[#111315]">
            Email verification
          </h1>

          {status === 'verifying' && (
            <div className="mt-6 flex items-center gap-3 rounded-lg border border-[#E5E2DC] bg-[#FAF9F6] p-4 text-sm text-[#373B40]">
              <Loader2 className="h-4 w-4 shrink-0 animate-spin text-[#0F4C3A]" />
              <p>Verifying your email address...</p>
            </div>
          )}

          {status === 'verified' && (
            <div className="mt-6 rounded-lg border border-[#7EC4AC]/60 bg-[#ECF3F0] p-4 text-sm text-[#0F4C3A]">
              <div className="flex items-start gap-2.5">
                <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
                <div>
                  <p className="font-medium">Your email address is verified.</p>
                  <p className="mt-1 text-xs text-[#0F4C3A]/80">
                    Your account is now confirmed for security alerts and workspace recovery.
                  </p>
                </div>
              </div>
              <Link
                to={user ? '/app' : '/login'}
                className="mt-4 inline-block rounded-md bg-[#0F4C3A] px-4 py-2 text-xs font-semibold text-white hover:bg-[#0B3A2C]"
              >
                {user ? 'Go to workspace' : 'Sign in now'}
              </Link>
            </div>
          )}

          {(status === 'idle' || status === 'error') && (
            <form onSubmit={handleSubmit} className="mt-6 space-y-4">
              {status === 'error' && (
                <div className="flex items-start gap-2.5 rounded-md border border-[#E6C5C5] bg-[#F9ECEC] px-3.5 py-2.5 text-sm text-[#8C2323]">
                  <XCircle className="mt-0.5 h-4 w-4 shrink-0" />
                  <span>{error}</span>
                </div>
              )}
              <p className="text-sm text-[#4B5056]">
                {status === 'error'
                  ? 'This link may have expired or already been used. You can paste a newer token below or request a fresh link from inside your workspace.'
                  : 'Paste the verification token from your email to confirm your address.'}
              </p>
              <div>
                <label className="block text-xs font-medium text-[#373B40]">Verification token</label>
                <input
                  required
                  value={token}
                  onChange={(e) => setToken(e.target.value)}
                  placeholder="Paste token from email"
                  className="mt-1.5 w-full rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 font-mono text-xs focus:border-[#0F4C3A] focus:bg-white focus:outline-none focus:ring-2 focus:ring-[#0F4C3A]/20"
                />
              </div>
              <button
                type="submit"
                className="w-full rounded-md bg-[#0F4C3A] px-4 py-2.5 text-sm font-semibold text-white transition-colors hover:bg-[#0B3A2C]"
              >
                Verify email
              </button>
            </form>
          )}
        </div>
      </main>
    </div>
  );
}
