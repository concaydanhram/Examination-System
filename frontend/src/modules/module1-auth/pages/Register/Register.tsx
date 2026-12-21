import React from 'react';
import { Card } from '../../../../components/ui';

/** Self-registration is disabled by design (POST /api/auth/register always returns 403). */
export default function Register() {
  return (
    <div className="min-h-screen flex items-center justify-center bg-surface-2 p-4">
      <Card className="max-w-[420px] p-7 text-center">
        <h1 className="font-display text-[18px] font-bold text-secondary mb-2">Registration is closed</h1>
        <p className="text-[13px] text-muted">
          Faculty and student accounts are created by the Head Admin. Contact your administrator to get access.
        </p>
      </Card>
    </div>
  );
}
export { Register };
