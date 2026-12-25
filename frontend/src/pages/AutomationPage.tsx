import { useCallback, useEffect, useState } from 'react';
import { KeyRound, Plus, Webhook, Workflow } from 'lucide-react';
import { apiRequest } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { Modal } from '../components/Modal';

interface ApiKeyItem { id: string; name: string; keyPrefix: string; scope: string; active: boolean; }
interface WebhookItem { id: string; name: string; targetUrl: string; eventType: string; secretPrefix: string; active: boolean; }
interface RuleItem { id: string; name: string; triggerEvent: string; conditionExpr: string | null; actionType: string; actionTarget: string; active: boolean; }

export function AutomationPage() {
  const { hasPermission } = useAuth();
  const { notify } = useToast();
  const canManage = hasPermission('automation.manage');

  const [tab, setTab] = useState<'rules' | 'webhooks' | 'keys'>('rules');
  const [rules, setRules] = useState<RuleItem[]>([]);
  const [webhooks, setWebhooks] = useState<WebhookItem[]>([]);
  const [keys, setKeys] = useState<ApiKeyItem[]>([]);
  const [revealedSecret, setRevealedSecret] = useState<{ label: string; value: string } | null>(null);

  const [ruleModal, setRuleModal] = useState(false);
  const [ruleForm, setRuleForm] = useState({ name: '', triggerEvent: 'invoice.overdue', conditionExpr: '', actionType: 'SEND_WEBHOOK', actionTarget: '' });
  const [whModal, setWhModal] = useState(false);
  const [whForm, setWhForm] = useState({ name: '', targetUrl: '', eventType: 'invoice.paid' });
  const [keyModal, setKeyModal] = useState(false);
  const [keyForm, setKeyForm] = useState({ name: '', scope: 'READ' });

  const load = useCallback(async () => {
    try {
      const [r, w, k] = await Promise.all([
        apiRequest<RuleItem[]>('/api/v1/automation/rules'),
        apiRequest<WebhookItem[]>('/api/v1/automation/webhooks'),
        apiRequest<ApiKeyItem[]>('/api/v1/automation/api-keys'),
      ]);
      setRules(r); setWebhooks(w); setKeys(k);
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Failed to load automation data', 'error');
    }
  }, [notify]);

  useEffect(() => { load(); }, [load]);

  const createRule = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await apiRequest('/api/v1/automation/rules', { method: 'POST', body: JSON.stringify(ruleForm) });
      notify('Workflow rule created.');
      setRuleModal(false);
      setRuleForm({ name: '', triggerEvent: 'invoice.overdue', conditionExpr: '', actionType: 'SEND_WEBHOOK', actionTarget: '' });
      await load();
    } catch (err) { notify(err instanceof Error ? err.message : 'Failed to create rule', 'error'); }
  };

  const createWebhook = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      const res = await apiRequest<{ webhook: WebhookItem; signingSecret: string }>('/api/v1/automation/webhooks', {
        method: 'POST', body: JSON.stringify(whForm),
      });
      setWhModal(false);
      setWhForm({ name: '', targetUrl: '', eventType: 'invoice.paid' });
      setRevealedSecret({ label: 'Webhook Signing Secret (shown once)', value: res.signingSecret });
      await load();
    } catch (err) { notify(err instanceof Error ? err.message : 'Failed to register webhook', 'error'); }
  };

  const createKey = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      const res = await apiRequest<{ key: ApiKeyItem; secretKey: string }>('/api/v1/automation/api-keys', {
        method: 'POST', body: JSON.stringify(keyForm),
      });
      setKeyModal(false);
      setKeyForm({ name: '', scope: 'READ' });
      setRevealedSecret({ label: 'API Key (shown once)', value: res.secretKey });
      await load();
    } catch (err) { notify(err instanceof Error ? err.message : 'Failed to create API key', 'error'); }
  };

  const revokeKey = async (id: string) => {
    try {
      await apiRequest(`/api/v1/automation/api-keys/${id}/revoke`, { method: 'POST' });
      notify('API key revoked.');
      await load();
    } catch (err) { notify(err instanceof Error ? err.message : 'Failed to revoke key', 'error'); }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <p className="font-mono text-[11px] uppercase tracking-[0.12em] text-[#0F4C3A]">Platform Extensibility</p>
          <h1 className="mt-1 font-display text-2xl font-semibold tracking-[-0.02em] text-[#111315]">Automation &amp; API</h1>
          <p className="mt-1 text-sm text-[#6B7076]">Configure no-code workflow rules, outbound webhooks, and scoped API keys.</p>
        </div>
        {canManage && (
          <button
            type="button"
            onClick={() => (tab === 'rules' ? setRuleModal(true) : tab === 'webhooks' ? setWhModal(true) : setKeyModal(true))}
            className="inline-flex items-center gap-1.5 rounded-lg bg-[#0F4C3A] px-4 py-2 text-xs font-medium text-white hover:bg-[#0B3B2D]"
          >
            <Plus className="h-3.5 w-3.5" />
            {tab === 'rules' ? 'New Rule' : tab === 'webhooks' ? 'Add Webhook' : 'Generate API Key'}
          </button>
        )}
      </div>

      <div className="flex gap-1 border-b border-[#E5E2DC]">
        <button type="button" onClick={() => setTab('rules')} className={`inline-flex items-center gap-2 border-b-2 px-4 py-2.5 text-sm font-medium ${tab === 'rules' ? 'border-[#0F4C3A] text-[#0F4C3A]' : 'border-transparent text-[#6B7076]'}`}>
          <Workflow className="h-4 w-4" /> Workflow Rules ({rules.length})
        </button>
        <button type="button" onClick={() => setTab('webhooks')} className={`inline-flex items-center gap-2 border-b-2 px-4 py-2.5 text-sm font-medium ${tab === 'webhooks' ? 'border-[#0F4C3A] text-[#0F4C3A]' : 'border-transparent text-[#6B7076]'}`}>
          <Webhook className="h-4 w-4" /> Webhooks ({webhooks.length})
        </button>
        <button type="button" onClick={() => setTab('keys')} className={`inline-flex items-center gap-2 border-b-2 px-4 py-2.5 text-sm font-medium ${tab === 'keys' ? 'border-[#0F4C3A] text-[#0F4C3A]' : 'border-transparent text-[#6B7076]'}`}>
          <KeyRound className="h-4 w-4" /> API Keys ({keys.length})
        </button>
      </div>

      <div className="overflow-hidden rounded-xl border border-[#E5E2DC] bg-white">
        {tab === 'rules' ? (
          <table className="w-full text-left text-sm">
            <thead className="border-b border-[#E5E2DC] bg-[#FAF9F6] font-mono text-[11px] uppercase tracking-[0.08em] text-[#6B7076]">
              <tr><th className="px-4 py-3">Rule</th><th className="px-4 py-3">Trigger</th><th className="px-4 py-3">Action</th><th className="px-4 py-3">Status</th></tr>
            </thead>
            <tbody className="divide-y divide-[#EFECE6]">
              {rules.length === 0 ? <tr><td colSpan={4} className="px-4 py-10 text-center text-[#6B7076]">No workflow rules configured.</td></tr> : rules.map((r) => (
                <tr key={r.id}>
                  <td className="px-4 py-3 font-medium text-[#111315]">{r.name}</td>
                  <td className="px-4 py-3 font-mono text-xs text-[#4B5056]">{r.triggerEvent}</td>
                  <td className="px-4 py-3 text-xs text-[#4B5056]">{r.actionType} → {r.actionTarget}</td>
                  <td className="px-4 py-3"><span className={`rounded px-2 py-0.5 font-mono text-[11px] ${r.active ? 'bg-[#E6F2EE] text-[#0F4C3A]' : 'bg-[#F3F1EC] text-[#6B7076]'}`}>{r.active ? 'ACTIVE' : 'PAUSED'}</span></td>
                </tr>
              ))}
            </tbody>
          </table>
        ) : tab === 'webhooks' ? (
          <table className="w-full text-left text-sm">
            <thead className="border-b border-[#E5E2DC] bg-[#FAF9F6] font-mono text-[11px] uppercase tracking-[0.08em] text-[#6B7076]">
              <tr><th className="px-4 py-3">Name</th><th className="px-4 py-3">Event</th><th className="px-4 py-3">Endpoint</th><th className="px-4 py-3">Secret</th></tr>
            </thead>
            <tbody className="divide-y divide-[#EFECE6]">
              {webhooks.length === 0 ? <tr><td colSpan={4} className="px-4 py-10 text-center text-[#6B7076]">No outbound webhooks registered.</td></tr> : webhooks.map((w) => (
                <tr key={w.id}>
                  <td className="px-4 py-3 font-medium text-[#111315]">{w.name}</td>
                  <td className="px-4 py-3 font-mono text-xs text-[#0F4C3A]">{w.eventType}</td>
                  <td className="px-4 py-3 font-mono text-xs text-[#6B7076]">{w.targetUrl}</td>
                  <td className="px-4 py-3 font-mono text-xs text-[#6B7076]">{w.secretPrefix}</td>
                </tr>
              ))}
            </tbody>
          </table>
        ) : (
          <table className="w-full text-left text-sm">
            <thead className="border-b border-[#E5E2DC] bg-[#FAF9F6] font-mono text-[11px] uppercase tracking-[0.08em] text-[#6B7076]">
              <tr><th className="px-4 py-3">Name</th><th className="px-4 py-3">Prefix</th><th className="px-4 py-3">Scope</th><th className="px-4 py-3">Status</th><th className="px-4 py-3 text-right">Action</th></tr>
            </thead>
            <tbody className="divide-y divide-[#EFECE6]">
              {keys.length === 0 ? <tr><td colSpan={5} className="px-4 py-10 text-center text-[#6B7076]">No API keys generated.</td></tr> : keys.map((k) => (
                <tr key={k.id}>
                  <td className="px-4 py-3 font-medium text-[#111315]">{k.name}</td>
                  <td className="px-4 py-3 font-mono text-xs text-[#6B7076]">{k.keyPrefix}</td>
                  <td className="px-4 py-3 font-mono text-xs text-[#4B5056]">{k.scope}</td>
                  <td className="px-4 py-3"><span className={`rounded px-2 py-0.5 font-mono text-[11px] ${k.active ? 'bg-[#E6F2EE] text-[#0F4C3A]' : 'bg-[#FCECEB] text-[#9F2B23]'}`}>{k.active ? 'ACTIVE' : 'REVOKED'}</span></td>
                  <td className="px-4 py-3 text-right">
                    {canManage && k.active && (
                      <button type="button" onClick={() => revokeKey(k.id)} className="text-xs font-medium text-[#9F2B23] hover:underline">Revoke</button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>

      {/* One-time secret reveal modal */}
      <Modal open={!!revealedSecret} onClose={() => setRevealedSecret(null)} title={revealedSecret?.label ?? 'Secret'}>
        <div className="space-y-3">
          <p className="text-xs text-[#6B7076]">Copy and store this value safely. It is hashed in the database and will not be shown again.</p>
          <div className="break-all rounded-lg border border-[#D4D0C7] bg-[#FAF9F6] p-3 font-mono text-xs text-[#111315]">{revealedSecret?.value}</div>
          <div className="flex justify-end">
            <button type="button" onClick={() => setRevealedSecret(null)} className="rounded-lg bg-[#0F4C3A] px-4 py-2 text-xs font-medium text-white">Done</button>
          </div>
        </div>
      </Modal>

      <Modal open={ruleModal} onClose={() => setRuleModal(false)} title="Create Workflow Rule">
        <form onSubmit={createRule} className="space-y-3">
          <input required placeholder="Rule name" value={ruleForm.name} onChange={(e) => setRuleForm({ ...ruleForm, name: e.target.value })} className="w-full rounded-lg border border-[#D4D0C7] px-3 py-2 text-sm" />
          <input required placeholder="Trigger event (e.g. invoice.overdue)" value={ruleForm.triggerEvent} onChange={(e) => setRuleForm({ ...ruleForm, triggerEvent: e.target.value })} className="w-full rounded-lg border border-[#D4D0C7] px-3 py-2 font-mono text-sm" />
          <input placeholder="Condition (optional)" value={ruleForm.conditionExpr} onChange={(e) => setRuleForm({ ...ruleForm, conditionExpr: e.target.value })} className="w-full rounded-lg border border-[#D4D0C7] px-3 py-2 text-sm" />
          <input required placeholder="Action target (email or webhook URL)" value={ruleForm.actionTarget} onChange={(e) => setRuleForm({ ...ruleForm, actionTarget: e.target.value })} className="w-full rounded-lg border border-[#D4D0C7] px-3 py-2 text-sm" />
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setRuleModal(false)} className="rounded-lg border border-[#D4D0C7] px-4 py-2 text-xs font-medium">Cancel</button>
            <button type="submit" className="rounded-lg bg-[#0F4C3A] px-4 py-2 text-xs font-medium text-white">Create Rule</button>
          </div>
        </form>
      </Modal>

      <Modal open={whModal} onClose={() => setWhModal(false)} title="Register Outbound Webhook">
        <form onSubmit={createWebhook} className="space-y-3">
          <input required placeholder="Webhook name" value={whForm.name} onChange={(e) => setWhForm({ ...whForm, name: e.target.value })} className="w-full rounded-lg border border-[#D4D0C7] px-3 py-2 text-sm" />
          <input required placeholder="https://example.com/webhook" value={whForm.targetUrl} onChange={(e) => setWhForm({ ...whForm, targetUrl: e.target.value })} className="w-full rounded-lg border border-[#D4D0C7] px-3 py-2 font-mono text-sm" />
          <input required placeholder="Event type (e.g. invoice.paid)" value={whForm.eventType} onChange={(e) => setWhForm({ ...whForm, eventType: e.target.value })} className="w-full rounded-lg border border-[#D4D0C7] px-3 py-2 font-mono text-sm" />
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setWhModal(false)} className="rounded-lg border border-[#D4D0C7] px-4 py-2 text-xs font-medium">Cancel</button>
            <button type="submit" className="rounded-lg bg-[#0F4C3A] px-4 py-2 text-xs font-medium text-white">Register</button>
          </div>
        </form>
      </Modal>

      <Modal open={keyModal} onClose={() => setKeyModal(false)} title="Generate Scoped API Key">
        <form onSubmit={createKey} className="space-y-3">
          <input required placeholder="Key name (e.g. PowerBI Sync)" value={keyForm.name} onChange={(e) => setKeyForm({ ...keyForm, name: e.target.value })} className="w-full rounded-lg border border-[#D4D0C7] px-3 py-2 text-sm" />
          <select value={keyForm.scope} onChange={(e) => setKeyForm({ ...keyForm, scope: e.target.value })} className="w-full rounded-lg border border-[#D4D0C7] px-3 py-2 text-sm">
            <option value="READ">READ</option>
            <option value="READ_WRITE">READ_WRITE</option>
            <option value="ADMIN">ADMIN</option>
          </select>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setKeyModal(false)} className="rounded-lg border border-[#D4D0C7] px-4 py-2 text-xs font-medium">Cancel</button>
            <button type="submit" className="rounded-lg bg-[#0F4C3A] px-4 py-2 text-xs font-medium text-white">Generate</button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
