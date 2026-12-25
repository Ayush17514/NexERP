export type ShowcaseTabId = 'stock' | 'purchasing' | 'sales' | 'billing';

export interface OutcomeMetric {
  value: string;
  label: string;
  detail: string;
}

export interface HeroPreviewRow {
  ref: string;
  item: string;
  location: string;
  status: string;
  tone: 'emerald' | 'amber' | 'slate';
  amount: number;
  stockPct: number;
}

export interface ShowcaseRow {
  id: string;
  primary: string;
  secondary: string;
  site: string;
  metricLabel: string;
  metricValue: string;
  status: string;
  tone: 'emerald' | 'amber' | 'slate';
  progressPct?: number;
  amount?: number;
}

export interface ShowcaseTabData {
  id: ShowcaseTabId;
  label: string;
  shortLabel: string;
  windowTitle: string;
  eyebrow: string;
  headline: string;
  description: string;
  summaryLeft: { label: string; value: string };
  summaryMid: { label: string; value: string };
  summaryRight: { label: string; value: string };
  columns: [string, string, string, string];
  rows: ShowcaseRow[];
}

export interface OperationChapter {
  id: string;
  eyebrow: string;
  title: string;
  summary: string;
  bullets: string[];
  statLabel: string;
  statValue: string;
  note: string;
}

export interface GovernanceGuarantee {
  id: string;
  title: string;
  summary: string;
  detail: string;
}

export interface FaqEntry {
  q: string;
  a: string;
}

export const BUSINESS_OUTCOMES: OutcomeMetric[] = [
  {
    value: '0',
    label: 'Oversold orders',
    detail: 'Inventory locks automatically the moment a sales order is approved—so you never promise stock you no longer have.',
  },
  {
    value: '1',
    label: 'Unified ledger',
    detail: 'Warehouses, purchasing, sales orders, and invoices share one live record instead of disconnected spreadsheets.',
  },
  {
    value: '100%',
    label: 'Audit-ready',
    detail: 'Every approval, transfer, delivery receipt, and payment records who acted and when—ready for finance review.',
  },
];

export const HERO_PREVIEW_ROWS: HeroPreviewRow[] = [
  {
    ref: 'SO-2026-0118',
    item: 'Ball Bearing 6205-2RS · Apex Auto',
    location: 'Delhi Hub',
    status: 'Reserved',
    tone: 'emerald',
    amount: 34220,
    stockPct: 79,
  },
  {
    ref: 'PO-2026-0041',
    item: 'Hydraulic Hose 1/2" · Bharat Precision',
    location: 'Mumbai Hub',
    status: 'Approved',
    tone: 'amber',
    amount: 28450,
    stockPct: 38,
  },
  {
    ref: 'INV-2026-0204',
    item: '24V Solenoid Valve · Sterling Pump',
    location: 'Mumbai Hub',
    status: 'Paid',
    tone: 'emerald',
    amount: 19600,
    stockPct: 92,
  },
];

