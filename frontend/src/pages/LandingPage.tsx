import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowDownRight, ArrowRight, ArrowUpRight } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { BrandMark } from '../components/BrandMark';

const RIBBON_MODULES = [
  {
    num: '01',
    title: 'Inventory',
    price: '$19 / mo',
    tag: 'OPTIMISTIC LOCKING',
    desc: 'SKU catalogs, categories, stock movements, and automated reorder alerts across every bay.',
    meta: 'REAL-TIME BALANCES',
  },
  {
    num: '02',
    title: 'Warehouses',
    price: '$15 / mo',
    tag: 'ATOMIC TRANSFERS',
    desc: 'Track physical, reserved, and available inventory across unlimited regional facilities.',
    meta: 'ZERO OVERSELLING',
  },
  {
    num: '03',
    title: 'Sales & Invoicing',
    price: '$24 / mo',
    tag: 'GAPLESS SEQUENCES',
    desc: 'Approval workflows, automatic stock reservation, tax math, and printable PDF invoices.',
    meta: 'SO → INV → PAID',
  },
  {
    num: '04',
    title: 'Accounting & GL',
    price: '$29 / mo',
    tag: 'DOUBLE-ENTRY',
    desc: 'Standard Chart of Accounts, balanced journals, live Trial Balance, P&L, and credit notes.',
    meta: 'DR = CR ENFORCED',
  },
  {
    num: '05',
    title: 'CRM Pipeline',
    price: '$19 / mo',
    tag: 'REVENUE FORECAST',
    desc: 'Structured lead intake, deal stage progression, and open versus won opportunity totals.',
    meta: 'NEW → WON',
  },
  {
    num: '06',
    title: 'HR & Automation',
    price: '$22 / mo',
    tag: 'API & WEBHOOKS',
    desc: 'Employee directory, leave approvals, HMAC-signed outbound webhooks, and scoped API keys.',
    meta: 'EVENT-DRIVEN',
  },
];

