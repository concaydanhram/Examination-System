package com.testnexus.module5_grading.service;
import com.testnexus.module2_exam.service.ExamService;
import com.testnexus.module3_taking.service.Judge0Service;
import com.testnexus.module3_taking.service.SqlSandboxService;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.testnexus.module2_exam.dto.ExamDto;
import com.testnexus.module2_exam.entity.Exam;
import com.testnexus.module2_exam.entity.Question;
import com.testnexus.module2_exam.entity.QuestionOption;
import com.testnexus.module2_exam.entity.SqlMetadata;
import com.testnexus.module2_exam.repository.QuestionOptionRepository;
import com.testnexus.module2_exam.repository.QuestionRepository;
import com.testnexus.module3_taking.util.ShuffleUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Automatic grading engine for Module 5 (Grading, Results & Analytics).
 *
 * Handles:
 *  - MCQ auto-grading with optional negative marking & option shuffle reversal
 *  - Coding evaluation via Judge0Service (Module 3)
 *  - SQL evaluation via SqlSandboxService (Module 3)
 *  - WebDev score aggregation
 *  - Letter grade & pass/fail computation
 */
@Service
public class GradingService {

    private static final Logger log = LoggerFactory.getLogger(GradingService.class);

    private final QuestionRepository questionRepository;
    private final QuestionOptionRepository questionOptionRepository;
    private final ObjectMapper objectMapper;
    private final SqlSandboxService sqlSandboxService;
    private final Judge0Service judge0Service;

    public GradingService(
            QuestionRepository questionRepository,
            QuestionOptionRepository questionOptionRepository,
            ObjectMapper objectMapper,
            SqlSandboxService sqlSandboxService,
            Judge0Service judge0Service
    ) {
        this.questionRepository = questionRepository;
        this.questionOptionRepository = questionOptionRepository;
        this.objectMapper = objectMapper;
        this.sqlSandboxService = sqlSandboxService;
        this.judge0Service = judge0Service;
    }

    public static class GradingResult {
        public int mcqScore, codingScore, sqlScore, webScore, totalScore, maxScore;
        public double percentage;
        public boolean passed;
        public String grade;
        public Map<String, Object> executionDetails;
    }

    /**
     * Full submission grading entry point used by ExamService.submit (Module 2).
     */
    public GradingResult grade(Exam exam, ExamDto.SubmitRequest submission, Long studentId) {
        List<Long> mcqIds = ShuffleUtil.resolveShownIds(studentId, parseIdsJson(exam.getMcqQuestionIds()), exam.getRandomizeMcqCount());
        List<Long> codingIds = ShuffleUtil.resolveShownIds(studentId, parseIdsJson(exam.getCodingQuestionIds()), exam.getRandomizeCodingCount());

        GradingResult result = new GradingResult();
        result.executionDetails = new HashMap<>();
        result.mcqScore = gradeMcqSubmission(exam, submission, studentId, mcqIds);
        result.codingScore = gradeCodingSubmission(submission, codingIds, result.executionDetails);
        result.sqlScore = gradeSqlSubmission(exam, submission, result.executionDetails);
        result.webScore = gradeWebSubmission(exam, submission, result.executionDetails);
        result.totalScore = result.mcqScore + result.codingScore + result.sqlScore + result.webScore;
        result.maxScore = sumMarks(mcqIds) + sumMarks(codingIds)
                + sumMarks(parseIdsJson(exam.getSqlQuestionIds()))
                + sumMarks(parseIdsJson(exam.getWebDevQuestionIds()));
        result.percentage = result.maxScore > 0
                ? roundTwoDecimals((double) result.totalScore * 100.0 / result.maxScore)
                : 0.0;
        double passThreshold = resolvePassingPercentage(exam, result.maxScore);
        result.passed = result.percentage >= passThreshold;
        result.grade = computeGrade(result.percentage);
        return result;
    }

    private int gradeMcqSubmission(Exam exam, ExamDto.SubmitRequest submission, Long studentId, List<Long> mcqIds) {
        if (submission.getMcqAnswers() == null) return 0;
        double rawScore = 0.0;
        for (Long qId : mcqIds) {
            Integer selected = submission.getMcqAnswers().get(String.valueOf(qId));
            if (selected == null) continue;
            var qOpt = questionRepository.findById(qId);
            if (qOpt.isEmpty()) continue;
            Question q = qOpt.get();
            List<QuestionOption> options = questionOptionRepository.findByQuestionIdOrderById(qId);
            if (options.isEmpty()) continue;
            if (exam.isRandomizeOpts()) {
                selected = ShuffleUtil.toOriginalIndex(studentId, qId, options.size(), selected);
            }
            if (selected >= 0 && selected < options.size()) {
                if (options.get(selected).isCorrect()) {
                    rawScore += q.getMarks();
                } else if (exam.isNegativeMarking() && exam.getNegativeMarkPercent() > 0) {
                    rawScore -= q.getMarks() * (exam.getNegativeMarkPercent() / 100.0);
                }
            }
        }
        return (int) Math.max(0, Math.round(rawScore));
    }

