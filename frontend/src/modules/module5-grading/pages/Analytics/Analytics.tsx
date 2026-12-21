import { useEffect, useState } from 'react';
import { useAuth } from '../../../module1-auth/context/AuthContext';
import {
  fetchDashboardStats,
  fetchExamAnalyticsFull,
} from '../../services/analyticsService';
import StatCard from '../../../../components/StatCard/StatCard';
import { Card } from '../../../../components/ui/Card';
import { Badge } from '../../../../components/Badge/Badge';
import { getErrorMessage } from '../../../../utils/helpers';
import type { DashboardStats, FullExamAnalytics } from '../../../../types';

export default function Analytics() {
  const { state } = useAuth();
  const exams = state.exams || [];
  const [selectedExamId, setSelectedExamId] = useState<string>('');
  const [platform, setPlatform] = useState<DashboardStats | null>(null);
  const [examAnalytics, setExamAnalytics] = useState<FullExamAnalytics | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    (async () => {
      try {
        setLoading(true);
        const stats = await fetchDashboardStats();
        if (active) setPlatform(stats);
      } catch (err) {
        if (active) setError(getErrorMessage(err, 'Failed to load analytics summary.'));
      } finally {
        if (active) setLoading(false);
      }
    })();
    return () => { active = false; };
  }, []);

  useEffect(() => {
    if (!selectedExamId) {
      setExamAnalytics(null);
      return;
    }
    let active = true;
    (async () => {
      try {
        setError(null);
        const data = await fetchExamAnalyticsFull(Number(selectedExamId));
        if (active) setExamAnalytics(data);
      } catch (err) {
        if (active) setError(getErrorMessage(err, 'Failed to load exam analytics.'));
      }
    })();
    return () => { active = false; };
  }, [selectedExamId]);

  const maxBucket = (map: Record<string, number>) =>
    Math.max(1, ...Object.values(map || {}));

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="font-display text-2xl font-bold text-foreground">Analytics Dashboard</h1>
          <p className="text-sm text-muted">Track pass rates, score distributions, and question difficulty.</p>
        </div>
        <select
          value={selectedExamId}
          onChange={(e) => setSelectedExamId(e.target.value)}
          className="rounded-xl border border-line bg-surface px-3 py-2 text-sm text-foreground"
        >
          <option value="">Platform Overview</option>
          {exams.map((ex) => (
            <option key={ex.id} value={ex.id}>{ex.title}</option>
          ))}
        </select>
      </div>

      {error && (
        <div className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          {error}
        </div>
      )}

      {loading && !platform ? (
        <div className="py-12 text-center text-sm text-muted">Loading analytics...</div>
      ) : platform && !examAnalytics ? (
        <>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <StatCard icon="📚" label="Total Exams" value={platform.totalExams} color="#0284c7" />
            <StatCard icon="👥" label="Total Students" value={platform.totalStudents} color="#7c3aed" />
            <StatCard icon="📄" label="Total Submissions" value={platform.totalSubmissions} color="#d97706" />
            <StatCard icon="🎯" label="Overall Pass Rate" value={`${platform.overallPassRate}%`} color="#16a34a" />
          </div>

          <Card>
            <h2 className="font-display text-base font-bold text-foreground mb-3">Recent Submissions</h2>
            {platform.recentSubmissions.length === 0 ? (
              <div className="py-6 text-center text-sm text-muted">No submissions recorded yet.</div>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead className="border-b border-line text-xs uppercase text-muted">
                    <tr>
                      <th className="py-2 pr-3">Student</th>
                      <th className="py-2 pr-3">Exam</th>
                      <th className="py-2 pr-3">Percentage</th>
                      <th className="py-2 pr-3">Grade</th>
                      <th className="py-2">Status</th>
                    </tr>
                  </thead>
                  <tbody>
                    {platform.recentSubmissions.map((r) => (
                      <tr key={r.resultId} className="border-b border-line/60">
                        <td className="py-2 pr-3 font-medium">{r.studentName}</td>
                        <td className="py-2 pr-3 text-muted">{r.examTitle}</td>
                        <td className="py-2 pr-3 font-semibold">{r.percentage}%</td>
                        <td className="py-2 pr-3">{r.grade}</td>
                        <td className="py-2">
                          <Badge cls={r.passed ? 'b-green' : 'b-red'}>{r.passed ? 'PASS' : 'FAIL'}</Badge>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </Card>
        </>
      ) : examAnalytics ? (
        <>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <StatCard icon="📄" label="Submissions" value={examAnalytics.totalSubmissions} color="#0284c7" />
            <StatCard icon="📈" label="Average Score" value={`${examAnalytics.averagePercentage}%`} color="#7c3aed" />
            <StatCard icon="🎯" label="Pass Rate" value={`${examAnalytics.passRate}%`} color="#16a34a" />
            <StatCard icon="⚠️" label="Suspicious" value={examAnalytics.suspiciousSubmissions} color="#dc2626" />
          </div>

          <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
            <Card>
              <h2 className="font-display text-base font-bold text-foreground mb-3">Grade Distribution</h2>
              <div className="space-y-3">
                {Object.entries(examAnalytics.gradeDistribution).map(([grade, count]) => (
                  <div key={grade}>
                    <div className="flex justify-between text-xs mb-1">
                      <span className="font-semibold">Grade {grade}</span>
                      <span className="text-muted">{count} student(s)</span>
                    </div>
                    <div className="h-2.5 w-full overflow-hidden rounded-full bg-slate-200/70">
                      <div
                        className="h-full rounded-full bg-emerald-600"
                        style={{ width: `${(count / maxBucket(examAnalytics.gradeDistribution)) * 100}%` }}
                      />
                    </div>
                  </div>
                ))}
              </div>
            </Card>

            <Card>
              <h2 className="font-display text-base font-bold text-foreground mb-3">Score Histogram (%)</h2>
              <div className="space-y-3">
                {Object.entries(examAnalytics.scoreHistogram).map(([bucket, count]) => (
                  <div key={bucket}>
                    <div className="flex justify-between text-xs mb-1">
                      <span className="font-semibold">{bucket}%</span>
                      <span className="text-muted">{count} student(s)</span>
                    </div>
                    <div className="h-2.5 w-full overflow-hidden rounded-full bg-slate-200/70">
                      <div
                        className="h-full rounded-full bg-sky-600"
                        style={{ width: `${(count / maxBucket(examAnalytics.scoreHistogram)) * 100}%` }}
                      />
                    </div>
                  </div>
                ))}
              </div>
            </Card>
          </div>

          {examAnalytics.questionAnalytics.length > 0 && (
            <Card>
              <h2 className="font-display text-base font-bold text-foreground mb-3">Question Difficulty Analysis</h2>
              <div className="overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead className="border-b border-line text-xs uppercase text-muted">
                    <tr>
                      <th className="py-2 pr-3">Question ID</th>
                      <th className="py-2 pr-3">Correct</th>
                      <th className="py-2 pr-3">Wrong</th>
                      <th className="py-2 pr-3">Skipped</th>
                      <th className="py-2">Accuracy %</th>
                    </tr>
                  </thead>
                  <tbody>
                    {examAnalytics.questionAnalytics.map((qa) => (
                      <tr key={qa.questionId} className="border-b border-line/60">
                        <td className="py-2 pr-3 font-mono">#{qa.questionId}</td>
                        <td className="py-2 pr-3 text-emerald-700 font-semibold">{qa.correct}</td>
                        <td className="py-2 pr-3 text-red-600 font-semibold">{qa.wrong}</td>
                        <td className="py-2 pr-3 text-amber-600">{qa.skipped}</td>
                        <td className="py-2 font-semibold">{qa.percentage}%</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </Card>
          )}
        </>
      ) : null}
    </div>
  );
}

export { Analytics };
