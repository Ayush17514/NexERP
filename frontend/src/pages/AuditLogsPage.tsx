import { useEffect, useState } from 'react';
import { apiRequest } from '../api/client';

interface AuditLogEntry {
  id: string;
  action: string;
  resourceType: string;
  resourceId?: string | null;
  details?: string | null;
  ipAddress?: string | null;
  createdAt: string;
}

interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
}

export function AuditLogsPage() {
  const [logs, setLogs] = useState<AuditLogEntry[]>([]);
  const [actionFilter, setActionFilter] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [error, setError] = useState('');

  const load = async () => {
    try {
      const qs = new URLSearchParams({ page: String(page), size: '25' });
      if (actionFilter.trim()) qs.set('action', actionFilter.trim());
      const res = await apiRequest<PageResponse<AuditLogEntry>>(`/api/v1/audit-logs?${qs.toString()}`);
      setLogs(res.content);
      setTotalPages(Math.max(res.totalPages, 1));
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load audit logs');
    }
  };

  useEffect(() => { load(); }, [page]);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-4 border-b border-[#E5E2DC] pb-5">
        <div>
          <p className="font-mono text-[10.5px] uppercase tracking-[0.14em] text-[#0F4C3A]">
            Compliance Stream
          </p>
          <h1 className="mt-1.5 text-[1.75rem] font-semibold tracking-[-0.03em] text-[#111315]">
            Audit Logs
          </h1>
        </div>
        <form
          onSubmit={(e) => { e.preventDefault(); setPage(0); load(); }}
          className="flex gap-2"
        >
          <input
            placeholder="Filter by action (e.g. USER_CREATED)"
            value={actionFilter}
            onChange={(e) => setActionFilter(e.target.value)}
            className="w-64 rounded-md border border-[#D4D0C7] bg-white px-3 py-2 font-mono text-[12px] text-[#111315] placeholder:text-[#8E9399] focus:border-[#0F4C3A] focus:outline-none focus:ring-2 focus:ring-[#0F4C3A]/15"
          />
          <button type="submit" className="rounded-md bg-[#111315] px-4 py-2 text-[13px] font-medium text-white transition-colors hover:bg-[#26292E]">
            Filter
          </button>
        </form>
      </div>

      {error && (
        <div className="rounded-md border border-[#E6C5C5] bg-[#F9ECEC] px-4 py-2.5 text-[13px] text-[#8C2323]">
          {error}
        </div>
      )}

      <div className="overflow-x-auto rounded-lg border border-[#E5E2DC] bg-white">
        <table className="w-full min-w-[680px] border-collapse text-left text-[13px]">
          <thead className="border-b border-[#E5E2DC] bg-[#F3F1EC]/70 font-mono text-[10.5px] uppercase tracking-[0.08em] text-[#6B7076]">
            <tr>
              <th className="px-4 py-3 font-medium">Time</th>
              <th className="px-4 py-3 font-medium">Action</th>
              <th className="px-4 py-3 font-medium">Resource</th>
              <th className="px-4 py-3 font-medium">Details</th>
              <th className="px-4 py-3 font-medium">IP</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-[#ECEAE4]">
            {logs.map((l) => (
              <tr key={l.id} className="transition-colors hover:bg-[#FAF9F6]">
                <td className="px-4 py-3 whitespace-nowrap font-mono text-[11px] text-[#6B7076] tabular-nums">
                  {new Date(l.createdAt).toLocaleString()}
                </td>
                <td className="px-4 py-3 font-mono text-[11.5px] font-medium text-[#0F4C3A]">{l.action}</td>
                <td className="px-4 py-3 font-mono text-[11px] text-[#4B5056]">{l.resourceType}</td>
                <td className="px-4 py-3 text-[#2F3338]">{l.details || '—'}</td>
                <td className="px-4 py-3 font-mono text-[11px] text-[#6B7076] tabular-nums">{l.ipAddress || '—'}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="flex items-center justify-end gap-2.5 text-[13px]">
        <button
          disabled={page === 0}
          onClick={() => setPage((p) => p - 1)}
          className="rounded-md border border-[#D4D0C7] bg-white px-3.5 py-1.5 font-medium text-[#111315] transition-colors hover:bg-[#FAF9F6] disabled:opacity-40"
        >
          Previous
        </button>
        <span className="font-mono text-[12px] text-[#6B7076] tabular-nums">
          Page {page + 1} of {totalPages}
        </span>
        <button
          disabled={page + 1 >= totalPages}
          onClick={() => setPage((p) => p + 1)}
          className="rounded-md border border-[#D4D0C7] bg-white px-3.5 py-1.5 font-medium text-[#111315] transition-colors hover:bg-[#FAF9F6] disabled:opacity-40"
        >
          Next
        </button>
      </div>
    </div>
  );
}
