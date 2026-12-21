import { apiGet } from '../../../services/apiClient';
import type { DashboardStats, FullExamAnalytics } from '../../../types';

export async function fetchDashboardStats(): Promise<DashboardStats> {
  return apiGet<DashboardStats>('/analytics/summary');
}

export async function fetchExamAnalyticsFull(examId: number): Promise<FullExamAnalytics> {
  return apiGet<FullExamAnalytics>(`/analytics/exams/${examId}`);
}
