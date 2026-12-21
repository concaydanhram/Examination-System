import { Card } from '../../../../components/ui/Card';
import { Badge } from '../../../../components/Badge/Badge';
import { Button } from '../../../../components/ui/Button';
import { ScoreRing } from '../ScoreRing/ScoreRing';
import type { ExamResultSummary } from '../../../../types';

interface ResultCardProps {
  result: ExamResultSummary;
  showStudentName?: boolean;
  onViewAnalysis?: (result: ExamResultSummary) => void;
  onViewCertificate?: (result: ExamResultSummary) => void;
}

export function ResultCard({
  result,
  showStudentName = false,
  onViewAnalysis,
  onViewCertificate,
}: ResultCardProps) {
  const formatTimeUsed = (seconds: number) => {
    const mins = Math.floor((seconds || 0) / 60);
    const secs = (seconds || 0) % 60;
    return `${mins}m ${secs}s`;
  };

  return (
    <Card className="transition-shadow hover:shadow-md">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div className="flex items-center gap-4">
          <ScoreRing
            percentage={result.pct}
            size={84}
            strokeWidth={8}
            sublabel={`Grade ${result.grade}`}
          />
          <div>
            <div className="flex flex-wrap items-center gap-2">
              <h3 className="font-display text-[15px] font-bold text-foreground">
                {result.examTitle}
              </h3>
              <Badge cls={result.pass ? 'b-green' : 'b-red'}>
                {result.pass ? 'PASS' : 'FAIL'}
              </Badge>
              {result.isFinalExam && <Badge cls="b-purple">Final Exam</Badge>}
            </div>

            {showStudentName && (
              <div className="mt-0.5 text-[12px] font-medium text-foreground/80">
                Student: {result.studentName}
              </div>
            )}

            <div className="mt-1 flex flex-wrap gap-x-3 gap-y-1 text-[12px] text-muted">
              <span>
                Score: <strong className="text-foreground">{result.total}/{result.maxTotal}</strong>
              </span>
              <span>Mode: {String(result.mode || 'mcq').toUpperCase()}</span>
              <span>Time: {formatTimeUsed(result.timeUsed)}</span>
              {result.date && <span>Date: {result.date}</span>}
            </div>

            <div className="mt-2 flex flex-wrap gap-1.5">
              {result.mcqScore > 0 && <Badge cls="b-blue">MCQ: {result.mcqScore}</Badge>}
              {result.codeScore > 0 && <Badge cls="b-green">Code: {result.codeScore}</Badge>}
              {result.sqlScore > 0 && <Badge cls="b-yellow">SQL: {result.sqlScore}</Badge>}
              {result.webScore > 0 && <Badge cls="b-purple">Web: {result.webScore}</Badge>}
              {result.tabCount > 0 && <Badge cls="b-red">Tab switches: {result.tabCount}</Badge>}
            </div>
          </div>
        </div>

        <div className="flex shrink-0 flex-wrap gap-2">
          {onViewAnalysis && (
            <Button variant="secondary" size="sm" onClick={() => onViewAnalysis(result)}>
              View Analysis
            </Button>
          )}
          {onViewCertificate && result.certificateIssued && (
            <Button variant="primary" size="sm" onClick={() => onViewCertificate(result)}>
              Certificate
            </Button>
          )}
        </div>
      </div>
    </Card>
  );
}

export default ResultCard;
