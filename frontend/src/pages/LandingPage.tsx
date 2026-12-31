import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowDownRight, ArrowRight, ArrowUpRight } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { BrandMark } from '../components/BrandMark';

const RIBBON_MODULES = [
  {
    title: 'Inventory',
    price: '$19 / mo',
    desc: 'Track SKUs, categories, stock movements, and low-stock alerts in real time—no spreadsheet mismatches.',
    meta: 'LIVE STOCK ACCURACY',
  },
  {
    title: 'Warehouses',
    price: '$15 / mo',
    desc: 'See physical, reserved, and available units across every facility and move stock between hubs in one step.',
    meta: 'NO OVERSELLING',
  },
  {
    title: 'Procurement',
    price: '$24 / mo',
    desc: 'Manage vendors, purchase orders, approvals, and goods receipts that update warehouse stock immediately.',
    meta: 'PO → RECEIVED',
  },
  {
    title: 'Sales & Invoicing',
    price: '$24 / mo',
    desc: 'Approve orders, auto-reserve stock, apply tax and discounts, and send clean printable PDF invoices.',
    meta: 'SO → INV → PAID',
  },
  {
    title: 'Accounting & GL',
    price: '$29 / mo',
    desc: 'Ready-made Chart of Accounts, balanced journals, live Trial Balance, Profit & Loss, and credit notes.',
    meta: 'DEBITS = CREDITS',
  },
  {
    title: 'CRM, HR & API',
    price: '$19 / mo',
    desc: 'Pipeline tracking, employee records, leave approvals, webhooks, and scoped API keys on the same database.',
    meta: 'READY TO INTEGRATE',
  },
];

const SPECIFICATIONS = [
  {
    label: '01 · PRIVACY',
    title: 'Private By Architecture',
    copy: 'Every organization is strictly isolated from every other—your data, users, and permissions never cross boundaries.',
  },
  {
    label: '02 · TRUST',
    title: 'Audit-Ready Books',
    copy: 'Every order, invoice, purchase, and journal entry stays sequential, balanced, and permanently traceable.',
  },
  {
    label: '03 · FREEDOM',
    title: 'Pay Only For What You Run',
    copy: 'Start with Platform Core at $0 and switch modules on or off anytime—dependencies resolve automatically.',
  },
];

