import React, { useEffect, useState } from 'react';
import { useAuth } from '../../../context/AuthContext';
import { fetchProfile, updateOwnProfile } from '../../../services/userService';
import { updateStoredUser } from '../../../services/authService';
import { getErrorMessage } from '../../../utils/helpers';
import { Badge, Button, Card, CardHead, Field, Input } from '../../../components/ui';
import type { User } from '../../../types';

const ROLE_LABEL: Record<string, string> = { superadmin: 'Head Admin', faculty: 'Faculty', student: 'Student' };

export default function Profile() {
  const { state, dispatch } = useAuth();
  const [user, setUser] = useState<User | null>(state.currentUser);
  const [form, setForm] = useState<Partial<User>>({});
  const [editing, setEditing] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [saved, setSaved] = useState(false);
  const [busy, setBusy] = useState(false);

  // Refresh from the server so a permission change by the Head Admin shows up without re-login.
  useEffect(() => {
    let cancelled = false;
    fetchProfile().then(u => { if (!cancelled) setUser(u); }).catch(() => { /* keep cached copy */ });
    return () => { cancelled = true; };
  }, []);

  if (!user) return null;

  const set = (k: keyof User) => (e: React.ChangeEvent<HTMLInputElement>) =>
    setForm(f => ({ ...f, [k]: e.target.value }));

  const startEdit = () => { setForm({ ...user }); setSaved(false); setError(null); setEditing(true); };

  const save = async (e: React.FormEvent) => {
    e.preventDefault();
    setBusy(true); setError(null);
    try {
      const updated = await updateOwnProfile(form);
      setUser(updated);
      updateStoredUser(updated);
      dispatch({ type: 'SET', payload: { currentUser: updated, adminInfo: updated, userName: updated.name } });
      setEditing(false); setSaved(true);
    } catch (err) {
      setError(getErrorMessage(err, 'Could not save profile.'));
    } finally {
      setBusy(false);
    }
  };

  const rows: Array<[string, string | undefined]> = [
    ['Name', user.name], ['Email', user.email], ['Phone', user.phone],
    ...(user.role === 'student' ? [['Roll no.', user.roll], ['Branch', user.branch], ['Year', user.year]] as Array<[string, string | undefined]> : []),
    ...(user.role === 'faculty' ? [['Department', user.dept], ['Subject', user.subject]] as Array<[string, string | undefined]> : []),
    ...(user.role === 'superadmin' ? [['Institute', user.institute]] as Array<[string, string | undefined]> : []),
  ];

  const editable: Array<[keyof User, string]> = [
    ['name', 'Name'], ['phone', 'Phone'],
    ...(user.role === 'student' ? [['branch', 'Branch'], ['year', 'Year']] as Array<[keyof User, string]> : []),
    ...(user.role === 'faculty' ? [['dept', 'Department'], ['subject', 'Subject']] as Array<[keyof User, string]> : []),
    ...(user.role === 'superadmin' ? [['institute', 'Institute']] as Array<[keyof User, string]> : []),
  ];

  return (
    <div className="max-w-[560px]">
      <Card>
        <CardHead
          title="My profile"
          subtitle={<Badge tone="blue">{ROLE_LABEL[user.role]}</Badge>}
          action={!editing && (user.canEditProfile
            ? <Button size="sm" onClick={startEdit}>Edit</Button>
            : <span className="text-[11.5px] text-muted">Editing is disabled by your Head Admin</span>)}
        />
        {saved && <div role="status" className="text-[12.5px] text-accent mb-3">Profile saved.</div>}
        {editing ? (
          <form onSubmit={save}>
            {editable.map(([k, label]) => (
              <Field key={k} label={label}>
                <Input value={String(form[k] ?? '')} onChange={set(k)} required={k === 'name'} />
              </Field>
            ))}
            {error && <div role="alert" className="text-[12.5px] text-danger mb-3">{error}</div>}
            <div className="flex gap-2">
              <Button type="submit" variant="primary" disabled={busy || !String(form.name ?? '').trim()}>
                {busy ? 'Saving...' : 'Save'}
              </Button>
              <Button type="button" onClick={() => setEditing(false)}>Cancel</Button>
            </div>
          </form>
        ) : (
          <dl className="grid grid-cols-[130px_1fr] gap-y-2.5 text-[13px]">
            {rows.map(([label, value]) => (
              <React.Fragment key={label}>
                <dt className="text-muted">{label}</dt>
                <dd className="text-foreground">{value || '--'}</dd>
              </React.Fragment>
            ))}
          </dl>
        )}
      </Card>
      <Button onClick={() => dispatch({ type: 'GOTO_PAGE', page: 'chpw' })}>Change password</Button>
    </div>
  );
}
export { Profile };
