import { useState, type KeyboardEvent } from 'react';
import { Link } from 'react-router-dom';
import {
  AlertTriangle,
  ArrowRight,
  ArrowUpRight,
  Check,
  Copy,
  FileCheck2,
  GitBranch,
  KeyRound,
  Lock,
  Menu,
  PackageCheck,
  ShieldCheck,
  X,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { BrandMark } from '../components/BrandMark';
import {
  BlueprintCornerMarks,
  HeroAmbientGeometry,
  OperationalFlowDiagram,
  RuleDivider,
  TenantIsolationDiagram,
} from '../components/Graphics';
import { formatMoney } from '../utils/currency';

type PreviewTab = 'inventory' | 'purchase_orders' | 'invoices';
type WarehouseFilter = 'ALL' | 'WH-MUM' | 'WH-DEL';

const PREVIEW_TABS: { id: PreviewTab; label: string }[] = [
  { id: 'inventory', label: 'Inventory' },
  { id: 'purchase_orders', label: 'Purchase Orders' },
  { id: 'invoices', label: 'Invoices' },
];

interface InventoryRow {
  sku: string;
  name: string;
  warehouse: 'WH-MUM' | 'WH-DEL';
  onHand: number;
  reserved: number;
  reorder: number;
  unitCost: number;
  status: 'Healthy' | 'Low stock' | 'Critical';
}

interface PurchaseOrderRow {
  number: string;
  supplier: string;
  warehouse: 'WH-MUM' | 'WH-DEL';
  eta: string;
  amount: number;
  status: 'Approved' | 'Ready for GRN' | 'Received';
}

interface InvoiceRow {
  number: string;
  customer: string;
  dueDate: string;
  total: number;
  balance: number;
  status: 'Paid' | 'Partial' | 'Open';
}

const INVENTORY_ROWS: InventoryRow[] = [
  {
    sku: 'SKU-1042',
    name: 'Ball Bearing 6205-2RS',
    warehouse: 'WH-MUM',
    onHand: 640,
    reserved: 180,
    reorder: 200,
    unitCost: 28.5,
    status: 'Healthy',
  },
  {
    sku: 'SKU-1088',
    name: 'Hydraulic Hose ½" braided',
    warehouse: 'WH-MUM',
    onHand: 112,
    reserved: 64,
    reorder: 150,
    unitCost: 74,
    status: 'Low stock',
  },
  {
    sku: 'SKU-2105',
    name: 'SS304 Hex Bolt M12×50',
    warehouse: 'WH-DEL',
    onHand: 490,
    reserved: 90,
    reorder: 180,
    unitCost: 4.25,
    status: 'Healthy',
  },
  {
    sku: 'SKU-3019',
    name: '24V Solenoid Valve NPT',
    warehouse: 'WH-DEL',
    onHand: 34,
    reserved: 22,
    reorder: 50,
    unitCost: 189,
    status: 'Critical',
  },
  {
    sku: 'SKU-4402',
    name: 'Corrugated Carton 45×35',
    warehouse: 'WH-MUM',
    onHand: 144,
    reserved: 40,
    reorder: 160,
    unitCost: 6.8,
    status: 'Low stock',
  },
];

const PO_ROWS: PurchaseOrderRow[] = [
  {
    number: 'PO-2026-0041',
    supplier: 'Bharat Precision Castings',
    warehouse: 'WH-MUM',
    eta: '28 Dec',
    amount: 28450,
    status: 'Ready for GRN',
  },
  {
    number: 'PO-2026-0040',
    supplier: 'Kalyani Fasteners Pvt Ltd',
    warehouse: 'WH-DEL',
    eta: '30 Dec',
    amount: 11240,
    status: 'Approved',
  },
  {
    number: 'PO-2026-0039',
    supplier: 'Deccan Fluid Systems',
    warehouse: 'WH-MUM',
    eta: '19 Dec',
    amount: 43680,
    status: 'Received',
  },
  {
    number: 'PO-2026-0038',
    supplier: 'Metro Pack & Board Co.',
    warehouse: 'WH-DEL',
    eta: '15 Dec',
    amount: 6420,
    status: 'Received',
  },
];

const INVOICE_ROWS: InvoiceRow[] = [
  {
    number: 'INV-2026-0204',
    customer: 'Apex Auto Components',
    dueDate: '22 Dec',
    total: 34220,
    balance: 0,
    status: 'Paid',
  },
  {
    number: 'INV-2026-0203',
    customer: 'Vanguard Engineering Works',
    dueDate: '04 Jan',
    total: 19600,
    balance: 7600,
    status: 'Partial',
  },
  {
    number: 'INV-2026-0202',
    customer: 'Narmada Agro Machineries',
    dueDate: '09 Jan',
    total: 21850,
    balance: 21850,
    status: 'Open',
  },
  {
    number: 'INV-2026-0201',
    customer: 'Sterling Pump Industries',
    dueDate: '18 Dec',
    total: 14580,
    balance: 0,
    status: 'Paid',
  },
];

interface ModuleSpec {
  id: string;
  index: string;
  name: string;
  summary: string;
  headline: string;
  description: string;
  capabilities: string[];
  artifactLabel: string;
  artifactRows: { k: string; v: string; tag?: string }[];
}

const MODULES: ModuleSpec[] = [
  {
    id: 'core',
    index: '01',
    name: 'Tenant Core & RBAC',
    summary: 'Isolated workspaces and least-privilege roles',
    headline: 'Every organization runs inside a hard database boundary.',
    description:
      'Provision a dedicated tenant workspace with OWNER, ADMIN, MANAGER, and EMPLOYEE roles ready out of the box—or define custom permission sets scoped to exact actions.',
    capabilities: [
      'Composite keys prevent cross-organization leaks',
      'Default role hierarchy with granular permissions',
      'Team invitations with active/suspended controls',
      'Per-tenant currency, tax rules & numbering prefixes',
    ],
    artifactLabel: 'ROLE PERMISSION MATRIX · TENANT: acme-corp',
    artifactRows: [
      { k: 'OWNER', v: 'org.*, rbac.*, inventory.*, sales.*, billing.*', tag: 'System' },
      { k: 'MANAGER', v: 'po.approve, grn.post, so.approve, inv.issue', tag: 'Default' },
      { k: 'EMPLOYEE', v: 'inventory.read, so.draft, customer.read', tag: 'Default' },
      { k: 'AUDITOR', v: 'audit.read, inv.read, stock.ledger.read', tag: 'Custom' },
    ],
  },
  {
    id: 'inventory',
    index: '02',
    name: 'Inventory & Warehouses',
    summary: 'Real-time available stock across hubs',
    headline: 'Know what is physically on the shelf versus already promised.',
    description:
      'Track on-hand, reserved, and available quantities across multiple warehouses. Stock transfers execute atomically with optimistic locking so concurrent edits never corrupt balances.',
    capabilities: [
      'Multi-warehouse stock ledger with bin cost basis',
      'Available = on-hand minus reserved on every read',
      'Atomic inter-warehouse transfers with history',
      'Reorder points that surface low-stock alerts',
    ],
    artifactLabel: 'STOCK MOVEMENT LEDGER · WH-MUM → WH-DEL',
    artifactRows: [
      { k: 'SKU-1042', v: 'On-hand 640 · Reserved 180 · Avail 460', tag: 'WH-MUM' },
      { k: 'TRF-2026-019', v: '−80 WH-MUM  /  +80 WH-DEL (Atomic)', tag: 'Posted' },
      { k: 'SKU-3019', v: 'On-hand 34 · Reorder 50 · Avail 12', tag: 'Reorder' },
      { k: 'LOCK_VER', v: 'row_version incremented 14 → 15', tag: 'Verified' },
    ],
  },
  {
    id: 'procurement',
    index: '03',
    name: 'Procurement & GRN',
    summary: 'Supplier POs straight into warehouse stock',
    headline: 'Receive goods against approved purchase orders—never blind.',
    description:
      'Maintain a clean supplier directory, issue sequential purchase orders through manager approval, and post Goods Receipt Notes (GRN) that update warehouse stock in the same transaction.',
    capabilities: [
      'Supplier master with terms and contact logs',
      'Draft → Submit → Approve spend workflow',
      'Partial and full GRN receiving tied to PO lines',
      'Atomic stock ledger post on receipt confirmation',
    ],
    artifactLabel: 'GOODS RECEIPT NOTE · GRN-2026-0089',
    artifactRows: [
      { k: 'Source PO', v: 'PO-2026-0041 · Bharat Precision Castings', tag: 'Approved' },
      { k: 'Destination', v: 'WH-MUM · Dock B receiving bay', tag: 'Active' },
      { k: 'Line 01', v: 'SKU-1042 · Ordered 240 · Received 240', tag: 'Complete' },
      { k: 'Ledger Post', v: '+240 units committed to stock balance', tag: 'Atomic' },
    ],
  },
  {
    id: 'sales',
    index: '04',
    name: 'Sales & Reservations',
    summary: 'Approval flows that lock inventory automatically',
    headline: 'Stop overselling the same SKU across two open quotes.',
    description:
      'Draft sales orders with line-level tax and discounts. The moment a manager approves an order, NexERP reserves inventory against the assigned warehouse so teams see true availability.',
    capabilities: [
      'Taxable & discounted lines with live totals',
      'Manager approval gates before commitment',
      'Optimistic-locked reservations prevent double-booking',
      'Clean release or fulfillment transitions',
    ],
    artifactLabel: 'RESERVATION COMMIT · SO-2026-0118',
    artifactRows: [
      { k: 'Customer', v: 'Apex Auto Components (Net 15)', tag: 'Approved' },
      { k: 'SKU-1042', v: '120 units reserved from WH-MUM', tag: 'Locked' },
      { k: 'Tax Breakdown', v: `Subtotal ${formatMoney(29000)} · Tax ${formatMoney(5220)}`, tag: '18%' },
      { k: 'Net Total', v: `${formatMoney(34220)} ready for invoicing`, tag: 'Confirmed' },
    ],
  },
  {
    id: 'invoicing',
    index: '05',
    name: 'Invoicing & Payments',
    summary: 'Sequential bills, partial payments, clean PDFs',
    headline: 'Turn approved orders into auditable receivables in one click.',
    description:
      'Generate gapless sequential invoices directly from sales orders. Record partial or full settlements across bank transfer, UPI, card, or cheque, void unpaid drafts cleanly, and print PDFs.',
    capabilities: [
      'One-click conversion from order to invoice',
      'Partial payment tracking with live balance due',
      'Void workflow for unpaid invoices',
      'Print-ready PDF layout with payment history',
    ],
    artifactLabel: 'RECEIVABLE LEDGER · INV-2026-0203',
    artifactRows: [
      { k: 'Invoice Total', v: `${formatMoney(19600)} · Due 04 Jan 2027`, tag: 'Partial' },
      { k: 'PMT-0881', v: `${formatMoney(12000)} · Wire Ref #N4910283`, tag: 'Cleared' },
      { k: 'Open Balance', v: `${formatMoney(7600)} remaining`, tag: 'Due' },
      { k: 'Sequence Key', v: 'INV-2026-0203 (gapless counter)', tag: 'Locked' },
    ],
  },
  {
    id: 'audit',
    index: '06',
    name: 'Audit Trail & Security',
    summary: 'Immutable logs and hardened authentication',
    headline: 'Every state change has an actor, timestamp, and correlation ID.',
    description:
      'Every sign-in, role update, stock transfer, GRN, reservation, and invoice void is recorded in a tenant-isolated audit stream for clean compliance reviews.',
    capabilities: [
      'BCrypt hashing with 5-attempt account lockout',
      'Rotating SHA-256 refresh tokens',
      'Request correlation IDs across API and DB logs',
      'Filterable per-tenant compliance audit stream',
    ],
    artifactLabel: 'AUDIT EVENT STREAM · CORR-8f41c2',
    artifactRows: [
      { k: '09:42:11 UTC', v: 'GRN_POSTED · owner@acme.local · GRN-0089', tag: '200 OK' },
      { k: '09:44:03 UTC', v: 'SO_RESERVED · mgr@acme.local · SO-0118', tag: '200 OK' },
      { k: '09:46:28 UTC', v: 'TOKEN_ROTATED · sha256:9a4e…c102', tag: 'Auth' },
      { k: '09:48:15 UTC', v: 'INV_ISSUED · owner@acme.local · INV-0204', tag: '201' },
    ],
  },
];

const WORKFLOW_STEPS = [
  {
    step: '01',
    icon: FileCheck2,
    code: 'PO-2026-0041',
    title: 'Supplier PO',
    detail: 'Issue a sequential purchase order to an approved vendor and route through sign-off.',
    meta: `${formatMoney(28450)} · WH-MUM`,
    status: 'Approved',
  },
  {
    step: '02',
    icon: PackageCheck,
    code: 'GRN-2026-0089',
    title: 'GRN Stock Receipt',
    detail: 'Receive partial or full shipments at the dock. Warehouse balances update atomically.',
    meta: '+240 units received',
    status: 'Posted',
  },
  {
    step: '03',
    icon: Lock,
    code: 'SO-2026-0118',
    title: 'Sales Order Reserve',
    detail: 'On approval, stock locks against the fulfillment warehouse to prevent overselling.',
    meta: '120 units reserved',
    status: 'Locked',
  },
  {
    step: '04',
    icon: GitBranch,
    code: 'INV-2026-0204',
    title: 'Invoice & Payment',
    detail: 'Generate a gapless sequential invoice, record settlements, and print clean PDFs.',
    meta: `${formatMoney(0)} balance due`,
    status: 'Paid',
  },
];

const ARCHITECTURE_SPECS = [
  {
    tag: 'COMPOSITE (tenant_id, id) FOREIGN KEYS',
    title: 'Tenant isolation enforced by PostgreSQL',
    detail:
      'Every child table references its parent through composite foreign keys including tenant_id—preventing cross-organization references at the database layer.',
  },
  {
    tag: 'OPTIMISTIC LOCKING · VERSIONED ROWS',
    title: 'Concurrency-safe stock balances',
    detail:
      'Stock deductions and reservations validate row version numbers on commit so competing orders can never oversell the same warehouse bin.',
  },
  {
    tag: 'ROTATING SHA-256 REFRESH TOKENS',
    title: 'Hardened session & credential security',
    detail:
      'Refresh tokens are stored hashed with SHA-256 and rotated on every exchange, paired with BCrypt hashing and 5-strike account lockout.',
  },
  {
    tag: 'GAPLESS SEQUENTIAL COUNTERS',
    title: 'Audit-grade document numbering',
    detail:
      'POs, GRNs, sales orders, and invoices pull from atomic per-tenant counters alongside an immutable audit log carrying correlation IDs.',
  },
];

const DEMO_CREDENTIALS = [
  { label: 'Organization', value: 'acme-corp' },
  { label: 'Email', value: 'owner@acme.local' },
  { label: 'Password', value: 'Password@123' },
];

function StatusPill({ status }: { status: string }) {
  let cls = 'border-[#E5E2DC] bg-[#F3F1EC] text-[#4B5056]';
  let glyph = <span className="h-1.5 w-1.5 rounded-full border border-current" aria-hidden="true" />;

  if (status === 'Paid' || status === 'Received' || status === 'Healthy' || status === 'Posted' || status === 'Locked') {
    cls = 'border-[#C5DDD4] bg-[#ECF3F0] text-[#0F4C3A]';
    glyph = <span className="h-1.5 w-1.5 rounded-full bg-current" aria-hidden="true" />;
  } else if (status === 'Approved' || status === 'Ready for GRN' || status === 'Open') {
    cls = 'border-[#CAD6E5] bg-[#EEF2F7] text-[#1E3A5F]';
    glyph = <span className="h-1.5 w-1.5 rounded-full border-[1.5px] border-current" aria-hidden="true" />;
  } else if (status === 'Low stock' || status === 'Partial') {
    cls = 'border-[#E7D4B0] bg-[#FAF3E6] text-[#8A4B08]';
    glyph = <AlertTriangle className="h-2.5 w-2.5" aria-hidden="true" />;
  } else if (status === 'Critical') {
    cls = 'border-[#E6C5C5] bg-[#F9ECEC] text-[#8C2323]';
    glyph = <AlertTriangle className="h-2.5 w-2.5" aria-hidden="true" />;
  }

  return (
    <span className={`inline-flex items-center gap-1.5 rounded border px-2 py-0.5 font-mono text-[10.5px] font-medium ${cls}`}>
      {glyph}
      {status}
    </span>
  );
}

export function LandingPage() {
  const { user } = useAuth();
  const [activeTab, setActiveTab] = useState<PreviewTab>('inventory');
  const [warehouse, setWarehouse] = useState<WarehouseFilter>('ALL');
  const [activeModuleId, setActiveModuleId] = useState<string>('inventory');
  const [copiedField, setCopiedField] = useState<string | null>(null);
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  const filteredInventory =
    warehouse === 'ALL'
      ? INVENTORY_ROWS
      : INVENTORY_ROWS.filter((row) => row.warehouse === warehouse);

  const totalOnHand = filteredInventory.reduce((acc, r) => acc + r.onHand, 0);
  const totalReserved = filteredInventory.reduce((acc, r) => acc + r.reserved, 0);
  const belowReorder = filteredInventory.filter((r) => r.onHand <= r.reorder).length;

  const activeModule = MODULES.find((m) => m.id === activeModuleId) ?? MODULES[0];

  const handleCopy = async (label: string, value: string) => {
    try {
      await navigator.clipboard.writeText(value);
      setCopiedField(label);
      window.setTimeout(() => setCopiedField((prev) => (prev === label ? null : prev)), 1800);
    } catch {
      // Clipboard API may be unavailable
    }
  };

  const handlePreviewTabKeyDown = (e: KeyboardEvent<HTMLButtonElement>, idx: number) => {
    let nextIdx = idx;
    if (e.key === 'ArrowRight') nextIdx = (idx + 1) % PREVIEW_TABS.length;
    else if (e.key === 'ArrowLeft') nextIdx = (idx - 1 + PREVIEW_TABS.length) % PREVIEW_TABS.length;
    else if (e.key === 'Home') nextIdx = 0;
    else if (e.key === 'End') nextIdx = PREVIEW_TABS.length - 1;
    else return;
    e.preventDefault();
    const next = PREVIEW_TABS[nextIdx];
    setActiveTab(next.id);
    document.getElementById(`preview-tab-${next.id}`)?.focus();
  };

  const handleModuleTabKeyDown = (e: KeyboardEvent<HTMLButtonElement>, idx: number) => {
    let nextIdx = idx;
    if (e.key === 'ArrowDown' || e.key === 'ArrowRight') nextIdx = (idx + 1) % MODULES.length;
    else if (e.key === 'ArrowUp' || e.key === 'ArrowLeft') nextIdx = (idx - 1 + MODULES.length) % MODULES.length;
    else if (e.key === 'Home') nextIdx = 0;
    else if (e.key === 'End') nextIdx = MODULES.length - 1;
    else return;
    e.preventDefault();
    const next = MODULES[nextIdx];
    setActiveModuleId(next.id);
    document.getElementById(`module-tab-${next.id}`)?.focus();
  };

  return (
    <div className="relative min-h-screen bg-[#F8F7F4] text-[#111315] selection:bg-[#0F4C3A] selection:text-white">
      {/* Visible architectural drafting grid background */}
      <div
        aria-hidden="true"
        className="pointer-events-none fixed inset-0 z-0"
        style={{
          backgroundImage:
            'linear-gradient(to right, rgba(17,19,21,0.06) 1px, transparent 1px), linear-gradient(to bottom, rgba(17,19,21,0.06) 1px, transparent 1px)',
          backgroundSize: '44px 44px',
          maskImage: 'radial-gradient(ellipse 90% 60% at 50% 0%, #000 35%, transparent 100%)',
          WebkitMaskImage: 'radial-gradient(ellipse 90% 60% at 50% 0%, #000 35%, transparent 100%)',
        }}
      />

      {/* Screen-reader live region for copy feedback */}
      <div aria-live="polite" className="sr-only">
        {copiedField ? `${copiedField} copied to clipboard.` : ''}
      </div>

      {/* Header */}
      <header className="sticky top-0 z-40 border-b border-[#E5E2DC] bg-[#F8F7F4]/92 backdrop-blur-md">
        <div className="mx-auto flex h-16 max-w-7xl items-center justify-between px-5 sm:px-8">
          <div className="flex items-center gap-10">
            <Link
              to="/"
              className="inline-flex items-center gap-2.5 rounded text-[16.5px] font-semibold tracking-[-0.025em] text-[#111315] focus:outline-none focus-visible:ring-2 focus-visible:ring-[#0F4C3A] focus-visible:ring-offset-2"
            >
              <BrandMark />
              <span>NexERP</span>
            </Link>

            <nav aria-label="Primary" className="hidden items-center gap-7 text-[13.5px] font-medium text-[#4B5056] md:flex">
              <a href="#modules" className="transition-colors hover:text-[#111315]">
                Modules
              </a>
              <a href="#workflow" className="transition-colors hover:text-[#111315]">
                Workflow
              </a>
              <a href="#architecture" className="transition-colors hover:text-[#111315]">
                Architecture
              </a>
            </nav>
          </div>

          <div className="hidden items-center gap-3 md:flex">
            {user ? (
              <Link
                to="/app"
                className="inline-flex items-center gap-1.5 rounded-md bg-[#0F4C3A] px-4 py-2 text-[13.5px] font-medium text-white transition-colors duration-150 hover:bg-[#0B3A2C]"
              >
                Open Workspace
                <ArrowRight className="h-3.5 w-3.5" />
              </Link>
            ) : (
              <>
                <Link
                  to="/login"
                  className="px-3.5 py-2 text-[13.5px] font-medium text-[#4B5056] transition-colors hover:text-[#111315]"
                >
                  Sign in
                </Link>
                <Link
                  to="/register"
                  className="rounded-md bg-[#0F4C3A] px-4 py-2 text-[13.5px] font-medium text-white transition-colors duration-150 hover:bg-[#0B3A2C]"
                >
                  Get Started
                </Link>
              </>
            )}
          </div>

          <button
            type="button"
            aria-label={mobileMenuOpen ? 'Close navigation menu' : 'Open navigation menu'}
            aria-expanded={mobileMenuOpen}
            onClick={() => setMobileMenuOpen((v) => !v)}
            className="inline-flex h-9 w-9 items-center justify-center rounded-md border border-[#D4D0C7] bg-white text-[#111315] md:hidden"
          >
            {mobileMenuOpen ? <X className="h-4 w-4" /> : <Menu className="h-4 w-4" />}
          </button>
        </div>

        {/* Mobile Drawer */}
        {mobileMenuOpen && (
          <div className="border-t border-[#E5E2DC] bg-[#F8F7F4] px-5 py-4 md:hidden">
            <nav aria-label="Mobile" className="flex flex-col gap-3 text-sm font-medium text-[#4B5056]">
              <a href="#modules" onClick={() => setMobileMenuOpen(false)} className="py-1 hover:text-[#111315]">
                Modules
              </a>
              <a href="#workflow" onClick={() => setMobileMenuOpen(false)} className="py-1 hover:text-[#111315]">
                Workflow
              </a>
              <a href="#architecture" onClick={() => setMobileMenuOpen(false)} className="py-1 hover:text-[#111315]">
                Architecture
              </a>
            </nav>
            <div className="mt-4 flex flex-col gap-2.5 border-t border-[#E5E2DC] pt-4">
              {user ? (
                <Link
                  to="/app"
                  className="inline-flex items-center justify-center gap-1.5 rounded-md bg-[#0F4C3A] px-4 py-2.5 text-sm font-medium text-white"
                >
                  Open Workspace <ArrowRight className="h-4 w-4" />
                </Link>
              ) : (
                <>
                  <Link
                    to="/register"
                    className="inline-flex items-center justify-center rounded-md bg-[#0F4C3A] px-4 py-2.5 text-sm font-medium text-white"
                  >
                    Get Started
                  </Link>
                  <Link
                    to="/login"
                    className="inline-flex items-center justify-center rounded-md border border-[#D4D0C7] bg-white px-4 py-2.5 text-sm font-medium text-[#111315]"
                  >
                    Sign in
                  </Link>
                </>
              )}
            </div>
          </div>
        )}
      </header>

      <main className="relative z-10">
        {/* Asymmetric 5/7 Split Hero */}
        <section className="relative overflow-hidden border-b border-[#E5E2DC]">
          <HeroAmbientGeometry />
          <div className="relative mx-auto max-w-7xl px-5 pb-16 pt-12 sm:px-8 lg:pb-24 lg:pt-20">
            <div className="grid grid-cols-1 items-start gap-12 lg:grid-cols-12 lg:gap-10">
              {/* Left (5 cols) */}
              <div className="lg:col-span-5 lg:pt-4">
                <p className="font-mono text-[11px] font-medium uppercase tracking-[0.14em] text-[#0F4C3A]">
                  Multi-Tenant Operations ERP
                </p>
                <h1 className="mt-5 text-[2.45rem] font-semibold leading-[1.06] tracking-[-0.035em] text-[#111315] sm:text-[3.1rem] lg:text-[3.35rem]">
                  Inventory, orders, and receivables on one exact ledger.
                </h1>
                <p className="mt-6 max-w-[44ch] text-[15.5px] leading-[1.65] text-[#4B5056]">
                  Built for distributors and multi-warehouse SMEs that have outgrown spreadsheets. Every SKU movement, GRN, reservation, and invoice stays balanced and tenant-isolated in PostgreSQL.
                </p>

                <div className="mt-8 flex flex-wrap items-center gap-3">
                  <Link
                    to="/register"
                    className="inline-flex items-center gap-2 rounded-md bg-[#0F4C3A] px-5 py-2.5 text-[14px] font-medium text-white transition-colors duration-150 hover:bg-[#0B3A2C] focus:outline-none focus-visible:ring-2 focus-visible:ring-[#0F4C3A] focus-visible:ring-offset-2 focus-visible:ring-offset-[#F8F7F4]"
                  >
                    Create organization
                    <ArrowRight className="h-4 w-4" />
                  </Link>
                  <Link
                    to="/login"
                    className="inline-flex items-center gap-2 rounded-md border border-[#D4D0C7] bg-white px-5 py-2.5 text-[14px] font-medium text-[#111315] transition-colors duration-150 hover:border-[#111315]/40 hover:bg-[#FAF9F6] focus:outline-none focus-visible:ring-2 focus-visible:ring-[#0F4C3A] focus-visible:ring-offset-2 focus-visible:ring-offset-[#F8F7F4]"
                  >
                    Sign in
                  </Link>
                </div>

                <dl className="mt-10 grid max-w-md grid-cols-3 gap-4 border-t border-[#E5E2DC] pt-6">
                  <div>
                    <dt className="font-mono text-[10.5px] uppercase tracking-[0.08em] text-[#6B7076]">
                      Isolation
                    </dt>
                    <dd className="mt-1 text-[13.5px] font-medium text-[#111315]">
                      Composite FKs
                    </dd>
                  </div>
                  <div>
                    <dt className="font-mono text-[10.5px] uppercase tracking-[0.08em] text-[#6B7076]">
                      Concurrency
                    </dt>
                    <dd className="mt-1 text-[13.5px] font-medium text-[#111315]">
                      Optimistic lock
                    </dd>
                  </div>
                  <div>
                    <dt className="font-mono text-[10.5px] uppercase tracking-[0.08em] text-[#6B7076]">
                      Documents
                    </dt>
                    <dd className="mt-1 text-[13.5px] font-medium text-[#111315]">
                      Gapless seq.
                    </dd>
                  </div>
                </dl>
              </div>

              {/* Right (7 cols) Interactive Live Ledger Preview — corner marks OUTSIDE overflow-hidden */}
              <div className="lg:col-span-7">
                <div className="relative">
                  <BlueprintCornerMarks size={10} offset={-6} />
                  <div className="overflow-hidden rounded-lg border border-[#D4D0C7] bg-white shadow-[0_18px_50px_-24px_rgba(17,19,21,0.16)]">
                    {/* Window Header */}
                    <div className="flex flex-wrap items-center justify-between gap-2 border-b border-[#E5E2DC] bg-[#F3F1EC] px-4 py-2.5">
                      <div className="flex items-center gap-2.5">
                        <span className="inline-flex h-2 w-2 rounded-full bg-[#0F4C3A]" aria-hidden="true" />
                        <span className="font-mono text-[11.5px] font-medium text-[#111315]">
                          acme-corp
                        </span>
                        <span className="text-[#B8B4AB]">/</span>
                        <span className="font-mono text-[11px] text-[#6B7076]">
                          live-ledger
                        </span>
                      </div>
                      <span className="font-mono text-[10.5px] text-[#6B7076] tabular-nums">
                        FY 2026–27 · USD
                      </span>
                    </div>

                    {/* Tabs + Hub Filter */}
                    <div className="flex flex-wrap items-center justify-between gap-3 border-b border-[#E5E2DC] px-4">
                      <div role="tablist" aria-label="Ledger preview views" className="flex items-center gap-5">
                        {PREVIEW_TABS.map((tab, idx) => {
                          const selected = activeTab === tab.id;
                          return (
                            <button
                              key={tab.id}
                              id={`preview-tab-${tab.id}`}
                              role="tab"
                              type="button"
                              aria-selected={selected}
                              aria-controls={`preview-panel-${tab.id}`}
                              tabIndex={selected ? 0 : -1}
                              onClick={() => setActiveTab(tab.id)}
                              onKeyDown={(e) => handlePreviewTabKeyDown(e, idx)}
                              className={`relative py-3 text-[13px] font-medium transition-colors duration-150 focus:outline-none focus-visible:ring-2 focus-visible:ring-[#0F4C3A] ${
                                selected ? 'text-[#111315]' : 'text-[#6B7076] hover:text-[#111315]'
                              }`}
                            >
                              {tab.label}
                              {selected && (
                                <span className="absolute inset-x-0 bottom-0 h-[2px] bg-[#0F4C3A]" />
                              )}
                            </button>
                          );
                        })}
                      </div>

                      {activeTab === 'inventory' && (
                        <div className="flex items-center gap-1 py-2" aria-label="Filter by warehouse hub">
                          {(['ALL', 'WH-MUM', 'WH-DEL'] as const).map((wh) => (
                            <button
                              key={wh}
                              type="button"
                              aria-pressed={warehouse === wh}
                              onClick={() => setWarehouse(wh)}
                              className={`rounded px-2 py-0.5 font-mono text-[10.5px] font-medium transition-colors duration-150 ${
                                warehouse === wh
                                  ? 'bg-[#111315] text-white'
                                  : 'text-[#6B7076] hover:bg-[#F3F1EC] hover:text-[#111315]'
                              }`}
                            >
                              {wh === 'ALL' ? 'All hubs' : wh}
                            </button>
                          ))}
                        </div>
                      )}
                    </div>

                    {/* Table Body */}
                    <div
                      id={`preview-panel-${activeTab}`}
                      role="tabpanel"
                      aria-labelledby={`preview-tab-${activeTab}`}
                      className="overflow-x-auto transition-opacity duration-150 motion-reduce:transition-none"
                    >
                      {activeTab === 'inventory' && (
                        <table className="w-full min-w-[540px] border-collapse text-left">
                          <thead>
                            <tr className="border-b border-[#E5E2DC] bg-[#FAF9F6] font-mono text-[10.5px] uppercase tracking-[0.06em] text-[#6B7076]">
                              <th className="px-4 py-2.5 font-medium">SKU / Item</th>
                              <th className="px-3 py-2.5 font-medium">Hub</th>
                              <th className="px-3 py-2.5 text-right font-medium">On hand</th>
                              <th className="px-3 py-2.5 text-right font-medium">Reserved</th>
                              <th className="px-3 py-2.5 font-medium">Health</th>
                              <th className="px-4 py-2.5 text-right font-medium">Unit cost</th>
                            </tr>
                          </thead>
                          <tbody className="divide-y divide-[#ECEAE4] text-[12.5px]">
                            {filteredInventory.map((row) => {
                              const ratio = Math.min(100, Math.round((row.onHand / (row.reorder * 2.5)) * 100));
                              const avail = row.onHand - row.reserved;
                              const barColor =
                                row.status === 'Critical'
                                  ? 'bg-[#8C2323]'
                                  : row.status === 'Low stock'
                                  ? 'bg-[#B46914]'
                                  : 'bg-[#0F4C3A]';

                              return (
                                <tr key={`${row.sku}-${row.warehouse}`} className="transition-colors hover:bg-[#FAF9F6]">
                                  <td className="px-4 py-3">
                                    <div className="font-mono text-[11px] font-medium text-[#0F4C3A]">
                                      {row.sku}
                                    </div>
                                    <div className="mt-0.5 font-medium text-[#111315]">
                                      {row.name}
                                    </div>
                                  </td>
                                  <td className="px-3 py-3">
                                    <span className="rounded border border-[#E5E2DC] bg-[#F8F7F4] px-1.5 py-0.5 font-mono text-[10.5px] text-[#4B5056]">
                                      {row.warehouse}
                                    </span>
                                  </td>
                                  <td className="px-3 py-3 text-right font-mono tabular-nums text-[#111315]">
                                    {row.onHand}
                                  </td>
                                  <td className="px-3 py-3 text-right font-mono tabular-nums text-[#6B7076]">
                                    {row.reserved}
                                  </td>
                                  <td className="px-3 py-3">
                                    <div className="flex items-center gap-2">
                                      <div className="h-1.5 w-16 overflow-hidden rounded-full bg-[#ECEAE4]">
                                        <div
                                          className={`h-full rounded-full transition-all duration-200 motion-reduce:transition-none ${barColor}`}
                                          style={{ width: `${Math.max(12, ratio)}%` }}
                                        />
                                      </div>
                                      <span className="font-mono text-[10px] text-[#6B7076] tabular-nums">
                                        {avail} av
                                      </span>
                                    </div>
                                  </td>
                                  <td className="px-4 py-3 text-right font-mono tabular-nums text-[#111315]">
                                    {formatMoney(row.unitCost)}
                                  </td>
                                </tr>
                              );
                            })}
                          </tbody>
                        </table>
                      )}

                      {activeTab === 'purchase_orders' && (
                        <table className="w-full min-w-[540px] border-collapse text-left">
                          <thead>
                            <tr className="border-b border-[#E5E2DC] bg-[#FAF9F6] font-mono text-[10.5px] uppercase tracking-[0.06em] text-[#6B7076]">
                              <th className="px-4 py-2.5 font-medium">PO Number</th>
                              <th className="px-3 py-2.5 font-medium">Supplier</th>
                              <th className="px-3 py-2.5 font-medium">Hub</th>
                              <th className="px-3 py-2.5 font-medium">ETA</th>
                              <th className="px-3 py-2.5 text-right font-medium">Amount</th>
                              <th className="px-4 py-2.5 text-right font-medium">Status</th>
                            </tr>
                          </thead>
                          <tbody className="divide-y divide-[#ECEAE4] text-[12.5px]">
                            {PO_ROWS.map((row) => (
                              <tr key={row.number} className="transition-colors hover:bg-[#FAF9F6]">
                                <td className="px-4 py-3 font-mono text-[11.5px] font-medium text-[#111315]">
                                  {row.number}
                                </td>
                                <td className="px-3 py-3 font-medium text-[#111315]">
                                  {row.supplier}
                                </td>
                                <td className="px-3 py-3">
                                  <span className="rounded border border-[#E5E2DC] bg-[#F8F7F4] px-1.5 py-0.5 font-mono text-[10.5px] text-[#4B5056]">
                                    {row.warehouse}
                                  </span>
                                </td>
                                <td className="px-3 py-3 font-mono text-[11.5px] text-[#6B7076] tabular-nums">
                                  {row.eta}
                                </td>
                                <td className="px-3 py-3 text-right font-mono tabular-nums text-[#111315]">
                                  {formatMoney(row.amount)}
                                </td>
                                <td className="px-4 py-3 text-right">
                                  <StatusPill status={row.status} />
                                </td>
                              </tr>
                            ))}
                          </tbody>
                        </table>
                      )}

                      {activeTab === 'invoices' && (
                        <table className="w-full min-w-[540px] border-collapse text-left">
                          <thead>
                            <tr className="border-b border-[#E5E2DC] bg-[#FAF9F6] font-mono text-[10.5px] uppercase tracking-[0.06em] text-[#6B7076]">
                              <th className="px-4 py-2.5 font-medium">Invoice</th>
                              <th className="px-3 py-2.5 font-medium">Customer</th>
                              <th className="px-3 py-2.5 font-medium">Due</th>
                              <th className="px-3 py-2.5 text-right font-medium">Total</th>
                              <th className="px-3 py-2.5 text-right font-medium">Balance</th>
                              <th className="px-4 py-2.5 text-right font-medium">Status</th>
                            </tr>
                          </thead>
                          <tbody className="divide-y divide-[#ECEAE4] text-[12.5px]">
                            {INVOICE_ROWS.map((row) => (
                              <tr key={row.number} className="transition-colors hover:bg-[#FAF9F6]">
                                <td className="px-4 py-3 font-mono text-[11.5px] font-medium text-[#111315]">
                                  {row.number}
                                </td>
                                <td className="px-3 py-3 font-medium text-[#111315]">
                                  {row.customer}
                                </td>
                                <td className="px-3 py-3 font-mono text-[11.5px] text-[#6B7076] tabular-nums">
                                  {row.dueDate}
                                </td>
                                <td className="px-3 py-3 text-right font-mono tabular-nums text-[#111315]">
                                  {formatMoney(row.total)}
                                </td>
                                <td className="px-3 py-3 text-right font-mono tabular-nums text-[#4B5056]">
                                  {formatMoney(row.balance)}
                                </td>
                                <td className="px-4 py-3 text-right">
                                  <StatusPill status={row.status} />
                                </td>
                              </tr>
                            ))}
                          </tbody>
                        </table>
                      )}
                    </div>

                    {/* Live Footer Totals */}
                    <div className="flex flex-wrap items-center justify-between gap-2 border-t border-[#E5E2DC] bg-[#F3F1EC]/70 px-4 py-2.5 font-mono text-[11px] text-[#4B5056] tabular-nums">
                      {activeTab === 'inventory' && (
                        <>
                          <span>
                            {filteredInventory.length} SKUs · {totalOnHand} on hand · {totalReserved} reserved
                          </span>
                          <span className="text-[#8A4B08]">
                            {belowReorder} below reorder point
                          </span>
                        </>
                      )}
                      {activeTab === 'purchase_orders' && (
                        <>
                          <span>4 active orders · 2 pending dock receipt</span>
                          <span>Open commit: {formatMoney(39690)}</span>
                        </>
                      )}
                      {activeTab === 'invoices' && (
                        <>
                          <span>4 sequential invoices · 2 settled in full</span>
                          <span>Receivable: {formatMoney(29450)}</span>
                        </>
                      )}
                    </div>
                  </div>
                </div>
                <p className="mt-3 text-right font-mono text-[10.5px] text-[#6B7076]">
                  Interactive preview reflecting live NexERP schema
                </p>
              </div>
            </div>
          </div>
        </section>

        <RuleDivider index="02" label="SYSTEM MODULES" className="pt-12" />

        {/* Interactive Module Walkthrough */}
        <section id="modules" className="border-b border-[#E5E2DC] py-16 lg:py-24">
          <div className="mx-auto max-w-7xl px-5 sm:px-8">
            <div className="flex flex-col justify-between gap-4 border-b border-[#E5E2DC] pb-8 lg:flex-row lg:items-end">
              <div className="max-w-2xl">
                <h2 className="text-[2rem] font-semibold leading-[1.1] tracking-[-0.03em] text-[#111315] sm:text-[2.45rem]">
                  Six cohesive modules sharing one operational truth.
                </h2>
              </div>
              <p className="max-w-sm text-[14.5px] leading-relaxed text-[#4B5056]">
                Select a module to inspect its workflows, safeguards, and operational record structure.
              </p>
            </div>

            <div className="mt-10 grid grid-cols-1 gap-8 lg:grid-cols-12 lg:gap-12">
              {/* Left Selector */}
              <div className="lg:col-span-5" role="tablist" aria-label="NexERP modules" aria-orientation="vertical">
                <div className="divide-y divide-[#E5E2DC] border-y border-[#E5E2DC]">
                  {MODULES.map((mod, idx) => {
                    const isActive = mod.id === activeModule.id;
                    return (
                      <button
                        key={mod.id}
                        id={`module-tab-${mod.id}`}
                        type="button"
                        role="tab"
                        aria-selected={isActive}
                        aria-controls={`module-panel-${mod.id}`}
                        tabIndex={isActive ? 0 : -1}
                        onClick={() => setActiveModuleId(mod.id)}
                        onKeyDown={(e) => handleModuleTabKeyDown(e, idx)}
                        className={`group flex w-full items-start gap-4 px-3 py-4 text-left transition-colors duration-150 focus:outline-none focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-[#0F4C3A] ${
                          isActive ? 'bg-white' : 'hover:bg-[#F3F1EC]/70'
                        }`}
                      >
                        <span
                          className={`mt-0.5 font-mono text-[11.5px] font-medium tabular-nums ${
                            isActive ? 'text-[#0F4C3A]' : 'text-[#6B7076]'
                          }`}
                        >
                          {mod.index}
                        </span>
                        <div className="min-w-0 flex-1">
                          <div className="flex items-center justify-between gap-2">
                            <span
                              className={`text-[15px] font-semibold tracking-[-0.015em] ${
                                isActive ? 'text-[#111315]' : 'text-[#373B40] group-hover:text-[#111315]'
                              }`}
                            >
                              {mod.name}
                            </span>
                            {isActive && (
                              <span className="h-1.5 w-1.5 shrink-0 rounded-full bg-[#0F4C3A]" aria-hidden="true" />
                            )}
                          </div>
                          <p className="mt-1 text-[13px] text-[#6B7076]">{mod.summary}</p>
                        </div>
                      </button>
                    );
                  })}
                </div>
              </div>

              {/* Right Specification Panel */}
              <div
                id={`module-panel-${activeModule.id}`}
                role="tabpanel"
                aria-labelledby={`module-tab-${activeModule.id}`}
                className="lg:col-span-7"
              >
                <div className="relative flex h-full flex-col justify-between rounded-lg border border-[#D4D0C7] bg-white p-6 transition-all duration-150 sm:p-8 lg:p-10 motion-reduce:transition-none">
                  <BlueprintCornerMarks size={9} offset={-5} />
                  <div>
                    <div className="flex items-center gap-2 font-mono text-[11px] uppercase tracking-[0.12em] text-[#0F4C3A]">
                      <span>Module {activeModule.index}</span>
                      <span className="text-[#C7C2B8]">/</span>
                      <span className="text-[#6B7076]">{activeModule.name}</span>
                    </div>

                    <h3 className="mt-4 text-[1.55rem] font-semibold leading-[1.18] tracking-[-0.025em] text-[#111315] sm:text-[1.85rem]">
                      {activeModule.headline}
                    </h3>

                    <p className="mt-4 max-w-[60ch] text-[14.5px] leading-[1.68] text-[#4B5056]">
                      {activeModule.description}
                    </p>

                    <ul className="mt-6 grid grid-cols-1 gap-2.5 sm:grid-cols-2">
                      {activeModule.capabilities.map((cap) => (
                        <li
                          key={cap}
                          className="flex items-start gap-2.5 text-[13.5px] leading-[1.45] text-[#2F3338]"
                        >
                          <Check className="mt-0.5 h-4 w-4 shrink-0 text-[#0F4C3A]" />
                          <span>{cap}</span>
                        </li>
                      ))}
                    </ul>
                  </div>

                  {/* Operational Record Preview */}
                  <div className="mt-8 overflow-hidden rounded-md border border-[#E5E2DC] bg-[#FAF9F6]">
                    <div className="border-b border-[#E5E2DC] bg-[#F3F1EC] px-4 py-2 font-mono text-[10.5px] uppercase tracking-[0.08em] text-[#4B5056]">
                      {activeModule.artifactLabel}
                    </div>
                    <div className="divide-y divide-[#ECEAE4]">
                      {activeModule.artifactRows.map((row) => (
                        <div
                          key={row.k}
                          className="flex flex-wrap items-center justify-between gap-2 px-4 py-2.5 text-[12px]"
                        >
                          <div className="flex flex-wrap items-center gap-3">
                            <span className="w-28 shrink-0 font-mono text-[11px] font-medium text-[#111315]">
                              {row.k}
                            </span>
                            <span className="font-mono text-[11.5px] text-[#4B5056] tabular-nums">
                              {row.v}
                            </span>
                          </div>
                          {row.tag && (
                            <span className="rounded border border-[#E5E2DC] bg-white px-1.5 py-0.5 font-mono text-[10px] font-medium text-[#0F4C3A]">
                              {row.tag}
                            </span>
                          )}
                        </div>
                      ))}
                    </div>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </section>

        <RuleDivider index="03" label="OPERATIONAL FLOW" className="pt-12" />

        {/* 4-Stage Operational Flow */}
        <section id="workflow" className="border-b border-[#E5E2DC] bg-white/70 py-16 lg:py-24">
          <div className="mx-auto max-w-7xl px-5 sm:px-8">
            <div className="max-w-2xl">
              <h2 className="text-[2rem] font-semibold leading-[1.1] tracking-[-0.03em] text-[#111315] sm:text-[2.35rem]">
                From supplier purchase order to cleared invoice.
              </h2>
            </div>

            <div className="mt-10">
              <OperationalFlowDiagram />
            </div>

            <div className="mt-6 grid grid-cols-1 gap-5 md:grid-cols-2 lg:grid-cols-4 lg:gap-4">
              {WORKFLOW_STEPS.map((item, idx) => {
                const Icon = item.icon;
                return (
                  <div key={item.step} className="relative flex flex-col">
                    <div className="flex h-full flex-col justify-between rounded-lg border border-[#E5E2DC] bg-[#FAF9F6] p-5 transition-colors duration-150 hover:border-[#CFCAC0]">
                      <div>
                        <div className="flex items-center justify-between">
                          <span className="inline-flex h-8 w-8 items-center justify-center rounded-md border border-[#E5E2DC] bg-white text-[#0F4C3A]">
                            <Icon className="h-4 w-4" />
                          </span>
                          <span className="font-mono text-[11px] text-[#6B7076] tabular-nums">
                            {item.step} / 04
                          </span>
                        </div>
                        <h3 className="mt-5 text-[16px] font-semibold tracking-[-0.015em] text-[#111315]">
                          {item.title}
                        </h3>
                        <p className="mt-2 text-[13.5px] leading-[1.55] text-[#4B5056]">
                          {item.detail}
                        </p>
                      </div>

                      <div className="mt-6 flex items-center justify-between border-t border-[#E5E2DC] pt-3.5">
                        <div>
                          <div className="font-mono text-[11px] font-medium text-[#111315]">
                            {item.code}
                          </div>
                          <div className="mt-0.5 font-mono text-[10.5px] text-[#6B7076] tabular-nums">
                            {item.meta}
                          </div>
                        </div>
                        <StatusPill status={item.status} />
                      </div>
                    </div>

                    {idx < WORKFLOW_STEPS.length - 1 && (
                      <div
                        aria-hidden="true"
                        className="pointer-events-none absolute -right-3 top-1/2 z-10 hidden -translate-y-1/2 rounded-full border border-[#D4D0C7] bg-white p-1 text-[#4B5056] lg:flex"
                      >
                        <ArrowRight className="h-3 w-3" />
                      </div>
                    )}
                  </div>
                );
              })}
            </div>
          </div>
        </section>

        <RuleDivider index="04" label="ARCHITECTURE" className="pt-12" />

        {/* Architectural Trust Band */}
        <section id="architecture" className="border-b border-[#E5E2DC] py-16 lg:py-24">
          <div className="mx-auto max-w-7xl px-5 sm:px-8">
            <div className="max-w-2xl">
              <div className="inline-flex items-center gap-2 font-mono text-[11px] uppercase tracking-[0.14em] text-[#0F4C3A]">
                <ShieldCheck className="h-4 w-4" />
                <span>Engineering &amp; Integrity</span>
              </div>
              <h2 className="mt-4 text-[2rem] font-semibold leading-[1.1] tracking-[-0.03em] text-[#111315] sm:text-[2.45rem]">
                Engineered like an accounting system, not a spreadsheet wrapper.
              </h2>
            </div>

            <div className="mt-10">
              <TenantIsolationDiagram />
            </div>

            <div className="mt-6 grid grid-cols-1 gap-4 md:grid-cols-2">
              {ARCHITECTURE_SPECS.map((spec) => (
                <div
                  key={spec.tag}
                  className="rounded-lg border border-[#E5E2DC] bg-white p-6 transition-colors duration-150 hover:border-[#CFCAC0]"
                >
                  <div className="flex items-center gap-2 font-mono text-[10.5px] uppercase tracking-[0.11em] text-[#0F4C3A]">
                    <KeyRound className="h-3.5 w-3.5" />
                    <span>{spec.tag}</span>
                  </div>
                  <h3 className="mt-3 text-[17.5px] font-semibold tracking-[-0.02em] text-[#111315]">
                    {spec.title}
                  </h3>
                  <p className="mt-2 text-[14px] leading-[1.65] text-[#4B5056]">
                    {spec.detail}
                  </p>
                </div>
              ))}
            </div>
          </div>
        </section>

        {/* Sandbox Credentials Strip */}
        <section className="border-b border-[#E5E2DC] bg-[#F8F7F4] py-14">
          <div className="mx-auto max-w-7xl px-5 sm:px-8">
            <div className="relative rounded-lg border border-[#D4D0C7] bg-white p-6 lg:p-8">
              <BlueprintCornerMarks size={8} offset={-5} />
              <div className="flex flex-col justify-between gap-6 lg:flex-row lg:items-center">
                <div className="max-w-md">
                  <p className="font-mono text-[10.5px] uppercase tracking-[0.14em] text-[#0F4C3A]">
                    Sandbox Access
                  </p>
                  <h2 className="mt-1.5 text-[20px] font-semibold tracking-[-0.02em] text-[#111315]">
                    Explore the seeded Acme Corp workspace.
                  </h2>
                  <p className="mt-1 text-[13.5px] text-[#4B5056]">
                    Click any credential to copy, then sign in.
                  </p>
                </div>

                <div className="grid flex-1 grid-cols-1 gap-2.5 sm:grid-cols-3 lg:max-w-xl">
                  {DEMO_CREDENTIALS.map((cred) => {
                    const isCopied = copiedField === cred.label;
                    return (
                      <button
                        key={cred.label}
                        type="button"
                        onClick={() => handleCopy(cred.label, cred.value)}
                        aria-label={`Copy ${cred.label}: ${cred.value}`}
                        className="group flex flex-col items-start rounded-md border border-[#E5E2DC] bg-[#FAF9F6] px-3.5 py-2.5 text-left transition-colors duration-150 hover:border-[#0F4C3A]/50 hover:bg-[#ECF3F0]/50 focus:outline-none focus-visible:ring-2 focus-visible:ring-[#0F4C3A]"
                      >
                        <div className="flex w-full items-center justify-between gap-2">
                          <span className="font-mono text-[10px] uppercase tracking-[0.08em] text-[#6B7076]">
                            {cred.label}
                          </span>
                          {isCopied ? (
                            <span className="inline-flex items-center gap-1 font-mono text-[10px] font-medium text-[#0F4C3A]">
                              <Check className="h-3 w-3" /> Copied
                            </span>
                          ) : (
                            <Copy className="h-3 w-3 text-[#8E9399] transition-colors group-hover:text-[#0F4C3A]" />
                          )}
                        </div>
                        <span className="mt-1 truncate font-mono text-[12.5px] font-medium text-[#111315]">
                          {cred.value}
                        </span>
                      </button>
                    );
                  })}
                </div>

                <Link
                  to="/login"
                  className="inline-flex shrink-0 items-center justify-center gap-1.5 rounded-md bg-[#111315] px-4 py-2.5 text-[13.5px] font-medium text-white transition-colors duration-150 hover:bg-[#26292E]"
                >
                  Open sign-in
                  <ArrowUpRight className="h-4 w-4" />
                </Link>
              </div>
            </div>
          </div>
        </section>
      </main>

      {/* Minimal Footer */}
      <footer className="relative z-10 py-10">
        <div className="mx-auto flex max-w-7xl flex-col items-start justify-between gap-6 px-5 sm:flex-row sm:items-center sm:px-8">
          <div className="flex flex-col gap-1 sm:flex-row sm:items-center sm:gap-4">
            <Link to="/" className="inline-flex items-center gap-2 text-[15px] font-semibold tracking-[-0.02em] text-[#111315]">
              <BrandMark size={20} />
              <span>NexERP</span>
            </Link>
            <span className="hidden text-[#D4D0C7] sm:inline">|</span>
            <p className="text-[13px] text-[#6B7076]">
              Multi-tenant operations ERP for inventory, procurement, sales &amp; invoicing.
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-6 text-[13px] font-medium text-[#4B5056]">
            <Link to="/login" className="transition-colors hover:text-[#111315]">
              Sign in
            </Link>
            <Link to="/register" className="transition-colors hover:text-[#111315]">
              Register
            </Link>
            <Link to="/app" className="transition-colors hover:text-[#111315]">
              Workspace
            </Link>
            <span className="font-mono text-[11.5px] font-normal text-[#6B7076]">
              © 2026 NexERP
            </span>
          </div>
        </div>
      </footer>
    </div>
  );
}
