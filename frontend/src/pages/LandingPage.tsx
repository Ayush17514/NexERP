import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  ArrowRight,
  Check,
  ChevronDown,
  Copy,
  Menu,
  ShieldCheck,
  Lock,
  History,
  X,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { BrandMark } from '../components/BrandMark';
import { formatMoney } from '../utils/currency';
import {
  BUSINESS_OUTCOMES,
  DEMO_SANDBOX_CREDENTIALS,
  FAQ_ENTRIES,
  GOVERNANCE_GUARANTEES,
  HERO_PREVIEW_ROWS,
  OPERATION_CHAPTERS,
  SHOWCASE_TABS,
  type ShowcaseTabId,
} from './landingContent';

const STATUS_BADGE_STYLES: Record<'emerald' | 'amber' | 'slate', string> = {
  emerald: 'bg-[#E9F3EE] text-[#0F4C3A]',
  amber: 'bg-[#FBF3E2] text-[#8A5A10]',
  slate: 'bg-[#F1EFEA] text-[#4B4E52]',
};

const STATUS_DOT_STYLES: Record<'emerald' | 'amber' | 'slate', string> = {
  emerald: 'bg-[#0F4C3A]',
  amber: 'bg-[#B7791F]',
  slate: 'bg-[#6F747A]',
};

const BAR_FILL_STYLES: Record<'emerald' | 'amber' | 'slate', string> = {
  emerald: 'bg-[#0F4C3A]',
  amber: 'bg-[#B7791F]',
  slate: 'bg-[#5A5F65]',
};

const GOVERNANCE_ICONS = {
  private: Lock,
  roles: ShieldCheck,
  history: History,
} as const;

