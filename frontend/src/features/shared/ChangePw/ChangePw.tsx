import React, { useState } from 'react';
import { useAuth } from '../../../context/AuthContext';
import { changePassword } from '../../../services/userService';
import { updateStoredUser } from '../../../services/authService';
import { getErrorMessage } from '../../../utils/helpers';
import { Button, Card, CardHead, Field, Input } from '../../../components/ui';

export default function ChangePw() {
  const { state, dispatch } = useAuth();
  const user = state.currentUser;
  const forced = !!user?.mustChangePassword;

  const [current, setCurrent] = useState('');
  const [next, setNext] = useState('');
  const [confirm, setConfirm] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [done, setDone] = useState(false);
  const [busy, setBusy] = useState(false);

  const mismatch = confirm.length > 0 && next !== confirm;
  const tooShort = next.length > 0 && next.length < 6;
  const canSubmit = !!current && next.length >= 6 && next === confirm && !busy;

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!canSubmit) return;
    setError(null);
    setBusy(true);
    try {
      await changePassword(current, next);
      if (user) {
        const updated = { ...user, mustChangePassword: false };
        updateStoredUser(updated);
        dispatch({ type: 'SET', payload: { currentUser: updated, adminInfo: updated } });
      }
      setDone(true);
      setCurrent(''); setNext(''); setConfirm('');
      if (forced) dispatch({ type: 'GOTO_PAGE', page: 'dashboard' });
    } catch (err) {
      setError(getErrorMessage(err, 'Could not change password.'));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="max-w-[460px]">
      <Card>
        <CardHead title="Change password"
          subtitle={forced ? 'You must set a new password before continuing.' : 'Use at least 6 characters.'} />
        <form onSubmit={submit} noValidate>
          <Field label="Current password">
            <Input type="password" autoComplete="current-password" value={current}
              onChange={e => setCurrent(e.target.value)} />
          </Field>
          <Field label="New password">
            <Input type="password" autoComplete="new-password" value={next}
              onChange={e => setNext(e.target.value)} />
            {tooShort && <div className="text-[11.5px] text-danger mt-1">At least 6 characters.</div>}
          </Field>
          <Field label="Confirm new password">
            <Input type="password" autoComplete="new-password" value={confirm}
              onChange={e => setConfirm(e.target.value)} />
            {mismatch && <div className="text-[11.5px] text-danger mt-1">Passwords do not match.</div>}
          </Field>
          {error && <div role="alert" className="text-[12.5px] text-danger mb-3">{error}</div>}
          {done && <div role="status" className="text-[12.5px] text-accent mb-3">Password updated.</div>}
          <Button type="submit" variant="primary" disabled={!canSubmit}>
            {busy ? 'Saving...' : 'Update password'}
          </Button>
        </form>
      </Card>
    </div>
  );
}
export { ChangePw };
