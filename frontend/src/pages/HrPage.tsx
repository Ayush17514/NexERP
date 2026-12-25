import { useCallback, useEffect, useState } from 'react';
import { CalendarDays, Check, Plus, Users, X } from 'lucide-react';
import { apiRequest } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { Modal } from '../components/Modal';

interface Employee {
  id: string;
  employeeCode: string;
  fullName: string;
  email: string | null;
  department: string;
  designation: string;
  hireDate: string;
  status: string;
}

interface LeaveRequest {
  id: string;
  employeeCode: string;
  employeeName: string;
  department: string;
  leaveType: 'ANNUAL' | 'SICK' | 'CASUAL' | 'UNPAID';
  startDate: string;
  endDate: string;
  reason: string;
  status: 'PENDING' | 'APPROVED' | 'REJECTED';
}

export function HrPage() {
  const { hasPermission } = useAuth();
  const { notify } = useToast();
  const canManage = hasPermission('hr.manage');

  const [tab, setTab] = useState<'employees' | 'leaves'>('employees');
  const [employees, setEmployees] = useState<Employee[]>([]);
  const [leaves, setLeaves] = useState<LeaveRequest[]>([]);
  const [loading, setLoading] = useState(true);

  const [empModal, setEmpModal] = useState(false);
  const [empForm, setEmpForm] = useState({ employeeCode: '', fullName: '', email: '', department: '', designation: '' });

  const [leaveModal, setLeaveModal] = useState(false);
  const [leaveForm, setLeaveForm] = useState({ employeeId: '', leaveType: 'ANNUAL', startDate: '', endDate: '', reason: '' });

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const [e, l] = await Promise.all([
        apiRequest<Employee[]>('/api/v1/hr/employees'),
        apiRequest<LeaveRequest[]>('/api/v1/hr/leaves'),
      ]);
      setEmployees(e);
      setLeaves(l);
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Failed to load HR records', 'error');
    } finally {
      setLoading(false);
    }
  }, [notify]);

  useEffect(() => { load(); }, [load]);

  const addEmployee = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await apiRequest('/api/v1/hr/employees', {
        method: 'POST',
        body: JSON.stringify({ ...empForm, email: empForm.email.trim() || null }),
      });
      notify('Employee added.');
      setEmpModal(false);
      setEmpForm({ employeeCode: '', fullName: '', email: '', department: '', designation: '' });
      await load();
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Failed to add employee', 'error');
    }
  };

  const addLeave = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await apiRequest('/api/v1/hr/leaves', {
        method: 'POST',
        body: JSON.stringify(leaveForm),
      });
      notify('Leave request submitted.');
      setLeaveModal(false);
      setLeaveForm({ employeeId: '', leaveType: 'ANNUAL', startDate: '', endDate: '', reason: '' });
      await load();
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Failed to submit leave', 'error');
    }
  };

  const reviewLeave = async (id: string, action: 'approve' | 'reject') => {
    try {
      await apiRequest(`/api/v1/hr/leaves/${id}/${action}`, { method: 'POST' });
      notify(`Leave ${action}d.`);
      await load();
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Action failed', 'error');
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <p className="font-mono text-[11px] uppercase tracking-[0.12em] text-[#0F4C3A]">People Operations</p>
          <h1 className="mt-1 font-display text-2xl font-semibold tracking-[-0.02em] text-[#111315]">HR &amp; Attendance</h1>
          <p className="mt-1 text-sm text-[#6B7076]">Employee directory, departments, and leave approval workflows.</p>
        </div>
        {canManage && (
          <div className="flex gap-2">
            <button type="button" onClick={() => setLeaveModal(true)} className="inline-flex items-center gap-1.5 rounded-lg border border-[#D4D0C7] bg-white px-3.5 py-2 text-xs font-medium text-[#111315] hover:bg-[#F3F1EC]">
              <CalendarDays className="h-3.5 w-3.5" /> Request Leave
            </button>
            <button type="button" onClick={() => setEmpModal(true)} className="inline-flex items-center gap-1.5 rounded-lg bg-[#0F4C3A] px-4 py-2 text-xs font-medium text-white hover:bg-[#0B3B2D]">
              <Plus className="h-3.5 w-3.5" /> Add Employee
            </button>
          </div>
        )}
      </div>

      <div className="flex gap-1 border-b border-[#E5E2DC]">
        <button type="button" onClick={() => setTab('employees')} className={`inline-flex items-center gap-2 border-b-2 px-4 py-2.5 text-sm font-medium ${tab === 'employees' ? 'border-[#0F4C3A] text-[#0F4C3A]' : 'border-transparent text-[#6B7076]'}`}>
          <Users className="h-4 w-4" /> Employees ({employees.length})
        </button>
        <button type="button" onClick={() => setTab('leaves')} className={`inline-flex items-center gap-2 border-b-2 px-4 py-2.5 text-sm font-medium ${tab === 'leaves' ? 'border-[#0F4C3A] text-[#0F4C3A]' : 'border-transparent text-[#6B7076]'}`}>
          <CalendarDays className="h-4 w-4" /> Leave Requests ({leaves.length})
        </button>
      </div>

      <div className="overflow-hidden rounded-xl border border-[#E5E2DC] bg-white">
        {loading ? (
          <div className="p-10 text-center text-sm text-[#6B7076]">Loading HR records...</div>
        ) : tab === 'employees' ? (
          <table className="w-full text-left text-sm">
            <thead className="border-b border-[#E5E2DC] bg-[#FAF9F6] font-mono text-[11px] uppercase tracking-[0.08em] text-[#6B7076]">
              <tr>
                <th className="px-4 py-3">Code</th>
                <th className="px-4 py-3">Name</th>
                <th className="px-4 py-3">Department</th>
                <th className="px-4 py-3">Designation</th>
                <th className="px-4 py-3">Hire Date</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#EFECE6]">
              {employees.length === 0 ? (
                <tr><td colSpan={5} className="px-4 py-10 text-center text-[#6B7076]">No employees added yet.</td></tr>
              ) : (
                employees.map((e) => (
                  <tr key={e.id} className="hover:bg-[#FAF9F6]">
                    <td className="px-4 py-3 font-mono text-xs text-[#6B7076]">{e.employeeCode}</td>
                    <td className="px-4 py-3 font-medium text-[#111315]">{e.fullName}</td>
                    <td className="px-4 py-3 text-[#4B5056]">{e.department}</td>
                    <td className="px-4 py-3 text-[#4B5056]">{e.designation}</td>
                    <td className="px-4 py-3 font-mono text-xs text-[#6B7076]">{e.hireDate}</td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        ) : (
          <table className="w-full text-left text-sm">
            <thead className="border-b border-[#E5E2DC] bg-[#FAF9F6] font-mono text-[11px] uppercase tracking-[0.08em] text-[#6B7076]">
              <tr>
                <th className="px-4 py-3">Employee</th>
                <th className="px-4 py-3">Type</th>
                <th className="px-4 py-3">Dates</th>
                <th className="px-4 py-3">Reason</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#EFECE6]">
              {leaves.length === 0 ? (
                <tr><td colSpan={6} className="px-4 py-10 text-center text-[#6B7076]">No leave requests yet.</td></tr>
              ) : (
                leaves.map((l) => (
                  <tr key={l.id} className="hover:bg-[#FAF9F6]">
                    <td className="px-4 py-3 font-medium text-[#111315]">{l.employeeName} <span className="font-mono text-xs text-[#6B7076]">({l.employeeCode})</span></td>
                    <td className="px-4 py-3 font-mono text-xs text-[#4B5056]">{l.leaveType}</td>
                    <td className="px-4 py-3 font-mono text-xs text-[#6B7076]">{l.startDate} → {l.endDate}</td>
                    <td className="px-4 py-3 text-[#4B5056]">{l.reason}</td>
                    <td className="px-4 py-3">
                      <span className={`rounded px-2 py-0.5 font-mono text-[11px] ${l.status === 'APPROVED' ? 'bg-[#E6F2EE] text-[#0F4C3A]' : l.status === 'REJECTED' ? 'bg-[#FCECEB] text-[#9F2B23]' : 'bg-[#FEF3E6] text-[#9A4A06]'}`}>
                        {l.status}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-right">
                      {canManage && l.status === 'PENDING' && (
                        <div className="inline-flex gap-1.5">
                          <button type="button" onClick={() => reviewLeave(l.id, 'approve')} className="rounded bg-[#E6F2EE] p-1.5 text-[#0F4C3A] hover:bg-[#D4EAE2]" title="Approve"><Check className="h-3.5 w-3.5" /></button>
                          <button type="button" onClick={() => reviewLeave(l.id, 'reject')} className="rounded bg-[#FCECEB] p-1.5 text-[#9F2B23] hover:bg-[#F9D9D7]" title="Reject"><X className="h-3.5 w-3.5" /></button>
                        </div>
                      )}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        )}
      </div>

      <Modal open={empModal} onClose={() => setEmpModal(false)} title="Add Employee">
        <form onSubmit={addEmployee} className="space-y-3">
          <div className="grid grid-cols-2 gap-3">
            <input required placeholder="Code (EMP-001)" value={empForm.employeeCode} onChange={(e) => setEmpForm({ ...empForm, employeeCode: e.target.value })} className="rounded-lg border border-[#D4D0C7] px-3 py-2 font-mono text-sm" />
            <input required placeholder="Full name" value={empForm.fullName} onChange={(e) => setEmpForm({ ...empForm, fullName: e.target.value })} className="rounded-lg border border-[#D4D0C7] px-3 py-2 text-sm" />
          </div>
          <input type="email" placeholder="Work email" value={empForm.email} onChange={(e) => setEmpForm({ ...empForm, email: e.target.value })} className="w-full rounded-lg border border-[#D4D0C7] px-3 py-2 text-sm" />
          <div className="grid grid-cols-2 gap-3">
            <input required placeholder="Department" value={empForm.department} onChange={(e) => setEmpForm({ ...empForm, department: e.target.value })} className="rounded-lg border border-[#D4D0C7] px-3 py-2 text-sm" />
            <input required placeholder="Designation" value={empForm.designation} onChange={(e) => setEmpForm({ ...empForm, designation: e.target.value })} className="rounded-lg border border-[#D4D0C7] px-3 py-2 text-sm" />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setEmpModal(false)} className="rounded-lg border border-[#D4D0C7] px-4 py-2 text-xs font-medium">Cancel</button>
            <button type="submit" className="rounded-lg bg-[#0F4C3A] px-4 py-2 text-xs font-medium text-white">Save Employee</button>
          </div>
        </form>
      </Modal>

      <Modal open={leaveModal} onClose={() => setLeaveModal(false)} title="Submit Leave Request">
        <form onSubmit={addLeave} className="space-y-3">
          <select required value={leaveForm.employeeId} onChange={(e) => setLeaveForm({ ...leaveForm, employeeId: e.target.value })} className="w-full rounded-lg border border-[#D4D0C7] px-3 py-2 text-sm">
            <option value="">Select employee...</option>
            {employees.map((e) => <option key={e.id} value={e.id}>{e.employeeCode} — {e.fullName}</option>)}
          </select>
          <select value={leaveForm.leaveType} onChange={(e) => setLeaveForm({ ...leaveForm, leaveType: e.target.value })} className="w-full rounded-lg border border-[#D4D0C7] px-3 py-2 text-sm">
            <option value="ANNUAL">Annual</option>
            <option value="SICK">Sick</option>
            <option value="CASUAL">Casual</option>
            <option value="UNPAID">Unpaid</option>
          </select>
          <div className="grid grid-cols-2 gap-3">
            <input type="date" required value={leaveForm.startDate} onChange={(e) => setLeaveForm({ ...leaveForm, startDate: e.target.value })} className="rounded-lg border border-[#D4D0C7] px-3 py-2 text-sm" />
            <input type="date" required value={leaveForm.endDate} onChange={(e) => setLeaveForm({ ...leaveForm, endDate: e.target.value })} className="rounded-lg border border-[#D4D0C7] px-3 py-2 text-sm" />
          </div>
          <input required placeholder="Reason" value={leaveForm.reason} onChange={(e) => setLeaveForm({ ...leaveForm, reason: e.target.value })} className="w-full rounded-lg border border-[#D4D0C7] px-3 py-2 text-sm" />
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setLeaveModal(false)} className="rounded-lg border border-[#D4D0C7] px-4 py-2 text-xs font-medium">Cancel</button>
            <button type="submit" className="rounded-lg bg-[#0F4C3A] px-4 py-2 text-xs font-medium text-white">Submit Request</button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
