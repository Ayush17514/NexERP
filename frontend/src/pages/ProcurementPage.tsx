import { useEffect, useState, type FormEvent } from 'react';
import { Plus, X } from 'lucide-react';
import { apiRequest } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { formatMoney } from '../utils/currency';
import type { Product, Warehouse } from '../types';

interface Supplier { id: string; code: string; name: string; email?: string | null; status: string; }
interface PurchaseOrder {
  id: string; poNumber: string; supplierName: string; warehouseCode: string;
  status: string; totalAmount: number;
}

const inputCls =
  'mt-1.5 w-full rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 text-[13px] text-[#111315] placeholder:text-[#8E9399] focus:border-[#0F4C3A] focus:bg-white focus:outline-none focus:ring-2 focus:ring-[#0F4C3A]/15';

function statusBadge(status: string) {
  if (status === 'RECEIVED') return 'border-[#C5DDD4] bg-[#ECF3F0] text-[#0F4C3A]';
  if (status === 'APPROVED') return 'border-[#CAD6E5] bg-[#EEF2F7] text-[#1E3A5F]';
  if (status === 'CANCELLED') return 'border-[#E6C5C5] bg-[#F9ECEC] text-[#8C2323]';
  return 'border-[#E5E2DC] bg-[#F3F1EC] text-[#4B5056]';
}

type ModalType = 'supplier' | 'po' | null;

