import { useEffect, useState, type FormEvent } from 'react';
import { apiRequest } from '../api/client';
import { useAuth } from '../context/AuthContext';
import type { PermissionRecord, RoleRecord } from '../types';

const inputCls =
  'rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 text-[13px] text-[#111315] placeholder:text-[#8E9399] focus:border-[#0F4C3A] focus:bg-white focus:outline-none focus:ring-2 focus:ring-[#0F4C3A]/15';

export function RolesPage() {
  const { hasPermission } = useAuth();
  const [roles, setRoles] = useState<RoleRecord[]>([]);
  const [permissions, setPermissions] = useState<PermissionRecord[]>([]);
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [selectedPerms, setSelectedPerms] = useState<string[]>([]);
  const [error, setError] = useState('');

  const load = async () => {
    try {
      const [r, p] = await Promise.all([
        apiRequest<RoleRecord[]>('/api/v1/roles'),
        apiRequest<PermissionRecord[]>('/api/v1/permissions'),
      ]);
      setRoles(r);
      setPermissions(p);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load roles');
    }
  };

  useEffect(() => { load(); }, []);

  const togglePerm = (code: string) => {
    setSelectedPerms((prev) =>
      prev.includes(code) ? prev.filter((c) => c !== code) : [...prev, code]
    );
  };

  const handleCreate = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      await apiRequest('/api/v1/roles', {
        method: 'POST',
        body: JSON.stringify({ name, description, permissionCodes: selectedPerms }),
      });
      setName('');
      setDescription('');
      setSelectedPerms([]);
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create role');
    }
  };

  return (
    <div className="space-y-6">
      <div className="border-b border-[#E5E2DC] pb-5">
        <p className="font-mono text-[10.5px] uppercase tracking-[0.14em] text-[#0F4C3A]">
          Access Control
        </p>
        <h1 className="mt-1.5 text-[1.75rem] font-semibold tracking-[-0.03em] text-[#111315]">
          Roles &amp; RBAC
        </h1>
      </div>

      {error && (
        <div className="rounded-md border border-[#E6C5C5] bg-[#F9ECEC] px-4 py-2.5 text-[13px] text-[#8C2323]">
          {error}
        </div>
      )}

      {hasPermission('roles.create') && (
        <form onSubmit={handleCreate} className="space-y-4 rounded-lg border border-[#E5E2DC] bg-white p-5">
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
            <input required placeholder="Custom role name" value={name} onChange={(e) => setName(e.target.value)} className={inputCls} />
            <input placeholder="Description" value={description} onChange={(e) => setDescription(e.target.value)} className={inputCls} />
            <button type="submit" className="rounded-md bg-[#0F4C3A] px-4 py-2 text-[13px] font-medium text-white transition-colors hover:bg-[#0B3A2C]">
              Create role
            </button>
          </div>
          <div className="flex flex-wrap gap-2">
            {permissions.map((p) => (
              <label
                key={p.code}
                className={`flex cursor-pointer items-center gap-1.5 rounded border px-2.5 py-1 font-mono text-[11px] transition-colors ${
                  selectedPerms.includes(p.code)
                    ? 'border-[#C5DDD4] bg-[#ECF3F0] text-[#0F4C3A]'
                    : 'border-[#E5E2DC] bg-[#FAF9F6] text-[#4B5056] hover:border-[#CFCAC0]'
                }`}
              >
                <input
                  type="checkbox"
                  checked={selectedPerms.includes(p.code)}
                  onChange={() => togglePerm(p.code)}
                  className="accent-[#0F4C3A]"
                />
                {p.code}
              </label>
            ))}
          </div>
        </form>
      )}

      <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
        {roles.map((r) => (
          <div key={r.id} className="rounded-lg border border-[#E5E2DC] bg-white p-5">
            <div className="flex items-center justify-between">
              <h2 className="text-[16px] font-semibold tracking-[-0.015em] text-[#111315]">{r.name}</h2>
              <span className="rounded border border-[#E5E2DC] bg-[#F3F1EC] px-2 py-0.5 font-mono text-[10.5px] font-medium text-[#4B5056]">
                {r.system ? 'System' : 'Custom'}
              </span>
            </div>
            {r.description && <p className="mt-1 text-[13px] text-[#6B7076]">{r.description}</p>}
            <div className="mt-3.5 flex flex-wrap gap-1.5">
              {r.permissions.map((code) => (
                <span key={code} className="rounded border border-[#C5DDD4] bg-[#ECF3F0] px-2 py-0.5 font-mono text-[10.5px] text-[#0F4C3A]">
                  {code}
                </span>
              ))}
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}
