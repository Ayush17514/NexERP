import { useEffect, useState, type FormEvent } from 'react';
import { Plus, X } from 'lucide-react';
import { apiRequest } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { formatMoney } from '../utils/currency';
import type { Customer, Product, SalesOrder, Warehouse } from '../types';

const inputCls =
  'mt-1.5 w-full rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 text-[13px] text-[#111315] placeholder:text-[#8E9399] focus:border-[#0F4C3A] focus:bg-white focus:outline-none focus:ring-2 focus:ring-[#0F4C3A]/15';

function statusBadge(status: string) {
  if (status === 'INVOICED' || status === 'APPROVED') return 'border-[#C5DDD4] bg-[#ECF3F0] text-[#0F4C3A]';
  if (status === 'PENDING_APPROVAL') return 'border-[#E7D4B0] bg-[#FAF3E6] text-[#8A4B08]';
  if (status === 'CANCELLED') return 'border-[#E6C5C5] bg-[#F9ECEC] text-[#8C2323]';
  return 'border-[#E5E2DC] bg-[#F3F1EC] text-[#4B5056]';
}

type ModalType = 'customer' | 'order' | null;

export function SalesOrdersPage() {
  const { hasPermission } = useAuth();
  const [orders, setOrders] = useState<SalesOrder[]>([]);
  const [customers, setCustomers] = useState<Customer[]>([]);
  const [warehouses, setWarehouses] = useState<Warehouse[]>([]);
  const [products, setProducts] = useState<Product[]>([]);
  const [activeModal, setActiveModal] = useState<ModalType>(null);
  const [custForm, setCustForm] = useState({ code: '', name: '', email: '' });
  const [orderForm, setOrderForm] = useState({ customerId: '', warehouseId: '', productId: '', quantity: '1' });
  const [error, setError] = useState('');

  const load = async () => {
    try {
      const [o, c, w, p] = await Promise.all([
        apiRequest<SalesOrder[]>('/api/v1/sales/orders'),
        apiRequest<Customer[]>('/api/v1/sales/customers'),
        hasPermission('warehouses.view') ? apiRequest<Warehouse[]>('/api/v1/warehouses') : Promise.resolve([]),
        hasPermission('inventory.view') ? apiRequest<Product[]>('/api/v1/inventory/products') : Promise.resolve([]),
      ]);
      setOrders(o);
      setCustomers(c);
      setWarehouses(w);
      setProducts(p);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load sales data');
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

  const handleCreateCustomer = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      await apiRequest('/api/v1/sales/customers', { method: 'POST', body: JSON.stringify(custForm) });
      setCustForm({ code: '', name: '', email: '' });
      setActiveModal(null);
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create customer');
    }
  };

  const handleCreateOrder = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      await apiRequest('/api/v1/sales/orders', {
        method: 'POST',
        body: JSON.stringify({
          customerId: orderForm.customerId,
          warehouseId: orderForm.warehouseId,
          items: [{ productId: orderForm.productId, quantity: Number(orderForm.quantity) }],
        }),
      });
      setActiveModal(null);
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create order');
    }
  };

  const trigger = async (path: string) => {
    setError('');
    try {
      await apiRequest(path, { method: 'POST' });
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
            Orders &amp; Reservations
          </p>
          <h1 className="mt-1.5 text-[1.75rem] font-semibold tracking-[-0.03em] text-[#111315]">
            Sales Orders &amp; Customers
          </h1>
        </div>

        {hasPermission('sales.create') && (
          <div className="flex flex-wrap items-center gap-2.5">
            <button
              type="button"
              onClick={() => setActiveModal('customer')}
              className="inline-flex items-center gap-1.5 rounded-md border border-[#D4D0C7] bg-white px-3.5 py-2 text-[13px] font-medium text-[#111315] transition-colors duration-150 hover:bg-[#FAF9F6]"
            >
              <Plus className="h-3.5 w-3.5" />
              Add Customer
            </button>
            <button
              type="button"
              onClick={() => setActiveModal('order')}
              className="inline-flex items-center gap-1.5 rounded-md bg-[#0F4C3A] px-3.5 py-2 text-[13px] font-medium text-white transition-colors duration-150 hover:bg-[#0B3A2C]"
            >
              <Plus className="h-3.5 w-3.5" />
              Create SO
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
            <p className="text-[14px] font-medium text-[#111315]">No sales orders yet.</p>
            <p className="mt-1 text-[13px] text-[#6B7076]">
              Add a customer and draft your first sales order to reserve stock on approval.
            </p>
            {hasPermission('sales.create') && (
              <button
                type="button"
                onClick={() => setActiveModal('order')}
                className="mt-4 inline-flex items-center gap-1.5 rounded-md bg-[#0F4C3A] px-4 py-2 text-[13px] font-medium text-white hover:bg-[#0B3A2C]"
              >
                <Plus className="h-3.5 w-3.5" />
                Create SO
              </button>
            )}
          </div>
        ) : (
          <table className="w-full min-w-[640px] border-collapse text-left text-[13px]">
            <thead className="border-b border-[#E5E2DC] bg-[#F3F1EC]/70 font-mono text-[10.5px] uppercase tracking-[0.08em] text-[#6B7076]">
              <tr>
                <th className="px-4 py-3 font-medium">Order #</th>
                <th className="px-4 py-3 font-medium">Customer</th>
                <th className="px-4 py-3 font-medium">Warehouse</th>
                <th className="px-4 py-3 text-right font-medium">Total</th>
                <th className="px-4 py-3 font-medium">Status</th>
                <th className="px-4 py-3 text-right font-medium">Workflow</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#ECEAE4]">
              {orders.map((o) => (
                <tr key={o.id} className="transition-colors hover:bg-[#FAF9F6]">
                  <td className="px-4 py-3 font-mono text-[11.5px] font-medium text-[#111315]">{o.orderNumber}</td>
                  <td className="px-4 py-3 font-medium text-[#111315]">{o.customerName}</td>
                  <td className="px-4 py-3">
                    <span className="rounded border border-[#E5E2DC] bg-[#F8F7F4] px-1.5 py-0.5 font-mono text-[10.5px] text-[#4B5056]">
                      {o.warehouseCode}
                    </span>
                  </td>
                  <td className="px-4 py-3 text-right font-mono font-medium tabular-nums text-[#111315]">
                    {formatMoney(o.totalAmount)}
                  </td>
                  <td className="px-4 py-3">
                    <span className={`rounded border px-2 py-0.5 font-mono text-[10.5px] font-medium ${statusBadge(o.status)}`}>
                      {o.status}
                    </span>
                  </td>
                  <td className="px-4 py-3 text-right space-x-3">
                    {(o.status === 'DRAFT' || o.status === 'PENDING_APPROVAL') && hasPermission('sales.approve') && (
                      <button onClick={() => trigger(`/api/v1/sales/orders/${o.id}/approve`)} className="text-[12px] font-semibold text-[#0F4C3A] hover:underline">
                        Approve
                      </button>
                    )}
                    {o.status === 'APPROVED' && hasPermission('invoices.create') && (
                      <button onClick={() => trigger(`/api/v1/invoices/from-order/${o.id}`)} className="text-[12px] font-semibold text-[#1E3A5F] hover:underline">
                        Generate Invoice
                      </button>
                    )}
                    {o.status !== 'INVOICED' && o.status !== 'CANCELLED' && hasPermission('sales.cancel') && (
                      <button onClick={() => trigger(`/api/v1/sales/orders/${o.id}/cancel`)} className="text-[12px] font-medium text-[#8C2323] hover:underline">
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
      {activeModal === 'customer' && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-[1px]"
          onClick={(e) => { if (e.target === e.currentTarget) setActiveModal(null); }}
        >
          <form
            role="dialog"
            aria-modal="true"
            aria-labelledby="modal-add-customer-title"
            onSubmit={handleCreateCustomer}
            className="w-full max-w-md space-y-4 rounded-lg border border-[#D4D0C7] bg-white p-6 shadow-xl"
          >
            <div className="flex items-start justify-between border-b border-[#E5E2DC] pb-3">
              <div>
                <p className="font-mono text-[10.5px] uppercase tracking-[0.1em] text-[#0F4C3A]">Accounts</p>
                <h2 id="modal-add-customer-title" className="mt-1 text-[1.15rem] font-semibold tracking-[-0.02em] text-[#111315]">
                  Add Customer
                </h2>
              </div>
              <button type="button" aria-label="Close modal" onClick={() => setActiveModal(null)} className="rounded p-1 text-[#6B7076] hover:bg-[#F3F1EC] hover:text-[#111315]">
                <X className="h-4 w-4" />
              </button>
            </div>
            <div>
              <label className="block text-[12.5px] font-medium text-[#373B40]">Customer code</label>
              <input required placeholder="CUST-001" value={custForm.code} onChange={(e) => setCustForm({ ...custForm, code: e.target.value })} className={`${inputCls} font-mono`} />
            </div>
            <div>
              <label className="block text-[12.5px] font-medium text-[#373B40]">Customer name</label>
              <input required placeholder="Apex Auto Components" value={custForm.name} onChange={(e) => setCustForm({ ...custForm, name: e.target.value })} className={inputCls} />
            </div>
            <div>
              <label className="block text-[12.5px] font-medium text-[#373B40]">Email</label>
              <input type="email" placeholder="ap@customer.com" value={custForm.email} onChange={(e) => setCustForm({ ...custForm, email: e.target.value })} className={inputCls} />
            </div>
            <div className="flex justify-end gap-2.5 border-t border-[#E5E2DC] pt-4">
              <button type="button" onClick={() => setActiveModal(null)} className="rounded-md border border-[#D4D0C7] bg-white px-4 py-2 text-[13px] font-medium text-[#111315] hover:bg-[#FAF9F6]">
                Cancel
              </button>
              <button type="submit" className="rounded-md bg-[#111315] px-4 py-2 text-[13px] font-medium text-white hover:bg-[#26292E]">
                Add customer
              </button>
            </div>
          </form>
        </div>
      )}

      {activeModal === 'order' && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-[1px]"
          onClick={(e) => { if (e.target === e.currentTarget) setActiveModal(null); }}
        >
          <form
            role="dialog"
            aria-modal="true"
            aria-labelledby="modal-create-so-title"
            onSubmit={handleCreateOrder}
            className="w-full max-w-md space-y-4 rounded-lg border border-[#D4D0C7] bg-white p-6 shadow-xl"
          >
            <div className="flex items-start justify-between border-b border-[#E5E2DC] pb-3">
              <div>
                <p className="font-mono text-[10.5px] uppercase tracking-[0.1em] text-[#0F4C3A]">Sales</p>
                <h2 id="modal-create-so-title" className="mt-1 text-[1.15rem] font-semibold tracking-[-0.02em] text-[#111315]">
                  Create Sales Order
                </h2>
              </div>
              <button type="button" aria-label="Close modal" onClick={() => setActiveModal(null)} className="rounded p-1 text-[#6B7076] hover:bg-[#F3F1EC] hover:text-[#111315]">
                <X className="h-4 w-4" />
              </button>
            </div>
            <div>
              <label className="block text-[12.5px] font-medium text-[#373B40]">Customer</label>
              <select required value={orderForm.customerId} onChange={(e) => setOrderForm({ ...orderForm, customerId: e.target.value })} className={inputCls}>
                <option value="">Select customer</option>
                {customers.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
              </select>
            </div>
            <div>
              <label className="block text-[12.5px] font-medium text-[#373B40]">Fulfillment warehouse</label>
              <select required value={orderForm.warehouseId} onChange={(e) => setOrderForm({ ...orderForm, warehouseId: e.target.value })} className={inputCls}>
                <option value="">Select warehouse</option>
                {warehouses.map((w) => <option key={w.id} value={w.id}>{w.code} — {w.name}</option>)}
              </select>
            </div>
            <div className="grid grid-cols-3 gap-3">
              <div className="col-span-2">
                <label className="block text-[12.5px] font-medium text-[#373B40]">Product</label>
                <select required value={orderForm.productId} onChange={(e) => setOrderForm({ ...orderForm, productId: e.target.value })} className={inputCls}>
                  <option value="">Select product</option>
                  {products.map((p) => <option key={p.id} value={p.id}>{p.sku} — {p.name}</option>)}
                </select>
              </div>
              <div>
                <label className="block text-[12.5px] font-medium text-[#373B40]">Quantity</label>
                <input required type="number" min="1" value={orderForm.quantity} onChange={(e) => setOrderForm({ ...orderForm, quantity: e.target.value })} className={`${inputCls} font-mono tabular-nums`} />
              </div>
            </div>
            <div className="flex justify-end gap-2.5 border-t border-[#E5E2DC] pt-4">
              <button type="button" onClick={() => setActiveModal(null)} className="rounded-md border border-[#D4D0C7] bg-white px-4 py-2 text-[13px] font-medium text-[#111315] hover:bg-[#FAF9F6]">
                Cancel
              </button>
              <button type="submit" className="rounded-md bg-[#0F4C3A] px-4 py-2 text-[13px] font-medium text-white hover:bg-[#0B3A2C]">
                Create SO
              </button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}
