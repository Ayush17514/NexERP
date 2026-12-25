import { useCallback, useEffect, useState } from 'react';
import { Plus } from 'lucide-react';
import { apiRequest } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { Modal } from '../components/Modal';
import { formatMoney } from '../utils/currency';

type Stage = 'NEW' | 'CONTACTED' | 'QUALIFIED' | 'PROPOSAL' | 'WON' | 'LOST';

interface Lead {
  id: string;
  leadNumber: string;
  title: string;
  contactName: string;
  companyName: string | null;
  email: string | null;
  stage: Stage;
  estimatedValue: number;
  source: string | null;
}

interface PipelineSummary {
  totalLeads: number;
  wonCount: number;
  openPipelineValue: number;
  wonValue: number;
  leads: Lead[];
}

const STAGES: Stage[] = ['NEW', 'CONTACTED', 'QUALIFIED', 'PROPOSAL', 'WON', 'LOST'];
const STAGE_BADGE: Record<Stage, string> = {
  NEW: 'bg-[#ECEEF8] text-[#2F3E7A]',
  CONTACTED: 'bg-[#FEF3E6] text-[#9A4A06]',
  QUALIFIED: 'bg-[#E6F2EE] text-[#0F4C3A]',
  PROPOSAL: 'bg-[#E0F2FE] text-[#075985]',
  WON: 'bg-[#E3F5EB] text-[#11643A]',
  LOST: 'bg-[#FCECEB] text-[#9F2B23]',
};

