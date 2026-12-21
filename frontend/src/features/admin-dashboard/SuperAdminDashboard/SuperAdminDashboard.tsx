import React, { useCallback, useEffect, useState } from 'react';
import { useAuth } from '../../../context/AuthContext';
import { fetchAuditLogs, type AuditLogEntry } from '../../../services/auditService';
import { getErrorMessage } from '../../../utils/helpers';
import { Button, Card, CardHead, Spinner, StatCard, Table } from '../../../components/ui';
import SystemSettings from '../SystemSettings/SystemSettings';

const PAGE_SIZE = 10;

export default function SuperAdminDashboard() {
  const { state, dispatch } = useAuth();
  const students = state.users.filter(u => u.role === 'student');
  const faculty = state.users.filter(u => u.role === 'faculty');
  const inactive = state.users.filter(u => u.status === 'INACTIVE').length;

  const [logs, setLogs] = useState<AuditLogEntry[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async (p: number) => {
    setLoading(true); setError(null);
    try {
      const res = await fetchAuditLogs(p, PAGE_SIZE);
      setLogs(res.content); setTotalPages(res.totalPages); setPage(res.number);
    } catch (err) {
      setError(getErrorMessage(err, 'Could not load the audit log.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { void load(0); }, [load]);

  const columns = [
    { key: 'timestamp', header: 'When', render: (l: AuditLogEntry) => new Date(l.timestamp).toLocaleString() },
    { key: 'performedByName', header: 'By' },
    { key: 'action', header: 'Action', render: (l: AuditLogEntry) => <span className="font-semibold">{l.action}</span> },
    { key: 'entity', header: 'Target', render: (l: AuditLogEntry) => `${l.entity}${l.entityId ? ` #${l.entityId}` : ''}` },
    { key: 'newValue', header: 'Detail', render: (l: AuditLogEntry) => l.newValue || l.oldValue || '--' },
  ];

  return (
    <div>
      <div className="grid grid-cols-[repeat(auto-fit,minmax(180px,1fr))] gap-3.5 mb-4">
        <StatCard icon={<i className="ti ti-users" />} label="Students" value={students.length} />
        <StatCard icon={<i className="ti ti-user-star" />} label="Faculty" value={faculty.length} />
        <StatCard icon={<i className="ti ti-user-off" />} label="Deactivated accounts" value={inactive} accent="var(--danger, #e0455e)" />
      </div>
      <div className="flex gap-2 mb-4">
        <Button variant="primary" onClick={() => dispatch({ type: 'GOTO_PAGE', page: 'faculty' })}>Manage faculty</Button>
        <Button variant="primary" onClick={() => dispatch({ type: 'GOTO_PAGE', page: 'students' })}>Manage students</Button>
      </div>
      <Card>
        <CardHead title="Audit log" subtitle="Recent administrative actions"
          action={<Button size="sm" onClick={() => load(page)} disabled={loading}>Refresh</Button>} />
        {error && <div role="alert" className="text-[12.5px] text-danger mb-3">{error}</div>}
        {loading ? <Spinner /> : (
          <Table<AuditLogEntry & Record<string, unknown>> columns={columns as never} rows={logs as never}
            rowKey={l => l.id} empty="No audit entries yet." />
        )}
        <div className="flex items-center justify-end gap-2 mt-3 text-[12px] text-muted">
          <Button size="sm" disabled={loading || page === 0} onClick={() => load(page - 1)}>Previous</Button>
          <span>Page {totalPages === 0 ? 0 : page + 1} of {totalPages}</span>
          <Button size="sm" disabled={loading || page + 1 >= totalPages} onClick={() => load(page + 1)}>Next</Button>
        </div>
      </Card>
      <SystemSettings />
    </div>
  );
}
export { SuperAdminDashboard };
