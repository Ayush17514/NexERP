import { useEffect, useState } from 'react';
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import {
  Blocks,
  Boxes,
  ClipboardList,
  FileText,
  History,
  Landmark,
  LayoutDashboard,
  LogOut,
  MailWarning,
  Menu,
  ShieldCheck,
  ShoppingCart,
  Target,
  UserCheck,
  Users,
  Warehouse,
  Workflow,
  X,
} from 'lucide-react';
import { apiRequest } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { BrandLogo } from './BrandMark';

const navItems = [
  { to: '/app', label: 'Dashboard', icon: LayoutDashboard, perm: null, mod: 'PLATFORM' },
  { to: '/app/inventory', label: 'Inventory', icon: Boxes, perm: 'inventory.view', mod: 'INVENTORY' },
  { to: '/app/warehouses', label: 'Warehouses', icon: Warehouse, perm: 'warehouses.view', mod: 'WAREHOUSES' },
  { to: '/app/procurement', label: 'Procurement', icon: ClipboardList, perm: 'procurement.view', mod: 'PROCUREMENT' },
  { to: '/app/sales', label: 'Sales Orders', icon: ShoppingCart, perm: 'sales.view', mod: 'SALES' },
  { to: '/app/invoices', label: 'Invoices', icon: FileText, perm: 'invoices.view', mod: 'INVOICING' },
  { to: '/app/accounting', label: 'Accounting', icon: Landmark, perm: 'accounting.view', mod: 'ACCOUNTING' },
  { to: '/app/crm', label: 'CRM Pipeline', icon: Target, perm: 'crm.view', mod: 'CRM' },
  { to: '/app/hr', label: 'HR & People', icon: UserCheck, perm: 'hr.view', mod: 'HR' },
  { to: '/app/automation', label: 'Automation', icon: Workflow, perm: 'automation.view', mod: 'PLATFORM' },
  { to: '/app/users', label: 'Users', icon: Users, perm: 'users.view', mod: 'PLATFORM' },
  { to: '/app/roles', label: 'Roles & RBAC', icon: ShieldCheck, perm: 'roles.view', mod: 'PLATFORM' },
  { to: '/app/audit-logs', label: 'Audit Logs', icon: History, perm: 'audit.view', mod: 'AUDIT' },
  { to: '/app/modules', label: 'Modules & Billing', icon: Blocks, perm: null, mod: 'PLATFORM' },
];

