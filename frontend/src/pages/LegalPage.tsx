import { useEffect } from 'react';
import { Link } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';
import { BrandMark } from '../components/BrandMark';

type LegalDocType = 'terms' | 'privacy' | 'refund';

interface LegalSection {
  heading: string;
  paragraphs: string[];
  bullets?: string[];
}

const CONTACT_EMAIL = 'ayushagrawal0429@gmail.com';
const EFFECTIVE_DATE = 'December 27, 2026';

const DOCUMENTS: Record<
  LegalDocType,
  { eyebrow: string; title: string; summary: string; sections: LegalSection[] }
> = {
  terms: {
    eyebrow: 'Legal · 01',
    title: 'Terms of Service',
    summary:
      'These terms govern your organization’s access to and use of NexERP, our modular cloud ERP platform, APIs, webhooks, and related services.',
    sections: [
      {
        heading: '1. Accounts & Organization Workspaces',
        paragraphs: [
          'When you register an organization on NexERP, you create an isolated tenant workspace governed by the primary Owner account. You are responsible for maintaining the confidentiality of login credentials, tenant-scoped API keys (nxk_*), and role assignments granted to your team members.',
          'You must provide accurate business, contact, and billing details during registration and keep them up to date.',
        ],
      },
      {
        heading: '2. Modular Subscriptions & Pricing',
        paragraphs: [
          'NexERP operates on a pay-per-module subscription model. Platform Core is included at no charge, and paid modules (such as Inventory, Multi-Warehouse, Procurement, Sales, Invoicing, Accounting, CRM, and HR) are billed monthly or annually based on the modules active in your workspace.',
          'New workspaces may receive a 14-day free trial. When a billing cycle is due, a single pending invoice is generated in Modules & Billing. Paid modules remain active only while your subscription is in good standing.',
        ],
      },
      {
        heading: '3. Acceptable Use & External Integrations',
        paragraphs: [
          'You may connect external storefronts, POS systems, accounting tools, or custom applications using NexERP REST APIs and HMAC-signed outbound webhooks. You agree not to:',
        ],
        bullets: [
          'Attempt to bypass tenant isolation, module entitlement checks, rate limits, or payment verification.',
          'Use the platform to store or transmit unlawful, fraudulent, or malicious content.',
          'Share secret API keys in public client-side code or unauthorized repositories.',
          'Interfere with platform availability or probe undocumented infrastructure endpoints.',
        ],
      },
      {
        heading: '4. Data Ownership & Availability',
        paragraphs: [
          'Your organization retains full ownership of all operational, inventory, financial, CRM, and HR records entered into NexERP. We implement industry-standard safeguards, encrypted transport (HTTPS/TLS), and strict tenant-level access controls, but we do not guarantee uninterrupted, error-free operation at all times.',
        ],
      },
      {
        heading: '5. Suspension & Termination',
        paragraphs: [
          'Workspace Owners may cancel a subscription at any time from Modules & Billing. We reserve the right to suspend workspaces with overdue unpaid balances or verified violations of these Terms.',
        ],
      },
      {
        heading: '6. Governing Law & Contact',
        paragraphs: [
          `These Terms are governed by the laws of India. For enterprise onboarding, legal inquiries, or disputes, contact us at ${CONTACT_EMAIL}.`,
        ],
      },
    ],
  },
  privacy: {
    eyebrow: 'Legal · 02',
    title: 'Privacy Policy',
    summary:
      'NexERP collects only the information needed to operate your multi-tenant workspace, verify payments securely, and support your organization.',
    sections: [
      {
        heading: '1. Information We Collect',
        paragraphs: [
          'When an organization registers and uses NexERP, we process:',
        ],
        bullets: [
          'Account & Business Data: organization name, workspace slug, industry, optional GSTIN/Tax ID, owner name, email address, phone number, and city.',
          'Operational Workspace Data: products, stock balances, warehouses, suppliers, purchase orders, sales orders, invoices, accounting journals, CRM leads, and HR records submitted by your team.',
          'Billing & Payment Metadata: selected modules, billing cycle, invoice status, and payment gateway order references. NexERP never stores your card numbers, CVV, UPI PINs, or bank passwords.',
          'Security & Audit Logs: IP addresses, login timestamps, role changes, module toggles, and API usage records to protect your workspace.',
        ],
      },
      {
        heading: '2. How We Use Information',
        paragraphs: [
          'We use your information strictly to provision and isolate your ERP workspace, authenticate users, enforce role-based access control, process and verify subscription payments, deliver transactional notifications, and maintain auditability.',
          'We do not sell, rent, or trade your organization’s data to third parties or advertisers.',
        ],
      },
      {
        heading: '3. Payment Processing',
        paragraphs: [
          'Subscription payments are processed securely by authorized payment gateways (including Cashfree Payments and Stripe, depending on availability). When you complete a payment, the gateway confirms order status back to NexERP server-side before activating your subscription or clearing a pending bill.',
        ],
      },
      {
        heading: '4. Multi-Tenant Isolation & Security',
        paragraphs: [
          'Every database query is scoped to your organization’s unique tenant_id. Passwords are hashed using strong adaptive hashing (BCrypt), authentication tokens are cryptographically signed, API keys are hashed and scoped per tenant, and all external communication uses HTTPS/TLS encryption.',
        ],
      },
      {
        heading: '5. Data Retention & Your Rights',
        paragraphs: [
          `We retain workspace data while your account remains active and as required for legal, tax, and audit obligations. Workspace Owners may request data export, correction, or deletion by emailing ${CONTACT_EMAIL}.`,
        ],
      },
      {
        heading: '6. Policy Updates & Contact',
        paragraphs: [
          `We may update this Privacy Policy as NexERP evolves. Material changes will be reflected by the effective date above. Questions may be sent to ${CONTACT_EMAIL}.`,
        ],
      },
    ],
  },
  refund: {
    eyebrow: 'Legal · 03',
    title: 'Refund & Cancellation Policy',
    summary:
      'Transparent, straightforward billing rules for NexERP modular subscriptions, cancellations, duplicate charges, and refund timelines.',
    sections: [
      {
        heading: '1. Free Trial & Transparent Billing',
        paragraphs: [
          'New organizations may evaluate NexERP with a 14-day free trial before committing to a paid subscription. Every paid module’s monthly price is displayed clearly in your billing currency before checkout.',
        ],
      },
      {
        heading: '2. Cancellation Policy',
        paragraphs: [
          'Workspace Owners may cancel their subscription at any time from Modules & Billing with no cancellation fee. After cancellation, you will not be billed for future cycles, and paid modules remain disabled once the current paid period expires.',
          'You may also disable individual optional modules at any time to reduce your next billing cycle’s total.',
        ],
      },
      {
        heading: '3. Refund Eligibility',
        paragraphs: [
          'Because NexERP provides instant access to cloud ERP software, completed monthly and annual subscription payments are generally non-refundable once the billing period has begun. However, we will issue a full or prorated refund in the following cases:',
        ],
        bullets: [
          'Duplicate or accidental multiple charges for the same billing period.',
          'Verified payment deducted by the bank/UPI while the order failed to activate or remained uncredited.',
          'Billing errors resulting from incorrect module pricing or system malfunction.',
          'Refund requests submitted within 7 days of an initial first-time subscription charge if the workspace was not actively used.',
        ],
      },
      {
        heading: '4. How to Request a Refund',
        paragraphs: [
          `Email ${CONTACT_EMAIL} from your registered Owner email address with your organization slug, invoice number (SAAS-...), and payment reference ID (e.g., nexerp_...). We review all requests within 2 business days.`,
        ],
      },
      {
        heading: '5. Refund Processing Timeline',
        paragraphs: [
          'Approved refunds are returned to the original payment method (UPI, card, or net banking) via Cashfree Payments or the applicable gateway. Depending on your bank, funds typically reflect within 5–7 business days.',
        ],
      },
    ],
  },
};

