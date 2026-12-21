/** User management against /api/users (profile, password, Head Admin CRUD). */
import { apiDelete, apiGet, apiPatch, apiPost, apiPut } from '../../../services/apiClient';
import type { Role, User } from '../../../types';

export interface UserProfileDto {
  id: number;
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
  status: string;
  canEditProfile: boolean;
  mustChangePassword: boolean;
}

export interface CreateUserInput {
  name: string;
  email: string;
  role: 'faculty' | 'student';
  password?: string;
  roll?: string;
  branch?: string;
  dept?: string;
  subject?: string;
}

export interface BulkCreateResult { added: number; skipped: number; errors: string[]; }

export function mapUserFromBackend(dto: UserProfileDto): User {
  return {
    id: dto.id,
    name: dto.name,
    email: dto.email,
    role: dto.role.replace('ROLE_', '').toLowerCase() as Role,
    status: dto.status === 'INACTIVE' ? 'INACTIVE' : 'ACTIVE',
    mustChangePassword: dto.mustChangePassword,
    canEditProfile: dto.canEditProfile,
    branch: dto.branch ?? undefined,
    year: dto.year ?? undefined,
    roll: dto.roll ?? undefined,
    dept: dto.dept ?? undefined,
    subject: dto.subject ?? undefined,
    institute: dto.institute ?? undefined,
    phone: dto.phone ?? undefined,
  };
}

const query = (search?: string) => (search ? `?search=${encodeURIComponent(search)}` : '');

export const fetchProfile = async (): Promise<User> =>
  mapUserFromBackend(await apiGet<UserProfileDto>('/users/profile'));

export const fetchStudents = async (search?: string): Promise<User[]> =>
  (await apiGet<UserProfileDto[]>(`/users/students${query(search)}`)).map(mapUserFromBackend);

export const fetchFaculty = async (search?: string): Promise<User[]> =>
  (await apiGet<UserProfileDto[]>(`/users/faculty${query(search)}`)).map(mapUserFromBackend);

export const updateOwnProfile = async (data: Partial<User>): Promise<User> =>
  mapUserFromBackend(await apiPut<UserProfileDto>('/users/profile', data));

export const changePassword = (currentPassword: string, newPassword: string) =>
  apiPost<{ message: string }>('/users/change-password', { currentPassword, newPassword });

export const createUser = async (input: CreateUserInput): Promise<User> =>
  mapUserFromBackend(await apiPost<UserProfileDto>('/users/create', input));

export const bulkCreateUsers = (users: CreateUserInput[]) =>
  apiPost<BulkCreateResult>('/users/bulk-upload', { users });

export const adminUpdateUser = async (id: number, data: Partial<User>): Promise<User> =>
  mapUserFromBackend(await apiPut<UserProfileDto>(`/users/${id}`, data));

export const setUserStatus = async (id: number, status: 'ACTIVE' | 'INACTIVE'): Promise<User> =>
  mapUserFromBackend(await apiPatch<UserProfileDto>(`/users/${id}/status`, { status }));

export const setEditPermission = async (id: number, canEditProfile: boolean): Promise<User> =>
  mapUserFromBackend(await apiPatch<UserProfileDto>(`/users/${id}/edit-permission`, { canEditProfile }));

export const deleteUser = (id: number) => apiDelete<{ message: string }>(`/users/${id}`);
