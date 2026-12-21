import { useEffect, useState } from 'react';
import { useAuth } from '../../../module1-auth/context/AuthContext';
import { fetchResultAnalysis } from '../../services/resultService';
import { ScoreRing } from '../../components/ScoreRing/ScoreRing';
import StatCard from '../../../../components/StatCard/StatCard';
import { Card } from '../../../../components/ui/Card';
import { Badge } from '../../../../components/Badge/Badge';
import { Button } from '../../../../components/ui/Button';
import { getErrorMessage } from '../../../../utils/helpers';
import type { ResultAnalysis } from '../../../../types';

export default function ExamAnalysis() {
  const { state, dispatch } = useAuth();
  const targetResult = state.lastResult || (state.examHistory && state.examHistory[0]) || null;
  const [analysis, setAnalysis] = useState<ResultAnalysis | null>(state.lastAnalysis || null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!targetResult?.id) return;
    let active = true;
    (async () => {
      try {
        setLoading(true);
        setError(null);
        const data = await fetchResultAnalysis(targetResult.id);
        if (!active) return;
        setAnalysis(data);
        dispatch({ type: 'SET', payload: { lastAnalysis: data } });
      } catch (err) {
        if (active) setError(getErrorMessage(err, 'Could not load detailed analysis.'));
      } finally {
        if (active) setLoading(false);
      }
    })();
    return () => { active = false; };
  }, [targetResult?.id, dispatch]);

  if (!targetResult) {
    return (
      <div className="rounded-2xl border border-line bg-surface p-10 text-center">
        <div className="text-4xl">📊</div>
        <div className="mt-2 font-display text-lg font-bold text-foreground">No exam selected</div>
        <p className="mt-1 text-sm text-muted">Open any result from My Results to inspect its analysis.</p>
        <div className="mt-4">
          <Button variant="primary" size="sm" onClick={() => dispatch({ type: 'SET', payload: { page: 'myresults' } })}>
            Go to My Results
          </Button>
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="font-display text-2xl font-bold text-foreground">Exam Analysis</h1>
          <p className="text-sm text-muted">{analysis?.summary?.examTitle || targetResult.examTitle}</p>
        </div>
        <Button variant="secondary" size="sm" onClick={() => dispatch({ type: 'SET', payload: { page: 'myresults' } })}>
          ← Back to My Results
        </Button>
      </div>

      {error && (
        <div className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          {error}
        </div>
      )}

      {loading && !analysis ? (
        <div className="py-12 text-center text-sm text-muted">Analyzing exam attempt...</div>
      ) : analysis ? (
        <>
          <div className="grid grid-cols-1 gap-4 lg:grid-cols-3">
            <Card className="flex items-center gap-5 lg:col-span-1">
              <ScoreRing
                percentage={analysis.overall.percentage}
                size={110}
                strokeWidth={10}
                sublabel={`Grade ${analysis.overall.grade}`}
              />
              <div>
                <Badge cls={analysis.summary.passed ? 'b-green' : 'b-red'}>
                  {analysis.summary.passed ? 'PASSED' : 'FAILED'}
                </Badge>
                <div className="mt-2 text-sm text-muted">
                  Accuracy: <strong className="text-foreground">{analysis.overall.accuracyPct}%</strong>
                </div>
                {analysis.overall.rank != null && (
                  <div className="text-sm text-muted">
                    Rank: <strong className="text-foreground">#{analysis.overall.rank}</strong> / {analysis.overall.totalStudents}
                  </div>
                )}
                {analysis.overall.percentile != null && (
                  <div className="text-sm text-muted">
                    Percentile: <strong className="text-foreground">{analysis.overall.percentile}%</strong>
                  </div>
                )}
              </div>
            </Card>

            <div className="grid grid-cols-2 gap-4 sm:grid-cols-4 lg:col-span-2">
              <StatCard icon="✅" label="Correct" value={analysis.overall.correct} color="#16a34a" />
              <StatCard icon="❌" label="Wrong" value={analysis.overall.wrong} color="#dc2626" />
              <StatCard icon="⏭️" label="Skipped" value={analysis.overall.skipped} color="#d97706" />
              <StatCard
                icon="⏱️"
                label="Time Used"
                value={`${Math.floor(analysis.time.usedSeconds / 60)}m`}
                color="#0284c7"
              />
            </div>
          </div>

          <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
            <Card>
              <h2 className="font-display text-base font-bold text-foreground mb-3">Subject Breakdown</h2>
              <div className="space-y-3">
                {analysis.subjects.map((s) => (
                  <div key={s.subject}>
                    <div className="flex justify-between text-xs mb-1">
                      <span className="font-medium text-foreground">{s.subject}</span>
                      <span className="text-muted">
                        {s.correct}/{s.total} correct ({s.accuracyPct}%)
                      </span>
                    </div>
                    <div className="h-2.5 w-full overflow-hidden rounded-full bg-slate-200/70">
                      <div
                        className="h-full rounded-full bg-sky-600 transition-all"
                        style={{ width: `${Math.min(100, s.accuracyPct)}%` }}
                      />
                    </div>
                  </div>
                ))}
              </div>
            </Card>

            <Card>
              <h2 className="font-display text-base font-bold text-foreground mb-3">Difficulty Breakdown</h2>
              <div className="space-y-3">
                {analysis.difficulty.map((d) => (
                  <div key={d.difficulty}>
                    <div className="flex justify-between text-xs mb-1">
                      <span className="font-medium text-foreground">{d.difficulty}</span>
                      <span className="text-muted">
                        {d.correct}/{d.total} correct ({d.accuracyPct}%)
                      </span>
                    </div>
                    <div className="h-2.5 w-full overflow-hidden rounded-full bg-slate-200/70">
                      <div
                        className="h-full rounded-full transition-all"
                        style={{
                          width: `${Math.min(100, d.accuracyPct)}%`,
                          backgroundColor: d.difficulty === 'Easy' ? '#16a34a' : d.difficulty === 'Hard' ? '#dc2626' : '#d97706',
                        }}
                      />
                    </div>
                  </div>
                ))}
              </div>
            </Card>
          </div>

          <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
            <Card>
              <h2 className="font-display text-base font-bold text-foreground mb-3">Peer Comparison</h2>
              <div className="grid grid-cols-3 gap-3 text-center">
                <div className="rounded-xl bg-sky-50 p-3">
                  <div className="text-xs text-muted">You</div>
                  <div className="font-display text-xl font-bold text-sky-700">{analysis.comparison.you}%</div>
                </div>
                <div className="rounded-xl bg-slate-50 p-3">
                  <div className="text-xs text-muted">Class Avg</div>
                  <div className="font-display text-xl font-bold text-slate-800">
                    {analysis.comparison.classAverage ?? '--'}%
                  </div>
                </div>
                <div className="rounded-xl bg-emerald-50 p-3">
                  <div className="text-xs text-muted">Top Score</div>
                  <div className="font-display text-xl font-bold text-emerald-700">
                    {analysis.comparison.topPerformer ?? '--'}%
                  </div>
                </div>
              </div>
            </Card>

            <Card>
              <h2 className="font-display text-base font-bold text-foreground mb-3">Insights & Recommendations</h2>
              <ul className="space-y-1.5 text-sm text-foreground/90">
                {analysis.insights.strengths.map((t, i) => <li key={`s-${i}`}>✅ {t}</li>)}
                {analysis.insights.weaknesses.map((t, i) => <li key={`w-${i}`}>⚠️ {t}</li>)}
                {analysis.insights.timeInsights.map((t, i) => <li key={`t-${i}`}>⏱️ {t}</li>)}
                {analysis.insights.recommendations.map((t, i) => <li key={`r-${i}`}>💡 {t}</li>)}
              </ul>
            </Card>
          </div>

          <Card>
            <h2 className="font-display text-base font-bold text-foreground mb-4">Question-by-Question Review</h2>
            <div className="space-y-3">
              {analysis.questionReview.map((q) => (
                <div key={q.questionId} className="rounded-xl border border-line p-4">
                  <div className="flex flex-wrap items-center justify-between gap-2 mb-2">
                    <div className="font-semibold text-sm text-foreground">
                      Q{q.index}. {q.questionText}
                    </div>
                    <div className="flex gap-1.5">
                      <Badge cls="b-blue">{q.subject}</Badge>
                      <Badge cls="b-yellow">{q.difficulty}</Badge>
                      <Badge cls={q.status === 'correct' ? 'b-green' : q.status === 'wrong' ? 'b-red' : 'b-purple'}>
                        {q.status.toUpperCase()}
                      </Badge>
                    </div>
                  </div>
                  <div className="grid grid-cols-1 gap-1.5 sm:grid-cols-2">
                    {q.options.map((opt, idx) => {
                      const isCorrect = idx === q.correctIndex;
                      const isSelected = idx === q.selectedIndex;
                      const cls = isCorrect
                        ? 'border-emerald-300 bg-emerald-50 text-emerald-900'
                        : isSelected && !isCorrect
                          ? 'border-red-300 bg-red-50 text-red-900'
                          : 'border-line bg-surface text-foreground/80';
                      return (
                        <div key={idx} className={`rounded-lg border px-3 py-1.5 text-xs ${cls}`}>
                          <strong>{String.fromCharCode(65 + idx)}.</strong> {opt}
                          {isCorrect && ' ✓'}
                          {isSelected && !isCorrect && ' (Your answer)'}
                        </div>
                      );
                    })}
                  </div>
                </div>
              ))}
            </div>
          </Card>
        </>
      ) : null}
    </div>
  );
}

export { ExamAnalysis };
