/** Audit log and system settings (Head Admin only). */
import { apiGet, apiPut } from '../../../services/apiClient';

export interface AuditLogEntry {
  id: number;
  performedBy: number | null;
  performedByName: string;
  action: string;
  entity: string;
  entityId: number | null;
  oldValue: string | null;
  newValue: string | null;
  timestamp: string;
}

export interface AuditLogPage {
  content: AuditLogEntry[];
  totalElements: number;
  totalPages: number;
  number: number;
}

export interface SystemSettingEntry {
  id: number;
  key: string;
  value: string;
  description?: string | null;
  type: string;
  updatedAt?: string | null;
}

export const fetchAuditLogs = (page = 0, size = 20) =>
  apiGet<AuditLogPage>(`/audit-logs?page=${page}&size=${size}`);

export const fetchSettings = () => apiGet<SystemSettingEntry[]>('/settings');

export const updateSetting = (key: string, value: string, description?: string) =>
  apiPut<SystemSettingEntry>(`/settings/${encodeURIComponent(key)}`, { value, description });
