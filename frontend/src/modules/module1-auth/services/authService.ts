/**
 * Authentication: login / logout / session restore against /api/auth.
 * The JWT + refresh token live in apiClient's storage; the signed-in user snapshot is kept
 * here so a page refresh can restore the UI immediately (data is re-fetched right after).
 */
import { apiGet, apiPost, clearToken, getToken, setRefreshToken, setToken } from '../../../services/apiClient';
import { mapUserFromBackend } from './userService';
import type { Role, User } from '../../../types';

interface AuthResponseDto {
  token: string;
  refreshToken: string;
  userId: number;
  name: string;
  email: string;
  role: string;
  branch?: string | null;
  year?: string | null;
  roll?: string | null;
  dept?: string | null;
  subject?: string | null;
  institute?: string | null;
  phone?: string | null;
  mustChangePassword: boolean;
  canEditProfile: boolean;
}

const USER_KEY = 'testnexus_user';

export interface StoredSession {
  role: Role;
  name: string;
  email: string;
  user: User;
}

const roleFromBackend = (r: string): Role => r.replace('ROLE_', '').toLowerCase() as Role;

function persistUser(user: User): void {
  try { localStorage.setItem(USER_KEY, JSON.stringify(user)); } catch { /* ignore */ }
}

export const hasStoredSession = (): boolean => {
  try { return !!getToken() && !!localStorage.getItem(USER_KEY); } catch { return false; }
};

export function getStoredSessionUser(): StoredSession | null {
  try {
    const raw = localStorage.getItem(USER_KEY);
    if (!raw) return null;
    const user = JSON.parse(raw) as User;
    return { role: user.role, name: user.name, email: user.email, user };
  } catch { return null; }
}

export async function login(email: string, password: string): Promise<StoredSession> {
  const res = await apiPost<AuthResponseDto>('/auth/login', { email: email.trim(), password });
  setToken(res.token);
  setRefreshToken(res.refreshToken);
  const user: User = {
    id: res.userId,
    name: res.name,
    email: res.email,
    role: roleFromBackend(res.role),
    status: 'ACTIVE',
    mustChangePassword: res.mustChangePassword,
    canEditProfile: res.canEditProfile,
    branch: res.branch ?? undefined,
    year: res.year ?? undefined,
    roll: res.roll ?? undefined,
    dept: res.dept ?? undefined,
    subject: res.subject ?? undefined,
    institute: res.institute ?? undefined,
    phone: res.phone ?? undefined,
  };
  persistUser(user);
  return { role: user.role, name: user.name, email: user.email, user };
}

/** Ends the session server-side; always clears local state, even if the request fails. */
export async function logout(): Promise<void> {
  try {
    if (getToken()) await apiPost('/auth/logout');
  } catch { /* offline or already expired: fall through to the local clear */ }
  clearToken();
  try { localStorage.removeItem(USER_KEY); } catch { /* ignore */ }
}

/** Confirms the stored token is still accepted and refreshes the cached user from the server. */
export async function validateSession(): Promise<User> {
  const res = await apiGet<{ valid: boolean; user: Parameters<typeof mapUserFromBackend>[0] }>('/auth/validate');
  const user = mapUserFromBackend(res.user);
  persistUser(user);
  return user;
}

/** Keeps the cached user in sync after the profile or password changes. */
export function updateStoredUser(user: User): void { persistUser(user); }
