import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useAuth } from '../../../context/AuthContext';
import {
  adminUpdateUser, bulkCreateUsers, createUser, deleteUser, fetchFaculty, fetchStudents,
  setEditPermission, setUserStatus, type BulkCreateResult, type CreateUserInput,
} from '../../../services/userService';
import { downloadUserTemplate, parseUsersFile } from '../../../services/bulkUsers';
import { getErrorMessage } from '../../../utils/helpers';
import { Badge, Button, Card, CardHead, Field, Input, Modal, Spinner, Table } from '../../../components/ui';
import type { User } from '../../../types';

type ManagedRole = 'faculty' | 'student';
const EMPTY: CreateUserInput = { name: '', email: '', role: 'student' };

export default function UserManagement({ role }: { role: ManagedRole }) {
  const { state, dispatch } = useAuth();
  const isStudent = role === 'student';
  const label = isStudent ? 'Student' : 'Faculty';

  const [users, setUsers] = useState<User[]>([]);
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const [form, setForm] = useState<CreateUserInput | null>(null);       // create dialog
  const [editing, setEditing] = useState<User | null>(null);            // edit dialog
  const [deleting, setDeleting] = useState<User | null>(null);          // delete confirmation
  const [bulk, setBulk] = useState<BulkCreateResult | null>(null);
  const [busy, setBusy] = useState(false);
  const fileRef = useRef<HTMLInputElement>(null);

  const load = useCallback(async () => {
    setLoading(true); setError(null);
    try {
      const list = await (isStudent ? fetchStudents() : fetchFaculty());
      setUsers(list);
    } catch (err) {
      setError(getErrorMessage(err, `Could not load ${label.toLowerCase()} accounts.`));
    } finally {
      setLoading(false);
    }
  }, [isStudent, label]);

  useEffect(() => { void load(); }, [load]);

  // Keep the shared app state (dashboard counts etc.) in step with what this page shows.
  const syncShared = (next: User[]) => {
    const others = state.users.filter(u => u.role !== role);
    dispatch({ type: 'SET', payload: { users: [...others, ...next] } });
  };
  const apply = (next: User[]) => { setUsers(next); syncShared(next); };

  const run = async (fn: () => Promise<void>, fallback: string) => {
    setBusy(true); setError(null); setNotice(null);
    try { await fn(); } catch (err) { setError(getErrorMessage(err, fallback)); } finally { setBusy(false); }
  };

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return q ? users.filter(u => `${u.name} ${u.email} ${u.roll ?? ''} ${u.dept ?? ''}`.toLowerCase().includes(q)) : users;
  }, [users, search]);

  const onCreate = (e: React.FormEvent) => {
    e.preventDefault();
    if (!form) return;
    void run(async () => {
      const created = await createUser({ ...form, role });
      apply([...users, created]);
      setForm(null);
      setNotice(`${label} account created. They must change the password on first sign-in.`);
    }, 'Could not create account.');
  };

  const onEdit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!editing) return;
    void run(async () => {
      const updated = await adminUpdateUser(editing.id, editing);
      apply(users.map(u => (u.id === updated.id ? updated : u)));
      setEditing(null);
    }, 'Could not update account.');
  };

  const toggleStatus = (u: User) => run(async () => {
    const updated = await setUserStatus(u.id, u.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE');
    apply(users.map(x => (x.id === u.id ? updated : x)));
  }, 'Could not change status.');

  const togglePermission = (u: User) => run(async () => {
    const updated = await setEditPermission(u.id, !u.canEditProfile);
    apply(users.map(x => (x.id === u.id ? updated : x)));
  }, 'Could not change permission.');

  const confirmDelete = () => {
    if (!deleting) return;
    void run(async () => {
      await deleteUser(deleting.id);
      apply(users.filter(u => u.id !== deleting.id));
      setDeleting(null);
    }, 'Could not delete account.');
  };

  const onFile = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    void run(async () => {
      const rows = await parseUsersFile(file, role);
      if (rows.length === 0) throw new Error('No rows found. Use the template for the expected columns.');
      const result = await bulkCreateUsers(rows);
      setBulk(result);
      await load();
    }, 'Bulk upload failed.');
  };

  const columns = [
    { key: 'name', header: 'Name', render: (u: User) => <span className="font-semibold">{u.name}</span> },
    { key: 'email', header: 'Email' },
    isStudent
      ? { key: 'roll', header: 'Roll / Branch', render: (u: User) => [u.roll, u.branch].filter(Boolean).join(' / ') || '--' }
      : { key: 'dept', header: 'Dept / Subject', render: (u: User) => [u.dept, u.subject].filter(Boolean).join(' / ') || '--' },
    { key: 'status', header: 'Status', render: (u: User) => <Badge tone={u.status === 'ACTIVE' ? 'green' : 'red'}>{u.status}</Badge> },
    { key: 'canEditProfile', header: 'Self-edit', render: (u: User) => (
        <Button size="sm" disabled={busy} onClick={() => togglePermission(u)}>{u.canEditProfile ? 'Allowed' : 'Blocked'}</Button>) },
    { key: 'actions', header: 'Actions', render: (u: User) => (
        <div className="flex gap-1.5">
          <Button size="sm" onClick={() => setEditing({ ...u })}>Edit</Button>
          <Button size="sm" variant={u.status === 'ACTIVE' ? 'warning' : 'success'} disabled={busy} onClick={() => toggleStatus(u)}>
            {u.status === 'ACTIVE' ? 'Deactivate' : 'Activate'}
          </Button>
          <Button size="sm" variant="danger" onClick={() => setDeleting(u)}>Delete</Button>
        </div>) },
  ];

  const setF = (k: keyof CreateUserInput) => (e: React.ChangeEvent<HTMLInputElement>) =>
    setForm(f => (f ? { ...f, [k]: e.target.value } : f));
  const setE = (k: keyof User) => (e: React.ChangeEvent<HTMLInputElement>) =>
    setEditing(u => (u ? { ...u, [k]: e.target.value } : u));

  return (
    <div>
      <Card>
        <CardHead
          title={`Manage ${label}`}
          subtitle={`${users.length} account${users.length === 1 ? '' : 's'}`}
          action={
            <div className="flex gap-2">
              <Button size="sm" onClick={() => downloadUserTemplate(role)}>Template</Button>
              <Button size="sm" disabled={busy} onClick={() => fileRef.current?.click()}>Bulk upload</Button>
              <Button size="sm" variant="primary" onClick={() => setForm({ ...EMPTY, role })}>Add {label.toLowerCase()}</Button>
              <input ref={fileRef} type="file" accept=".xlsx,.xls,.csv" hidden onChange={onFile} />
            </div>
          }
        />
        <Input placeholder="Search by name, email, roll or department" value={search}
          onChange={e => setSearch(e.target.value)} className="mb-3.5 max-w-[360px]" />
        {error && <div role="alert" className="text-[12.5px] text-danger mb-3">{error}</div>}
        {notice && <div role="status" className="text-[12.5px] text-accent mb-3">{notice}</div>}
        {loading ? <Spinner /> : (
          <Table<User & Record<string, unknown>> columns={columns as never} rows={filtered as never}
            rowKey={u => u.id} empty={`No ${label.toLowerCase()} accounts found.`} />
        )}
      </Card>

      <Modal open={!!form} onClose={() => setForm(null)} title={`Add ${label.toLowerCase()}`}>
        {form && (
          <form onSubmit={onCreate}>
            <Field label="Full name"><Input required value={form.name} onChange={setF('name')} /></Field>
            <Field label="Email"><Input required type="email" value={form.email} onChange={setF('email')} /></Field>
            {isStudent ? (<>
              <Field label="Roll no."><Input value={form.roll ?? ''} onChange={setF('roll')} /></Field>
              <Field label="Branch"><Input value={form.branch ?? ''} onChange={setF('branch')} /></Field>
            </>) : (<>
              <Field label="Department"><Input value={form.dept ?? ''} onChange={setF('dept')} /></Field>
              <Field label="Subject"><Input value={form.subject ?? ''} onChange={setF('subject')} /></Field>
            </>)}
            <Field label="Temporary password (optional)">
              <Input type="text" value={form.password ?? ''} onChange={setF('password')} placeholder="Leave blank to use the platform default" />
            </Field>
            <div className="flex gap-2 justify-end">
              <Button type="button" onClick={() => setForm(null)}>Cancel</Button>
              <Button type="submit" variant="primary" disabled={busy || !form.name.trim() || !form.email.trim()}>Create</Button>
            </div>
          </form>
        )}
      </Modal>

      <Modal open={!!editing} onClose={() => setEditing(null)} title={`Edit ${label.toLowerCase()}`}>
        {editing && (
          <form onSubmit={onEdit}>
            <Field label="Full name"><Input required value={editing.name} onChange={setE('name')} /></Field>
            <Field label="Email"><Input required type="email" value={editing.email} onChange={setE('email')} /></Field>
            {isStudent ? (<>
              <Field label="Roll no."><Input value={editing.roll ?? ''} onChange={setE('roll')} /></Field>
              <Field label="Branch"><Input value={editing.branch ?? ''} onChange={setE('branch')} /></Field>
            </>) : (<>
              <Field label="Department"><Input value={editing.dept ?? ''} onChange={setE('dept')} /></Field>
              <Field label="Subject"><Input value={editing.subject ?? ''} onChange={setE('subject')} /></Field>
            </>)}
            <div className="flex gap-2 justify-end">
              <Button type="button" onClick={() => setEditing(null)}>Cancel</Button>
              <Button type="submit" variant="primary" disabled={busy}>Save</Button>
            </div>
          </form>
        )}
      </Modal>

      <Modal open={!!deleting} onClose={() => setDeleting(null)} title="Delete account" width={430}>
        <p className="text-[13px] text-foreground mb-4">
          Permanently delete <b>{deleting?.name}</b> ({deleting?.email})? This cannot be undone.
          Accounts with exam attempts or results cannot be deleted; deactivate them instead.
        </p>
        <div className="flex gap-2 justify-end">
          <Button onClick={() => setDeleting(null)}>Cancel</Button>
          <Button variant="danger" disabled={busy} onClick={confirmDelete}>Delete</Button>
        </div>
      </Modal>

      <Modal open={!!bulk} onClose={() => setBulk(null)} title="Bulk upload result" width={480}>
        {bulk && (
          <div className="text-[13px]">
            <p className="mb-2"><b>{bulk.added}</b> added, <b>{bulk.skipped}</b> skipped.</p>
            {bulk.errors.length > 0 && (
              <ul className="list-disc pl-5 text-danger max-h-[220px] overflow-y-auto mb-3">
                {bulk.errors.map((m, i) => <li key={i}>{m}</li>)}
              </ul>
            )}
            <div className="flex justify-end"><Button variant="primary" onClick={() => setBulk(null)}>Close</Button></div>
          </div>
        )}
      </Modal>
    </div>
  );
}
export { UserManagement };