export const SHOWCASE_TABS: ShowcaseTabData[] = [
  {
    id: 'stock',
    label: 'Stock & Warehouses',
    shortLabel: 'Stock',
    windowTitle: 'Inventory overview · All hubs',
    eyebrow: 'Real-time visibility',
    headline: 'Know what is on every shelf before your team commits.',
    description:
      'See available, reserved, and reorder quantities across every warehouse in one clean view. Move goods between sites without spreadsheets or lost variance.',
    summaryLeft: { label: 'Active SKUs', value: '1,248' },
    summaryMid: { label: 'On-hand value', value: '$412,850' },
    summaryRight: { label: 'Low-stock alerts', value: '3 items' },
    columns: ['Item / SKU', 'Warehouse', 'Available / Cap', 'Status'],
    rows: [
      {
        id: 'SKU-1042',
        primary: 'Ball Bearing 6205-2RS',
        secondary: 'SKU-1042 · 160 reserved',
        site: 'Delhi Hub',
        metricLabel: '460 / 600',
        metricValue: '460 units',
        status: 'Healthy',
        tone: 'emerald',
        progressPct: 77,
      },
      {
        id: 'SKU-1088',
        primary: 'Hydraulic Hose 1/2" Braided',
        secondary: 'SKU-1088 · 240 on order',
        site: 'Mumbai Hub',
        metricLabel: '48 / 250',
        metricValue: '48 units',
        status: 'Reorder',
        tone: 'amber',
        progressPct: 19,
      },
      {
        id: 'SKU-2105',
        primary: 'SS304 Hex Bolt M12×50',
        secondary: 'SKU-2105 · 80 transferred',
        site: 'Bengaluru Hub',
        metricLabel: '490 / 600',
        metricValue: '490 units',
        status: 'Healthy',
        tone: 'emerald',
        progressPct: 82,
      },
      {
        id: 'SKU-3019',
        primary: '24V Solenoid Valve NPT',
        secondary: 'SKU-3019 · Ready to ship',
        site: 'Mumbai Hub',
        metricLabel: '215 / 300',
        metricValue: '215 units',
        status: 'In stock',
        tone: 'slate',
        progressPct: 72,
      },
    ],
  },
  {
    id: 'purchasing',
    label: 'Purchasing & GRN',
    shortLabel: 'Purchasing',
    windowTitle: 'Purchase orders & goods receipts',
    eyebrow: 'Inbound control',
    headline: 'Receive partial or full shipments directly into live stock.',
    description:
      'Keep vendor terms, manager sign-offs, and dock receipts tied to the same order. Stock counts update the instant a delivery is checked in.',
    summaryLeft: { label: 'Open POs', value: '14 orders' },
    summaryMid: { label: 'Committed spend', value: '$96,420' },
    summaryRight: { label: 'Due this week', value: '5 deliveries' },
    columns: ['Order / Supplier', 'Receiving Hub', 'Order Value', 'Status'],
    rows: [
      {
        id: 'PO-2026-0041',
        primary: 'Bharat Precision Castings',
        secondary: 'PO-2026-0041 · Net 30',
        site: 'Mumbai Dock B',
        metricLabel: '240 units expected',
        metricValue: '240 units',
        amount: 28450,
        status: 'Approved',
        tone: 'amber',
        progressPct: 60,
      },
      {
        id: 'GRN-2026-0090',
        primary: 'Kalyani Forgings Ltd.',
        secondary: 'GRN-2026-0090 · Against PO-0038',
        site: 'Delhi Dock A',
        metricLabel: 'Full receipt posted',
        metricValue: '320 units',
        amount: 41200,
        status: 'Received',
        tone: 'emerald',
        progressPct: 100,
      },
      {
        id: 'PO-2026-0044',
        primary: 'Shakti Fasteners Co.',
        secondary: 'PO-2026-0044 · Partial delivery',
        site: 'Bengaluru Hub',
        metricLabel: '180 / 300 received',
        metricValue: '180 / 300',
        amount: 14800,
        status: 'Partial',
        tone: 'slate',
        progressPct: 60,
      },
      {
        id: 'PO-2026-0047',
        primary: 'Vardhman Seals India',
        secondary: 'PO-2026-0047 · Awaiting review',
        site: 'Mumbai Hub',
        metricLabel: 'Draft order',
        metricValue: '95 units',
        amount: 11970,
        status: 'Pending',
        tone: 'amber',
        progressPct: 25,
      },
    ],
  },
  {
    id: 'sales',
    label: 'Sales & Reservations',
    shortLabel: 'Sales',
    windowTitle: 'Sales orders & stock reservations',
    eyebrow: 'Reliable fulfillment',
    headline: 'Approve orders knowing every promised unit is actually held.',
    description:
      'When your sales manager approves an order, NexERP immediately sets aside the exact quantities from the chosen warehouse so nothing gets double-sold.',
    summaryLeft: { label: 'Open orders', value: '22 orders' },
    summaryMid: { label: 'Reserved value', value: '$138,740' },
    summaryRight: { label: 'On-time rate', value: '99.4%' },
    columns: ['Order / Customer', 'Fulfillment Hub', 'Order Value', 'Status'],
    rows: [
      {
        id: 'SO-2026-0118',
        primary: 'Apex Auto Components',
        secondary: 'SO-2026-0118 · 120 units locked',
        site: 'Delhi Hub',
        metricLabel: 'Ships tomorrow',
        metricValue: '120 units',
        amount: 34220,
        status: 'Reserved',
        tone: 'emerald',
        progressPct: 100,
      },
      {
        id: 'SO-2026-0121',
        primary: 'Meridian Hydraulics',
        secondary: 'SO-2026-0121 · Priority pick',
        site: 'Mumbai Hub',
        metricLabel: 'Packing in progress',
        metricValue: '85 units',
        amount: 22900,
        status: 'Dispatched',
        tone: 'emerald',
        progressPct: 100,
      },
      {
        id: 'SO-2026-0124',
        primary: 'Northstar Heavy Works',
        secondary: 'SO-2026-0124 · Manager approval',
        site: 'Bengaluru Hub',
        metricLabel: 'Awaiting sign-off',
        metricValue: '200 units',
        amount: 46800,
        status: 'In review',
        tone: 'amber',
        progressPct: 45,
      },
      {
        id: 'SO-2026-0127',
        primary: 'Deccan Fluid Systems',
        secondary: 'SO-2026-0127 · Standard freight',
        site: 'Mumbai Hub',
        metricLabel: 'Scheduled Fri',
        metricValue: '60 units',
        amount: 16450,
        status: 'Reserved',
        tone: 'slate',
        progressPct: 80,
      },
    ],
  },
  {
    id: 'billing',
    label: 'Billing & Payments',
    shortLabel: 'Billing',
    windowTitle: 'Invoices & receivables',
    eyebrow: 'Clean close',
    headline: 'Sequential invoices and settled balances without month-end chaos.',
    description:
      'Generate numbered invoices straight from fulfilled orders, record full or partial wire settlements, and always know which receivables remain open.',
    summaryLeft: { label: 'Invoiced MTD', value: '$284,600' },
    summaryMid: { label: 'Collected', value: '$241,150' },
    summaryRight: { label: 'Open balance', value: '$43,450' },
    columns: ['Invoice / Customer', 'Sequence', 'Amount', 'Status'],
    rows: [
      {
        id: 'INV-2026-0204',
        primary: 'Sterling Pump Industries',
        secondary: 'INV-2026-0204 · Wire settled',
        site: 'Seq #0204',
        metricLabel: 'Balance $0.00',
        metricValue: 'Cleared',
        amount: 19600,
        status: 'Paid',
        tone: 'emerald',
        progressPct: 100,
      },
      {
        id: 'INV-2026-0205',
        primary: 'Apex Auto Components',
        secondary: 'INV-2026-0205 · Due in 14 days',
        site: 'Seq #0205',
        metricLabel: '$12,000 paid so far',
        metricValue: 'Partial',
        amount: 34220,
        status: 'Partial',
        tone: 'amber',
        progressPct: 35,
      },
      {
        id: 'INV-2026-0206',
        primary: 'Meridian Hydraulics',
        secondary: 'INV-2026-0206 · ACH cleared',
        site: 'Seq #0206',
        metricLabel: 'Balance $0.00',
        metricValue: 'Cleared',
        amount: 22900,
        status: 'Paid',
        tone: 'emerald',
        progressPct: 100,
      },
      {
        id: 'INV-2026-0207',
        primary: 'Deccan Fluid Systems',
        secondary: 'INV-2026-0207 · Net 30 issued',
        site: 'Seq #0207',
        metricLabel: 'Sent to finance',
        metricValue: 'Open',
        amount: 16450,
        status: 'Issued',
        tone: 'slate',
        progressPct: 10,
      },
    ],
  },
];

