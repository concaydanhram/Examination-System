import { apiGet, apiGetBlob } from '../../../services/apiClient';
import type { ResultDto } from '../../../services/dto';
import { mapResultFromBackend } from '../../../services/mappers';
import type {
  ExamAnalytics,
  ExamResultSummary,
  ResultAnalysis,
} from '../../../types';

export interface LeaderboardEntry {
  rank: number;
  studentId: number;
  studentName: string;
  roll?: string | null;
  branch?: string | null;
  percentage: number;
  totalScore: number;
  maxScore: number;
  grade: string;
  passed: boolean;
  submittedAt?: string | null;
}

export interface LeaderboardResponse {
  examId?: number | null;
  examTitle: string;
  entries: LeaderboardEntry[];
  totalSubmissions: number;
}

export async function fetchMyResults(): Promise<ExamResultSummary[]> {
  const rows = await apiGet<ResultDto[]>('/results/my');
  return (rows || []).map(mapResultFromBackend);
}

export async function fetchAllResults(): Promise<ExamResultSummary[]> {
  const rows = await apiGet<ResultDto[]>('/results');
  return (rows || []).map(mapResultFromBackend);
}

export async function fetchResultsByExam(examId: number): Promise<ExamResultSummary[]> {
  const rows = await apiGet<ResultDto[]>(`/results/exam/${examId}`);
  return (rows || []).map(mapResultFromBackend);
}

/** Alias kept for ExamManagement (Module 2) compatibility. */
export const fetchExamResults = fetchResultsByExam;

export async function fetchResultsByStudent(studentId: number): Promise<ExamResultSummary[]> {
  const rows = await apiGet<ResultDto[]>(`/results/student/${studentId}`);
  return (rows || []).map(mapResultFromBackend);
}

export async function fetchResultById(resultId: number): Promise<ExamResultSummary> {
  const row = await apiGet<ResultDto>(`/results/${resultId}`);
  return mapResultFromBackend(row);
}

export async function fetchResultAnalysis(resultId: number): Promise<ResultAnalysis> {
  return apiGet<ResultAnalysis>(`/results/${resultId}/analysis`);
}

export async function fetchExamAnalytics(examId: number): Promise<ExamAnalytics> {
  return apiGet<ExamAnalytics>(`/analytics/exams/${examId}/summary`);
}

export async function fetchExamLeaderboard(examId: number, limit = 50): Promise<LeaderboardResponse> {
  return apiGet<LeaderboardResponse>(`/leaderboard/exam/${examId}?limit=${limit}`);
}

export async function fetchGlobalLeaderboard(limit = 20): Promise<LeaderboardResponse> {
  return apiGet<LeaderboardResponse>(`/leaderboard?limit=${limit}`);
}

export async function exportResultsCsv(examId?: number): Promise<Blob> {
  const path = examId ? `/results/export?examId=${examId}` : '/results/export';
  return apiGetBlob(path);
}
