/** Parses an uploaded .xlsx/.csv of accounts into rows for POST /users/bulk-upload. */
import * as XLSX from 'xlsx';
import type { CreateUserInput } from './userService';

const pick = (row: Record<string, unknown>, ...keys: string[]): string => {
  for (const k of Object.keys(row)) {
    if (keys.includes(k.trim().toLowerCase())) return String(row[k] ?? '').trim();
  }
  return '';
};

export async function parseUsersFile(file: File, role: 'faculty' | 'student'): Promise<CreateUserInput[]> {
  const wb = XLSX.read(await file.arrayBuffer(), { type: 'array' });
  const sheet = wb.Sheets[wb.SheetNames[0]];
  if (!sheet) return [];
  const rows = XLSX.utils.sheet_to_json<Record<string, unknown>>(sheet, { defval: '' });
  return rows
    .map((r): CreateUserInput => ({
      role,
      name: pick(r, 'name', 'full name'),
      email: pick(r, 'email', 'e-mail'),
      password: pick(r, 'password') || undefined,
      roll: pick(r, 'roll', 'roll no', 'rollno') || undefined,
      branch: pick(r, 'branch') || undefined,
      dept: pick(r, 'dept', 'department') || undefined,
      subject: pick(r, 'subject') || undefined,
    }))
    .filter(u => u.name || u.email);
}

/** Downloads a ready-to-fill template for the given role. */
export function downloadUserTemplate(role: 'faculty' | 'student'): void {
  const header = role === 'student'
    ? [{ Name: '', Email: '', Roll: '', Branch: '', Password: '' }]
    : [{ Name: '', Email: '', Dept: '', Subject: '', Password: '' }];
  const ws = XLSX.utils.json_to_sheet(header);
  const wb = XLSX.utils.book_new();
  XLSX.utils.book_append_sheet(wb, ws, role);
  XLSX.writeFile(wb, `${role}-template.xlsx`);
}
