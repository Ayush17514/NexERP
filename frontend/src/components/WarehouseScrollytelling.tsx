import { useEffect, useRef, useState } from 'react';

interface StoryBeat {
  step: string;
  eyebrow: string;
  title: string;
  description: string;
  metricLabel: string;
  metricValue: string;
  image: string;
  alt: string;
}

const STORY_BEATS: StoryBeat[] = [
  {
    step: '01',
    eyebrow: 'Inbound & Automation',
    title: 'Every pallet hits the ledger the moment it clears the dock.',
    description:
      'Purchase orders convert into goods receipts with optimistic stock locking—eliminating double-counts across automated picking floors and manual receiving bays.',
    metricLabel: 'SKU Sync Accuracy',
    metricValue: '99.98%',
    image: '/images/warehouse-robotics-floor.webp',
    alt: 'Autonomous robotic arm loading cartons along a modern warehouse conveyor line',
  },
  {
    step: '02',
    eyebrow: 'Multi-Warehouse Depth',
    title: 'Balance regional hubs without spreadsheet handoffs.',
    description:
      'Track physical, reserved, and available inventory across every aisle and facility. Atomic inter-warehouse transfers keep both source and destination balanced in one transaction.',
    metricLabel: 'Transfer Settlement',
    metricValue: 'Atomic · <40ms',
    image: '/images/warehouse-robotics-aisle.webp',
    alt: 'Robotic picker moving stock between high-bay shelving aisles in a warehouse',
  },
  {
    step: '03',
    eyebrow: 'Order-to-Cash & GL',
    title: 'Shipments automatically post to your double-entry books.',
    description:
      'Sales approvals reserve real stock, invoices consume it with gapless numbering, and payments auto-post balanced debit and credit lines straight into your live Trial Balance and P&L.',
    metricLabel: 'Trial Balance Check',
    metricValue: 'DR = CR · Live',
    image: '/images/warehouse-robotics-floor.webp',
    alt: 'Automated fulfillment floor synced with real-time financial accounting',
  },
];

