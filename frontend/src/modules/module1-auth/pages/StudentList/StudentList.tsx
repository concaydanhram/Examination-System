import React, { useEffect, useMemo, useState } from 'react';
import { fetchStudents } from '../../services/userService';
import { getErrorMessage } from '../../../../utils/helpers';
import { Badge, Card, CardHead, Input, Spinner, Table } from '../../../../components/ui';
import type { User } from '../../../../types';

/** Read-only student roster for Faculty (account management stays with the Head Admin). */
export default function StudentList() {
  const [students, setStudents] = useState<User[]>([]);
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    fetchStudents()
      .then(list => { if (!cancelled) setStudents(list); })
      .catch(err => { if (!cancelled) setError(getErrorMessage(err, 'Could not load students.')); })
      .finally(() => { if (!cancelled) setLoading(false); });
    return () => { cancelled = true; };
  }, []);

  const rows = useMemo(() => {
    const q = search.trim().toLowerCase();
    return q ? students.filter(s => `${s.name} ${s.email} ${s.roll ?? ''} ${s.branch ?? ''}`.toLowerCase().includes(q)) : students;
  }, [students, search]);

  const columns = [
    { key: 'name', header: 'Name', render: (s: User) => <span className="font-semibold">{s.name}</span> },
    { key: 'email', header: 'Email' },
    { key: 'roll', header: 'Roll no.', render: (s: User) => s.roll || '--' },
    { key: 'branch', header: 'Branch', render: (s: User) => s.branch || '--' },
    { key: 'status', header: 'Status', render: (s: User) => <Badge tone={s.status === 'ACTIVE' ? 'green' : 'red'}>{s.status}</Badge> },
  ];

  return (
    <Card>
      <CardHead title="Students" subtitle={`${students.length} registered`} />
      <Input placeholder="Search by name, email, roll or branch" value={search}
        onChange={e => setSearch(e.target.value)} className="mb-3.5 max-w-[360px]" />
      {error && <div role="alert" className="text-[12.5px] text-danger mb-3">{error}</div>}
      {loading ? <Spinner /> : (
        <Table<User & Record<string, unknown>> columns={columns as never} rows={rows as never}
          rowKey={s => s.id} empty="No students found." />
      )}
    </Card>
  );
}
export { StudentList };