export const OPERATION_CHAPTERS: OperationChapter[] = [
  {
    id: 'inventory',
    eyebrow: '01 · Clarity on every shelf',
    title: 'Multi-warehouse stock that stays balanced automatically.',
    summary:
      'Run regional hubs from a single screen. See what is available to sell, what is already promised to customers, and what is moving between locations.',
    bullets: [
      'Separate on-hand, reserved, and in-transit balances per warehouse',
      'One-step transfers that subtract from source and add to destination together',
      'Automatic low-stock highlights before key SKUs run out',
    ],
    statLabel: 'Transfer variance',
    statValue: '0 units',
    note: 'Unit costs carry forward cleanly across every receipt and transfer.',
  },
  {
    id: 'orders',
    eyebrow: '02 · Confidence on every order',
    title: 'Stop losing deals to broken promises or double-booked stock.',
    summary:
      'Connect purchasing and sales around the same live inventory. Managers approve once, goods are held reliably, and fulfillment moves forward without back-and-forth.',
    bullets: [
      'Approve purchase orders and receive full or partial deliveries in seconds',
      'Reserve sales-order inventory the moment approval is granted',
      'Clear order status from draft through dispatch and delivery',
    ],
    statLabel: 'Oversell incidents',
    statValue: 'Zero',
    note: 'Competing approvals can never sell the last unit twice.',
  },
  {
    id: 'finance',
    eyebrow: '03 · Control over every dollar',
    title: 'Close the month faster with gapless billing and live receivables.',
    summary:
      'Every fulfilled order flows straight into sequential invoicing and payment tracking. Finance leads see paid, partial, and open balances without chasing warehouse emails.',
    bullets: [
      'Unbroken invoice numbering that keeps auditors and tax teams happy',
      'Full and partial payment tracking tied directly to customer invoices',
      'Live view of committed vendor spend alongside open receivables',
    ],
    statLabel: 'Invoice sequence',
    statValue: 'Gapless',
    note: 'Every payment updates the customer balance in real time.',
  },
];