export function WarehouseScrollytelling() {
  const sectionRef = useRef<HTMLElement | null>(null);
  const [progress, setProgress] = useState(0);

  useEffect(() => {
    const prefersReduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    let rafId = 0;

    const update = () => {
      rafId = 0;
      const el = sectionRef.current;
      if (!el) return;
      const rect = el.getBoundingClientRect();
      const total = Math.max(1, el.offsetHeight - window.innerHeight);
      const raw = -rect.top / total;
      const clamped = Math.min(1, Math.max(0, raw));
      setProgress(prefersReduced ? 0.5 : clamped);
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

  const activeIndex = progress < 0.34 ? 0 : progress < 0.68 ? 1 : 2;
  const activeBeat = STORY_BEATS[activeIndex];
  // Subtle parallax & depth scale driven directly by scroll progress
  const zoomScale = 1.03 + progress * 0.08;
  const driftY = (progress - 0.5) * -28;

  return (
    <section
      ref={sectionRef}
      id="scrollytelling"
      className="relative border-y border-[#272A2E] bg-[#111315] text-white"
    >
      <div className="mx-auto grid max-w-6xl grid-cols-1 gap-10 px-5 py-20 sm:px-8 lg:grid-cols-12 lg:gap-12 lg:py-24">
        {/* Left: Narrative Beats advancing in sync with scroll */}
        <div className="space-y-12 lg:col-span-5 lg:py-16">
          <div className="nex-reveal">
            <p className="font-mono text-[11px] uppercase tracking-[0.14em] text-[#7EC4AC]">
              How NexERP Moves With Your Floor
            </p>
            <h2 className="mt-3 font-display text-3xl font-semibold tracking-[-0.03em] text-white sm:text-4xl">
              From dock scan to balanced ledger.
            </h2>
            {/* Live scroll progress rail */}
            <div className="mt-6 h-1 w-full overflow-hidden rounded-full bg-white/10">
              <div
                className="h-full rounded-full bg-[#7EC4AC] transition-transform duration-150 ease-out"
                style={{
                  transformOrigin: 'left center',
                  transform: `scaleX(${Math.max(0.06, progress).toFixed(4)})`,
                }}
              />
            </div>
          </div>

          <div className="space-y-16 lg:space-y-32">
            {STORY_BEATS.map((beat, idx) => {
              const isActive = idx === activeIndex;
              return (
                <article
                  key={beat.step}
                  className={`rounded-xl border p-6 transition-all duration-500 ${
                    isActive
                      ? 'translate-x-0 border-[#7EC4AC]/50 bg-[#191D20] opacity-100 shadow-[0_20px_50px_-24px_rgba(0,0,0,0.65)]'
                      : 'border-white/10 bg-white/[0.02] opacity-55 lg:translate-x-1'
                  }`}
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-mono text-[11px] uppercase tracking-[0.12em] text-[#7EC4AC]">
                      {beat.step} · {beat.eyebrow}
                    </span>
                    <span
                      className={`h-2 w-2 rounded-full transition-colors ${
                        isActive ? 'bg-[#7EC4AC] nex-pulse-dot' : 'bg-white/25'
                      }`}
                    />
                  </div>
                  <h3 className="mt-3 font-display text-xl font-semibold tracking-[-0.02em] text-white">
                    {beat.title}
                  </h3>
                  <p className="mt-2.5 text-[14.5px] leading-[1.65] text-[#B8BEC5]">
                    {beat.description}
                  </p>
                  <div className="mt-5 flex items-center justify-between border-t border-white/10 pt-3.5 font-mono text-xs">
                    <span className="text-[#8E9399]">{beat.metricLabel}</span>
                    <span className="font-semibold text-[#7EC4AC]">{beat.metricValue}</span>
                  </div>
                </article>
              );
            })}
          </div>
        </div>

        {/* Right: Sticky Parallax Viewport cross-fading between uploaded robotic warehouse images */}
        <div className="lg:col-span-7">
          <div className="lg:sticky lg:top-24">
            <div className="relative aspect-[16/10] w-full overflow-hidden rounded-2xl border border-white/15 bg-[#181B1F] shadow-2xl">
              {STORY_BEATS.map((beat, idx) => (
                <div
                  key={beat.step}
                  aria-hidden={idx !== activeIndex}
                  className={`absolute inset-0 transition-opacity duration-700 ease-out will-change-transform ${
                    idx === activeIndex ? 'opacity-100' : 'opacity-0'
                  }`}
                  style={{
                    transform: `translate3d(0, ${driftY.toFixed(1)}px, 0) scale(${zoomScale.toFixed(4)})`,
                  }}
                >
                  <img
                    src={beat.image}
                    alt={beat.alt}
                    className="h-full w-full object-cover object-center"
                  />
                </div>
              ))}

              {/* Architectural scrim */}
              <div
                aria-hidden="true"
                className="pointer-events-none absolute inset-0 bg-gradient-to-t from-[#111315]/85 via-[#111315]/15 to-transparent"
              />

              {/* Scroll-synced live HUD overlay */}
              <div className="absolute inset-x-0 bottom-0 flex flex-wrap items-end justify-between gap-4 p-5 sm:p-6">
                <div className="rounded-lg border border-white/15 bg-[#111315]/70 px-4 py-3 backdrop-blur-md">
                  <p className="font-mono text-[10px] uppercase tracking-[0.14em] text-[#7EC4AC]">
                    Active Stage {activeBeat.step} / 03
                  </p>
                  <p className="mt-0.5 text-sm font-semibold text-white">{activeBeat.eyebrow}</p>
                </div>
                <div className="rounded-lg border border-[#7EC4AC]/35 bg-[#0F4C3A]/85 px-4 py-2.5 text-right backdrop-blur-md">
                  <p className="font-mono text-[10px] uppercase tracking-[0.12em] text-[#CFEBE0]">
                    {activeBeat.metricLabel}
                  </p>
                  <p className="font-mono text-base font-semibold tabular-nums text-white">
                    {activeBeat.metricValue}
                  </p>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}