export function Layout() {
  const { user, tenantName, logout, refreshMe, hasPermission, hasModule } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [bannerDismissed, setBannerDismissed] = useState(false);
  const [sendingVerify, setSendingVerify] = useState(false);
  const [verifyingOtp, setVerifyingOtp] = useState(false);
  const [otpCode, setOtpCode] = useState('');
  const [verifySent, setVerifySent] = useState(false);
  const [verifyCooldown, setVerifyCooldown] = useState(0);
  const [verifyError, setVerifyError] = useState('');

  useEffect(() => {
    if (verifyCooldown <= 0) return;
    const timer = window.setTimeout(() => setVerifyCooldown((c) => c - 1), 1000);
    return () => window.clearTimeout(timer);
  }, [verifyCooldown]);

  const handleResendVerification = async () => {
    if (sendingVerify || verifyCooldown > 0) return;
    setSendingVerify(true);
    setVerifyError('');
    try {
      await apiRequest('/api/v1/auth/request-email-verification', { method: 'POST' });
      setVerifySent(true);
      setVerifyCooldown(60);
    } catch (err) {
      setVerifyError(err instanceof Error ? err.message : 'Unable to send verification code');
    } finally {
      setSendingVerify(false);
    }
  };

  const handleVerifyOtp = async (e: React.FormEvent) => {
    e.preventDefault();
    const cleaned = otpCode.replace(/\D/g, '').slice(0, 6);
    if (cleaned.length !== 6) {
      setVerifyError('Enter the 6-digit code from your email.');
      return;
    }
    setVerifyingOtp(true);
    setVerifyError('');
    try {
      await apiRequest('/api/v1/auth/verify-email-otp', {
        method: 'POST',
        body: JSON.stringify({ code: cleaned }),
      });
      setOtpCode('');
      await refreshMe();
    } catch (err) {
      setVerifyError(err instanceof Error ? err.message : 'Invalid or expired code');
    } finally {
      setVerifyingOtp(false);
    }
  };

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  const visibleItems = navItems.filter(
    (item) => (!item.perm || hasPermission(item.perm)) && hasModule(item.mod)
  );

  const sidebarContent = (
    <div className="flex h-full flex-col bg-[#111315] text-[#F8F7F4]">
      {/* Brand header */}
      <div className="flex items-center justify-between border-b border-[#272A2E] px-5 py-5">
        <Link to="/app" className="flex min-w-0 flex-col items-start focus:outline-none">
          <BrandLogo height={24} tone="dark" />
          <div className="mt-1 max-w-full truncate font-mono text-[10.5px] text-[#8E9399]">
            {tenantName || user?.tenantSlug || 'Workspace'}
          </div>
        </Link>
        <button
          type="button"
          aria-label="Close sidebar"
          onClick={() => setSidebarOpen(false)}
          className="rounded p-1 text-[#8E9399] hover:text-white lg:hidden"
        >
          <X className="h-4 w-4" />
        </button>
      </div>

      {/* Navigation */}
      <nav aria-label="Workspace navigation" className="flex-1 space-y-0.5 overflow-y-auto px-3 py-4">
        <div className="mb-2 px-3 font-mono text-[10px] uppercase tracking-[0.12em] text-[#6B7076]">
          Operations
        </div>
        {visibleItems.map(({ to, label, icon: Icon }) => (
          <NavLink
            key={to}
            to={to}
            end={to === '/app'}
            onClick={() => setSidebarOpen(false)}
            className={({ isActive }) =>
              `relative flex items-center gap-3 rounded-md px-3 py-2 text-[13.5px] font-medium transition-colors ${
                isActive
                  ? 'bg-[#0F4C3A] text-white'
                  : 'text-[#B5BBC2] hover:bg-[#1C1F23] hover:text-white'
              }`
            }
          >
            <Icon className="h-4 w-4 shrink-0" />
            <span className="truncate">{label}</span>
          </NavLink>
        ))}
      </nav>

      {/* User Footer */}
      <div className="border-t border-[#272A2E] p-4">
        <div className="mb-3 rounded-md bg-[#181B1F] px-3 py-2.5">
          <div className="truncate text-[12.5px] font-medium text-white">{user?.email}</div>
          <div className="mt-0.5 truncate font-mono text-[10.5px] uppercase tracking-[0.06em] text-[#7EC4AC]">
            {user?.roles.join(' · ') || 'MEMBER'}
          </div>
        </div>
        <button
          type="button"
          onClick={handleLogout}
          className="flex w-full items-center justify-center gap-2 rounded-md border border-[#2C3036] bg-transparent px-3 py-2 text-[13px] font-medium text-[#C7CCD2] transition-colors hover:border-[#3F444C] hover:bg-[#1C1F23] hover:text-white"
        >
          <LogOut className="h-3.5 w-3.5" />
          Sign out
        </button>
      </div>
    </div>
  );

  return (
    <div className="flex min-h-screen bg-[#F8F7F4] text-[#111315]">
      {/* Desktop sidebar */}
      <aside className="hidden w-64 shrink-0 border-r border-[#272A2E] lg:sticky lg:top-0 lg:block lg:h-screen">
        {sidebarContent}
      </aside>

      {/* Mobile drawer overlay */}
      {sidebarOpen && (
        <div className="fixed inset-0 z-50 flex lg:hidden">
          <div
            className="fixed inset-0 bg-black/50 backdrop-blur-[1px]"
            onClick={() => setSidebarOpen(false)}
            aria-hidden="true"
          />
          <aside className="relative z-10 flex w-64 max-w-[80vw] flex-col">
            {sidebarContent}
          </aside>
        </div>
      )}

      {/* Main content area */}
      <div className="flex min-w-0 flex-1 flex-col">
        {/* Mobile header */}
        <header className="sticky top-0 z-30 flex h-14 items-center justify-between border-b border-[#E5E2DC] bg-[#F8F7F4]/95 px-4 backdrop-blur lg:hidden">
          <div className="flex items-center gap-2.5">
            <button
              type="button"
              aria-label="Open navigation menu"
              onClick={() => setSidebarOpen(true)}
              className="inline-flex h-8 w-8 items-center justify-center rounded-md border border-[#D4D0C7] bg-white text-[#111315]"
            >
              <Menu className="h-4 w-4" />
            </button>
            <BrandLogo height={24} />
          </div>
          <span className="max-w-[40vw] truncate font-mono text-[11px] text-[#6B7076]">
            {tenantName || user?.tenantSlug || 'workspace'}
          </span>
        </header>

        <main className="flex-1 overflow-auto p-5 sm:p-8 lg:p-10">
          <div key={location.pathname} className="nex-route-view mx-auto max-w-6xl">
            {user && user.emailVerified === false && !bannerDismissed && (
              <div className="mb-6 flex flex-wrap items-center justify-between gap-3 rounded-lg border border-[#E5C99A] bg-[#FDF6E9] px-4 py-3 text-sm text-[#7A4A0A]">
                <div className="flex items-start gap-2.5">
                  <MailWarning className="mt-0.5 h-4 w-4 shrink-0" />
                  <div>
                    <span className="font-medium">Verify your email</span>{' '}
                    <span className="text-[#7A4A0A]/80">({user.email})</span>
                    {verifySent && !verifyError && (
                      <span className="ml-2 text-xs font-medium text-[#0F4C3A]">
                        — 6-digit code sent.
                      </span>
                    )}
                    {verifyError && (
                      <span className="ml-2 text-xs font-medium text-[#8C2323]">
                        — {verifyError}
                      </span>
                    )}
                  </div>
                </div>
                <form onSubmit={handleVerifyOtp} className="flex flex-wrap items-center gap-2">
                  <input
                    type="text"
                    inputMode="numeric"
                    autoComplete="one-time-code"
                    maxLength={6}
                    value={otpCode}
                    onChange={(e) => setOtpCode(e.target.value.replace(/\D/g, '').slice(0, 6))}
                    placeholder="000000"
                    aria-label="6-digit verification code"
                    className="w-24 rounded-md border border-[#D9B67A] bg-white px-2.5 py-1.5 text-center font-mono text-xs font-semibold tracking-[0.2em] text-[#111315] placeholder:tracking-[0.2em] placeholder:text-[#A59D90] focus:border-[#0F4C3A] focus:outline-none focus:ring-2 focus:ring-[#0F4C3A]/20"
                  />
                  <button
                    type="submit"
                    disabled={verifyingOtp || otpCode.length !== 6}
                    className="rounded-md bg-[#0F4C3A] px-3 py-1.5 text-xs font-semibold text-white transition-colors hover:bg-[#0B3A2C] disabled:opacity-50"
                  >
                    {verifyingOtp ? 'Checking...' : 'Verify'}
                  </button>
                  <button
                    type="button"
                    onClick={handleResendVerification}
                    disabled={sendingVerify || verifyCooldown > 0}
                    className="rounded-md border border-[#D9B67A] bg-white/80 px-2.5 py-1.5 text-xs font-medium text-[#7A4A0A] transition-colors hover:bg-white disabled:opacity-60"
                  >
                    {sendingVerify
                      ? 'Sending...'
                      : verifyCooldown > 0
                        ? `Resend (${verifyCooldown}s)`
                        : 'Resend code'}
                  </button>
                  <button
                    type="button"
                    aria-label="Dismiss verification banner"
                    onClick={() => setBannerDismissed(true)}
                    className="rounded p-1 text-[#7A4A0A]/70 hover:bg-[#7A4A0A]/10 hover:text-[#7A4A0A]"
                  >
                    <X className="h-3.5 w-3.5" />
                  </button>
                </form>
              </div>
            )}
            <Outlet />
          </div>
        </main>
      </div>
    </div>
  );
}