export function ProcurementPage() {
  const { hasPermission } = useAuth();
  const { notify } = useToast();
  const [suppliers, setSuppliers] = useState<Supplier[]>([]);
  const [orders, setOrders] = useState<PurchaseOrder[]>([]);
  const [warehouses, setWarehouses] = useState<Warehouse[]>([]);
  const [products, setProducts] = useState<Product[]>([]);
  const [activeModal, setActiveModal] = useState<ModalType>(null);
  const [supForm, setSupForm] = useState({ code: '', name: '', email: '' });
  const [poForm, setPoForm] = useState({ supplierId: '', warehouseId: '', productId: '', quantity: '10', unitCost: '100' });
  const [error, setError] = useState('');

  const load = async () => {
    try {
      const [s, o, w, p] = await Promise.all([
        apiRequest<Supplier[]>('/api/v1/procurement/suppliers'),
        apiRequest<PurchaseOrder[]>('/api/v1/procurement/orders'),
        hasPermission('warehouses.view') ? apiRequest<Warehouse[]>('/api/v1/warehouses') : Promise.resolve([]),
        hasPermission('inventory.view') ? apiRequest<Product[]>('/api/v1/inventory/products') : Promise.resolve([]),
      ]);
      setSuppliers(s); setOrders(o); setWarehouses(w); setProducts(p);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load procurement data');
    }
  };

  useEffect(() => { load(); }, []);

  useEffect(() => {
    if (!activeModal) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setActiveModal(null);
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [activeModal]);

  const createSupplier = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      await apiRequest('/api/v1/procurement/suppliers', { method: 'POST', body: JSON.stringify(supForm) });
      setSupForm({ code: '', name: '', email: '' });
      setActiveModal(null);
      notify('Supplier added');
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to add supplier');
    }
  };

  const createPo = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      await apiRequest('/api/v1/procurement/orders', {
        method: 'POST',
        body: JSON.stringify({
          supplierId: poForm.supplierId,
          warehouseId: poForm.warehouseId,
          items: [{ productId: poForm.productId, quantity: Number(poForm.quantity), unitCost: Number(poForm.unitCost) }],
        }),
      });
      setActiveModal(null);
      notify('Purchase order created');
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create purchase order');
    }
  };

  const action = async (path: string, msg: string) => {
    setError('');
    try {
      await apiRequest(path, { method: 'POST' });
      notify(msg);
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Action failed');
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-4 border-b border-[#E5E2DC] pb-5">
        <div>
          <p className="font-mono text-[10.5px] uppercase tracking-[0.14em] text-[#0F4C3A]">
            Purchasing &amp; GRN
          </p>
          <h1 className="mt-1.5 text-[1.75rem] font-semibold tracking-[-0.03em] text-[#111315]">
            Procurement &amp; Purchase Orders
          </h1>
        </div>

        {hasPermission('procurement.create') && (
          <div className="flex flex-wrap items-center gap-2.5">
            <button
              type="button"
              onClick={() => setActiveModal('supplier')}
              className="inline-flex items-center gap-1.5 rounded-md border border-[#D4D0C7] bg-white px-3.5 py-2 text-[13px] font-medium text-[#111315] transition-colors duration-150 hover:bg-[#FAF9F6]"
            >
              <Plus className="h-3.5 w-3.5" />
              Add Supplier
            </button>
            <button
              type="button"
              onClick={() => setActiveModal('po')}
              className="inline-flex items-center gap-1.5 rounded-md bg-[#0F4C3A] px-3.5 py-2 text-[13px] font-medium text-white transition-colors duration-150 hover:bg-[#0B3A2C]"
            >
              <Plus className="h-3.5 w-3.5" />
              Create PO
            </button>
          </div>
        )}
      </div>

      {error && (
        <div className="rounded-md border border-[#E6C5C5] bg-[#F9ECEC] px-4 py-2.5 text-[13px] text-[#8C2323]">
          {error}
        </div>
      )}

      <div className="overflow-x-auto rounded-lg border border-[#E5E2DC] bg-white">
        {orders.length === 0 ? (
          <div className="px-6 py-12 text-center">
            <p className="text-[14px] font-medium text-[#111315]">No purchase orders yet.</p>
            <p className="mt-1 text-[13px] text-[#6B7076]">
              Add a supplier and issue your first sequential purchase order.
            </p>
            {hasPermission('procurement.create') && (
              <button
                type="button"
                onClick={() => setActiveModal('po')}
                className="mt-4 inline-flex items-center gap-1.5 rounded-md bg-[#0F4C3A] px-4 py-2 text-[13px] font-medium text-white hover:bg-[#0B3A2C]"
              >
                <Plus className="h-3.5 w-3.5" />
                Create PO
              </button>
            )}
          </div>
        ) : (
          <table className="w-full min-w-[640px] border-collapse text-left text-[13px]">
            <thead className="border-b border-[#E5E2DC] bg-[#F3F1EC]/70 font-mono text-[10.5px] uppercase tracking-[0.08em] text-[#6B7076]">
              <tr>
                <th className="px-4 py-3 font-medium">PO #</th>
                <th className="px-4 py-3 font-medium">Supplier</th>
                <th className="px-4 py-3 font-medium">Warehouse</th>
                <th className="px-4 py-3 text-right font-medium">Total</th>
                <th className="px-4 py-3 font-medium">Status</th>
                <th className="px-4 py-3 text-right font-medium">Workflow</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#ECEAE4]">
              {orders.map((po) => (
                <tr key={po.id} className="transition-colors hover:bg-[#FAF9F6]">
                  <td className="px-4 py-3 font-mono text-[11.5px] font-medium text-[#111315]">{po.poNumber}</td>
                  <td className="px-4 py-3 font-medium text-[#111315]">{po.supplierName}</td>
                  <td className="px-4 py-3">
                    <span className="rounded border border-[#E5E2DC] bg-[#F8F7F4] px-1.5 py-0.5 font-mono text-[10.5px] text-[#4B5056]">
                      {po.warehouseCode}
                    </span>
                  </td>
                  <td className="px-4 py-3 text-right font-mono font-medium tabular-nums text-[#111315]">
                    {formatMoney(po.totalAmount)}
                  </td>
                  <td className="px-4 py-3">
                    <span className={`rounded border px-2 py-0.5 font-mono text-[10.5px] font-medium ${statusBadge(po.status)}`}>
                      {po.status}
                    </span>
                  </td>
                  <td className="px-4 py-3 text-right space-x-3">
                    {po.status === 'DRAFT' && hasPermission('procurement.approve') && (
                      <button onClick={() => action(`/api/v1/procurement/orders/${po.id}/approve`, 'PO approved')} className="text-[12px] font-semibold text-[#1E3A5F] hover:underline">
                        Approve
                      </button>
                    )}
                    {po.status === 'APPROVED' && hasPermission('procurement.receive') && (
                      <button onClick={() => action(`/api/v1/procurement/orders/${po.id}/receive`, 'GRN received into inventory!')} className="text-[12px] font-semibold text-[#0F4C3A] hover:underline">
                        Receive (GRN)
                      </button>
                    )}
                    {po.status !== 'RECEIVED' && po.status !== 'CANCELLED' && hasPermission('procurement.cancel') && (
                      <button onClick={() => action(`/api/v1/procurement/orders/${po.id}/cancel`, 'PO cancelled')} className="text-[12px] font-medium text-[#8C2323] hover:underline">
                        Cancel
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>

      {/* Modals */}
      {activeModal === 'supplier' && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-[1px]"
          onClick={(e) => { if (e.target === e.currentTarget) setActiveModal(null); }}
        >
          <form
            role="dialog"
            aria-modal="true"
            aria-labelledby="modal-add-supplier-title"
            onSubmit={createSupplier}
            className="w-full max-w-md space-y-4 rounded-lg border border-[#D4D0C7] bg-white p-6 shadow-xl"
          >
            <div className="flex items-start justify-between border-b border-[#E5E2DC] pb-3">
              <div>
                <p className="font-mono text-[10.5px] uppercase tracking-[0.1em] text-[#0F4C3A]">Vendors</p>
                <h2 id="modal-add-supplier-title" className="mt-1 text-[1.15rem] font-semibold tracking-[-0.02em] text-[#111315]">
                  Add Supplier
                </h2>
              </div>
              <button type="button" aria-label="Close modal" onClick={() => setActiveModal(null)} className="rounded p-1 text-[#6B7076] hover:bg-[#F3F1EC] hover:text-[#111315]">
                <X className="h-4 w-4" />
              </button>
            </div>
            <div>
              <label className="block text-[12.5px] font-medium text-[#373B40]">Supplier code</label>
              <input required placeholder="SUP-001" value={supForm.code} onChange={(e) => setSupForm({ ...supForm, code: e.target.value })} className={`${inputCls} font-mono`} />
            </div>
            <div>
              <label className="block text-[12.5px] font-medium text-[#373B40]">Supplier name</label>
              <input required placeholder="Acme Castings Ltd." value={supForm.name} onChange={(e) => setSupForm({ ...supForm, name: e.target.value })} className={inputCls} />
            </div>
            <div>
              <label className="block text-[12.5px] font-medium text-[#373B40]">Email</label>
              <input type="email" placeholder="orders@supplier.com" value={supForm.email} onChange={(e) => setSupForm({ ...supForm, email: e.target.value })} className={inputCls} />
            </div>
            <div className="flex justify-end gap-2.5 border-t border-[#E5E2DC] pt-4">
              <button type="button" onClick={() => setActiveModal(null)} className="rounded-md border border-[#D4D0C7] bg-white px-4 py-2 text-[13px] font-medium text-[#111315] hover:bg-[#FAF9F6]">
                Cancel
              </button>
              <button type="submit" className="rounded-md bg-[#111315] px-4 py-2 text-[13px] font-medium text-white hover:bg-[#26292E]">
                Add supplier
              </button>
            </div>
          </form>
        </div>
      )}

      {activeModal === 'po' && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-[1px]"
          onClick={(e) => { if (e.target === e.currentTarget) setActiveModal(null); }}
        >
          <form
            role="dialog"
            aria-modal="true"
            aria-labelledby="modal-create-po-title"
            onSubmit={createPo}
            className="w-full max-w-md space-y-4 rounded-lg border border-[#D4D0C7] bg-white p-6 shadow-xl"
          >
            <div className="flex items-start justify-between border-b border-[#E5E2DC] pb-3">
              <div>
                <p className="font-mono text-[10.5px] uppercase tracking-[0.1em] text-[#0F4C3A]">Purchasing</p>
                <h2 id="modal-create-po-title" className="mt-1 text-[1.15rem] font-semibold tracking-[-0.02em] text-[#111315]">
                  Create Purchase Order
                </h2>
              </div>
              <button type="button" aria-label="Close modal" onClick={() => setActiveModal(null)} className="rounded p-1 text-[#6B7076] hover:bg-[#F3F1EC] hover:text-[#111315]">
                <X className="h-4 w-4" />
              </button>
            </div>
            <div>
              <label className="block text-[12.5px] font-medium text-[#373B40]">Supplier</label>
              <select required value={poForm.supplierId} onChange={(e) => setPoForm({ ...poForm, supplierId: e.target.value })} className={inputCls}>
                <option value="">Select supplier</option>
                {suppliers.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
              </select>
            </div>
            <div>
              <label className="block text-[12.5px] font-medium text-[#373B40]">Destination warehouse</label>
              <select required value={poForm.warehouseId} onChange={(e) => setPoForm({ ...poForm, warehouseId: e.target.value })} className={inputCls}>
                <option value="">Select warehouse</option>
                {warehouses.map((w) => <option key={w.id} value={w.id}>{w.code} — {w.name}</option>)}
              </select>
            </div>
            <div>
              <label className="block text-[12.5px] font-medium text-[#373B40]">Product</label>
              <select required value={poForm.productId} onChange={(e) => setPoForm({ ...poForm, productId: e.target.value })} className={inputCls}>
                <option value="">Select product</option>
                {products.map((p) => <option key={p.id} value={p.id}>{p.sku} — {p.name}</option>)}
              </select>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="block text-[12.5px] font-medium text-[#373B40]">Quantity</label>
                <input required type="number" min="1" value={poForm.quantity} onChange={(e) => setPoForm({ ...poForm, quantity: e.target.value })} className={`${inputCls} font-mono tabular-nums`} />
              </div>
              <div>
                <label className="block text-[12.5px] font-medium text-[#373B40]">Unit cost</label>
                <input required type="number" min="0" step="0.01" value={poForm.unitCost} onChange={(e) => setPoForm({ ...poForm, unitCost: e.target.value })} className={`${inputCls} font-mono tabular-nums`} />
              </div>
            </div>
            <div className="flex justify-end gap-2.5 border-t border-[#E5E2DC] pt-4">
              <button type="button" onClick={() => setActiveModal(null)} className="rounded-md border border-[#D4D0C7] bg-white px-4 py-2 text-[13px] font-medium text-[#111315] hover:bg-[#FAF9F6]">
                Cancel
              </button>
              <button type="submit" className="rounded-md bg-[#0F4C3A] px-4 py-2 text-[13px] font-medium text-white hover:bg-[#0B3A2C]">
                Create PO
              </button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}