    private int gradeCodingSubmission(ExamDto.SubmitRequest submission, List<Long> codingIds, Map<String, Object> executionDetails) {
        if (submission.getCodeResults() == null) return 0;
        int score = 0;
        for (Long qId : codingIds) {
            ExamDto.CodeResult cr = submission.getCodeResults().get(String.valueOf(qId));
            if (cr == null) continue;
            var qOpt = questionRepository.findById(qId);
            if (qOpt.isEmpty()) continue;
            Question q = qOpt.get();
            String sourceCode = cr.getSourceCode();
            int languageId = cr.getLanguageId();
            if (sourceCode == null || sourceCode.isBlank() || languageId == 0) continue;
            Judge0Service.JudgeResponse jr = judge0Service.runCodeForGrading(qId, sourceCode, languageId);
            int totalTestCases = jr.total();
            int passedTestCases = jr.passed();
            if (totalTestCases > 0) {
                score += (int) Math.round(passedTestCases * ((double) q.getMarks() / totalTestCases));
            }
            Map<String, Object> detail = new HashMap<>();
            detail.put("passed", passedTestCases);
            detail.put("total", totalTestCases);
            detail.put("results", jr.results());
            executionDetails.put(String.valueOf(qId), detail);
        }
        return score;
    }

    private int gradeSqlSubmission(Exam exam, ExamDto.SubmitRequest submission, Map<String, Object> executionDetails) {
        if (submission.getSqlQueries() == null) return 0;
        int score = 0;
        for (Long qId : parseIdsJson(exam.getSqlQuestionIds())) {
            String query = submission.getSqlQueries().get(String.valueOf(qId));
            if (query == null || query.isBlank()) continue;
            var qOpt = questionRepository.findById(qId);
            if (qOpt.isEmpty()) continue;
            Question q = qOpt.get();
            SqlMetadata sqlMeta = q.getSqlMetadata();
            SqlSandboxService.SqlGrade grade = sqlSandboxService.grade(
                    sqlMeta != null ? sqlMeta.getSeedDataSql() : null,
                    sqlMeta != null ? sqlMeta.getExpectedOutputJson() : null, query);
            if (grade.totalRows() > 0) {
                score += (int) Math.round(grade.matchedRows() * ((double) q.getMarks() / grade.totalRows()));
            }
            Map<String, Object> detail = new HashMap<>();
            detail.put("matchedRows", grade.matchedRows());
            detail.put("totalRows", grade.totalRows());
            detail.put("allMatch", grade.allMatch());
            detail.put("error", grade.error());
            executionDetails.put(String.valueOf(qId), detail);
        }
        return score;
    }

    private int gradeWebSubmission(Exam exam, ExamDto.SubmitRequest submission, Map<String, Object> executionDetails) {
        if (submission.getWebResults() == null) return 0;
        int score = 0;
        for (Long qId : parseIdsJson(exam.getWebDevQuestionIds())) {
            ExamDto.WebDevResult wr = submission.getWebResults().get(String.valueOf(qId));
            if (wr == null) continue;
            var qOpt = questionRepository.findById(qId);
            if (qOpt.isEmpty()) continue;
            boolean hasContent = (wr.getHtml() != null && !wr.getHtml().isBlank())
                    || (wr.getCss() != null && !wr.getCss().isBlank())
                    || (wr.getJs() != null && !wr.getJs().isBlank());
            if (hasContent) score += qOpt.get().getMarks();
            Map<String, Object> detail = new HashMap<>();
            detail.put("hasContent", hasContent);
            detail.put("htmlLength", wr.getHtml() != null ? wr.getHtml().length() : 0);
            detail.put("cssLength", wr.getCss() != null ? wr.getCss().length() : 0);
            detail.put("jsLength", wr.getJs() != null ? wr.getJs().length() : 0);
            executionDetails.put(String.valueOf(qId), detail);
        }
        return score;
    }

    private int sumMarks(List<Long> ids) {
        return ids.stream().flatMap(id -> questionRepository.findById(id).stream()).mapToInt(Question::getMarks).sum();
    }

    private List<Long> parseIdsJson(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<List<Long>>() {});
        } catch (Exception e) {
            log.warn("Failed to parse IDs as JSON, falling back to parseIdList: {}", json);
            return parseIdList(json);
        }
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