export function LandingPage() {
  const { user } = useAuth();
  const [scrollProgress, setScrollProgress] = useState(0);
  const [ribbonProgress, setRibbonProgress] = useState(0);

  const plateRef = useRef<HTMLDivElement | null>(null);
  const ribbonSectionRef = useRef<HTMLElement | null>(null);

  useEffect(() => {
    const prefersReduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    let rafId = 0;

    const onFrame = () => {
      rafId = 0;
      const sy = window.scrollY;
      const maxScroll = Math.max(1, document.documentElement.scrollHeight - window.innerHeight);
      setScrollProgress(Math.min(1, Math.max(0, sy / maxScroll)));

      if (!prefersReduced && plateRef.current) {
        const rect = plateRef.current.getBoundingClientRect();
        const vh = window.innerHeight || 1;
        const pct = Math.min(1, Math.max(0, 1 - rect.top / (vh + rect.height)));
        const translateY = (0.5 - pct) * 20;
        const scale = 1.02 - Math.abs(pct - 0.5) * 0.02;
        plateRef.current.style.transform = `translate3d(0, ${translateY.toFixed(2)}px, 0) scale(${scale.toFixed(4)})`;
      }

      if (ribbonSectionRef.current) {
        const rect = ribbonSectionRef.current.getBoundingClientRect();
        const total = Math.max(1, ribbonSectionRef.current.offsetHeight - window.innerHeight);
        const raw = Math.min(1, Math.max(0, -rect.top / total));
        setRibbonProgress(prefersReduced ? 0 : raw);
      }
    };

    const schedule = () => {
      if (!rafId) rafId = window.requestAnimationFrame(onFrame);
    };

    onFrame();
    window.addEventListener('scroll', schedule, { passive: true });
    window.addEventListener('resize', schedule, { passive: true });

    const els = document.querySelectorAll('.mono-reveal');
    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            entry.target.classList.add('is-visible');
            observer.unobserve(entry.target);
          }
        });
      },
      { threshold: 0.12, rootMargin: '0px 0px -30px 0px' }
    );
    els.forEach((el) => observer.observe(el));

    return () => {
      window.removeEventListener('scroll', schedule);
      window.removeEventListener('resize', schedule);
      if (rafId) window.cancelAnimationFrame(rafId);
      observer.disconnect();
    };
  }, []);

  const ribbonTranslatePct = ribbonProgress * 58;

  return (
    <div
      className="min-h-screen bg-[#F5F2EB] text-[#0E0F10] selection:bg-[#0F4C3A] selection:text-white"
      style={{
        backgroundImage:
          'linear-gradient(to right, rgba(14,15,16,0.055) 1px, transparent 1px), linear-gradient(to bottom, rgba(14,15,16,0.055) 1px, transparent 1px)',
        backgroundSize: '64px 64px',
      }}
    >
      {/* Minimal Swiss Masthead */}
      <header className="fixed inset-x-0 top-0 z-50 border-b border-[#0E0F10]/12 bg-[#F5F2EB]/90 backdrop-blur-md">
        <div className="mx-auto flex h-16 max-w-[1440px] items-center justify-between px-5 sm:px-10">
          <Link to="/" className="flex items-center gap-2.5 text-[15px] font-semibold tracking-[-0.025em] text-[#0E0F10]">
            <BrandMark size={20} />
            <span>NexERP</span>
          </Link>

          <nav aria-label="Primary navigation" className="hidden items-center gap-8 text-[13px] font-medium text-[#4B5056] md:flex">
            <a href="#top" className="transition hover:text-[#0E0F10]">Home</a>
            <a href="#ribbon" className="transition hover:text-[#0E0F10]">Pricing</a>
            <a href="#plate" className="transition hover:text-[#0E0F10]">Workspace</a>
            <a href="#specs" className="transition hover:text-[#0E0F10]">Architecture</a>
            <Link to="/docs" className="transition hover:text-[#0E0F10]">Docs</Link>
            <a href="#contact" className="transition hover:text-[#0E0F10]">Contact</a>
          </nav>

          <div className="flex items-center gap-4">
            {user ? (
              <Link
                to="/app"
                className="inline-flex items-center gap-1.5 bg-[#0E0F10] px-4 py-2 font-mono text-[11px] uppercase tracking-[0.12em] text-[#F5F2EB] transition hover:bg-[#0F4C3A]"
              >
                Workspace <ArrowUpRight className="h-3.5 w-3.5" />
              </Link>
            ) : (
              <>
                <Link to="/login" className="font-mono text-[11px] uppercase tracking-[0.12em] text-[#0E0F10] underline-offset-4 hover:underline">
                  Sign in
                </Link>
                <Link
                  to="/register?plan=paid"
                  className="inline-flex items-center gap-1.5 bg-[#0E0F10] px-4 py-2 font-mono text-[11px] uppercase tracking-[0.12em] text-[#F5F2EB] transition hover:bg-[#0F4C3A]"
                >
                  Start <ArrowRight className="h-3.5 w-3.5" />
                </Link>
              </>
            )}
          </div>
        </div>
        <div
          aria-hidden="true"
          className="h-[2px] bg-[#0F4C3A] transition-transform duration-75 ease-out"
          style={{ transformOrigin: 'left center', transform: `scaleX(${scrollProgress.toFixed(4)})` }}
        />
      </header>

      <main>
        {/* 1. MONUMENTAL EDGE-TO-EDGE SWISS HERO */}
        <section id="top" className="mx-auto max-w-[1440px] px-5 pt-24 pb-14 sm:px-10 sm:pt-24 sm:pb-20">
          <h1 className="mt-4 font-display text-[clamp(3rem,8.4vw,7.6rem)] font-medium leading-[0.88] tracking-[-0.05em] text-[#0E0F10]">
            Make
            <br />
            business operations,
            <br />
            <span className="text-[#0F4C3A]">feel effortless.</span>
          </h1>

          <div className="mt-8 grid grid-cols-1 gap-8 border-t border-[#0E0F10]/20 pt-7 lg:grid-cols-12">
            <div className="flex flex-col justify-start lg:col-span-4">
              <p className="max-w-sm text-[15.5px] leading-[1.6] text-[#35393E]">
                One shared system for inventory, warehouses, purchasing, sales, invoicing,
                accounting, CRM, and HR—so you only pay for the modules your team actually uses.
              </p>
              <div className="mt-7 flex flex-wrap items-center gap-4">
                <Link
                  to="/register?plan=trial"
                  className="inline-flex items-center gap-2 bg-[#0F4C3A] px-6 py-3.5 text-sm font-medium text-white transition hover:bg-[#0B3A2C]"
                >
                  Start 14-day free trial <ArrowRight className="h-4 w-4" />
                </Link>
                <a
                  href="#ribbon"
                  className="inline-flex items-center gap-1.5 border-b border-[#0E0F10] pb-1 font-mono text-[11px] uppercase tracking-[0.12em] text-[#0E0F10] transition hover:border-[#0F4C3A] hover:text-[#0F4C3A]"
                >
                  Browse modules <ArrowDownRight className="h-3.5 w-3.5" />
                </a>
              </div>
            </div>

            {/* Clean Architectural Photo Diptych 
            <div className="grid grid-cols-2 gap-4 sm:gap-6 lg:col-span-8">
              <div>
                <div className="aspect-[4/3] overflow-hidden border border-[#0E0F10]/15 bg-[#EAE6DC]">
                  <img
                    src="/images/nexerp-swiss-plate.jpg"
                    alt="Sunlit enterprise operations headquarters overlooking pine courtyard"
                    className="h-full w-full object-cover object-center"
                  />
                </div>
              </div>
              <div className="mt-8 sm:mt-12">
                <div className="aspect-[4/3] overflow-hidden border border-[#0E0F10]/15 bg-[#EAE6DC]">
                  <img
                    src="/images/nexerp-swiss-aisle.jpg"
                    alt="Symmetrical minimalist high-bay warehouse aisle in morning light"
                    className="h-full w-full object-cover object-center"
                  />
                </div>
              </div>
            </div>*/}
          </div>
        </section>

        {/* 2. SCROLL-SCRUBBED HORIZONTAL MODULE RIBBON */}
        <section ref={ribbonSectionRef} id="ribbon" className="relative h-[220vh] border-y border-[#0E0F10] bg-[#0E0F10] text-[#F5F2EB]">
          <div className="sticky top-0 flex h-screen flex-col justify-center overflow-hidden">
            <div className="mx-auto mb-10 flex w-full max-w-[1440px] items-end justify-between px-5 sm:px-10">
              <div>
                <h2 className="mt-2 font-display text-3xl font-medium tracking-[-0.03em] sm:text-5xl">
                  Start with one. Add the rest as you grow.
                </h2>
              </div>
            </div>

            <div className="w-full overflow-hidden">
              <div
                className="flex gap-6 px-5 transition-transform duration-100 ease-out will-change-transform sm:px-10"
                style={{ transform: `translate3d(-${ribbonTranslatePct.toFixed(2)}%, 0, 0)` }}
              >
                {RIBBON_MODULES.map((m, idx) => (
                  <article
                    key={m.title}
                    className="flex h-[340px] w-[300px] shrink-0 flex-col justify-between border border-white/15 bg-[#151719] p-7 sm:h-[380px] sm:w-[380px]"
                  >
                    <div>
                      <div className="flex items-center justify-between font-mono text-[11px] text-[#7EC4AC]">
                        <span>{String(idx + 1).padStart(2, '0')}</span>
                      </div>
                      <h3 className="mt-6 font-display text-3xl font-medium tracking-[-0.03em] text-white">
                        {m.title}
                      </h3>
                      <p className="mt-4 text-[14.5px] leading-[1.6] text-[#B0B6BC]">{m.desc}</p>
                    </div>
                    <div className="flex items-end justify-between border-t border-white/10 pt-4 font-mono">
                      <span className="text-[10.5px] uppercase tracking-[0.12em] text-[#8E9399]">{m.meta}</span>
                      <span className="text-lg font-medium text-white">{m.price}</span>
                    </div>
                  </article>
                ))}
              </div>
            </div>
          </div>
        </section>

        {/* 3. EDITORIAL MONOGRAPH DASHBOARD PLATE */}
        <section id="plate" className="mx-auto max-w-[1440px] px-5 py-20 sm:px-10 sm:py-28">
          {/* Editorial Header Row */}
          <div className="nex-reveal mono-reveal grid grid-cols-1 gap-6 border-t border-[#0E0F10]/20 pt-8 lg:grid-cols-12 lg:items-end">
            <div className="lg:col-span-7">
              <h2 className="mt-3 font-display text-[clamp(2rem,4.2vw,3.4rem)] font-medium leading-[1.02] tracking-[-0.035em] text-[#0E0F10]">
                One floor. Every number live.
              </h2>
            </div>
          </div>

          {/* Asymmetric 12-Column Monograph Spread */}
          <div className="mt-12 grid grid-cols-1 gap-10 lg:grid-cols-12 lg:items-stretch lg:gap-0">
            {/* Elevated Architectural Mat with Registration Ticks */}
            <div className="nex-reveal mono-reveal relative lg:col-span-9 lg:pr-10">
              <div className="relative border border-[#0E0F10]/15 bg-[#ECE8DF] p-4 sm:p-7">
                {/* Corner print registration ticks */}
                <span aria-hidden="true" className="pointer-events-none absolute -top-2.5 -left-2.5 h-5 w-5 border-t border-l border-[#0E0F10]/45" />
                <span aria-hidden="true" className="pointer-events-none absolute -top-2.5 -right-2.5 h-5 w-5 border-t border-r border-[#0E0F10]/45" />
                <span aria-hidden="true" className="pointer-events-none absolute -bottom-2.5 -left-2.5 h-5 w-5 border-b border-l border-[#0E0F10]/45" />
                <span aria-hidden="true" className="pointer-events-none absolute -bottom-2.5 -right-2.5 h-5 w-5 border-b border-r border-[#0E0F10]/45" />

                {/* Subtle Plate Index Bar (no browser chrome / dots) */}
                <div className="mb-3 flex items-center justify-between font-mono text-[10px] uppercase tracking-[0.14em] text-[#5B6066]">
                  <span>Operational Dashboard</span>
                  <span className="hidden sm:inline">Live Tenant View</span>
                </div>

                {/* Screenshot Container */}
                <div className="overflow-hidden border border-[#0E0F10]/15 bg-white shadow-[0_24px_56px_-22px_rgba(14,15,16,0.22),0_2px_8px_-2px_rgba(14,15,16,0.08)]">
                  <div ref={plateRef} className="w-full will-change-transform">
                    <img
                      src="/images/nexerp-dashboard-preview.png"
                      alt="NexERP operational dashboard showing modular navigation, open receivables, and low-stock alerts"
                      className="block h-auto w-full"
                    />
                  </div>
                </div>
              </div>
            </div>

            {/* Restrained Swiss Margin Callouts */}
            <aside className="flex flex-col justify-between border-t border-[#0E0F10]/15 pt-8 lg:col-span-3 lg:border-t-0 lg:border-l lg:pt-0 lg:pl-8">
              <div className="flex flex-col divide-y divide-[#0E0F10]/15">
                <div className="nex-reveal mono-reveal pb-6" style={{ transitionDelay: '60ms' }}>
                  <div className="flex items-center gap-2 font-mono text-[10.5px] uppercase tracking-[0.14em] text-[#0F4C3A]">
                    <span className="inline-block h-px w-4 bg-[#0F4C3A]" aria-hidden="true" />
                    <span>01 · Modular Navigation</span>
                  </div>
                  <p className="mt-2.5 text-[13.5px] leading-[1.6] text-[#4B5056]">
                    Left rail exposes only active modules—Inventory, Warehouses, Procurement,
                    Orders, Accounting, CRM, and HR—scoped by RBAC.
                  </p>
                </div>

                <div className="nex-reveal mono-reveal py-6" style={{ transitionDelay: '120ms' }}>
                  <div className="flex items-center gap-2 font-mono text-[10.5px] uppercase tracking-[0.14em] text-[#0F4C3A]">
                    <span className="inline-block h-px w-4 bg-[#0F4C3A]" aria-hidden="true" />
                    <span>02 · Open Receivables</span>
                  </div>
                  <p className="mt-2.5 text-[13.5px] leading-[1.6] text-[#4B5056]">
                    Top KPI strip surfaces active SKUs, seats, sales orders, and live issued or
                    partially paid receivables in one glance.
                  </p>
                </div>

                <div className="nex-reveal mono-reveal pt-6" style={{ transitionDelay: '180ms' }}>
                  <div className="flex items-center gap-2 font-mono text-[10.5px] uppercase tracking-[0.14em] text-[#0F4C3A]">
                    <span className="inline-block h-px w-4 bg-[#0F4C3A]" aria-hidden="true" />
                    <span>03 · Low-Stock Alerts</span>
                  </div>
                  <p className="mt-2.5 text-[13.5px] leading-[1.6] text-[#4B5056]">
                    Ranked shortfall ledger flags SKU health, warehouse code, available units, and
                    exact reorder deficit before stockouts hit.
                  </p>
                </div>
              </div>
            </aside>
          </div>
        </section>

        {/* 4. ARCHITECTURAL SPECIFICATION LEDGER */}
        <section id="specs" className="border-t border-[#0E0F10] bg-[#F5F2EB] py-20 sm:py-28">
          <div className="mx-auto max-w-[1440px] px-5 sm:px-10">
            <h2 className="nex-reveal mono-reveal max-w-4xl font-display text-[clamp(2.2rem,5vw,4.4rem)] font-medium leading-[1.0] tracking-[-0.04em] text-[#0E0F10]">
              Stop paying for modules you never open.
            </h2>
            <p className="mt-4 max-w-2xl text-[16px] leading-[1.6] text-[#4B5056]">
              Replace bloated monoliths and disconnected spreadsheets with one secure, growing workspace built on a single source of truth.
            </p>

            <div className="mt-14 grid grid-cols-1 divide-y divide-[#0E0F10]/20 border-y border-[#0E0F10]/20 md:grid-cols-3 md:divide-x md:divide-y-0">
              {SPECIFICATIONS.map((s, idx) => (
                <div
                  key={s.label}
                  className="nex-reveal mono-reveal py-8 md:px-8 md:first:pl-0 md:last:pr-0"
                  style={{ transitionDelay: `${idx * 80}ms` }}
                >
                  <p className="font-mono text-[10.5px] uppercase tracking-[0.14em] text-[#0F4C3A]">{s.label}</p>
                  <h3 className="mt-4 font-display text-2xl font-medium tracking-[-0.025em] text-[#0E0F10]">
                    {s.title}
                  </h3>
                  <p className="mt-3 text-[14.5px] leading-[1.65] text-[#4B5056]">{s.copy}</p>
                </div>
              ))}
            </div>
          </div>
        </section>

        {/* 5. CLOSING CTA */}
        <section className="border-t border-[#0E0F10] bg-[#0F4C3A] px-5 py-24 text-[#F5F2EB] sm:px-10 sm:py-32">
          <div className="mx-auto flex max-w-[1440px] flex-col items-start justify-between gap-10 lg:flex-row lg:items-end">
            <h2 className="nex-reveal mono-reveal font-display text-[clamp(2.6rem,6vw,5.4rem)] font-medium leading-[0.94] tracking-[-0.045em]">
              Start free for
              <br />
              14 days today.
            </h2>
            <div className="flex flex-wrap gap-4">
              <Link
                to="/register?plan=trial"
                className="inline-flex items-center gap-2 bg-[#F5F2EB] px-7 py-4 font-mono text-xs font-semibold uppercase tracking-[0.12em] text-[#0E0F10] transition hover:bg-white"
              >
                Pick your modules <ArrowRight className="h-4 w-4" />
              </Link>
              <Link
                to="/login"
                className="inline-flex items-center gap-2 border border-white/40 px-7 py-4 font-mono text-xs font-medium uppercase tracking-[0.12em] text-white transition hover:border-white"
              >
                Sign in
              </Link>
            </div>
          </div>
        </section>
      </main>

      <footer id="contact" className="border-t border-[#0E0F10] bg-[#F5F2EB] px-5 pt-14 pb-8 sm:px-10">
        <div className="mx-auto max-w-[1440px]">
          <div className="grid grid-cols-1 gap-10 pb-12 sm:grid-cols-12">
            <div className="sm:col-span-5">
              <div className="flex items-center gap-2.5 text-[15px] font-semibold tracking-[-0.025em] text-[#0E0F10]">
                <BrandMark size={18} />
                <span>NexERP</span>
              </div>
              <p className="mt-3 max-w-sm text-[14px] leading-[1.6] text-[#4B5056]">
                A modular, multi-tenant cloud ERP built on one shared ledger. Start with the apps your team uses today and expand without migrating systems.
              </p>
            </div>

            <div className="sm:col-span-3">
              <p className="font-mono text-[10.5px] uppercase tracking-[0.14em] text-[#0F4C3A]">Platform</p>
              <ul className="mt-4 space-y-2.5 text-[13.5px] text-[#4B5056]">
                <li><a href="#ribbon" className="transition hover:text-[#0E0F10]">Pricing</a></li>
                <li><a href="#plate" className="transition hover:text-[#0E0F10]">Live Workspace</a></li>
                <li><a href="#specs" className="transition hover:text-[#0E0F10]">Architecture</a></li>
                <li><Link to="/register?plan=trial" className="transition hover:text-[#0E0F10]">Start 14-day free trial</Link></li>
              </ul>
            </div>

            <div className="sm:col-span-4">
              <p className="font-mono text-[10.5px] uppercase tracking-[0.14em] text-[#0F4C3A]">Contact</p>
              <ul className="mt-4 space-y-2.5 text-[13.5px] text-[#4B5056]">
                <li>
                  <a href="mailto:ayushagrawal0429@gmail.com" className="transition hover:text-[#0E0F10]">
                    ayushagrawal0429@gmail.com
                  </a>
                </li>
                <li>
                  <a href="mailto:ayushagrawal0429@gmail.com?subject=NexERP%20Enterprise%20Onboarding" className="transition hover:text-[#0E0F10]">
                    Enterprise onboarding &amp; support
                  </a>
                </li>
                <li className="font-mono text-[11.5px] text-[#6B7076]">Mon–Fri · 09:00–18:00 IST</li>
              </ul>
            </div>
          </div>

          <div className="flex flex-wrap items-center justify-between gap-4 border-t border-[#0E0F10]/15 pt-6 font-mono text-[11px] uppercase tracking-[0.1em] text-[#4B5056]">
            <span>© 2026 NexERP. All rights reserved.</span>
            <div className="flex flex-wrap items-center gap-6">
              <Link to="/terms" className="transition hover:text-[#0E0F10]">Terms of Service</Link>
              <Link to="/privacy" className="transition hover:text-[#0E0F10]">Privacy Policy</Link>
              <Link to="/refund" className="transition hover:text-[#0E0F10]">Refund &amp; Cancellation</Link>
            </div>
          </div>
        </div>
      </footer>
    </div>
  );
}
