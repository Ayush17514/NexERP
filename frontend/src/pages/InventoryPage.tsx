import { useEffect, useState, type FormEvent } from 'react';
import { Plus, Search, X } from 'lucide-react';
import { apiRequest } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import type { Product, ProductCategory, StockBalance, Warehouse } from '../types';

interface Movement {
  id: string; warehouseCode: string; productSku: string; movementType: string;
  quantity: number; balanceAfter: number; referenceType?: string | null; notes?: string | null; createdAt: string;
}

const inputCls =
  'mt-1.5 w-full rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 text-[13px] text-[#111315] placeholder:text-[#8E9399] focus:border-[#0F4C3A] focus:bg-white focus:outline-none focus:ring-2 focus:ring-[#0F4C3A]/15';

type ModalType = 'product' | 'movement' | null;

export function InventoryPage() {
  const { hasPermission } = useAuth();
  const { notify } = useToast();
  const [tab, setTab] = useState<'balances' | 'transfers' | 'movements' | 'categories'>('balances');
  const [products, setProducts] = useState<Product[]>([]);
  const [categories, setCategories] = useState<ProductCategory[]>([]);
  const [balances, setBalances] = useState<StockBalance[]>([]);
  const [movements, setMovements] = useState<Movement[]>([]);
  const [warehouses, setWarehouses] = useState<Warehouse[]>([]);
  const [search, setSearch] = useState('');
  const [activeModal, setActiveModal] = useState<ModalType>(null);
  const [productForm, setProductForm] = useState({ sku: '', name: '', unitPrice: '0', reorderLevel: '5', categoryId: '' });
  const [catForm, setCatForm] = useState({ name: '', description: '' });
  const [moveForm, setMoveForm] = useState({ warehouseId: '', productId: '', movementType: 'INBOUND', quantity: '1' });
  const [xferForm, setXferForm] = useState({ sourceWarehouseId: '', destinationWarehouseId: '', productId: '', quantity: '1', notes: '' });
  const [error, setError] = useState('');

  const load = async () => {
    try {
      const [p, c, b, m, w] = await Promise.all([
        apiRequest<Product[]>('/api/v1/inventory/products'),
        apiRequest<ProductCategory[]>('/api/v1/inventory/categories'),
        apiRequest<StockBalance[]>('/api/v1/inventory/stock/balances'),
        apiRequest<{ content: Movement[] }>('/api/v1/inventory/stock/movements?size=50'),
        hasPermission('warehouses.view') ? apiRequest<Warehouse[]>('/api/v1/warehouses') : Promise.resolve([]),
      ]);
      setProducts(p); setCategories(c); setBalances(b); setMovements(m.content); setWarehouses(w);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load inventory');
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

  const handleCreateProduct = async (e: FormEvent) => {
    e.preventDefault(); setError('');
    try {
      await apiRequest('/api/v1/inventory/products', {
        method: 'POST',
        body: JSON.stringify({
          sku: productForm.sku, name: productForm.name,
          categoryId: productForm.categoryId || null,
          unitPrice: Number(productForm.unitPrice), reorderLevel: Number(productForm.reorderLevel),
        }),
      });
      setProductForm({ sku: '', name: '', unitPrice: '0', reorderLevel: '5', categoryId: '' });
      setActiveModal(null);
      notify('Product added');
      await load();
    } catch (err) { setError(err instanceof Error ? err.message : 'Failed to create product'); }
  };

  const handleCreateCategory = async (e: FormEvent) => {
    e.preventDefault(); setError('');
    try {
      await apiRequest('/api/v1/inventory/categories', { method: 'POST', body: JSON.stringify(catForm) });
      setCatForm({ name: '', description: '' });
      notify('Category created');
      await load();
    } catch (err) { setError(err instanceof Error ? err.message : 'Failed to create category'); }
  };

  const handleMovement = async (e: FormEvent) => {
    e.preventDefault(); setError('');
    try {
      await apiRequest('/api/v1/inventory/stock/movements', {
        method: 'POST',
        body: JSON.stringify({ ...moveForm, quantity: Number(moveForm.quantity) }),
      });
      setActiveModal(null);
      notify('Stock movement recorded');
      await load();
    } catch (err) { setError(err instanceof Error ? err.message : 'Failed to record movement'); }
  };

  const handleTransfer = async (e: FormEvent) => {
    e.preventDefault(); setError('');
    try {
      await apiRequest('/api/v1/inventory/stock/transfers', {
        method: 'POST',
        body: JSON.stringify({ ...xferForm, quantity: Number(xferForm.quantity) }),
      });
      notify('Stock transferred');
      await load();
    } catch (err) { setError(err instanceof Error ? err.message : 'Transfer failed'); }
  };

  const needle = search.trim().toLowerCase();
  const filteredBalances = needle
    ? balances.filter(
        (b) =>
          b.productSku.toLowerCase().includes(needle) ||
          b.productName.toLowerCase().includes(needle) ||
          b.warehouseCode.toLowerCase().includes(needle)
      )
    : balances;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-4 border-b border-[#E5E2DC] pb-5">
        <div>
          <p className="font-mono text-[10.5px] uppercase tracking-[0.14em] text-[#0F4C3A]">
            Stock Ledger
          </p>
          <h1 className="mt-1.5 text-[1.75rem] font-semibold tracking-[-0.03em] text-[#111315]">
            Inventory Management
          </h1>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          {hasPermission('inventory.update') && (
            <button
              type="button"
              onClick={() => setActiveModal('movement')}
              className="inline-flex items-center gap-1.5 rounded-md border border-[#D4D0C7] bg-white px-3.5 py-2 text-[13px] font-medium text-[#111315] transition-colors duration-150 hover:bg-[#FAF9F6]"
            >
              <Plus className="h-3.5 w-3.5" />
              Record Movement
            </button>
          )}
          {hasPermission('inventory.create') && (
            <button
              type="button"
              onClick={() => setActiveModal('product')}
              className="inline-flex items-center gap-1.5 rounded-md bg-[#0F4C3A] px-3.5 py-2 text-[13px] font-medium text-white transition-colors duration-150 hover:bg-[#0B3A2C]"
            >
              <Plus className="h-3.5 w-3.5" />
              New Product
            </button>
          )}
        </div>
      </div>

      {/* Tabs + Quick Search */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex gap-1 rounded-md border border-[#E5E2DC] bg-[#F3F1EC] p-1 text-[12.5px] font-medium">
          {(['balances', 'transfers', 'movements', 'categories'] as const).map((t) => (
            <button
              key={t}
              onClick={() => setTab(t)}
              className={`rounded px-3 py-1.5 capitalize transition-colors duration-150 ${
                tab === t
                  ? 'bg-white text-[#111315] shadow-xs ring-1 ring-[#E5E2DC]'
                  : 'text-[#6B7076] hover:text-[#111315]'
              }`}
            >
              {t}
            </button>
          ))}
        </div>

        {tab === 'balances' && (
          <div className="relative w-full sm:w-64">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-[#8E9399]" />
            <input
              type="search"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Search SKU, name, or hub..."
              aria-label="Search stock balances"
              className="w-full rounded-md border border-[#D4D0C7] bg-white py-1.5 pl-8 pr-3 text-[13px] text-[#111315] placeholder:text-[#8E9399] focus:border-[#0F4C3A] focus:outline-none focus:ring-2 focus:ring-[#0F4C3A]/15"
            />
          </div>
        )}
      </div>

      {error && (
        <div className="rounded-md border border-[#E6C5C5] bg-[#F9ECEC] px-4 py-2.5 text-[13px] text-[#8C2323]">
          {error}
        </div>
      )}

      {tab === 'balances' && (
        <div className="overflow-x-auto rounded-lg border border-[#E5E2DC] bg-white">
          {filteredBalances.length === 0 ? (
            <div className="px-6 py-12 text-center">
              <p className="text-[14px] font-medium text-[#111315]">
                {needle ? 'No stock balances match your search.' : 'No stock balances yet.'}
              </p>
              <p className="mt-1 text-[13px] text-[#6B7076]">
                {needle
                  ? 'Try clearing your search filter.'
                  : 'Add a product and record an inbound movement to populate your ledger.'}
              </p>
              {!needle && hasPermission('inventory.create') && (
                <button
                  type="button"
                  onClick={() => setActiveModal('product')}
                  className="mt-4 inline-flex items-center gap-1.5 rounded-md bg-[#0F4C3A] px-4 py-2 text-[13px] font-medium text-white hover:bg-[#0B3A2C]"
                >
                  <Plus className="h-3.5 w-3.5" />
                  New Product
                </button>
              )}
            </div>
          ) : (
            <table className="w-full min-w-[640px] border-collapse text-left text-[13px]">
              <thead className="border-b border-[#E5E2DC] bg-[#F3F1EC]/70 font-mono text-[10.5px] uppercase tracking-[0.08em] text-[#6B7076]">
                <tr>
                  <th className="px-4 py-3 font-medium">SKU</th>
                  <th className="px-4 py-3 font-medium">Product</th>
                  <th className="px-4 py-3 font-medium">Warehouse</th>
                  <th className="px-4 py-3 text-right font-medium">On Hand</th>
                  <th className="px-4 py-3 text-right font-medium">Reserved</th>
                  <th className="px-4 py-3 text-right font-medium">Available</th>
                  <th className="px-4 py-3 font-medium">Status</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#ECEAE4]">
                {filteredBalances.map((b) => (
                  <tr key={b.id} className="transition-colors hover:bg-[#FAF9F6]">
                    <td className="px-4 py-3 font-mono text-[11.5px] font-medium text-[#0F4C3A]">{b.productSku}</td>
                    <td className="px-4 py-3 font-medium text-[#111315]">{b.productName}</td>
                    <td className="px-4 py-3">
                      <span className="rounded border border-[#E5E2DC] bg-[#F8F7F4] px-1.5 py-0.5 font-mono text-[10.5px] text-[#4B5056]">
                        {b.warehouseCode}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-right font-mono tabular-nums text-[#111315]">{b.quantity}</td>
                    <td className="px-4 py-3 text-right font-mono tabular-nums text-[#6B7076]">{b.reservedQuantity}</td>
                    <td className="px-4 py-3 text-right font-mono font-semibold tabular-nums text-[#111315]">{b.availableQuantity}</td>
                    <td className="px-4 py-3">
                      {b.lowStock ? (
                        <span className="rounded border border-[#E7D4B0] bg-[#FAF3E6] px-2 py-0.5 font-mono text-[10.5px] font-medium text-[#8A4B08]">
                          Low
                        </span>
                      ) : (
                        <span className="rounded border border-[#C5DDD4] bg-[#ECF3F0] px-2 py-0.5 font-mono text-[10.5px] font-medium text-[#0F4C3A]">
                          OK
                        </span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      {tab === 'transfers' && (
        <form onSubmit={handleTransfer} className="grid grid-cols-1 gap-3 rounded-lg border border-[#E5E2DC] bg-white p-5 sm:grid-cols-6">
          <select required value={xferForm.sourceWarehouseId} onChange={(e) => setXferForm({ ...xferForm, sourceWarehouseId: e.target.value })} className="rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 text-[13px] focus:border-[#0F4C3A] focus:bg-white focus:outline-none">
            <option value="">From warehouse</option>
            {warehouses.map((w) => <option key={w.id} value={w.id}>{w.code}</option>)}
          </select>
          <select required value={xferForm.destinationWarehouseId} onChange={(e) => setXferForm({ ...xferForm, destinationWarehouseId: e.target.value })} className="rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 text-[13px] focus:border-[#0F4C3A] focus:bg-white focus:outline-none">
            <option value="">To warehouse</option>
            {warehouses.map((w) => <option key={w.id} value={w.id}>{w.code}</option>)}
          </select>
          <select required value={xferForm.productId} onChange={(e) => setXferForm({ ...xferForm, productId: e.target.value })} className="rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 text-[13px] focus:border-[#0F4C3A] focus:bg-white focus:outline-none">
            <option value="">Product</option>
            {products.map((p) => <option key={p.id} value={p.id}>{p.sku}</option>)}
          </select>
          <input required type="number" min="0.01" step="0.01" value={xferForm.quantity} onChange={(e) => setXferForm({ ...xferForm, quantity: e.target.value })} className="rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 font-mono text-[13px] tabular-nums focus:border-[#0F4C3A] focus:bg-white focus:outline-none" />
          <input placeholder="Notes" value={xferForm.notes} onChange={(e) => setXferForm({ ...xferForm, notes: e.target.value })} className="rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 text-[13px] focus:border-[#0F4C3A] focus:bg-white focus:outline-none" />
          <button type="submit" className="rounded-md bg-[#0F4C3A] px-4 py-2 text-[13px] font-medium text-white transition-colors hover:bg-[#0B3A2C]">
            Transfer
          </button>
        </form>
      )}

      {tab === 'movements' && (
        <div className="overflow-x-auto rounded-lg border border-[#E5E2DC] bg-white">
          {movements.length === 0 ? (
            <div className="px-6 py-12 text-center">
              <p className="text-[14px] font-medium text-[#111315]">No stock movements recorded yet.</p>
            </div>
          ) : (
            <table className="w-full min-w-[680px] border-collapse text-left text-[13px]">
              <thead className="border-b border-[#E5E2DC] bg-[#F3F1EC]/70 font-mono text-[10.5px] uppercase tracking-[0.08em] text-[#6B7076]">
                <tr>
                  <th className="px-4 py-3 font-medium">Time</th>
                  <th className="px-4 py-3 font-medium">Type</th>
                  <th className="px-4 py-3 font-medium">SKU</th>
                  <th className="px-4 py-3 font-medium">Hub</th>
                  <th className="px-4 py-3 text-right font-medium">Qty</th>
                  <th className="px-4 py-3 text-right font-medium">Balance After</th>
                  <th className="px-4 py-3 font-medium">Notes</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#ECEAE4]">
                {movements.map((m) => (
                  <tr key={m.id} className="transition-colors hover:bg-[#FAF9F6]">
                    <td className="px-4 py-2.5 font-mono text-[11px] text-[#6B7076] tabular-nums">{new Date(m.createdAt).toLocaleString()}</td>
                    <td className="px-4 py-2.5 font-mono text-[11px] font-medium text-[#111315]">{m.movementType}</td>
                    <td className="px-4 py-2.5 font-mono text-[11.5px] text-[#0F4C3A]">{m.productSku}</td>
                    <td className="px-4 py-2.5">
                      <span className="rounded border border-[#E5E2DC] bg-[#F8F7F4] px-1.5 py-0.5 font-mono text-[10.5px] text-[#4B5056]">
                        {m.warehouseCode}
                      </span>
                    </td>
                    <td className="px-4 py-2.5 text-right font-mono tabular-nums text-[#111315]">{m.quantity}</td>
                    <td className="px-4 py-2.5 text-right font-mono font-semibold tabular-nums text-[#111315]">{m.balanceAfter}</td>
                    <td className="px-4 py-2.5 text-[#6B7076]">{m.notes || '—'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      {tab === 'categories' && (
        <div className="space-y-4">
          {hasPermission('inventory.create') && (
            <form onSubmit={handleCreateCategory} className="grid grid-cols-1 gap-3 rounded-lg border border-[#E5E2DC] bg-white p-5 sm:grid-cols-3">
              <input required placeholder="Category name" value={catForm.name} onChange={(e) => setCatForm({ ...catForm, name: e.target.value })} className="rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 text-[13px] focus:border-[#0F4C3A] focus:bg-white focus:outline-none" />
              <input placeholder="Description" value={catForm.description} onChange={(e) => setCatForm({ ...catForm, description: e.target.value })} className="rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 text-[13px] focus:border-[#0F4C3A] focus:bg-white focus:outline-none" />
              <button type="submit" className="rounded-md bg-[#0F4C3A] px-4 py-2 text-[13px] font-medium text-white transition-colors hover:bg-[#0B3A2C]">
                Add category
              </button>
            </form>
          )}
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
            {categories.map((c) => (
              <div key={c.id} className="rounded-lg border border-[#E5E2DC] bg-white p-4">
                <div className="font-semibold text-[#111315]">{c.name}</div>
                <div className="mt-1 text-[12.5px] text-[#6B7076]">{c.description || 'No description'}</div>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* Accessible Modals */}
      {activeModal === 'product' && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-[1px] transition-opacity duration-150 motion-reduce:transition-none"
          onClick={(e) => { if (e.target === e.currentTarget) setActiveModal(null); }}
        >
          <form
            role="dialog"
            aria-modal="true"
            aria-labelledby="modal-new-product-title"
            onSubmit={handleCreateProduct}
            className="w-full max-w-md space-y-4 rounded-lg border border-[#D4D0C7] bg-white p-6 shadow-xl"
          >
            <div className="flex items-start justify-between border-b border-[#E5E2DC] pb-3">
              <div>
                <p className="font-mono text-[10.5px] uppercase tracking-[0.1em] text-[#0F4C3A]">Catalog</p>
                <h2 id="modal-new-product-title" className="mt-1 text-[1.15rem] font-semibold tracking-[-0.02em] text-[#111315]">
                  New Product
                </h2>
              </div>
              <button type="button" aria-label="Close modal" onClick={() => setActiveModal(null)} className="rounded p-1 text-[#6B7076] hover:bg-[#F3F1EC] hover:text-[#111315]">
                <X className="h-4 w-4" />
              </button>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="block text-[12.5px] font-medium text-[#373B40]">SKU</label>
                <input required placeholder="SKU-1001" value={productForm.sku} onChange={(e) => setProductForm({ ...productForm, sku: e.target.value })} className={`${inputCls} font-mono`} />
              </div>
              <div>
                <label className="block text-[12.5px] font-medium text-[#373B40]">Category</label>
                <select value={productForm.categoryId} onChange={(e) => setProductForm({ ...productForm, categoryId: e.target.value })} className={inputCls}>
                  <option value="">No category</option>
                  {categories.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
                </select>
              </div>
            </div>
            <div>
              <label className="block text-[12.5px] font-medium text-[#373B40]">Product name</label>
              <input required placeholder="Ball Bearing 6205-2RS" value={productForm.name} onChange={(e) => setProductForm({ ...productForm, name: e.target.value })} className={inputCls} />
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="block text-[12.5px] font-medium text-[#373B40]">Unit price</label>
                <input required type="number" step="0.01" min="0" value={productForm.unitPrice} onChange={(e) => setProductForm({ ...productForm, unitPrice: e.target.value })} className={`${inputCls} font-mono tabular-nums`} />
              </div>
              <div>
                <label className="block text-[12.5px] font-medium text-[#373B40]">Reorder level</label>
                <input required type="number" min="0" value={productForm.reorderLevel} onChange={(e) => setProductForm({ ...productForm, reorderLevel: e.target.value })} className={`${inputCls} font-mono tabular-nums`} />
              </div>
            </div>
            <div className="flex justify-end gap-2.5 border-t border-[#E5E2DC] pt-4">
              <button type="button" onClick={() => setActiveModal(null)} className="rounded-md border border-[#D4D0C7] bg-white px-4 py-2 text-[13px] font-medium text-[#111315] hover:bg-[#FAF9F6]">
                Cancel
              </button>
              <button type="submit" className="rounded-md bg-[#0F4C3A] px-4 py-2 text-[13px] font-medium text-white hover:bg-[#0B3A2C]">
                Add product
              </button>
            </div>
          </form>
        </div>
      )}

      {activeModal === 'movement' && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-[1px] transition-opacity duration-150 motion-reduce:transition-none"
          onClick={(e) => { if (e.target === e.currentTarget) setActiveModal(null); }}
        >
          <form
            role="dialog"
            aria-modal="true"
            aria-labelledby="modal-record-movement-title"
            onSubmit={handleMovement}
            className="w-full max-w-md space-y-4 rounded-lg border border-[#D4D0C7] bg-white p-6 shadow-xl"
          >
            <div className="flex items-start justify-between border-b border-[#E5E2DC] pb-3">
              <div>
                <p className="font-mono text-[10.5px] uppercase tracking-[0.1em] text-[#0F4C3A]">Stock Ledger</p>
                <h2 id="modal-record-movement-title" className="mt-1 text-[1.15rem] font-semibold tracking-[-0.02em] text-[#111315]">
                  Record Stock Movement
                </h2>
              </div>
              <button type="button" aria-label="Close modal" onClick={() => setActiveModal(null)} className="rounded p-1 text-[#6B7076] hover:bg-[#F3F1EC] hover:text-[#111315]">
                <X className="h-4 w-4" />
              </button>
            </div>
            <div>
              <label className="block text-[12.5px] font-medium text-[#373B40]">Warehouse</label>
              <select required value={moveForm.warehouseId} onChange={(e) => setMoveForm({ ...moveForm, warehouseId: e.target.value })} className={inputCls}>
                <option value="">Select warehouse</option>
                {warehouses.map((w) => <option key={w.id} value={w.id}>{w.code} — {w.name}</option>)}
              </select>
            </div>
            <div>
              <label className="block text-[12.5px] font-medium text-[#373B40]">Product</label>
              <select required value={moveForm.productId} onChange={(e) => setMoveForm({ ...moveForm, productId: e.target.value })} className={inputCls}>
                <option value="">Select product</option>
                {products.map((p) => <option key={p.id} value={p.id}>{p.sku} — {p.name}</option>)}
              </select>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="block text-[12.5px] font-medium text-[#373B40]">Movement type</label>
                <select value={moveForm.movementType} onChange={(e) => setMoveForm({ ...moveForm, movementType: e.target.value })} className={`${inputCls} font-mono`}>
                  <option value="INBOUND">INBOUND</option>
                  <option value="OUTBOUND">OUTBOUND</option>
                  <option value="ADJUSTMENT_IN">ADJUSTMENT_IN</option>
                  <option value="ADJUSTMENT_OUT">ADJUSTMENT_OUT</option>
                </select>
              </div>
              <div>
                <label className="block text-[12.5px] font-medium text-[#373B40]">Quantity</label>
                <input required type="number" step="0.01" min="0.01" value={moveForm.quantity} onChange={(e) => setMoveForm({ ...moveForm, quantity: e.target.value })} className={`${inputCls} font-mono tabular-nums`} />
              </div>
            </div>
            <div className="flex justify-end gap-2.5 border-t border-[#E5E2DC] pt-4">
              <button type="button" onClick={() => setActiveModal(null)} className="rounded-md border border-[#D4D0C7] bg-white px-4 py-2 text-[13px] font-medium text-[#111315] hover:bg-[#FAF9F6]">
                Cancel
              </button>
              <button type="submit" className="rounded-md bg-[#111315] px-4 py-2 text-[13px] font-medium text-white hover:bg-[#26292E]">
                Record movement
              </button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}
