import { useEffect, useMemo, useState } from 'react';
import { useAuth } from '../../../module1-auth/context/AuthContext';
import { fetchMyResults } from '../../services/resultService';
import { ResultCard } from '../../components/ResultCard/ResultCard';
import StatCard from '../../../../components/StatCard/StatCard';
import { Button } from '../../../../components/ui/Button';
import { getErrorMessage } from '../../../../utils/helpers';
import type { ExamResultSummary } from '../../../../types';

export default function MyResults() {
  const { state, dispatch } = useAuth();
  const [results, setResults] = useState<ExamResultSummary[]>(state.examHistory || []);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [filter, setFilter] = useState<'all' | 'pass' | 'fail'>('all');

  useEffect(() => {
    let active = true;
    (async () => {
      try {
        setLoading(true);
        const rows = await fetchMyResults();
        if (!active) return;
        setResults(rows);
        dispatch({ type: 'SET', payload: { examHistory: rows } });
      } catch (err) {
        if (active) setError(getErrorMessage(err, 'Failed to load your exam results.'));
      } finally {
        if (active) setLoading(false);
      }
    })();
    return () => { active = false; };
  }, [dispatch]);

  const filtered = useMemo(() => {
    if (filter === 'pass') return results.filter((r) => r.pass);
    if (filter === 'fail') return results.filter((r) => !r.pass);
    return results;
  }, [results, filter]);

  const avgPct = results.length
    ? Math.round((results.reduce((acc, r) => acc + r.pct, 0) / results.length) * 10) / 10
    : 0;
  const passedCount = results.filter((r) => r.pass).length;
  const certCount = results.filter((r) => r.certificateIssued).length;

  const openAnalysis = (res: ExamResultSummary) => {
    dispatch({
      type: 'SET',
      payload: { lastResult: res, lastAnalysis: null, page: 'examanalysis' },
    });
  };

  const openCertificate = () => {
    dispatch({ type: 'SET', payload: { page: 'mycertificates' } });
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="font-display text-2xl font-bold text-foreground">My Results</h1>
          <p className="text-sm text-muted">Review your exam history, scores, and detailed performance analysis.</p>
        </div>
        <div className="flex gap-2">
          {(['all', 'pass', 'fail'] as const).map((key) => (
            <Button
              key={key}
              size="sm"
              variant={filter === key ? 'primary' : 'secondary'}
              onClick={() => setFilter(key)}
            >
              {key === 'all' ? 'All' : key === 'pass' ? 'Passed' : 'Failed'}
            </Button>
          ))}
        </div>
      </div>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <StatCard icon="📝" label="Total Attempts" value={results.length} color="#0284c7" />
        <StatCard icon="✅" label="Passed Exams" value={passedCount} color="#16a34a" />
        <StatCard icon="📈" label="Average Score" value={`${avgPct}%`} color="#7c3aed" />
        <StatCard icon="🎓" label="Certificates" value={certCount} color="#d97706" />
      </div>

      {error && (
        <div className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          {error}
        </div>
      )}

      {loading ? (
        <div className="py-12 text-center text-sm text-muted">Loading your results...</div>
      ) : filtered.length === 0 ? (
        <div className="rounded-2xl border border-line bg-surface p-10 text-center">
          <div className="text-4xl">📋</div>
          <div className="mt-2 font-display text-base font-bold text-foreground">No results found</div>
          <div className="mt-1 text-sm text-muted">
            Complete an exam to see your score and detailed breakdown here.
          </div>
        </div>
      ) : (
        <div className="space-y-3">
          {filtered.map((res) => (
            <ResultCard
              key={res.id}
              result={res}
              onViewAnalysis={openAnalysis}
              onViewCertificate={openCertificate}
            />
          ))}
        </div>
      )}
    </div>
  );
}

export { MyResults };
