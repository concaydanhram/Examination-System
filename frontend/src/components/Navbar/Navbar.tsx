import React from 'react';
import { useAuth } from '../../modules/module1-auth/context/AuthContext';

const PAGE_TITLES: Record<string, string> = {
  dashboard: 'Dashboard', questions: 'Question Bank', exams: 'Exam Config',
  exammanagement: 'Exam Management', peerapprovals: 'Exam Approval Center',
  livemonitor: 'Live Monitor', results: 'Results', students: 'Manage Students',
  faculty: 'Manage Faculty', examapprovals: 'Exam Approvals', certificates: 'Certificates',
  mycertificates: 'My Certificates', examanalysis: 'My Analysis',
  exam: 'Take Exam', myresults: 'My Results', profile: 'Profile',
  chpw: 'Change Password', analytics: 'Analytics',
};

interface NavbarProps {
  onToggleMenu?: () => void;
}

export default function Navbar({ onToggleMenu }: NavbarProps) {
  const { state, dispatch } = useAuth();
  const isDark = state.theme === 'dark';

  const toggleTheme = () => dispatch({ type: 'SET', payload: { theme: isDark ? 'light' : 'dark' } });

  return (
    <header className="bg-surface border-b border-line h-14 px-4 md:px-6 flex items-center justify-between shrink-0 shadow-card">
      <div className="flex items-center gap-2.5 min-w-0">
        {onToggleMenu && (
          <button
            type="button"
            className="md:hidden w-9 h-9 rounded-lg border border-line-strong bg-surface-2 text-foreground flex items-center justify-center cursor-pointer"
            onClick={onToggleMenu}
            aria-label="Open navigation menu"
          >
            <i className="ti ti-menu-2 text-[18px]" aria-hidden="true" />
          </button>
        )}
        <div className="font-display text-[17px] font-bold text-secondary truncate">{PAGE_TITLES[state.page] || 'Portal'}</div>
      </div>
      <div className="flex items-center gap-3">
        <button
          className="w-9 h-9 rounded-full border border-line-strong bg-surface-2 text-foreground cursor-pointer flex items-center justify-center text-[15px] transition-all duration-150 hover:bg-surface-3 hover:border-primary"
          onClick={toggleTheme}
          title={isDark ? 'Switch to light mode' : 'Switch to dark mode'}
          aria-label="Toggle light/dark theme"
        >
          <span className="leading-none">{isDark ? '🌙' : '☀️'}</span>
        </button>
        <div className="w-7.5 h-7.5 rounded-full bg-(image:--grad) flex items-center justify-center text-xs font-extrabold text-white font-display">{(state.userName || 'U')[0]}</div>
      </div>
    </header>
  );
}