export const GOVERNANCE_GUARANTEES: GovernanceGuarantee[] = [
  {
    id: 'private',
    title: 'Private per company',
    summary:
      'Every organization operates inside its own strictly separated workspace. Customer lists, stock counts, pricing, and invoices can never cross company lines.',
    detail: 'Dedicated company boundaries',
  },
  {
    id: 'roles',
    title: 'Role-based approvals',
    summary:
      'Give owners, admins, managers, and staff exactly the access they need. Keep order approvals, stock adjustments, and invoice issuance in trusted hands.',
    detail: 'Owner · Admin · Manager · Staff',
  },
  {
    id: 'history',
    title: 'Complete history',
    summary:
      'Every meaningful change leaves a permanent, readable trail—showing who approved an order, adjusted stock, or recorded a payment, along with the exact timestamp.',
    detail: 'Tamper-resistant activity log',
  },
];

export const FAQ_ENTRIES: FaqEntry[] = [
  {
    q: 'Who is NexERP built for?',
    a: 'Growing distribution, wholesale, and manufacturing businesses that have outgrown spreadsheets and need warehouses, purchasing, sales, and billing working from one calm, dependable system.',
  },
  {
    q: 'How does NexERP stop two sales reps from selling the same stock?',
    a: 'As soon as a manager approves a sales order, those exact units are locked for that customer inside the selected warehouse. If two orders compete for the same remaining stock, the system flags the conflict before anything is oversold.',
  },
  {
    q: 'Can we track multiple warehouses and move stock between them?',
    a: 'Yes. Each warehouse keeps its own live on-hand and reserved balances. Transfers update both the sending and receiving hub in one step so your total company inventory never drifts out of sync.',
  },
  {
    q: 'What happens when a supplier delivers only part of a purchase order?',
    a: 'Your receiving team can record a partial goods receipt right against the original purchase order. Stock updates immediately for what arrived, while the remaining quantity stays visibly open until the next delivery.',
  },
  {
    q: 'Can I explore a real workspace before creating an account?',
    a: 'Absolutely. Use the one-click sandbox credentials below (acme-corp / owner@acme.local) to sign in and explore realistic orders, warehouses, and invoices—or register your own company workspace in under a minute.',
  },
];

export const DEMO_SANDBOX_CREDENTIALS = [
  { label: 'Organization', value: 'acme-corp' },
  { label: 'Email', value: 'owner@acme.local' },
  { label: 'Password', value: 'Password@123' },
];
