import { useEffect, useState, type FormEvent } from 'react';
import { apiRequest } from '../api/client';
import { useAuth } from '../context/AuthContext';
import type { Warehouse } from '../types';

const inputCls =
  'rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 text-[13px] text-[#111315] placeholder:text-[#8E9399] focus:border-[#0F4C3A] focus:bg-white focus:outline-none focus:ring-2 focus:ring-[#0F4C3A]/15';

export function WarehousesPage() {
  const { hasPermission } = useAuth();
  const [warehouses, setWarehouses] = useState<Warehouse[]>([]);
  const [form, setForm] = useState({ code: '', name: '', location: '' });
  const [error, setError] = useState('');

  const load = async () => {
    try {
      setWarehouses(await apiRequest<Warehouse[]>('/api/v1/warehouses'));
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load warehouses');
    }
  };

  useEffect(() => { load(); }, []);

  const handleCreate = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      await apiRequest('/api/v1/warehouses', { method: 'POST', body: JSON.stringify(form) });
      setForm({ code: '', name: '', location: '' });
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create warehouse');
    }
  };

  return (
    <div className="space-y-6">
      <div className="border-b border-[#E5E2DC] pb-5">
        <p className="font-mono text-[10.5px] uppercase tracking-[0.14em] text-[#0F4C3A]">
          Distribution Hubs
        </p>
        <h1 className="mt-1.5 text-[1.75rem] font-semibold tracking-[-0.03em] text-[#111315]">
          Warehouses
        </h1>
      </div>

      {error && (
        <div className="rounded-md border border-[#E6C5C5] bg-[#F9ECEC] px-4 py-2.5 text-[13px] text-[#8C2323]">
          {error}
        </div>
      )}

      {hasPermission('warehouses.create') && (
        <form onSubmit={handleCreate} className="grid grid-cols-1 gap-3 rounded-lg border border-[#E5E2DC] bg-white p-5 sm:grid-cols-4">
          <input required placeholder="Code (e.g. WH-MUM)" value={form.code} onChange={(e) => setForm({ ...form, code: e.target.value })} className={`${inputCls} font-mono`} />
          <input required placeholder="Name" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} className={inputCls} />
          <input placeholder="Location" value={form.location} onChange={(e) => setForm({ ...form, location: e.target.value })} className={inputCls} />
          <button type="submit" className="rounded-md bg-[#0F4C3A] px-4 py-2 text-[13px] font-medium text-white transition-colors hover:bg-[#0B3A2C]">
            Add warehouse
          </button>
        </form>
      )}

      <div className="grid grid-cols-1 gap-4 md:grid-cols-3">
        {warehouses.map((w) => (
          <div key={w.id} className="rounded-lg border border-[#E5E2DC] bg-white p-5 transition-colors hover:border-[#CFCAC0]">
            <div className="flex items-center justify-between">
              <span className="rounded border border-[#E5E2DC] bg-[#F8F7F4] px-2 py-0.5 font-mono text-[11px] font-medium text-[#0F4C3A]">
                {w.code}
              </span>
              <span
                className={`rounded border px-2 py-0.5 font-mono text-[10.5px] font-medium ${
                  w.status === 'ACTIVE'
                    ? 'border-[#C5DDD4] bg-[#ECF3F0] text-[#0F4C3A]'
                    : 'border-[#E5E2DC] bg-[#F3F1EC] text-[#6B7076]'
                }`}
              >
                {w.status}
              </span>
            </div>
            <h2 className="mt-3 text-[16px] font-semibold tracking-[-0.015em] text-[#111315]">
              {w.name}
            </h2>
            <p className="mt-1 text-[13px] text-[#6B7076]">{w.location || 'No location set'}</p>
          </div>
        ))}
      </div>
    </div>
  );
}
