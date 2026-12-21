import type {
  CodeResultSummary,
  Exam,
  Grade,
  WebDevResult,
} from '../../../types';

export interface AutoGradeOutput {
  mcqScore: number;
  codingScore: number;
  sqlScore: number;
  webScore: number;
  totalScore: number;
  maxScore: number;
  percentage: number;
  grade: Grade;
  passed: boolean;
  correctMcq: number;
  wrongMcq: number;
  skippedMcq: number;
}

export function computeLetterGrade(percentage: number): Grade {
  if (percentage >= 85) return 'A';
  if (percentage >= 70) return 'B';
  if (percentage >= 55) return 'C';
  if (percentage >= 40) return 'D';
  return 'F';
}

export function autoGradeSubmission(
  exam: Exam,
  mcqAnswers: Record<string, number>,
  codeResults: Record<string, CodeResultSummary> = {},
  sqlPassedMap: Record<string, boolean> = {},
  webResults: Record<string, WebDevResult> = {},
): AutoGradeOutput {
  let maxScore = 0;
  let rawMcq = 0;
  let correctMcq = 0;
  let wrongMcq = 0;
  let skippedMcq = 0;

  for (const q of exam.mcqQ || []) {
    const marks = Math.max(1, q.marks || 1);
    maxScore += marks;
    const selected = mcqAnswers[String(q.id)];
    if (selected === undefined || selected === null || selected < 0) {
      skippedMcq++;
      continue;
    }
    if (q.ans !== undefined && selected === q.ans) {
      rawMcq += marks;
      correctMcq++;
    } else {
      wrongMcq++;
      if (exam.negativeMarking && exam.negativeMarkPercent) {
        rawMcq -= marks * (exam.negativeMarkPercent / 100);
      }
    }
  }
  const mcqScore = Math.max(0, Math.round(rawMcq));

  let rawCoding = 0;
  for (const q of exam.codingP || []) {
    const marks = Math.max(1, q.marks || 1);
    maxScore += marks;
    const evalRes = codeResults[String(q.id)];
    if (evalRes && evalRes.total > 0) {
      const ratio = Math.min(1, Math.max(0, evalRes.passed / evalRes.total));
      rawCoding += marks * ratio;
    }
  }
  const codingScore = Math.round(rawCoding);

  let sqlScore = 0;
  for (const q of exam.sqlP || []) {
    const marks = Math.max(1, q.marks || 1);
    maxScore += marks;
    if (sqlPassedMap[String(q.id)]) {
      sqlScore += marks;
    }
  }

  let webScore = 0;
  for (const q of exam.webP || []) {
    const marks = Math.max(1, q.marks || 1);
    maxScore += marks;
    if (webResults[String(q.id)]?.submitted) {
      webScore += marks;
    }
  }

  const totalScore = mcqScore + codingScore + sqlScore + webScore;
  const percentage = maxScore > 0 ? Math.round((totalScore * 10000) / maxScore) / 100 : 0;

  let passThreshold = 40;
  if (exam.passingMarks && exam.passingMarks > 0) {
    passThreshold =
      maxScore > 0 && exam.passingMarks <= maxScore
        ? (exam.passingMarks * 100) / maxScore
        : Math.min(100, exam.passingMarks);
  }

  return {
    mcqScore,
    codingScore,
    sqlScore,
    webScore,
    totalScore,
    maxScore,
    percentage,
    grade: computeLetterGrade(percentage),
    passed: percentage >= passThreshold,
    correctMcq,
    wrongMcq,
    skippedMcq,
  };
}