const NAV_LINKS: Array<{ type: LegalDocType; label: string; to: string }> = [
  { type: 'terms', label: 'Terms', to: '/terms' },
  { type: 'privacy', label: 'Privacy', to: '/privacy' },
  { type: 'refund', label: 'Refunds', to: '/refund' },
];

export function LegalPage({ type }: { type: LegalDocType }) {
  const doc = DOCUMENTS[type];

  useEffect(() => {
    window.scrollTo(0, 0);
  }, [type]);

  return (
    <div
      className="min-h-screen bg-[#F5F2EB] text-[#0E0F10]"
      style={{
        backgroundImage:
          'linear-gradient(to right, rgba(14,15,16,0.05) 1px, transparent 1px), linear-gradient(to bottom, rgba(14,15,16,0.05) 1px, transparent 1px)',
        backgroundSize: '64px 64px',
      }}
    >
      <header className="sticky top-0 z-20 border-b border-[#0E0F10]/10 bg-[#F5F2EB]/92 backdrop-blur-md">
        <div className="mx-auto flex h-16 max-w-5xl items-center justify-between px-6 sm:px-8">
          <Link to="/" className="inline-flex items-center gap-2.5 text-[15px] font-semibold tracking-[-0.025em]">
            <BrandMark size={20} />
            <span>NexERP</span>
          </Link>

          <nav className="flex items-center gap-5 font-mono text-[11px] uppercase tracking-[0.12em]">
            {NAV_LINKS.map((item) => (
              <Link
                key={item.type}
                to={item.to}
                className={`transition ${
                  item.type === type
                    ? 'font-semibold text-[#0F4C3A] underline decoration-[#0F4C3A] underline-offset-8'
                    : 'text-[#6B7076] hover:text-[#0E0F10]'
                }`}
              >
                {item.label}
              </Link>
            ))}
          </nav>
        </div>
      </header>

      <main className="mx-auto max-w-3xl px-6 py-14 sm:px-8 sm:py-20">
        <Link
          to="/"
          className="inline-flex items-center gap-1.5 font-mono text-[11px] uppercase tracking-[0.12em] text-[#4B5056] transition hover:text-[#0E0F10]"
        >
          <ArrowLeft className="h-3.5 w-3.5" /> Back to overview
        </Link>

        <header className="mt-8 border-b border-[#0E0F10]/15 pb-8">
          <p className="font-mono text-[11px] uppercase tracking-[0.16em] text-[#0F4C3A]">
            {doc.eyebrow}
          </p>
          <h1 className="mt-3 font-display text-4xl font-semibold tracking-[-0.03em] text-[#0E0F10] sm:text-5xl">
            {doc.title}
          </h1>
          <p className="mt-4 max-w-2xl text-[15.5px] leading-relaxed text-[#4B5056]">
            {doc.summary}
          </p>
          <p className="mt-5 font-mono text-[11px] uppercase tracking-[0.12em] text-[#6B7076]">
            Effective Date: {EFFECTIVE_DATE} · Contact: {CONTACT_EMAIL}
          </p>
        </header>

        <article className="mt-10 space-y-10">
          {doc.sections.map((section) => (
            <section key={section.heading} className="space-y-3">
              <h2 className="font-display text-xl font-semibold tracking-[-0.02em] text-[#0E0F10]">
                {section.heading}
              </h2>
              {section.paragraphs.map((p, idx) => (
                <p key={idx} className="text-[14.5px] leading-[1.75] text-[#373B40]">
                  {p}
                </p>
              ))}
              {section.bullets && (
                <ul className="space-y-2 pt-1 pl-5 text-[14.5px] leading-[1.7] text-[#373B40] list-disc marker:text-[#0F4C3A]">
                  {section.bullets.map((b, idx) => (
                    <li key={idx}>{b}</li>
                  ))}
                </ul>
              )}
            </section>
          ))}
        </article>

        <footer className="mt-16 flex flex-wrap items-center justify-between gap-4 border-t border-[#0E0F10]/15 pt-8 font-mono text-[11px] uppercase tracking-[0.1em] text-[#4B5056]">
          <span>© 2026 NexERP</span>
          <a
            href={`mailto:${CONTACT_EMAIL}`}
            className="text-[#0F4C3A] transition hover:underline"
          >
            {CONTACT_EMAIL}
          </a>
        </footer>
      </main>
    </div>
  );
}