export function CrmPage() {
  const { user, hasPermission } = useAuth();
  const { notify } = useToast();
  const currency = user?.currency || 'USD';
  const canManage = hasPermission('crm.manage');

  const [pipeline, setPipeline] = useState<PipelineSummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [modalOpen, setModalOpen] = useState(false);
  const [form, setForm] = useState({ title: '', contactName: '', companyName: '', email: '', estimatedValue: '', source: '' });
  const [saving, setSaving] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      setPipeline(await apiRequest<PipelineSummary>('/api/v1/crm/pipeline'));
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Failed to load CRM pipeline', 'error');
    } finally {
      setLoading(false);
    }
  }, [notify]);

  useEffect(() => { load(); }, [load]);

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    try {
      await apiRequest('/api/v1/crm/leads', {
        method: 'POST',
        body: JSON.stringify({
          title: form.title.trim(),
          contactName: form.contactName.trim(),
          companyName: form.companyName.trim() || null,
          email: form.email.trim() || null,
          estimatedValue: Number(form.estimatedValue) || 0,
          source: form.source.trim() || null,
        }),
      });
      notify('Lead created.');
      setModalOpen(false);
      setForm({ title: '', contactName: '', companyName: '', email: '', estimatedValue: '', source: '' });
      await load();
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Failed to create lead', 'error');
    } finally {
      setSaving(false);
    }
  };

  const changeStage = async (leadId: string, stage: Stage) => {
    try {
      await apiRequest(`/api/v1/crm/leads/${leadId}/stage`, {
        method: 'PATCH',
        body: JSON.stringify({ stage }),
      });
      notify(`Stage updated to ${stage}`);
      await load();
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Unable to update stage', 'error');
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <p className="font-mono text-[11px] uppercase tracking-[0.12em] text-[#0F4C3A]">Growth &amp; Revenue</p>
          <h1 className="mt-1 font-display text-2xl font-semibold tracking-[-0.02em] text-[#111315]">CRM &amp; Pipeline</h1>
          <p className="mt-1 text-sm text-[#6B7076]">Track leads, qualify opportunities, and manage deal stages.</p>
        </div>
        {canManage && (
          <button
            type="button"
            onClick={() => setModalOpen(true)}
            className="inline-flex items-center gap-1.5 rounded-lg bg-[#0F4C3A] px-4 py-2 text-xs font-medium text-white hover:bg-[#0B3B2D]"
          >
            <Plus className="h-3.5 w-3.5" /> New Lead
          </button>
        )}
      </div>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <div className="rounded-xl border border-[#E5E2DC] bg-white p-5">
          <p className="font-mono text-[10.5px] uppercase tracking-[0.1em] text-[#6B7076]">Open Pipeline</p>
          <p className="mt-2 font-mono text-2xl font-semibold text-[#111315]">
            {formatMoney(pipeline?.openPipelineValue ?? 0, currency)}
          </p>
        </div>
        <div className="rounded-xl border border-[#E5E2DC] bg-white p-5">
          <p className="font-mono text-[10.5px] uppercase tracking-[0.1em] text-[#6B7076]">Won Revenue</p>
          <p className="mt-2 font-mono text-2xl font-semibold text-[#0F4C3A]">
            {formatMoney(pipeline?.wonValue ?? 0, currency)}
          </p>
        </div>
        <div className="rounded-xl border border-[#E5E2DC] bg-white p-5">
          <p className="font-mono text-[10.5px] uppercase tracking-[0.1em] text-[#6B7076]">Total Leads / Won</p>
          <p className="mt-2 font-mono text-2xl font-semibold text-[#111315]">
            {pipeline?.totalLeads ?? 0} <span className="text-base font-normal text-[#6B7076]">/ {pipeline?.wonCount ?? 0}</span>
          </p>
        </div>
      </div>

      <div className="overflow-hidden rounded-xl border border-[#E5E2DC] bg-white">
        <table className="w-full text-left text-sm">
          <thead className="border-b border-[#E5E2DC] bg-[#FAF9F6] font-mono text-[11px] uppercase tracking-[0.08em] text-[#6B7076]">
            <tr>
              <th className="px-4 py-3">Lead</th>
              <th className="px-4 py-3">Title</th>
              <th className="px-4 py-3">Contact</th>
              <th className="px-4 py-3 text-right">Value</th>
              <th className="px-4 py-3">Stage</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-[#EFECE6]">
            {loading ? (
              <tr><td colSpan={5} className="px-4 py-10 text-center text-[#6B7076]">Loading pipeline...</td></tr>
            ) : !pipeline || pipeline.leads.length === 0 ? (
              <tr><td colSpan={5} className="px-4 py-10 text-center text-[#6B7076]">No CRM leads yet.</td></tr>
            ) : (
              pipeline.leads.map((l) => (
                <tr key={l.id} className="hover:bg-[#FAF9F6]">
                  <td className="px-4 py-3 font-mono text-xs text-[#6B7076]">{l.leadNumber}</td>
                  <td className="px-4 py-3 font-medium text-[#111315]">{l.title}</td>
                  <td className="px-4 py-3 text-[#4B5056]">
                    {l.contactName}{l.companyName ? ` · ${l.companyName}` : ''}
                  </td>
                  <td className="px-4 py-3 text-right font-mono font-medium text-[#111315]">
                    {formatMoney(l.estimatedValue, currency)}
                  </td>
                  <td className="px-4 py-3">
                    {canManage ? (
                      <select
                        value={l.stage}
                        onChange={(e) => changeStage(l.id, e.target.value as Stage)}
                        className={`rounded px-2 py-1 font-mono text-[11px] font-medium focus:outline-none ${STAGE_BADGE[l.stage]}`}
                      >
                        {STAGES.map((s) => <option key={s} value={s}>{s}</option>)}
                      </select>
                    ) : (
                      <span className={`rounded px-2 py-0.5 font-mono text-[11px] font-medium ${STAGE_BADGE[l.stage]}`}>{l.stage}</span>
                    )}
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>

      <Modal open={modalOpen} onClose={() => setModalOpen(false)} title="New CRM Lead">
        <form onSubmit={handleCreate} className="space-y-3">
          <input required placeholder="Opportunity title" value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} className="w-full rounded-lg border border-[#D4D0C7] px-3 py-2 text-sm" />
          <div className="grid grid-cols-2 gap-3">
            <input required placeholder="Contact name" value={form.contactName} onChange={(e) => setForm({ ...form, contactName: e.target.value })} className="rounded-lg border border-[#D4D0C7] px-3 py-2 text-sm" />
            <input placeholder="Company" value={form.companyName} onChange={(e) => setForm({ ...form, companyName: e.target.value })} className="rounded-lg border border-[#D4D0C7] px-3 py-2 text-sm" />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <input type="email" placeholder="Email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} className="rounded-lg border border-[#D4D0C7] px-3 py-2 text-sm" />
            <input type="number" min="0" step="0.01" placeholder="Estimated value" value={form.estimatedValue} onChange={(e) => setForm({ ...form, estimatedValue: e.target.value })} className="rounded-lg border border-[#D4D0C7] px-3 py-2 font-mono text-sm" />
          </div>
          <input placeholder="Source (e.g. Inbound, Referral)" value={form.source} onChange={(e) => setForm({ ...form, source: e.target.value })} className="w-full rounded-lg border border-[#D4D0C7] px-3 py-2 text-sm" />
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setModalOpen(false)} className="rounded-lg border border-[#D4D0C7] px-4 py-2 text-xs font-medium">Cancel</button>
            <button type="submit" disabled={saving} className="rounded-lg bg-[#0F4C3A] px-4 py-2 text-xs font-medium text-white disabled:opacity-50">{saving ? 'Saving...' : 'Create Lead'}</button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
