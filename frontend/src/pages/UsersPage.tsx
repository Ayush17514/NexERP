import { useEffect, useState, type FormEvent } from 'react';
import { apiRequest } from '../api/client';
import { useAuth } from '../context/AuthContext';
import type { RoleRecord, UserRecord } from '../types';

const inputCls =
  'rounded-md border border-[#D4D0C7] bg-[#FAF9F6] px-3 py-2 text-[13px] text-[#111315] placeholder:text-[#8E9399] focus:border-[#0F4C3A] focus:bg-white focus:outline-none focus:ring-2 focus:ring-[#0F4C3A]/15';

export function UsersPage() {
  const { hasPermission } = useAuth();
  const [users, setUsers] = useState<UserRecord[]>([]);
  const [roles, setRoles] = useState<RoleRecord[]>([]);
  const [form, setForm] = useState({ firstName: '', lastName: '', email: '', password: '', roleId: '' });
  const [error, setError] = useState('');

  const load = async () => {
    try {
      const [u, r] = await Promise.all([
        apiRequest<UserRecord[]>('/api/v1/users'),
        hasPermission('roles.view') ? apiRequest<RoleRecord[]>('/api/v1/roles') : Promise.resolve([]),
      ]);
      setUsers(u);
      setRoles(r);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load users');
    }
  };

  useEffect(() => { load(); }, []);

  const handleCreate = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      await apiRequest('/api/v1/users', {
        method: 'POST',
        body: JSON.stringify({
          firstName: form.firstName,
          lastName: form.lastName || null,
          email: form.email,
          password: form.password,
          roleIds: form.roleId ? [form.roleId] : [],
        }),
      });
      setForm({ firstName: '', lastName: '', email: '', password: '', roleId: '' });
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create user');
    }
  };

  const handleDeactivate = async (id: string) => {
    setError('');
    try {
      await apiRequest(`/api/v1/users/${id}`, { method: 'DELETE' });
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to deactivate user');
    }
  };

  return (
    <div className="space-y-6">
      <div className="border-b border-[#E5E2DC] pb-5">
        <p className="font-mono text-[10.5px] uppercase tracking-[0.14em] text-[#0F4C3A]">
          Team Directory
        </p>
        <h1 className="mt-1.5 text-[1.75rem] font-semibold tracking-[-0.03em] text-[#111315]">
          User Management
        </h1>
      </div>

      {error && (
        <div className="rounded-md border border-[#E6C5C5] bg-[#F9ECEC] px-4 py-2.5 text-[13px] text-[#8C2323]">
          {error}
        </div>
      )}

      {hasPermission('users.create') && (
        <form onSubmit={handleCreate} className="grid grid-cols-1 gap-3 rounded-lg border border-[#E5E2DC] bg-white p-5 sm:grid-cols-6">
          <input required placeholder="First name" value={form.firstName} onChange={(e) => setForm({ ...form, firstName: e.target.value })} className={inputCls} />
          <input placeholder="Last name" value={form.lastName} onChange={(e) => setForm({ ...form, lastName: e.target.value })} className={inputCls} />
          <input required type="email" placeholder="Email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} className={inputCls} />
          <input required type="password" minLength={8} placeholder="Password" value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} className={inputCls} />
          <select value={form.roleId} onChange={(e) => setForm({ ...form, roleId: e.target.value })} className={inputCls}>
            <option value="">No initial role</option>
            {roles.map((r) => <option key={r.id} value={r.id}>{r.name}</option>)}
          </select>
          <button type="submit" className="rounded-md bg-[#0F4C3A] px-4 py-2 text-[13px] font-medium text-white transition-colors hover:bg-[#0B3A2C]">
            Add user
          </button>
        </form>
      )}

      <div className="overflow-x-auto rounded-lg border border-[#E5E2DC] bg-white">
        <table className="w-full min-w-[600px] border-collapse text-left text-[13px]">
          <thead className="border-b border-[#E5E2DC] bg-[#F3F1EC]/70 font-mono text-[10.5px] uppercase tracking-[0.08em] text-[#6B7076]">
            <tr>
              <th className="px-4 py-3 font-medium">Name</th>
              <th className="px-4 py-3 font-medium">Email</th>
              <th className="px-4 py-3 font-medium">Roles</th>
              <th className="px-4 py-3 font-medium">Status</th>
              <th className="px-4 py-3 text-right font-medium">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-[#ECEAE4]">
            {users.map((u) => (
              <tr key={u.id} className="transition-colors hover:bg-[#FAF9F6]">
                <td className="px-4 py-3 font-medium text-[#111315]">{u.firstName} {u.lastName || ''}</td>
                <td className="px-4 py-3 font-mono text-[12px] text-[#4B5056]">{u.email}</td>
                <td className="px-4 py-3 font-mono text-[11px] text-[#4B5056]">{u.roles.join(', ') || '—'}</td>
                <td className="px-4 py-3">
                  <span
                    className={`rounded border px-2 py-0.5 font-mono text-[10.5px] font-medium ${
                      u.status === 'ACTIVE'
                        ? 'border-[#C5DDD4] bg-[#ECF3F0] text-[#0F4C3A]'
                        : 'border-[#E5E2DC] bg-[#F3F1EC] text-[#6B7076]'
                    }`}
                  >
                    {u.status}
                  </span>
                </td>
                <td className="px-4 py-3 text-right">
                  {u.status === 'ACTIVE' && hasPermission('users.delete') && (
                    <button onClick={() => handleDeactivate(u.id)} className="text-[12px] font-medium text-[#8C2323] hover:underline">
                      Deactivate
                    </button>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
