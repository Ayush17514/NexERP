import { useEffect } from 'react';
import { Link } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';
import { BrandMark } from '../components/BrandMark';

type LegalDocType = 'terms' | 'privacy' | 'refund';

interface LegalSection {
  id: string;
  heading: string;
  paragraphs: string[];
  bullets?: string[];
}

const CONTACT_EMAIL = 'ayushagrawal0429@gmail.com';
const LAST_UPDATED = 'December 28, 2026';

const DOCUMENTS: Record<
  LegalDocType,
  { eyebrow?: string; title: string; summary: string; sections: LegalSection[] }
> = {
  terms: {
    title: 'Terms of Service',
    summary:
      'These Terms govern access to and use of NexERP (https://nexerp-app.vercel.app/), including its web application, REST APIs, webhooks, and billing services.',
    sections: [
      {
        id: 'terms-1',
        heading: '1. Scope & Acceptance of Terms',
        paragraphs: [
          'By registering an organization workspace or using NexERP, you agree to these Terms of Service, our Privacy Policy, and our Refund & Cancellation Policy. These Terms form a legally binding electronic agreement under the Information Technology Act, 2000 and the Indian Contract Act, 1872.',
          'NexERP is intended primarily for business and commercial organizations. If you access NexERP on behalf of an organization, you represent that you have authority to bind that organization to these Terms. Where a sole proprietor, freelancer, or micro-enterprise qualifies as a “consumer” under the Consumer Protection Act, 2019 (self-employment exception), statutory consumer rights remain unaffected.',
        ],
      },
      {
        id: 'terms-2',
        heading: '2. Account Registration & Organization Ownership',
        paragraphs: [
          'Each workspace is created with a unique organization slug, an initial Owner account, and accurate business and contact information provided during onboarding. You are responsible for keeping registration details accurate and up to date.',
          'Passwords are stored using BCrypt adaptive hashing, and sessions use stateless HS256-signed JWT access tokens. You are responsible for safeguarding credentials and promptly notifying us of any suspected unauthorized access.',
        ],
      },
      {
        id: 'terms-3',
        heading: '3. Multi-Tenant Workspace Responsibilities',
        paragraphs: [
          'NexERP operates as a shared-database, multi-tenant platform in which operational records are isolated per organization using tenant identifiers (tenant_id) enforced by application and security filters. Each organization is solely responsible for the accuracy, legality, and authorization of data uploaded into its workspace.',
        ],
      },
      {
        id: 'terms-4',
        heading: '4. User Access, Roles & Permissions',
        paragraphs: [
          'Workspace Owners and authorized Administrators may add team members and assign roles and permissions through role-based access control (RBAC). You are responsible for all activity performed under accounts belonging to your workspace and for promptly revoking access for departed personnel.',
        ],
      },
      {
        id: 'terms-5',
        heading: '5. API Keys, Webhooks & External Integrations',
        paragraphs: [
          'Authorized users may generate tenant-scoped API keys (prefixed nxk_*) and register outbound webhook endpoints via /app/automation. API keys are validated by SHA-256 hash, active status, tenant status, and live subscription entitlements.',
          'Outbound webhook requests include an HMAC-SHA256 signature header (X-NexERP-Signature) and SSRF guards that block private, loopback, and link-local destinations. You are responsible for securing your receiving endpoints, rotating compromised keys, and complying with the terms of any third-party software you connect.',
        ],
      },
      {
        id: 'terms-6',
        heading: '6. Subscription Plans & Modular Pricing',
        paragraphs: [
          'Platform Core is included at no fee. Optional modules (Inventory, Multi-Warehouse, Procurement & GRN, Sales & Orders, Invoicing & Billing, Accounting & GL, CRM & Pipeline, and HR & Attendance) are priced individually per month or annually (with an annual billing discount displayed prior to checkout).',
          'Catalog base prices are denominated in USD and displayed in your selected billing currency using the platform’s configured conversion rate. Applicable taxes, if any, will be disclosed prior to finalizing live production payments.',
        ],
      },
      {
        id: 'terms-7',
        heading: '7. Free Trials, Renewals & Billing',
        paragraphs: [
          'New workspaces may begin with a 14-day free trial. When payment is due (during trial transition, past-due status, or after a paid period expires), NexERP maintains at most one open pending bill per organization in Modules & Billing.',
          'Subscription payments are currently initiated manually by an authorized Owner or Administrator through configured payment gateways (Cashfree Payments, Razorpay, or Stripe, depending on server availability). Payment status is updated only after server-side gateway verification.',
        ],
      },
      {
        id: 'terms-8',
        heading: '8. Failed Payments & Overdue Invoices',
        paragraphs: [
          'If a payment fails, expires, is dismissed, or fails cryptographic signature verification, the pending bill remains open and the subscription is not activated. Failed or expired gateway attempts are logged in our payment ledger for reconciliation.',
          'If a workspace’s trial expires or a paid period lapses without verified renewal, paid modules are restricted server-side while Platform Core remains accessible to settle billing.',
        ],
      },
      {
        id: 'terms-9',
        heading: '9. Module Activation, Deactivation & Entitlement',
        paragraphs: [
          'Owners and Administrators may enable or disable optional modules from Modules & Billing subject to module dependencies and active subscription entitlement. Disabling a module removes access to that module’s routes and updates your pending or future billing total.',
        ],
      },
      {
        id: 'terms-10',
        heading: '10. Acceptable Use & Prohibited Activities',
        paragraphs: ['You agree not to:'],
        bullets: [
          'Attempt to bypass tenant isolation, JWT/API-key authentication, RBAC permissions, module entitlement checks, rate limits, or payment verification.',
          'Upload unlawful, fraudulent, infringing, or malicious data or code.',
          'Expose API keys or webhook secrets in public client-side code or repositories.',
          'Probe, disrupt, reverse engineer, or overload platform infrastructure.',
        ],
      },
      {
        id: 'terms-11',
        heading: '11. Intellectual Property & Customer Data Ownership',
        paragraphs: [
          'All rights, title, and interest in NexERP’s software, design, branding, and documentation remain the property of NexERP and its operator.',
          'Your organization retains full ownership of all business, inventory, financial, CRM, and HR data entered into your workspace. You grant NexERP a limited license to host, process, and transmit that data solely as necessary to provide the service.',
        ],
      },
      {
        id: 'terms-12',
        heading: '12. Service Availability, Maintenance & No SLA',
        paragraphs: [
          'NexERP is an actively developing cloud SaaS platform hosted on third-party infrastructure (Vercel, Render, and Supabase). We do not currently offer a binding uptime service-level agreement (SLA) or guaranteed zero-downtime operation. Scheduled or emergency maintenance and cold starts on hosting tiers may occasionally affect response times.',
        ],
      },
      {
        id: 'terms-13',
        heading: '13. Suspension & Termination',
        paragraphs: [
          'Owners may cancel a subscription at any time from Modules & Billing. We may suspend or restrict access to workspaces with unpaid overdue balances, suspected security incidents, or material breaches of these Terms.',
        ],
      },
      {
        id: 'terms-14',
        heading: '14. Data Export, Retention & Deletion',
        paragraphs: [
          `Automated self-serve full-workspace export and permanent deletion tools are not yet implemented inside the application. Owners may request data export or deletion by emailing ${CONTACT_EMAIL}. We retain billing, payment, and audit records where necessary for reconciliation, tax, or legal obligations.`,
        ],
      },
      {
        id: 'terms-15',
        heading: '15. Limitation of Liability & Indemnification',
        paragraphs: [
          'To the maximum extent permitted by applicable Indian law, NexERP is provided on an “as is” and “as available” basis without implied warranties of merchantability, fitness for a particular purpose, or uninterrupted availability. We are not liable for indirect, incidental, special, consequential, or punitive damages, or loss of profits, revenue, or data.',
          'Where liability cannot be excluded, aggregate liability arising out of or relating to the service shall not exceed the total subscription fees paid by your organization to NexERP during the three (3) months preceding the claim. You agree to indemnify us against third-party claims arising from your unlawful use of the platform, violation of these Terms, or data uploaded to your workspace.',
        ],
      },
      {
        id: 'terms-16',
        heading: '16. Dispute Resolution & Governing Law',
        paragraphs: [
          `These Terms are governed by the laws of India. Before initiating formal proceedings, parties agree to attempt good-faith resolution by contacting ${CONTACT_EMAIL}. Statutory rights and court jurisdiction rules applicable under Indian law remain preserved.`,
        ],
      },
      {
        id: 'terms-17',
        heading: '17. Contact & Legal Notices',
        paragraphs: [
          `Legal notices, compliance inquiries, and enterprise onboarding requests may be sent to ${CONTACT_EMAIL}. Formal legal entity details (registration name, corporate identifier, and registered office address) should be confirmed in writing for enterprise contracts prior to live commercial deployment.`,
        ],
      },
    ],
  },
  privacy: {
    eyebrow: 'Legal · 02',
    title: 'Privacy Policy',
    summary:
      'This Privacy Policy explains what information NexERP collects, how it is processed and stored, the third-party infrastructure involved, and how individuals and organizations can exercise privacy rights under applicable Indian law.',
    sections: [
      {
        id: 'privacy-1',
        heading: '1. Regulatory Framework & Current Legal Status',
        paragraphs: [
          'NexERP is operated from India. Under India’s Digital Personal Data Protection Act, 2023 (DPDP Act) and the DPDP Rules, 2025 (notified November 13, 2025), enforcement is phased: institutional provisions and definitions took effect on November 13, 2025, Consent Manager provisions took effect on November 13, 2026, and primary substantive obligations (including notices, breach reporting, retention limits, and Section 44(2) omitting Section 43A of the IT Act) are scheduled to commence on May 13, 2027.',
          'Until full DPDP commencement, Section 43A of the Information Technology Act, 2000 and the Information Technology (Reasonable Security Practices and Procedures and Sensitive Personal Data or Information) Rules, 2011 remain applicable during the transition period, alongside Section 72A of the IT Act. This Privacy Policy is designed to support transparency across both frameworks as NexERP matures.',
        ],
      },
      {
        id: 'privacy-2',
        heading: '2. Categories of Information We Collect',
        paragraphs: ['Depending on the modules your organization activates, NexERP may process:'],
        bullets: [
          'Account & Organization Data: organization name, workspace slug, industry, optional GSTIN/Tax ID, owner name, email address, phone number, city, and billing currency.',
          'Employee & HR Records (when HR module is enabled): employee directory details, departments, designations, and leave requests entered by your organization.',
          'Business & Operational Records: products, categories, stock movements, warehouses, suppliers, purchase orders, sales orders, customers, invoices, accounting journals, and CRM leads.',
          'Billing & Payment Metadata: selected modules, billing cycle, invoice numbers, amounts, status, and gateway order/payment references. NexERP does not store raw card numbers, CVV, UPI PINs, or net-banking passwords.',
          'Technical & Audit Data: IP addresses recorded on security/audit events, timestamps, role changes, module toggles, and authentication or API requests.',
        ],
      },
      {
        id: 'privacy-3',
        heading: '3. Purposes & Grounds for Processing',
        paragraphs: [
          'We process personal and business data solely to: (a) create, authenticate, and isolate organization workspaces; (b) provide requested ERP modules and automation features; (c) calculate, present, and verify subscription payments; (d) send transactional emails such as password resets when email delivery is enabled; (e) maintain audit logs, rate limits, and platform security; and (f) comply with applicable legal obligations.',
          'We do not sell personal data or use customer ERP records for third-party advertising.',
        ],
      },
      {
        id: 'privacy-4',
        heading: '4. Hosting Infrastructure & International Data Transfers',
        paragraphs: [
          'NexERP uses third-party cloud infrastructure providers whose servers may be located outside India:',
        ],
        bullets: [
          'Frontend Hosting: Vercel (global CDN / edge hosting for the web interface).',
          'Backend Application Hosting: Render (application server hosting).',
          'Database Hosting: Supabase PostgreSQL (currently provisioned in the EU-West-1 region — Ireland — via SSL-required pooled connections).',
        ],
      },
      {
        id: 'privacy-5',
        heading: '5. Third-Party Service Providers & Integrations',
        paragraphs: ['Depending on active configuration and your payment selection, data may be shared with:'],
        bullets: [
          'Payment Gateways: Cashfree Payments, Razorpay, and/or Stripe (subject to their own privacy policies and PCI-compliant payment processing).',
          'Transactional Email: Resend (used only when live email delivery is configured for password reset and verification links).',
          'Browser Assets & Checkout Scripts: Google Fonts, Cashfree Checkout JS SDK, and Razorpay Checkout JS SDK loaded by your browser to render fonts and payment modals.',
          'Customer-Configured Webhooks: Any external HTTPS endpoint registered by your organization inside /app/automation.',
        ],
      },
      {
        id: 'privacy-6',
        heading: '6. Cookies, Local Storage & Authentication Tokens',
        paragraphs: [
          'NexERP uses stateless JWT authentication tokens rather than server-side HTTP session cookies. Browser storage (such as localStorage) may be used by the web application to maintain your signed-in session and UI state. Payment gateways may set their own cookies when you open their checkout modal or hosted payment page.',
        ],
      },
      {
        id: 'privacy-7',
        heading: '7. Data Security Practices (Implemented vs. Limitations)',
        paragraphs: [
          'Implemented technical safeguards verified in the current application include: HTTPS/TLS transport headers (including HSTS, CSP, X-Frame-Options, and X-Content-Type-Options), BCrypt password hashing, HS256-signed JWTs, SHA-256 hashed API keys, tenant_id scoping on application queries, server-side module entitlement checks, payment signature/status verification, database CHECK/UNIQUE integrity constraints, and SSRF guards on outbound webhooks.',
          'Current limitations: NexERP does not currently hold independent third-party security certifications (such as ISO 27001 or SOC 2) and has not published formal third-party penetration test reports. Users should avoid uploading unnecessary sensitive personal data outside legitimate business needs.',
        ],
      },
      {
        id: 'privacy-8',
        heading: '8. Data Retention & Deletion',
        paragraphs: [
          'We retain workspace data while an organization remains active and for a reasonable period afterward to handle support, reconciliation, tax, or legal requirements. Payment transaction records and audit logs may be retained for longer periods as required by law or dispute prevention.',
          `Self-serve full-workspace deletion is not yet automated in the UI. To request deletion or export of your organization’s data, email ${CONTACT_EMAIL} from the registered Owner email address.`,
        ],
      },
      {
        id: 'privacy-9',
        heading: '9. Data Principal Rights & Grievance Handling',
        paragraphs: [
          'Subject to applicable law (and the role of your organization as Data Fiduciary for employee/customer records it enters into NexERP), individuals may request access, correction, updating, or deletion of personal data, or raise a privacy grievance.',
          `Privacy requests and grievances can currently be submitted to ${CONTACT_EMAIL}. We aim to acknowledge requests promptly and resolve them within a reasonable timeframe consistent with applicable Indian law (including the 48-hour acknowledgment / 1-month resolution standard where Consumer E-Commerce Rules apply).`,
        ],
      },
      {
        id: 'privacy-10',
        heading: '10. Children’s Data',
        paragraphs: [
          'NexERP is a B2B enterprise software platform and is not directed to or intended for use by individuals under 18 years of age. Organizations must not upload personal data of minors unless legally authorized and compliant with applicable law.',
        ],
      },
      {
        id: 'privacy-11',
        heading: '11. Updates & Contact',
        paragraphs: [
          `We may revise this Privacy Policy to reflect product changes or evolving Indian regulatory requirements. The “Last Updated” date above reflects the most recent revision. Contact: ${CONTACT_EMAIL}.`,
        ],
      },
    ],
  },
  refund: {
    eyebrow: 'Legal · 03',
    title: 'Refund & Cancellation Policy',
    summary:
      'Clear, accurate rules governing NexERP subscription cancellations, free trials, failed or duplicate payments, and refund requests.',
    sections: [
      {
        id: 'refund-1',
        heading: '1. Free-Trial Cancellation & Transparent Pricing',
        paragraphs: [
          'New organizations may evaluate NexERP with a 14-day free trial (no card charged at signup when choosing the trial option). Monthly and annual module prices are shown clearly in your workspace’s billing currency before payment.',
          'You may stop using a trial workspace or cancel from Modules & Billing at any time before paying, with zero charge or cancellation fee.',
        ],
      },
      {
        id: 'refund-2',
        heading: '2. Subscription Cancellation Procedure',
        paragraphs: [
          'Workspace Owners and Administrators may cancel an active subscription at any time from /app/modules (Modules & Billing) by clicking Cancel. There is no cancellation fee. You may also disable optional individual modules to lower future bills.',
          'Because NexERP does not currently auto-charge saved cards without manual initiation, canceling stops future billing renewals and immediately marks the subscription canceled.',
        ],
      },
      {
        id: 'refund-3',
        heading: '3. Monthly & Annual Subscription Treatment',
        paragraphs: [
          'Monthly subscriptions cover one (1) month of access from the date of verified payment. Annual subscriptions include a displayed discount (currently 20% off the monthly rate) and cover twelve (12) months of access from the date of verified payment.',
          'Except where required by applicable law or described in Section 4 below, fees for active billing periods already started are generally non-refundable once verified access has been provisioned.',
        ],
      },
      {
        id: 'refund-4',
        heading: '4. Refund Eligibility (Erroneous, Duplicate & Failed Transactions)',
        paragraphs: ['You are eligible for a full refund or adjustment in the following cases:'],
        bullets: [
          'Duplicate Payments: you were charged more than once for the same billing period and invoice.',
          'Debited but Unactivated Transactions: funds were debited from your bank, UPI, or card while the payment remained unverified or failed to clear the pending bill.',
          'Billing or Pricing Errors: an incorrect amount was charged due to a verified platform error.',
          'Statutory Consumer Rights: where mandatory rights apply under the Consumer Protection Act, 2019 or applicable payment network rules, those rights are not restricted by this Policy.',
        ],
      },
      {
        id: 'refund-5',
        heading: '5. Failed, Dismissed & Incomplete Transactions',
        paragraphs: [
          'If you close the Cashfree or Razorpay checkout modal, abandon payment, or receive a payment-failed message, NexERP does not activate your subscription and your pending monthly bill remains open. If your bank temporarily debits funds for a failed attempt, payment gateways and banks typically auto-reverse the amount automatically.',
        ],
      },
      {
        id: 'refund-6',
        heading: '6. Refund Request Procedure',
        paragraphs: [
          `To request a refund or report a billing discrepancy, email ${CONTACT_EMAIL} from your registered Owner email address with:`,
        ],
        bullets: [
          'Your organization name and workspace slug.',
          'The invoice number (e.g., SAAS-2026-0001).',
          'The gateway order ID or payment ID (e.g., nexerp_..., order_..., or pay_...).',
          'A brief description of the issue and date of payment.',
        ],
      },
      {
        id: 'refund-7',
        heading: '7. Refund Processing Timelines',
        paragraphs: [
          'Approved refunds are initiated back to the original payment method (UPI, card, or net banking) via the gateway used for the transaction (Cashfree Payments, Razorpay, or Stripe). Actual credit timing depends on your bank or payment provider and typically reflects within 5–7 business days after gateway initiation.',
        ],
      },
      {
        id: 'refund-8',
        heading: '8. Support & Escalation',
        paragraphs: [
          `For billing questions, unresolved payment disputes, or escalation requests, email ${CONTACT_EMAIL}. We aim to acknowledge requests promptly and work with you and the payment gateway to resolve verified discrepancies fairly.`,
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

          <nav aria-label="Legal documents" className="flex items-center gap-5 font-mono text-[11px] uppercase tracking-[0.12em]">
            {NAV_LINKS.map((item) => (
              <Link
                key={item.type}
                to={item.to}
                aria-current={item.type === type ? 'page' : undefined}
                className={`transition ${item.type === type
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
          {doc.eyebrow && (
            <p className="font-mono text-[11px] uppercase tracking-[0.16em] text-[#0F4C3A]">
              {doc.eyebrow}
            </p>
          )}
          <h1 className="mt-3 font-display text-4xl font-semibold tracking-[-0.03em] text-[#0E0F10] sm:text-5xl">
            {doc.title}
          </h1>
          <p className="mt-4 max-w-2xl text-[15.5px] leading-relaxed text-[#4B5056]">
            {doc.summary}
          </p>
          <p className="mt-5 font-mono text-[11px] uppercase tracking-[0.12em] text-[#6B7076]">Last Updated: {LAST_UPDATED}
          </p>
        </header>

        <article className="mt-10 space-y-10">
          {doc.sections.map((section) => (
            <section key={section.id} aria-labelledby={section.id} className="space-y-3">
              <h2
                id={section.id}
                className="font-display text-xl font-semibold tracking-[-0.02em] text-[#0E0F10]"
              >
                {section.heading}
              </h2>
              {section.paragraphs.map((p, idx) => (
                <p key={idx} className="text-[14.5px] leading-[1.75] text-[#373B40]">
                  {p}
                </p>
              ))}
              {section.bullets && (
                <ul className="list-disc space-y-2 pt-1 pl-5 text-[14.5px] leading-[1.7] text-[#373B40] marker:text-[#0F4C3A]">
                  {section.bullets.map((b, idx) => (
                    <li key={idx}>{b}</li>
                  ))}
                </ul>
              )}
            </section>
          ))}

          <aside className="rounded-lg border border-[#0E0F10]/12 bg-[#FAF9F6] px-5 py-4 text-[13px] leading-relaxed text-[#4B5056]">
            <strong className="font-semibold text-[#0E0F10]">Review Notice:</strong> This policy is drafted to
            accurately reflect NexERP’s current software implementation and evolving Indian regulatory obligations.
            Before full commercial launch, NexERP recommends review by a qualified Indian legal professional and
            publication of final corporate registration, registered office address, and named Grievance Officer details.
          </aside>
        </article>

        <footer className="mt-16 flex flex-wrap items-center justify-between gap-4 border-t border-[#0E0F10]/15 pt-8 font-mono text-[11px] uppercase tracking-[0.1em] text-[#4B5056]">
          <div className="flex flex-wrap items-center gap-5">
            <span>© 2026 NexERP</span>
            <Link to="/terms" className="transition hover:text-[#0E0F10]">Terms</Link>
            <Link to="/privacy" className="transition hover:text-[#0E0F10]">Privacy</Link>
            <Link to="/refund" className="transition hover:text-[#0E0F10]">Refunds</Link>
          </div>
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
