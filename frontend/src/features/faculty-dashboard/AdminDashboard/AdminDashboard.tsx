import React from 'react';
import { useAuth } from '../../../context/AuthContext';
import { Button, Card, CardHead, StatCard } from '../../../components/ui';

/** Faculty landing page: a quick overview with shortcuts to the main faculty tasks. */
export default function AdminDashboard() {
  const { state, dispatch } = useAuth();
  const { userName, exams, users, allQ } = state;
  const go = (page: string) => dispatch({ type: 'GOTO_PAGE', page });

  const students = users.filter(u => u.role === 'student').length;
  const drafts = exams.filter(e => e.status === 'draft' || e.status === 'rejected').length;
  const active = exams.filter(e => e.status === 'active').length;

  return (
    <div>
      <Card>
        <CardHead title={`Welcome, ${userName}`} subtitle="Faculty panel" />
        <div className="flex flex-wrap gap-2">
          <Button variant="primary" onClick={() => go('questions')}>Question bank</Button>
          <Button variant="primary" onClick={() => go('exams')}>My exams</Button>
          <Button onClick={() => go('students')}>Students</Button>
          <Button onClick={() => go('profile')}>My profile</Button>
        </div>
      </Card>
      <div className="grid grid-cols-[repeat(auto-fit,minmax(180px,1fr))] gap-3.5">
        <StatCard icon={<i className="ti ti-users" />} label="Students" value={students} />
        <StatCard icon={<i className="ti ti-question-mark" />} label="Questions" value={allQ.length} />
        <StatCard icon={<i className="ti ti-clipboard-list" />} label="Active exams" value={active} />
        <StatCard icon={<i className="ti ti-pencil" />} label="Drafts / rejected" value={drafts} />
      </div>
    </div>
  );
}
export { AdminDashboard };
