import React, { useState } from 'react';
import { useAuth } from '../../context/AuthContext';
import { login } from '../../services/authService';
import { getErrorMessage } from '../../../../utils/helpers';
import { LogoFull } from '../../../../components/Logo/Logo';
import { Button, Card, Field, Input } from '../../../../components/ui';

export default function Login() {
  const { dispatch } = useAuth();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (busy) return;
    setError(null);
    setBusy(true);
    try {
      const s = await login(email, password);
      dispatch({ type: 'LOGIN', name: s.name, email: s.email, role: s.role, user: s.user });
      // First login with a generated password: force the change-password flow.
      if (s.user.mustChangePassword) dispatch({ type: 'GOTO_PAGE', page: 'chpw' });
    } catch (err) {
      setError(getErrorMessage(err, 'Could not sign in.'));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="min-h-screen flex items-center justify-center bg-surface-2 p-4">
      <div className="w-full max-w-[400px]">
        <div className="flex justify-center mb-6"><LogoFull maxWidth={220} /></div>
        <Card className="p-7">
          <h1 className="font-display text-[20px] font-bold text-secondary mb-1">Sign in</h1>
          <p className="text-[12.5px] text-muted mb-5">Use the account provided by your Head Admin.</p>
          <form onSubmit={submit} noValidate>
            <Field label="Email">
              <Input type="email" autoComplete="username" required value={email}
                onChange={e => setEmail(e.target.value)} placeholder="you@example.com" />
            </Field>
            <Field label="Password">
              <Input type="password" autoComplete="current-password" required value={password}
                onChange={e => setPassword(e.target.value)} placeholder="Password" />
            </Field>
            {error && (
              <div role="alert" className="text-[12.5px] text-danger bg-[rgba(224,69,94,.08)] rounded-lg px-3 py-2 mb-3.5">
                {error}
              </div>
            )}
            <Button type="submit" variant="primary" fullWidth disabled={busy || !email || !password}>
              {busy ? 'Signing in...' : 'Sign in'}
            </Button>
          </form>
          <p className="text-[11.5px] text-muted mt-4 text-center">
            Signing in on another device ends your previous session.
          </p>
        </Card>
      </div>
    </div>
  );
}
export { Login };