const SPECIFICATIONS = [
  {
    label: '01 · ISOLATION',
    title: 'Composite Tenant Keys',
    copy: 'Every row across PostgreSQL enforces (tenant_id, id) foreign keys beneath fail-closed RBAC and live subscription checks.',
  },
  {
    label: '02 · PRECISION',
    title: 'Gapless Financial Ledgers',
    copy: 'Sequential numbering for SO, INV, PO, JE, CN, and LD documents paired with strict balanced debit/credit posting.',
  },
  {
    label: '03 · MODULARITY',
    title: 'Pay-Per-Module Pricing',
    copy: 'Start with Platform Core at $0 and activate only the apps your teams operate—dependencies resolve automatically.',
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
        const scale = 1.02 + pct * 0.09;
        plateRef.current.style.transform = `scale(${scale.toFixed(4)})`;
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

          <nav className="hidden items-center gap-8 font-mono text-[11px] uppercase tracking-[0.14em] text-[#4B5056] md:flex">
            <a href="#ribbon" className="transition hover:text-[#0E0F10]">01 · Modules</a>
            <a href="#plate" className="transition hover:text-[#0E0F10]">02 · Floor</a>
            <a href="#specs" className="transition hover:text-[#0E0F10]">03 · Architecture</a>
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
                  to="/register"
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
        <section className="mx-auto max-w-[1440px] px-5 pt-24 pb-14 sm:px-10 sm:pt-24 sm:pb-20">
          <h1 className="mt-4 font-display text-[clamp(3rem,8.4vw,7.6rem)] font-medium leading-[0.88] tracking-[-0.05em] text-[#0E0F10]">
            Enterprise
            <br />
            operations,
            <br />
            <span className="text-[#0F4C3A]">quietly exact.</span>
          </h1>

          <div className="mt-8 grid grid-cols-1 gap-8 border-t border-[#0E0F10]/20 pt-7 lg:grid-cols-12">
            <div className="flex flex-col justify-start lg:col-span-4">
              <p className="max-w-sm text-[15.5px] leading-[1.6] text-[#35393E]">
                One shared ledger connecting inventory, warehouses, procurement, sales, invoicing,
                accounting, CRM, and HR—priced transparently module by module.
              </p>
              <div className="mt-7 flex flex-wrap items-center gap-4">
                <Link
                  to="/register"
                  className="inline-flex items-center gap-2 bg-[#0F4C3A] px-6 py-3.5 text-sm font-medium text-white transition hover:bg-[#0B3A2C]"
                >
                  Create organization <ArrowRight className="h-4 w-4" />
                </Link>
                <a
                  href="#ribbon"
                  className="inline-flex items-center gap-1.5 border-b border-[#0E0F10] pb-1 font-mono text-[11px] uppercase tracking-[0.12em] text-[#0E0F10] transition hover:border-[#0F4C3A] hover:text-[#0F4C3A]"
                >
                  Browse modules <ArrowDownRight className="h-3.5 w-3.5" />
                </a>
              </div>
            </div>

            {/* Clean Architectural Photo Diptych */}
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
            </div>
          </div>
        </section>

        {/* 2. SCROLL-SCRUBBED HORIZONTAL MODULE RIBBON */}
        <section ref={ribbonSectionRef} id="ribbon" className="relative h-[220vh] border-y border-[#0E0F10] bg-[#0E0F10] text-[#F5F2EB]">
          <div className="sticky top-0 flex h-screen flex-col justify-center overflow-hidden">
            <div className="mx-auto mb-10 flex w-full max-w-[1440px] items-end justify-between px-5 sm:px-10">
              <div>
                <p className="font-mono text-[11px] uppercase tracking-[0.16em] text-[#7EC4AC]">
                  App Store Modularity
                </p>
                <h2 className="mt-2 font-display text-3xl font-medium tracking-[-0.03em] sm:text-5xl">
                  Six modules. One database.
                </h2>
              </div>
              <div className="hidden font-mono text-xs tabular-nums text-[#A8ADB3] sm:block">
                SCROLL → {String(Math.round(ribbonProgress * 100)).padStart(3, '0')}%
              </div>
            </div>

            <div className="w-full overflow-hidden">
              <div
                className="flex gap-6 px-5 transition-transform duration-100 ease-out will-change-transform sm:px-10"
                style={{ transform: `translate3d(-${ribbonTranslatePct.toFixed(2)}%, 0, 0)` }}
              >
                {RIBBON_MODULES.map((m) => (
                  <article
                    key={m.num}
                    className="flex h-[340px] w-[300px] shrink-0 flex-col justify-between border border-white/15 bg-[#151719] p-7 sm:h-[380px] sm:w-[380px]"
                  >
                    <div>
                      <div className="flex items-center justify-between font-mono text-[11px] text-[#7EC4AC]">
                        <span>{m.num}</span>
                        <span>{m.tag}</span>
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

        {/* 3. FULL-BLEED EDITORIAL PHOTO PLATE */}
        <section id="plate" className="mx-auto max-w-[1440px] px-5 py-20 sm:px-10 sm:py-28">
          <div className="overflow-hidden border border-[#0E0F10]/20 bg-[#EAE6DC]">
            <div ref={plateRef} className="aspect-[16/8] w-full will-change-transform">
              <img
                src="/images/nexerp-swiss-aisle.jpg"
                alt="High-bay warehouse aisle managed by NexERP"
                className="h-full w-full object-cover object-center"
              />
            </div>
          </div>
          <div className="mt-4 flex flex-wrap items-center justify-between gap-4 font-mono text-[11px] uppercase tracking-[0.12em] text-[#4B5056]">
            <span>Plate 03 — Atomic Stock Transfer &amp; GL Synchronization</span>
            <span className="text-[#0F4C3A]">DR = CR · Verified Continuous Ledger</span>
          </div>
        </section>

        {/* 4. ARCHITECTURAL SPECIFICATION LEDGER */}
        <section id="specs" className="border-t border-[#0E0F10] bg-[#F5F2EB] py-20 sm:py-28">
          <div className="mx-auto max-w-[1440px] px-5 sm:px-10">
            <h2 className="nex-reveal mono-reveal max-w-4xl font-display text-[clamp(2.2rem,5vw,4.4rem)] font-medium leading-[1.0] tracking-[-0.04em] text-[#0E0F10]">
              Built on one shared PostgreSQL ledger.
            </h2>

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
              Start with what
              <br />
              you need today.
            </h2>
            <div className="flex flex-wrap gap-4">
              <Link
                to="/register"
                className="inline-flex items-center gap-2 bg-[#F5F2EB] px-7 py-4 font-mono text-xs font-semibold uppercase tracking-[0.12em] text-[#0E0F10] transition hover:bg-white"
              >
                Create workspace <ArrowRight className="h-4 w-4" />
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

      <footer className="border-t border-[#0E0F10] bg-[#F5F2EB] px-5 py-6 sm:px-10">
        <div className="mx-auto flex max-w-[1440px] flex-wrap items-center justify-between gap-4 font-mono text-[11px] uppercase tracking-[0.1em] text-[#4B5056]">
          <div className="flex items-center gap-2 text-[#0E0F10]">
            <BrandMark size={16} />
            <span>NexERP</span>
          </div>
          <span>Multi-Tenant Modular Cloud ERP · © 2026</span>
        </div>
      </footer>
    </div>
  );
}