export function LandingPage() {
  const { user } = useAuth();
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [headerSolid, setHeaderSolid] = useState(false);
  const [scrollProgress, setScrollProgress] = useState(0);
  const [activeTab, setActiveTab] = useState<ShowcaseTabId>('stock');
  const [openFaqIdx, setOpenFaqIdx] = useState<number | null>(0);
  const [copiedField, setCopiedField] = useState<string | null>(null);

  const heroSectionRef = useRef<HTMLElement | null>(null);
  const heroBgRef = useRef<HTMLDivElement | null>(null);
  const heroFrameRef = useRef<HTMLDivElement | null>(null);
  const editorialSectionRef = useRef<HTMLElement | null>(null);
  const editorialBgRef = useRef<HTMLDivElement | null>(null);

  // Scroll-linked progress, header morph, and GPU-composited parallax (reduced-motion safe)
  useEffect(() => {
    const prefersReduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    let rafId = 0;

    const update = () => {
      rafId = 0;
      const scrollY = window.scrollY;
      const doc = document.documentElement;
      const scrollable = doc.scrollHeight - window.innerHeight;
      const ratio = scrollable > 0 ? Math.min(1, Math.max(0, scrollY / scrollable)) : 0;
      setScrollProgress(ratio);

      const heroHeight = heroSectionRef.current?.offsetHeight ?? 760;
      setHeaderSolid(scrollY > Math.min(120, heroHeight * 0.22));

      if (prefersReduced) return;

      // Hero background parallax
      if (heroBgRef.current) {
        const clamped = Math.min(scrollY, heroHeight * 1.2);
        const offset = clamped * 0.28;
        heroBgRef.current.style.transform = `translate3d(0, ${offset.toFixed(1)}px, 0) scale(1.06)`;
      }

      // Peeking hero app frame gentle rise & scale
      if (heroFrameRef.current) {
        const progress = Math.min(1, Math.max(0, scrollY / 520));
        const translateY = -progress * 26;
        const scale = 0.985 + progress * 0.015;
        heroFrameRef.current.style.transform = `translate3d(0, ${translateY.toFixed(1)}px, 0) scale(${scale.toFixed(4)})`;
      }

      // Mid-page editorial photograph parallax
      if (editorialSectionRef.current && editorialBgRef.current) {
        const rect = editorialSectionRef.current.getBoundingClientRect();
        const vh = window.innerHeight || 1;
        if (rect.bottom > -200 && rect.top < vh + 200) {
          const centerOffset = (rect.top + rect.height / 2 - vh / 2) / vh;
          const shift = centerOffset * -58;
          editorialBgRef.current.style.transform = `translate3d(0, ${shift.toFixed(1)}px, 0) scale(1.12)`;
        }
      }
    };

    const onScroll = () => {
      if (!rafId) rafId = window.requestAnimationFrame(update);
    };

    update();
    window.addEventListener('scroll', onScroll, { passive: true });
    window.addEventListener('resize', onScroll, { passive: true });
    return () => {
      window.removeEventListener('scroll', onScroll);
      window.removeEventListener('resize', onScroll);
      if (rafId) window.cancelAnimationFrame(rafId);
    };
  }, []);

  // Staggered scroll reveal for .nex-reveal elements
  useEffect(() => {
    const nodes = Array.from(document.querySelectorAll<HTMLElement>('.nex-reveal'));
    if (nodes.length === 0) return;

    const prefersReduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    if (prefersReduced || typeof IntersectionObserver === 'undefined') {
      nodes.forEach((el) => el.classList.add('is-visible'));
      return;
    }

    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            entry.target.classList.add('is-visible');
            observer.unobserve(entry.target);
          }
        });
      },
      { threshold: 0.12, rootMargin: '0px 0px -36px 0px' }
    );
    nodes.forEach((el) => observer.observe(el));
    return () => observer.disconnect();
  }, []);

  const activeTabIdx = Math.max(
    0,
    SHOWCASE_TABS.findIndex((t) => t.id === activeTab)
  );
  const currentTab = SHOWCASE_TABS[activeTabIdx];

  const handleCopy = async (label: string, value: string) => {
    try {
      await navigator.clipboard.writeText(value);
      setCopiedField(label);
      window.setTimeout(() => setCopiedField((prev) => (prev === label ? null : prev)), 1800);
    } catch {
      // Clipboard may be unavailable in restricted contexts
    }
  };

  return (
    <div className="min-h-screen bg-[#FAF6EE] text-[#141413] selection:bg-[#0F4C3A] selection:text-white">
      <div aria-live="polite" className="sr-only">
        {copiedField ? `${copiedField} copied to clipboard.` : ''}
      </div>

      {/* Sticky Header: transparent glass over hero, morphs to solid frosted #FAF6EE/95 */}
      <header
        className={`fixed inset-x-0 top-0 z-50 transition-all duration-300 ${
          headerSolid || mobileMenuOpen
            ? 'border-b border-[#E6E0D6] bg-[#FAF6EE]/95 text-[#141413] backdrop-blur-md'
            : 'border-b border-white/10 bg-[#101213]/30 text-white backdrop-blur-sm'
        }`}
      >
        <div className="mx-auto flex h-16 max-w-6xl items-center justify-between px-5 sm:px-8">
          <Link
            to="/"
            className={`inline-flex items-center gap-2.5 text-[15px] font-semibold tracking-[-0.025em] transition-colors focus:outline-none focus-visible:ring-2 focus-visible:ring-[#0F4C3A] ${
              headerSolid || mobileMenuOpen ? 'text-[#141413]' : 'text-white'
            }`}
          >
            <BrandMark
              size={21}
              className={headerSolid || mobileMenuOpen ? 'text-[#0F4C3A]' : 'text-[#8FD1B8]'}
            />
            <span>NexERP</span>
          </Link>

          <nav
            aria-label="Primary"
            className={`hidden items-center gap-8 text-[13.5px] font-medium md:flex ${
              headerSolid ? 'text-[#4B4E52]' : 'text-white/80'
            }`}
          >
            {[
              ['#product', 'Product'],
              ['#operations', 'Operations'],
              ['#governance', 'Governance'],
              ['#faq', 'FAQ'],
            ].map(([href, label]) => (
              <a
                key={href}
                href={href}
                className={`transition-colors ${
                  headerSolid ? 'hover:text-[#141413]' : 'hover:text-white'
                }`}
              >
                {label}
              </a>
            ))}
          </nav>

          <div className="hidden items-center gap-3 md:flex">
            {user ? (
              <Link
                to="/app"
                className="inline-flex items-center gap-1.5 rounded-full bg-[#0F4C3A] px-4 py-2 text-[13px] font-medium text-white transition-all hover:bg-[#0B3A2C] active:scale-[0.98]"
              >
                Open workspace
                <ArrowRight className="h-3.5 w-3.5" />
              </Link>
            ) : (
              <>
                <Link
                  to="/login"
                  className={`rounded-full px-3.5 py-2 text-[13px] font-medium transition-colors ${
                    headerSolid
                      ? 'text-[#4B4E52] hover:text-[#141413]'
                      : 'text-white/85 hover:text-white'
                  }`}
                >
                  Sign in
                </Link>
                <Link
                  to="/register"
                  className={`inline-flex items-center gap-1.5 rounded-full px-4 py-2 text-[13px] font-medium transition-all active:scale-[0.98] ${
                    headerSolid
                      ? 'bg-[#141413] text-white hover:bg-[#0F4C3A]'
                      : 'bg-white text-[#141413] hover:bg-[#FAF6EE]'
                  }`}
                >
                  Get started
                </Link>
              </>
            )}
          </div>

          <button
            type="button"
            aria-label={mobileMenuOpen ? 'Close menu' : 'Open menu'}
            aria-expanded={mobileMenuOpen}
            onClick={() => setMobileMenuOpen((v) => !v)}
            className={`inline-flex h-9 w-9 items-center justify-center rounded-full border transition-colors md:hidden ${
              headerSolid || mobileMenuOpen
                ? 'border-[#DCD5C9] bg-white text-[#141413]'
                : 'border-white/25 bg-white/10 text-white'
            }`}
          >
            {mobileMenuOpen ? <X className="h-4 w-4" /> : <Menu className="h-4 w-4" />}
          </button>
        </div>

        {/* Scroll-linked 2px hairline progress */}
        <div
          aria-hidden="true"
          className={`h-[2px] w-full origin-left transition-colors duration-300 ${
            headerSolid || mobileMenuOpen ? 'bg-[#0F4C3A]' : 'bg-[#8FD1B8]'
          }`}
          style={{ transform: `scaleX(${scrollProgress})` }}
        />

        {mobileMenuOpen && (
          <div className="border-t border-[#E6E0D6] bg-[#FAF6EE] px-5 py-5 text-[#141413] md:hidden">
            <nav aria-label="Mobile" className="flex flex-col gap-3 text-[15px] font-medium text-[#4B4E52]">
              {[
                ['#product', 'Product'],
                ['#operations', 'Operations'],
                ['#governance', 'Governance'],
                ['#faq', 'FAQ'],
              ].map(([href, label]) => (
                <a
                  key={href}
                  href={href}
                  onClick={() => setMobileMenuOpen(false)}
                  className="py-1 hover:text-[#141413]"
                >
                  {label}
                </a>
              ))}
            </nav>
            <div className="mt-5 flex flex-col gap-2.5 border-t border-[#E6E0D6] pt-4">
              {user ? (
                <Link
                  to="/app"
                  className="inline-flex items-center justify-center gap-1.5 rounded-full bg-[#0F4C3A] px-4 py-2.5 text-sm font-medium text-white active:scale-[0.98]"
                >
                  Open workspace <ArrowRight className="h-4 w-4" />
                </Link>
              ) : (
                <>
                  <Link
                    to="/register"
                    className="inline-flex items-center justify-center rounded-full bg-[#141413] px-4 py-2.5 text-sm font-medium text-white active:scale-[0.98]"
                  >
                    Get started
                  </Link>
                  <Link
                    to="/login"
                    className="inline-flex items-center justify-center rounded-full border border-[#DCD5C9] bg-white px-4 py-2.5 text-sm font-medium text-[#141413]"
                  >
                    Sign in
                  </Link>
                </>
              )}
            </div>
          </div>
        )}
      </header>

      <main>
        {/* 1. Full-Bleed Cinematic Parallax Hero + Peeking White Product Frame */}
        <section
          ref={heroSectionRef}
          className="relative overflow-hidden bg-[#101213] pt-28 sm:pt-36 lg:pt-40"
        >
          {/* Parallax Background Photograph */}
          <div
            ref={heroBgRef}
            aria-hidden="true"
            className="pointer-events-none absolute inset-0 will-change-transform"
            style={{ transform: 'translate3d(0, 0, 0) scale(1.06)' }}
          >
            <img
              src="/images/hero-operations.jpg"
              alt=""
              className="h-full w-full object-cover object-center"
            />
          </div>

          {/* Refined dark vignette gradient for crisp white headline legibility */}
          <div
            aria-hidden="true"
            className="pointer-events-none absolute inset-0 bg-gradient-to-b from-[#0C0E10]/80 via-[#0C0E10]/55 to-[#0C0E10]/92"
          />
          <div
            aria-hidden="true"
            className="pointer-events-none absolute inset-0 bg-[radial-gradient(circle_at_50%_30%,rgba(15,76,58,0.22),transparent_62%)]"
          />

          <div className="relative z-10 mx-auto max-w-6xl px-5 sm:px-8">
            <div className="mx-auto max-w-4xl text-center">
              <p className="inline-flex items-center gap-2 text-[12px] font-medium uppercase tracking-[0.16em] text-[#B8E1D0]">
                <span className="h-1.5 w-1.5 rounded-full bg-[#8FD1B8] nex-pulse-dot" aria-hidden="true" />
                <span>Operations &amp; Finance Platform</span>
              </p>

              <h1 className="mt-6 text-5xl font-semibold leading-[0.98] tracking-[-0.04em] text-white sm:text-7xl lg:text-[5.5rem]">
                Every shelf, order, and dollar in sync.
              </h1>

              <p className="mx-auto mt-6 max-w-[54ch] text-[17px] leading-[1.6] text-white/80 sm:text-[19px]">
                Clarity on every shelf, confidence on every order, control over every dollar.
                NexERP unites warehouses, purchasing, sales, and billing in one calm workspace.
              </p>

              <div className="mt-9 flex flex-wrap items-center justify-center gap-3.5">
                <Link
                  to={user ? '/app' : '/register'}
                  className="inline-flex items-center gap-2 rounded-full bg-white px-7 py-3.5 text-[14.5px] font-semibold text-[#141413] shadow-[0_12px_32px_-12px_rgba(0,0,0,0.45)] transition-all hover:bg-[#FAF6EE] active:scale-[0.98]"
                >
                  {user ? 'Open workspace' : 'Start your workspace'}
                  <ArrowRight className="h-4 w-4" />
                </Link>
                <Link
                  to={user ? '/app' : '/login'}
                  className="inline-flex items-center rounded-full border border-white/30 bg-white/10 px-7 py-3.5 text-[14.5px] font-medium text-white backdrop-blur-sm transition-all hover:border-white/60 hover:bg-white/15 active:scale-[0.98]"
                >
                  {user ? 'View dashboard' : 'Sign in'}
                </Link>
              </div>
            </div>

            {/* Peeking Crisp White Product Frame */}
            <div
              ref={heroFrameRef}
              className="mx-auto mt-14 max-w-5xl will-change-transform sm:mt-20"
              style={{ transform: 'translate3d(0, 0, 0) scale(0.985)' }}
            >
              <div className="overflow-hidden rounded-t-2xl border border-b-0 border-white/25 bg-white shadow-[0_-24px_80px_-20px_rgba(0,0,0,0.55)]">
                {/* Window Chrome */}
                <div className="flex flex-wrap items-center justify-between gap-3 border-b border-[#ECE7DE] bg-[#FAF8F4] px-5 py-3.5 sm:px-7">
                  <div className="flex items-center gap-2.5">
                    <BrandMark size={16} className="text-[#0F4C3A]" />
                    <span className="text-[13px] font-semibold tracking-[-0.015em] text-[#141413]">
                      Acme Industrial Supply
                    </span>
                    <span className="hidden text-[#C8C1B6] sm:inline">·</span>
                    <span className="hidden text-[12.5px] text-[#6B6E72] sm:inline">
                      Operations snapshot
                    </span>
                  </div>
                  <div className="flex items-center gap-4 text-[12px] text-[#5B5F63] tabular-nums">
                    <span>
                      On hand: <strong className="font-semibold text-[#141413]">$412,850</strong>
                    </span>
                    <span className="hidden sm:inline">
                      On-time: <strong className="font-semibold text-[#0F4C3A]">99.4%</strong>
                    </span>
                  </div>
                </div>

                {/* Miniature Ledger Table */}
                <div className="divide-y divide-[#F0ECE4]">
                  <div className="hidden grid-cols-12 gap-4 px-7 py-2.5 text-[11px] font-medium uppercase tracking-[0.08em] text-[#7A7D80] sm:grid">
                    <span className="col-span-5">Order / Account</span>
                    <span className="col-span-2">Hub</span>
                    <span className="col-span-2">Stock health</span>
                    <span className="col-span-1 text-right">Status</span>
                    <span className="col-span-2 text-right">Value</span>
                  </div>

                  {HERO_PREVIEW_ROWS.map((row) => (
                    <div
                      key={row.ref}
                      className="grid grid-cols-12 items-center gap-3 px-5 py-4 transition-colors hover:bg-[#FCFBF8] sm:gap-4 sm:px-7"
                    >
                      <div className="col-span-7 sm:col-span-5">
                        <div className="font-mono text-[12px] font-semibold text-[#141413] tabular-nums">
                          {row.ref}
                        </div>
                        <div className="mt-0.5 truncate text-[13px] text-[#55585C]">
                          {row.item}
                        </div>
                      </div>

                      <div className="hidden text-[13px] text-[#55585C] sm:col-span-2 sm:block">
                        {row.location}
                      </div>

                      <div className="hidden items-center gap-2 sm:col-span-2 sm:flex">
                        <div className="h-1.5 w-full overflow-hidden rounded-full bg-[#ECE7DE]">
                          <div
                            className={`h-full rounded-full ${BAR_FILL_STYLES[row.tone]}`}
                            style={{ width: `${row.stockPct}%` }}
                          />
                        </div>
                        <span className="w-8 text-right font-mono text-[11px] text-[#6B6E72] tabular-nums">
                          {row.stockPct}%
                        </span>
                      </div>

                      <div className="col-span-5 flex items-center justify-end gap-3 sm:col-span-3 sm:gap-5">
                        <span
                          className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-[11.5px] font-medium ${STATUS_BADGE_STYLES[row.tone]}`}
                        >
                          <span className={`h-1.5 w-1.5 rounded-full ${STATUS_DOT_STYLES[row.tone]}`} />
                          {row.status}
                        </span>
                        <span className="min-w-[82px] text-right font-mono text-[13px] font-semibold text-[#141413] tabular-nums">
                          {formatMoney(row.amount)}
                        </span>
                      </div>
                    </div>
                  ))}
                </div>
              </div>
            </div>
          </div>
        </section>

        {/* 2. Warm Paper (#FAF6EE) Big Statement + Oversized 3-Column Business Outcomes */}
        <section className="border-b border-[#E6E0D6] bg-[#FAF6EE] py-24 sm:py-32">
          <div className="mx-auto max-w-6xl px-5 sm:px-8">
            <div className="nex-reveal max-w-4xl">
              <p className="text-[12px] font-semibold uppercase tracking-[0.14em] text-[#0F4C3A]">
                Built for operating teams
              </p>
              <h2 className="mt-5 text-[2.25rem] font-semibold leading-[1.06] tracking-[-0.035em] text-[#141413] sm:text-[3.4rem]">
                Replace guesswork, spreadsheet handoffs, and missed promises with one calm source of truth.
              </h2>
            </div>

            <div className="mt-16 grid gap-10 border-t border-[#DED7CB] pt-12 md:grid-cols-3 md:gap-12">
              {BUSINESS_OUTCOMES.map((metric, idx) => (
                <div
                  key={metric.label}
                  className="nex-reveal"
                  style={{ transitionDelay: `${idx * 90}ms` }}
                >
                  <div className="text-[4.25rem] font-semibold leading-none tracking-[-0.05em] text-[#0F4C3A] tabular-nums sm:text-[5.25rem]">
                    {metric.value}
                  </div>
                  <h3 className="mt-4 text-[1.2rem] font-semibold tracking-[-0.02em] text-[#141413]">
                    {metric.label}
                  </h3>
                  <p className="mt-2.5 text-[15px] leading-[1.6] text-[#4E5155]">
                    {metric.detail}
                  </p>
                </div>
              ))}
            </div>
          </div>
        </section>

        {/* 3. Full-Bleed Deep Evergreen (#0F4C3A) Interactive Showcase Band */}
        <section id="product" className="bg-[#0F4C3A] py-24 text-white sm:py-32">
          <div className="mx-auto max-w-6xl px-5 sm:px-8">
            <div className="nex-reveal flex flex-col gap-6 lg:flex-row lg:items-end lg:justify-between">
              <div className="max-w-2xl">
                <p className="text-[12px] font-semibold uppercase tracking-[0.14em] text-[#A9DAC7]">
                  Inside NexERP
                </p>
                <h2 className="mt-4 text-[2.25rem] font-semibold leading-[1.06] tracking-[-0.035em] text-white sm:text-[3.25rem]">
                  Four workflows. One connected workspace.
                </h2>
              </div>
              <p className="max-w-md text-[15.5px] leading-[1.6] text-white/75">
                Every team works in the view designed for their day—while leadership sees the
                exact same numbers across the business.
              </p>
            </div>

            {/* Sliding-Pill App Switcher */}
            <div className="nex-reveal mt-10">
              <div
                role="tablist"
                aria-label="Product workflows"
                className="relative grid grid-cols-2 gap-1 rounded-2xl border border-white/15 bg-white/[0.08] p-1.5 backdrop-blur-sm md:grid-cols-4 md:rounded-full"
              >
                <div
                  aria-hidden="true"
                  className="pointer-events-none absolute inset-y-1.5 left-1.5 hidden w-[calc(25%-3px)] rounded-full bg-white shadow-sm transition-transform duration-300 ease-[cubic-bezier(0.22,1,0.36,1)] md:block"
                  style={{ transform: `translateX(${activeTabIdx * 100}%)` }}
                />
                {SHOWCASE_TABS.map((tab) => {
                  const isActive = tab.id === activeTab;
                  return (
                    <button
                      key={tab.id}
                      role="tab"
                      type="button"
                      aria-selected={isActive}
                      onClick={() => setActiveTab(tab.id)}
                      className={`relative z-10 rounded-xl px-4 py-2.5 text-[13.5px] font-medium transition-colors md:rounded-full ${
                        isActive
                          ? 'bg-white text-[#0F4C3A] md:bg-transparent'
                          : 'text-white/80 hover:text-white'
                      }`}
                    >
                      <span className="hidden sm:inline">{tab.label}</span>
                      <span className="sm:hidden">{tab.shortLabel}</span>
                    </button>
                  );
                })}
              </div>
            </div>

            {/* Floating Crisp White Product Window */}
            <div
              key={currentTab.id}
              className="nex-panel-enter mt-8 overflow-hidden rounded-2xl bg-white text-[#141413] shadow-[0_32px_90px_-30px_rgba(0,0,0,0.48)]"
            >
              {/* Window Top Bar & Narrative */}
              <div className="grid gap-6 border-b border-[#ECE7DE] bg-[#FAF8F4] px-6 py-7 sm:px-9 lg:grid-cols-12 lg:items-end">
                <div className="lg:col-span-7">
                  <p className="text-[11.5px] font-semibold uppercase tracking-[0.12em] text-[#0F4C3A]">
                    {currentTab.eyebrow}
                  </p>
                  <h3 className="mt-2 text-[1.5rem] font-semibold leading-[1.15] tracking-[-0.025em] text-[#141413] sm:text-[1.85rem]">
                    {currentTab.headline}
                  </h3>
                  <p className="mt-2.5 max-w-[58ch] text-[14.5px] leading-[1.6] text-[#4E5155]">
                    {currentTab.description}
                  </p>
                </div>

                <div className="grid grid-cols-3 gap-4 border-t border-[#E6E0D6] pt-4 lg:col-span-5 lg:border-l lg:border-t-0 lg:pl-7 lg:pt-0">
                  {[currentTab.summaryLeft, currentTab.summaryMid, currentTab.summaryRight].map(
                    (s) => (
                      <div key={s.label}>
                        <div className="text-[11px] font-medium uppercase tracking-[0.06em] text-[#7A7D80]">
                          {s.label}
                        </div>
                        <div className="mt-1 text-[16px] font-semibold tracking-[-0.02em] text-[#141413] tabular-nums sm:text-[18px]">
                          {s.value}
                        </div>
                      </div>
                    )
                  )}
                </div>
              </div>

              {/* Window Subheader */}
              <div className="flex items-center justify-between border-b border-[#F0ECE4] px-6 py-3 sm:px-9">
                <span className="text-[12.5px] font-medium text-[#5B5F63]">
                  {currentTab.windowTitle}
                </span>
                <span className="inline-flex items-center gap-1.5 text-[12px] text-[#0F4C3A]">
                  <span className="h-1.5 w-1.5 rounded-full bg-[#0F4C3A]" />
                  Live ledger preview
                </span>
              </div>

              {/* Data-Dense Table */}
              <div className="overflow-x-auto">
                <div className="min-w-[600px]">
                  <div className="grid grid-cols-12 gap-4 border-b border-[#F0ECE4] px-6 py-2.5 text-[11px] font-medium uppercase tracking-[0.08em] text-[#7A7D80] sm:px-9">
                    <span className="col-span-5">{currentTab.columns[0]}</span>
                    <span className="col-span-2">{currentTab.columns[1]}</span>
                    <span className="col-span-3">{currentTab.columns[2]}</span>
                    <span className="col-span-2 text-right">{currentTab.columns[3]}</span>
                  </div>

                  <div className="divide-y divide-[#F0ECE4]">
                    {currentTab.rows.map((row) => (
                      <div
                        key={row.id}
                        className="grid grid-cols-12 items-center gap-4 px-6 py-4 transition-colors hover:bg-[#FCFBF8] sm:px-9"
                      >
                        <div className="col-span-5">
                          <div className="text-[14px] font-semibold text-[#141413]">
                            {row.primary}
                          </div>
                          <div className="mt-0.5 text-[12.5px] text-[#6B6E72]">
                            {row.secondary}
                          </div>
                        </div>

                        <div className="col-span-2 text-[13.5px] text-[#4E5155]">
                          {row.site}
                        </div>

                        <div className="col-span-3">
                          <div className="flex items-baseline justify-between gap-2">
                            <span className="font-mono text-[13px] font-semibold text-[#141413] tabular-nums">
                              {row.amount !== undefined ? formatMoney(row.amount) : row.metricValue}
                            </span>
                            <span className="text-[11.5px] text-[#7A7D80] tabular-nums">
                              {row.metricLabel}
                            </span>
                          </div>
                          {row.progressPct !== undefined && (
                            <div className="mt-1.5 h-1.5 w-full overflow-hidden rounded-full bg-[#ECE7DE]">
                              <div
                                className={`h-full rounded-full transition-all duration-500 ${BAR_FILL_STYLES[row.tone]}`}
                                style={{ width: `${row.progressPct}%` }}
                              />
                            </div>
                          )}
                        </div>

                        <div className="col-span-2 flex justify-end">
                          <span
                            className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-[11.5px] font-medium ${STATUS_BADGE_STYLES[row.tone]}`}
                          >
                            <span className={`h-1.5 w-1.5 rounded-full ${STATUS_DOT_STYLES[row.tone]}`} />
                            {row.status}
                          </span>
                        </div>
                      </div>
                    ))}
                  </div>
                </div>
              </div>
            </div>
          </div>
        </section>

        {/* 4. Full-Bleed Editorial Photograph Break with Subtle Parallax */}
        <section
          ref={editorialSectionRef}
          className="relative h-[62vh] min-h-[420px] max-h-[680px] overflow-hidden bg-[#1D1B18]"
        >
          <div
            ref={editorialBgRef}
            aria-hidden="true"
            className="pointer-events-none absolute inset-0 will-change-transform"
            style={{ transform: 'translate3d(0, 0, 0) scale(1.12)' }}
          >
            <img
              src="/images/editorial-director.jpg"
              alt="Operations director walking through a sunlit architectural atrium"
              className="h-full w-full object-cover object-[50%_22%]"
            />
          </div>

          <div
            aria-hidden="true"
            className="pointer-events-none absolute inset-0 bg-gradient-to-t from-[#141413]/75 via-[#141413]/15 to-transparent"
          />

          <div className="relative z-10 mx-auto flex h-full max-w-6xl items-end px-5 pb-10 sm:px-8 sm:pb-14">
            <div className="nex-reveal max-w-sm rounded-xl border border-white/20 bg-[#141413]/55 p-5 text-white backdrop-blur-md">
              <p className="text-[11px] font-semibold uppercase tracking-[0.14em] text-[#B8E1D0]">
                Designed for calm execution
              </p>
              <p className="mt-2 text-[15px] leading-[1.55] text-white/92">
                When finance, purchasing, and warehouse teams share the same live ledger,
                Monday mornings stop starting with reconciliation fires.
              </p>
            </div>
          </div>
        </section>

        {/* 5. Clean, Spacious Business Operations Chapters */}
        <section id="operations" className="border-b border-[#E6E0D6] bg-[#FAF6EE] py-24 sm:py-32">
          <div className="mx-auto max-w-6xl px-5 sm:px-8">
            <div className="nex-reveal max-w-3xl">
              <p className="text-[12px] font-semibold uppercase tracking-[0.14em] text-[#0F4C3A]">
                How teams run on NexERP
              </p>
              <h2 className="mt-4 text-[2.25rem] font-semibold leading-[1.06] tracking-[-0.035em] text-[#141413] sm:text-[3.25rem]">
                Operational discipline without the enterprise clutter.
              </h2>
            </div>

            <div className="mt-16 space-y-6">
              {OPERATION_CHAPTERS.map((chapter, idx) => (
                <article
                  key={chapter.id}
                  className="nex-reveal group grid gap-8 rounded-2xl border border-[#E6E0D6] bg-white p-7 transition-all duration-300 hover:border-[#0F4C3A]/35 hover:shadow-[0_18px_48px_-28px_rgba(20,20,19,0.18)] sm:p-10 lg:grid-cols-12 lg:items-center"
                  style={{ transitionDelay: `${idx * 60}ms` }}
                >
                  <div className="lg:col-span-8">
                    <p className="text-[12px] font-semibold uppercase tracking-[0.12em] text-[#0F4C3A]">
                      {chapter.eyebrow}
                    </p>
                    <h3 className="mt-3 text-[1.6rem] font-semibold leading-[1.15] tracking-[-0.025em] text-[#141413] sm:text-[2rem]">
                      {chapter.title}
                    </h3>
                    <p className="mt-3.5 max-w-[60ch] text-[15.5px] leading-[1.65] text-[#4E5155]">
                      {chapter.summary}
                    </p>

                    <ul className="mt-6 space-y-2.5">
                      {chapter.bullets.map((bullet) => (
                        <li key={bullet} className="flex items-start gap-2.5 text-[14.5px] text-[#2F3235]">
                          <Check className="mt-0.5 h-4 w-4 shrink-0 text-[#0F4C3A]" />
                          <span>{bullet}</span>
                        </li>
                      ))}
                    </ul>
                  </div>

                  <div className="rounded-xl border border-[#ECE7DE] bg-[#FAF8F4] p-6 lg:col-span-4">
                    <div className="text-[11.5px] font-medium uppercase tracking-[0.08em] text-[#6B6E72]">
                      {chapter.statLabel}
                    </div>
                    <div className="mt-2 text-[2.5rem] font-semibold leading-none tracking-[-0.04em] text-[#0F4C3A] tabular-nums">
                      {chapter.statValue}
                    </div>
                    <p className="mt-4 border-t border-[#E6E0D6] pt-4 text-[13.5px] leading-[1.55] text-[#4E5155]">
                      {chapter.note}
                    </p>
                  </div>
                </article>
              ))}
            </div>
          </div>
        </section>

        {/* 6. Deep Charcoal (#141413) Security & Governance Band */}
        <section id="governance" className="bg-[#141413] py-24 text-white sm:py-32">
          <div className="mx-auto max-w-6xl px-5 sm:px-8">
            <div className="nex-reveal max-w-3xl">
              <p className="text-[12px] font-semibold uppercase tracking-[0.14em] text-[#8FD1B8]">
                Governance &amp; Trust
              </p>
              <h2 className="mt-4 text-[2.25rem] font-semibold leading-[1.06] tracking-[-0.035em] text-white sm:text-[3.25rem]">
                Quietly protected. Always accountable.
              </h2>
              <p className="mt-4 max-w-[56ch] text-[16px] leading-[1.6] text-white/70">
                Built so owners can delegate daily operations across warehouses and teams
                without losing sight of who changed what.
              </p>
            </div>

            <div className="mt-14 grid gap-px overflow-hidden rounded-2xl border border-white/12 bg-white/12 md:grid-cols-3">
              {GOVERNANCE_GUARANTEES.map((item, idx) => {
                const Icon = GOVERNANCE_ICONS[item.id as keyof typeof GOVERNANCE_ICONS];
                return (
                  <div
                    key={item.id}
                    className="nex-reveal flex flex-col justify-between bg-[#1A1A19] p-8 transition-colors hover:bg-[#1F1F1E]"
                    style={{ transitionDelay: `${idx * 80}ms` }}
                  >
                    <div>
                      <div className="inline-flex h-10 w-10 items-center justify-center rounded-lg border border-white/15 bg-white/[0.05] text-[#8FD1B8]">
                        <Icon className="h-5 w-5" />
                      </div>
                      <h3 className="mt-6 text-[1.3rem] font-semibold tracking-[-0.02em] text-white">
                        {item.title}
                      </h3>
                      <p className="mt-3 text-[14.5px] leading-[1.65] text-white/70">
                        {item.summary}
                      </p>
                    </div>
                    <p className="mt-8 border-t border-white/10 pt-4 text-[12px] font-medium uppercase tracking-[0.09em] text-[#8FD1B8]">
                      {item.detail}
                    </p>
                  </div>
                );
              })}
            </div>
          </div>
        </section>

        {/* 7. Smooth CSS Grid FAQ Accordion */}
        <section id="faq" className="border-b border-[#E6E0D6] bg-[#FAF6EE] py-24 sm:py-28">
          <div className="mx-auto grid max-w-6xl gap-12 px-5 sm:px-8 lg:grid-cols-12">
            <div className="nex-reveal lg:col-span-4">
              <p className="text-[12px] font-semibold uppercase tracking-[0.14em] text-[#0F4C3A]">
                FAQ
              </p>
              <h2 className="mt-3 text-[2rem] font-semibold leading-[1.1] tracking-[-0.03em] text-[#141413]">
                Common questions, straight answers.
              </h2>
              <p className="mt-3 text-[14.5px] leading-[1.6] text-[#4E5155]">
                Everything you need to know about onboarding your warehouses, purchasing,
                and finance workflows.
              </p>
            </div>

            <div className="nex-reveal divide-y divide-[#DFD8CC] border-y border-[#DFD8CC] lg:col-span-8">
              {FAQ_ENTRIES.map((item, idx) => {
                const isOpen = openFaqIdx === idx;
                return (
                  <div key={item.q}>
                    <button
                      type="button"
                      aria-expanded={isOpen}
                      aria-controls={`faq-panel-${idx}`}
                      onClick={() => setOpenFaqIdx(isOpen ? null : idx)}
                      className="flex w-full items-center justify-between gap-4 py-6 text-left text-[16px] font-medium text-[#141413] transition-colors hover:text-[#0F4C3A]"
                    >
                      <span>{item.q}</span>
                      <ChevronDown
                        className={`h-4 w-4 shrink-0 text-[#6B6E72] transition-transform duration-300 ${
                          isOpen ? 'rotate-180 text-[#0F4C3A]' : ''
                        }`}
                      />
                    </button>
                    <div
                      id={`faq-panel-${idx}`}
                      data-open={isOpen}
                      className="nex-accordion-body"
                    >
                      <div className="nex-accordion-inner">
                        <p className="pb-6 pr-8 text-[15px] leading-[1.65] text-[#4E5155]">
                          {item.a}
                        </p>
                      </div>
                    </div>
                  </div>
                );
              })}
            </div>
          </div>
        </section>

        {/* 8. Compact Click-to-Copy Demo Bar */}
        <section className="bg-[#FAF6EE] py-14 sm:py-16">
          <div className="mx-auto max-w-6xl px-5 sm:px-8">
            <div className="nex-reveal flex flex-col gap-6 rounded-2xl border border-[#DFD8CC] bg-white p-6 shadow-[0_12px_36px_-24px_rgba(20,20,19,0.14)] sm:p-7 lg:flex-row lg:items-center lg:justify-between">
              <div>
                <div className="inline-flex items-center gap-2 text-[11px] font-semibold uppercase tracking-[0.12em] text-[#0F4C3A]">
                  <span className="h-1.5 w-1.5 rounded-full bg-[#0F4C3A] nex-pulse-dot" />
                  <span>Explore live demo</span>
                </div>
                <p className="mt-1.5 text-[14.5px] text-[#4E5155]">
                  Click any credential to copy and sign into our sample company right away.
                </p>
              </div>

              <div className="flex flex-wrap items-center gap-2.5">
                {DEMO_SANDBOX_CREDENTIALS.map((cred) => {
                  const copied = copiedField === cred.label;
                  return (
                    <button
                      key={cred.label}
                      type="button"
                      onClick={() => handleCopy(cred.label, cred.value)}
                      className="inline-flex items-center gap-2 rounded-lg border border-[#E6E0D6] bg-[#FAF8F4] px-3.5 py-2 text-left transition-all hover:border-[#0F4C3A] active:scale-[0.98]"
                    >
                      <span className="text-[10.5px] font-medium uppercase tracking-[0.06em] text-[#7A7D80]">
                        {cred.label}
                      </span>
                      <span className="font-mono text-[12.5px] font-semibold text-[#141413]">
                        {cred.value}
                      </span>
                      {copied ? (
                        <Check className="h-3.5 w-3.5 text-[#0F4C3A]" />
                      ) : (
                        <Copy className="h-3.5 w-3.5 text-[#7A7D80]" />
                      )}
                    </button>
                  );
                })}
                <Link
                  to={user ? '/app' : '/login'}
                  className="inline-flex items-center gap-1.5 rounded-full bg-[#0F4C3A] px-5 py-2.5 text-[13.5px] font-medium text-white transition-all hover:bg-[#0B3A2C] active:scale-[0.98]"
                >
                  {user ? 'Open app' : 'Sign in'}
                  <ArrowRight className="h-3.5 w-3.5" />
                </Link>
              </div>
            </div>
          </div>
        </section>
      </main>

      {/* 9. Dramatic Giant Cropped Wordmark + Clean #141413 Footer */}
      <footer className="overflow-hidden bg-[#141413] text-white">
        <div className="mx-auto max-w-6xl px-5 pt-14 sm:px-8 sm:pt-16">
          <div className="flex flex-col gap-10 border-b border-white/12 pb-12 md:flex-row md:items-start md:justify-between">
            <div className="max-w-sm">
              <Link
                to="/"
                className="inline-flex items-center gap-2.5 text-[16px] font-semibold tracking-[-0.02em] text-white"
              >
                <BrandMark size={22} className="text-[#8FD1B8]" />
                <span>NexERP</span>
              </Link>
              <p className="mt-3 text-[14px] leading-[1.6] text-white/60">
                Calm, dependable operations and billing for growing businesses running real
                inventory across real warehouses.
              </p>
            </div>

            <div className="flex flex-wrap gap-x-14 gap-y-8 text-[13.5px]">
              <div>
                <div className="text-[11px] font-semibold uppercase tracking-[0.12em] text-white/45">
                  Platform
                </div>
                <ul className="mt-3 space-y-2.5 text-white/75">
                  <li>
                    <a href="#product" className="transition-colors hover:text-white">
                      Product tour
                    </a>
                  </li>
                  <li>
                    <a href="#operations" className="transition-colors hover:text-white">
                      Operations
                    </a>
                  </li>
                  <li>
                    <a href="#governance" className="transition-colors hover:text-white">
                      Governance
                    </a>
                  </li>
                  <li>
                    <a href="#faq" className="transition-colors hover:text-white">
                      FAQ
                    </a>
                  </li>
                </ul>
              </div>

              <div>
                <div className="text-[11px] font-semibold uppercase tracking-[0.12em] text-white/45">
                  Workspace
                </div>
                <ul className="mt-3 space-y-2.5 text-white/75">
                  <li>
                    <Link to="/login" className="transition-colors hover:text-white">
                      Sign in
                    </Link>
                  </li>
                  <li>
                    <Link to="/register" className="transition-colors hover:text-white">
                      Create organization
                    </Link>
                  </li>
                  <li>
                    <Link to="/app" className="transition-colors hover:text-white">
                      Open app
                    </Link>
                  </li>
                </ul>
              </div>
            </div>
          </div>

          <div className="flex flex-col items-start justify-between gap-2 pt-6 text-[12px] text-white/45 sm:flex-row sm:items-center">
            <span>© {new Date().getFullYear()} NexERP. All rights reserved.</span>
            <span>Clarity on every shelf · Confidence on every order</span>
          </div>
        </div>

        {/* Dramatic Giant Cropped Wordmark */}
        <div
          aria-hidden="true"
          className="pointer-events-none select-none overflow-hidden pt-4 text-center"
        >
          <span className="block translate-y-[22%] font-[var(--font-display)] text-[24vw] font-bold leading-[0.8] tracking-[-0.055em] text-white/[0.06] sm:text-[21vw]">
            NexERP
          </span>
        </div>
      </footer>
    </div>
  );
}
