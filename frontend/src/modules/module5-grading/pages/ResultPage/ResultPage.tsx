import { useEffect, useMemo, useState } from 'react';
import { useAuth } from '../../../module1-auth/context/AuthContext';
import {
  exportResultsCsv,
  fetchAllResults,
  fetchExamLeaderboard,
  fetchResultsByExam,
  type LeaderboardResponse,
} from '../../services/resultService';
import { issueCertificate } from '../../services/certificateService';
import StatCard from '../../../../components/StatCard/StatCard';
import { Card } from '../../../../components/ui/Card';
import { Badge } from '../../../../components/Badge/Badge';
import { Button } from '../../../../components/ui/Button';
import { getErrorMessage } from '../../../../utils/helpers';
import type { ExamResultSummary } from '../../../../types';

export default function ResultPage() {
  const { state } = useAuth();
  const exams = state.exams || [];
  const [selectedExamId, setSelectedExamId] = useState<string>('all');
  const [results, setResults] = useState<ExamResultSummary[]>([]);
  const [leaderboard, setLeaderboard] = useState<LeaderboardResponse | null>(null);
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [issuingId, setIssuingId] = useState<number | null>(null);

  const loadData = async () => {
    try {
      setLoading(true);
      setError(null);
      if (selectedExamId === 'all') {
        const rows = await fetchAllResults();
        setResults(rows);
        setLeaderboard(null);
      } else {
        const id = Number(selectedExamId);
        const [rows, lb] = await Promise.all([
          fetchResultsByExam(id),
          fetchExamLeaderboard(id, 10),
        ]);
        setResults(rows);
        setLeaderboard(lb);
      }
    } catch (err) {
      setError(getErrorMessage(err, 'Failed to load results.'));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [selectedExamId]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    if (!q) return results;
    return results.filter(
      (r) =>
        r.studentName?.toLowerCase().includes(q) ||
        r.examTitle?.toLowerCase().includes(q) ||
        r.grade?.toLowerCase().includes(q),
    );
  }, [results, search]);

  const passCount = results.filter((r) => r.pass).length;
  const passRate = results.length ? Math.round((passCount * 1000) / results.length) / 10 : 0;
  const avgPct = results.length
    ? Math.round((results.reduce((a, r) => a + r.pct, 0) / results.length) * 10) / 10
    : 0;

  const handleExportCsv = async () => {
    try {
      const blob = await exportResultsCsv(selectedExamId === 'all' ? undefined : Number(selectedExamId));
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = selectedExamId === 'all' ? 'all-exam-results.csv' : `exam-${selectedExamId}-results.csv`;
      a.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      alert(getErrorMessage(err, 'Could not export CSV.'));
    }
  };

  const handleIssueCert = async (resultId: number) => {
    try {
      setIssuingId(resultId);
      await issueCertificate(resultId);
      await loadData();
    } catch (err) {
      alert(getErrorMessage(err, 'Could not issue certificate.'));
    } finally {
      setIssuingId(null);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="font-display text-2xl font-bold text-foreground">Exam Results</h1>
          <p className="text-sm text-muted">Inspect student scores, leaderboard standings, and export CSV reports.</p>
        </div>
        <Button variant="primary" size="sm" onClick={handleExportCsv}>
          Export CSV
        </Button>
      </div>

      <div className="flex flex-wrap gap-3">
        <select
          value={selectedExamId}
          onChange={(e) => setSelectedExamId(e.target.value)}
          className="rounded-xl border border-line bg-surface px-3 py-2 text-sm text-foreground"
        >
          <option value="all">All Exams</option>
          {exams.map((ex) => (
            <option key={ex.id} value={ex.id}>{ex.title}</option>
          ))}
        </select>
        <input
          type="text"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          placeholder="Search student, exam, or grade..."
          className="min-w-[220px] flex-1 rounded-xl border border-line bg-surface px-3 py-2 text-sm text-foreground"
        />
      </div>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <StatCard icon="📄" label="Submissions" value={results.length} color="#0284c7" />
        <StatCard icon="✅" label="Passed" value={passCount} color="#16a34a" />
        <StatCard icon="🎯" label="Pass Rate" value={`${passRate}%`} color="#7c3aed" />
        <StatCard icon="📊" label="Average Score" value={`${avgPct}%`} color="#d97706" />
      </div>

      {error && (
        <div className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">{error}</div>
      )}

      {leaderboard && leaderboard.entries.length > 0 && (
        <Card>
          <h2 className="font-display text-base font-bold text-foreground mb-3">
            Leaderboard — {leaderboard.examTitle}
          </h2>
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-line text-xs uppercase text-muted">
                <tr>
                  <th className="py-2 pr-3">Rank</th>
                  <th className="py-2 pr-3">Student</th>
                  <th className="py-2 pr-3">Score</th>
                  <th className="py-2 pr-3">Percentage</th>
                  <th className="py-2">Grade</th>
                </tr>
              </thead>
              <tbody>
                {leaderboard.entries.map((e) => (
                  <tr key={`${e.rank}-${e.studentId}`} className="border-b border-line/60">
                    <td className="py-2 pr-3 font-bold">#{e.rank}</td>
                    <td className="py-2 pr-3">{e.studentName}</td>
                    <td className="py-2 pr-3">{e.totalScore}/{e.maxScore}</td>
                    <td className="py-2 pr-3 font-semibold">{e.percentage}%</td>
                    <td className="py-2"><Badge cls={e.passed ? 'b-green' : 'b-red'}>{e.grade}</Badge></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </Card>
      )}

      <Card>
        <h2 className="font-display text-base font-bold text-foreground mb-3">All Submissions</h2>
        {loading ? (
          <div className="py-10 text-center text-sm text-muted">Loading results...</div>
        ) : filtered.length === 0 ? (
          <div className="py-10 text-center text-sm text-muted">No matching results found.</div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-line text-xs uppercase text-muted">
                <tr>
                  <th className="py-2 pr-3">Student</th>
                  <th className="py-2 pr-3">Exam</th>
                  <th className="py-2 pr-3">Score</th>
                  <th className="py-2 pr-3">%</th>
                  <th className="py-2 pr-3">Grade</th>
                  <th className="py-2 pr-3">Status</th>
                  <th className="py-2 pr-3">Tabs</th>
                  <th className="py-2">Certificate</th>
                </tr>
              </thead>
              <tbody>
                {filtered.map((r) => (
                  <tr key={r.id} className="border-b border-line/60">
                    <td className="py-2 pr-3 font-medium">{r.studentName}</td>
                    <td className="py-2 pr-3 text-muted">{r.examTitle}</td>
                    <td className="py-2 pr-3">{r.total}/{r.maxTotal}</td>
                    <td className="py-2 pr-3 font-semibold">{r.pct}%</td>
                    <td className="py-2 pr-3">{r.grade}</td>
                    <td className="py-2 pr-3">
                      <Badge cls={r.pass ? 'b-green' : 'b-red'}>{r.pass ? 'PASS' : 'FAIL'}</Badge>
                    </td>
                    <td className="py-2 pr-3">{r.tabCount}</td>
                    <td className="py-2">
                      {r.certificateIssued ? (
                        <Badge cls="b-blue">{r.certId || 'Issued'}</Badge>
                      ) : r.pass ? (
                        <Button
                          size="sm"
                          variant="secondary"
                          disabled={issuingId === r.id}
                          onClick={() => handleIssueCert(r.id)}
                        >
                          {issuingId === r.id ? 'Issuing…' : 'Issue'}
                        </Button>
                      ) : (
                        <span className="text-xs text-muted">—</span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>
    </div>
  );
}

export { ResultPage };
