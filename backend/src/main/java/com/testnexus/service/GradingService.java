package com.testnexus.service;

import com.testnexus.entity.Exam;
import com.testnexus.entity.Question;
import com.testnexus.entity.QuestionOption;
import com.testnexus.repository.QuestionRepository;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Automatic grading engine for Module 5 (Grading, Results & Analytics).
 *
 * Handles:
 *  - MCQ auto-grading with optional negative marking
 *  - Coding score aggregation from passed/total test-case evaluations
 *    (ready to receive output from Module 3's Judge0Service)
 *  - SQL score aggregation from query evaluation results
 *    (ready to receive output from Module 3's SqlSandboxService)
 *  - WebDev score aggregation
 *  - Letter grade & pass/fail computation
 */
@Service
public class GradingService {

    private final QuestionRepository questionRepository;

    public GradingService(QuestionRepository questionRepository) {
        this.questionRepository = questionRepository;
    }

    public static class GradeOutcome {
        public int mcqScore;
        public int codingScore;
        public int sqlScore;
        public int webScore;
        public int totalScore;
        public int maxScore;
        public double percentage;
        public boolean passed;
        public String grade;
        public int correctMcq;
        public int wrongMcq;
        public int skippedMcq;
    }

    public static class CodingEvaluation {
        public int passedTests;
        public int totalTests;

        public CodingEvaluation() {}
        public CodingEvaluation(int passedTests, int totalTests) {
            this.passedTests = passedTests;
            this.totalTests = totalTests;
        }
    }

    /**
     * Grades a full exam submission across MCQ, Coding, SQL, and WebDev sections.
     *
     * @param exam             exam configuration (negative marking, passing marks, question IDs)
     * @param mcqAnswers       map of questionId -> selected option displayOrder index
     * @param codingResults    map of questionId -> CodingEvaluation (from Judge0Service or client)
     * @param sqlPassedMap     map of questionId -> whether the SQL query matched expected output (from SqlSandboxService)
     * @param webSubmittedMap  map of questionId -> whether the WebDev task was submitted
     */
    public GradeOutcome gradeExam(
            Exam exam,
            Map<Long, Integer> mcqAnswers,
            Map<Long, CodingEvaluation> codingResults,
            Map<Long, Boolean> sqlPassedMap,
            Map<Long, Boolean> webSubmittedMap
    ) {
        GradeOutcome outcome = new GradeOutcome();
        int maxScore = 0;

        // 1. Grade MCQ questions
        List<Long> mcqIds = parseIdList(exam.getMcqQuestionIds());
        double rawMcqScore = 0.0;
        for (Long qId : mcqIds) {
            Question q = questionRepository.findById(qId).orElse(null);
            if (q == null) continue;
            int marks = Math.max(1, q.getMarks());
            maxScore += marks;

            Integer selected = mcqAnswers != null ? mcqAnswers.get(qId) : null;
            if (selected == null || selected < 0) {
                outcome.skippedMcq++;
                continue;
            }

            Integer correctIndex = findCorrectOptionIndex(q);
            if (correctIndex != null && correctIndex.equals(selected)) {
                rawMcqScore += marks;
                outcome.correctMcq++;
            } else {
                outcome.wrongMcq++;
                if (exam.isNegativeMarking() && exam.getNegativeMarkPercent() > 0) {
                    rawMcqScore -= marks * (exam.getNegativeMarkPercent() / 100.0);
                }
            }
        }
        outcome.mcqScore = (int) Math.max(0, Math.round(rawMcqScore));

        // 2. Aggregate Coding scores (proportional to passed test cases)
        List<Long> codingIds = parseIdList(exam.getCodingQuestionIds());
        double rawCodingScore = 0.0;
        for (Long qId : codingIds) {
            Question q = questionRepository.findById(qId).orElse(null);
            if (q == null) continue;
            int marks = Math.max(1, q.getMarks());
            maxScore += marks;

            CodingEvaluation eval = codingResults != null ? codingResults.get(qId) : null;
            if (eval != null && eval.totalTests > 0) {
                double ratio = Math.min(1.0, Math.max(0.0, (double) eval.passedTests / eval.totalTests));
                rawCodingScore += marks * ratio;
            }
        }
        outcome.codingScore = (int) Math.round(rawCodingScore);

        // 3. Aggregate SQL scores
        List<Long> sqlIds = parseIdList(exam.getSqlQuestionIds());
        int sqlScore = 0;
        for (Long qId : sqlIds) {
            Question q = questionRepository.findById(qId).orElse(null);
            if (q == null) continue;
            int marks = Math.max(1, q.getMarks());
            maxScore += marks;

            if (sqlPassedMap != null && Boolean.TRUE.equals(sqlPassedMap.get(qId))) {
                sqlScore += marks;
            }
        }
        outcome.sqlScore = sqlScore;

        // 4. Aggregate WebDev scores
        List<Long> webIds = parseIdList(exam.getWebDevQuestionIds());
        int webScore = 0;
        for (Long qId : webIds) {
            Question q = questionRepository.findById(qId).orElse(null);
            if (q == null) continue;
            int marks = Math.max(1, q.getMarks());
            maxScore += marks;

            if (webSubmittedMap != null && Boolean.TRUE.equals(webSubmittedMap.get(qId))) {
                webScore += marks;
            }
        }
        outcome.webScore = webScore;

        // 5. Compute totals, percentage, pass/fail, and letter grade
        outcome.maxScore = maxScore;
        outcome.totalScore = outcome.mcqScore + outcome.codingScore + outcome.sqlScore + outcome.webScore;
        outcome.percentage = maxScore > 0
                ? roundTwoDecimals((double) outcome.totalScore * 100.0 / maxScore)
                : 0.0;

        double passThreshold = resolvePassingPercentage(exam, maxScore);
        outcome.passed = outcome.percentage >= passThreshold;
        outcome.grade = computeGrade(outcome.percentage);

        return outcome;
    }

    /**
     * Convenience helper for letter grade calculation.
     */
    public String computeGrade(double percentage) {
        if (percentage >= 85.0) return "A";
        if (percentage >= 70.0) return "B";
        if (percentage >= 55.0) return "C";
        if (percentage >= 40.0) return "D";
        return "F";
    }

    /**
     * Resolves the passing percentage threshold from exam.passingMarks.
     * Falls back to 40% if passingMarks is not configured.
     */
    public double resolvePassingPercentage(Exam exam, int maxScore) {
        if (exam.getPassingMarks() <= 0) {
            return 40.0;
        }
        if (maxScore > 0 && exam.getPassingMarks() <= maxScore) {
            return (exam.getPassingMarks() * 100.0) / maxScore;
        }
        return Math.min(100.0, exam.getPassingMarks());
    }

    /**
     * Returns the displayOrder (or list index fallback) of the correct option for an MCQ question.
     */
    public Integer findCorrectOptionIndex(Question question) {
        List<QuestionOption> options = question.getOptions();
        if (options == null || options.isEmpty()) return null;

        List<QuestionOption> sorted = new ArrayList<>(options);
        sorted.sort(Comparator.comparingInt(QuestionOption::getDisplayOrder));
        for (int i = 0; i < sorted.size(); i++) {
            if (sorted.get(i).isCorrect()) {
                return i;
            }
        }
        return null;
    }

    /**
     * Parses a JSON array or comma-separated string of Long question IDs stored on Exam.
     */
    public List<Long> parseIdList(String raw) {
        if (raw == null || raw.isBlank()) return Collections.emptyList();
        String cleaned = raw.trim()
                .replace("[", "")
                .replace("]", "")
                .replace("\"", "")
                .replace(" ", "");
        if (cleaned.isEmpty()) return Collections.emptyList();

        List<Long> ids = new ArrayList<>();
        for (String token : cleaned.split(",")) {
            if (token.isBlank()) continue;
            try {
                ids.add(Long.parseLong(token.trim()));
            } catch (NumberFormatException ignored) {
                // Skip malformed entries gracefully
            }
        }
        return ids;
    }

    public static double roundTwoDecimals(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
