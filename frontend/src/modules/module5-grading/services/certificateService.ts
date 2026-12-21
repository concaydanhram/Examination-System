import { apiGet, apiPost } from '../../../services/apiClient';

export interface CertificateRecord {
  id: number;
  certId: string;
  examResultId?: number | null;
  studentId?: number | null;
  studentName: string;
  examTitle: string;
  grade: string;
  percentage: number;
  issuedByName?: string | null;
  issuedAt?: string | null;
}

export async function fetchAllCertificates(): Promise<CertificateRecord[]> {
  return apiGet<CertificateRecord[]>('/certificates');
}

export async function fetchMyCertificates(): Promise<CertificateRecord[]> {
  return apiGet<CertificateRecord[]>('/certificates/my');
}

export async function verifyCertificate(certId: string): Promise<CertificateRecord> {
  return apiGet<CertificateRecord>(`/certificates/${encodeURIComponent(certId)}`);
}

export async function issueCertificate(examResultId: number): Promise<CertificateRecord> {
  return apiPost<CertificateRecord>('/certificates', { examResultId });
}
