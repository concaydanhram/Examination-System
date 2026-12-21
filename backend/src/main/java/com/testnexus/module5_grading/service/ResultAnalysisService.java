package com.testnexus.module5_grading.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.testnexus.module5_grading.dto.ResultAnalysisDto;
import com.testnexus.module2_exam.entity.Exam;
import com.testnexus.module5_grading.entity.ExamResult;
import com.testnexus.module2_exam.entity.Question;
import com.testnexus.module2_exam.entity.QuestionOption;
import com.testnexus.module5_grading.repository.ExamResultRepository;
import com.testnexus.module2_exam.repository.QuestionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Computes real, server-side per-question, subject-wise, difficulty-wise,
 * timing, ranking, and peer-comparison analytics backing ExamAnalysis.tsx.
 */
@Service
public class ResultAnalysisService {

    private final ExamResultRepository examResultRepository;
    private final QuestionRepository questionRepository;
    private final GradingService gradingService;
    private final ObjectMapper objectMapper;

    public ResultAnalysisService(
            ExamResultRepository examResultRepository,
            QuestionRepository questionRepository,
            GradingService gradingService,
            ObjectMapper objectMapper
    ) {
        this.examResultRepository = examResultRepository;
        this.questionRepository = questionRepository;
        this.gradingService = gradingService;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public ResultAnalysisDto.Response analyzeResult(Long resultId) {
        ExamResult result = examResultRepository.findById(resultId)
                .orElseThrow(() -> new NoSuchElementException("ExamResult not found with id: " + resultId));
        Exam exam = result.getExam();
        List<ExamResult> peers = examResultRepository.findByExamId(exam.getId()).stream()
                .filter(r -> !r.isNotAttempted())
                .sorted(Comparator.comparingDouble(ExamResult::getPercentage).reversed())
                .collect(Collectors.toList());

        Map<Long, Integer> mcqAnswers = parseIntMap(result.getMcqAnswersSnapshot());
        Map<Long, Integer> questionTimes = parseIntMap(result.getQuestionTimesSnapshot());

        List<Long> mcqIds = gradingService.parseIdList(exam.getMcqQuestionIds());
        List<ResultAnalysisDto.QuestionReview> reviews = new ArrayList<>();
        List<ResultAnalysisDto.QuestionTime> perQuestionTimes = new ArrayList<>();
        Map<String, ResultAnalysisDto.SubjectBreakdown> subjectMap = new LinkedHashMap<>();
        Map<String, ResultAnalysisDto.DifficultyBreakdown> difficultyMap = new LinkedHashMap<>();

        int correct = 0;
        int wrong = 0;
        int skipped = 0;

        for (int i = 0; i < mcqIds.size(); i++) {
            Long qId = mcqIds.get(i);
            Question q = questionRepository.findById(qId).orElse(null);
            if (q == null) continue;

            List<QuestionOption> sortedOpts = new ArrayList<>(q.getOptions() != null ? q.getOptions() : Collections.emptyList());
            sortedOpts.sort(Comparator.comparingInt(QuestionOption::getDisplayOrder));
            List<String> optionTexts = sortedOpts.stream().map(QuestionOption::getOptionText).collect(Collectors.toList());

            Integer correctIndex = gradingService.findCorrectOptionIndex(q);
            Integer selectedIndex = mcqAnswers.get(qId);
            String status;
            if (selectedIndex == null || selectedIndex < 0) {
                status = "skipped";
                skipped++;
            } else if (correctIndex != null && correctIndex.equals(selectedIndex)) {
                status = "correct";
                correct++;
            } else {
                status = "wrong";
                wrong++;
            }

            String subject = q.getTopic() != null ? q.getTopic() : "General";
            String difficulty = q.getDifficulty() != null ? q.getDifficulty().name() : "Medium";
            int marks = Math.max(1, q.getMarks());
            Integer qTime = questionTimes.get(qId);

            // Question review row
            ResultAnalysisDto.QuestionReview qr = new ResultAnalysisDto.QuestionReview();
            qr.questionId = qId;
            qr.index = i + 1;
            qr.questionText = q.getQuestionText();
            qr.options = optionTexts;
            qr.correctIndex = correctIndex;
            qr.selectedIndex = selectedIndex;
            qr.status = status;
            qr.subject = subject;
            qr.difficulty = difficulty;
            qr.marks = marks;
            qr.timeSeconds = qTime;
            reviews.add(qr);

            if (qTime != null) {
                ResultAnalysisDto.QuestionTime qt = new ResultAnalysisDto.QuestionTime();
                qt.questionId = qId;
                qt.index = i + 1;
                qt.seconds = qTime;
                qt.status = status;
                perQuestionTimes.add(qt);
            }

            // Subject aggregation
            ResultAnalysisDto.SubjectBreakdown sb = subjectMap.computeIfAbsent(subject, k -> {
                ResultAnalysisDto.SubjectBreakdown s = new ResultAnalysisDto.SubjectBreakdown();
                s.subject = k;
                return s;
            });
            sb.total++;
            sb.totalMarks += marks;
            if ("correct".equals(status)) {
                sb.correct++;
                sb.marks += marks;
            } else if ("wrong".equals(status)) {
                sb.wrong++;
            } else {
                sb.skipped++;
            }

            // Difficulty aggregation
            ResultAnalysisDto.DifficultyBreakdown db = difficultyMap.computeIfAbsent(difficulty, k -> {
                ResultAnalysisDto.DifficultyBreakdown d = new ResultAnalysisDto.DifficultyBreakdown();
                d.difficulty = k;
                return d;
            });
            db.total++;
            if ("correct".equals(status)) db.correct++;
            else if ("wrong".equals(status)) db.wrong++;
            else db.skipped++;
        }

        int totalQuestions = reviews.size();
        for (ResultAnalysisDto.SubjectBreakdown sb : subjectMap.values()) {
            sb.accuracyPct = sb.total > 0 ? GradingService.roundTwoDecimals((sb.correct * 100.0) / sb.total) : 0.0;
            sb.estimatedTimeSeconds = totalQuestions > 0
                    ? (int) Math.round((double) result.getTimeUsedSeconds() * sb.total / totalQuestions)
                    : 0;
        }
        for (ResultAnalysisDto.DifficultyBreakdown db : difficultyMap.values()) {
            db.accuracyPct = db.total > 0 ? GradingService.roundTwoDecimals((db.correct * 100.0) / db.total) : 0.0;
        }

        // Exam statistics & peer comparison
        ResultAnalysisDto.ExamStatistics stats = buildExamStatistics(peers);
        ResultAnalysisDto.Comparison comparison = buildComparison(result, stats);

        // Ranking & percentile
        Integer rank = null;
        Integer percentile = null;
        Integer branchRank = null;
        Integer branchTotal = null;
        String studentBranch = result.getStudent() != null ? result.getStudent().getBranch() : null;

        for (int i = 0; i < peers.size(); i++) {
            if (Objects.equals(peers.get(i).getId(), result.getId())) {
                rank = i + 1;
                break;
            }
        }
        if (rank != null && !peers.isEmpty()) {
            percentile = (int) Math.round(((peers.size() - rank + 1) * 100.0) / peers.size());
        }
        if (studentBranch != null && !studentBranch.isBlank()) {
            List<ExamResult> branchPeers = peers.stream()
                    .filter(r -> r.getStudent() != null && studentBranch.equalsIgnoreCase(r.getStudent().getBranch()))
                    .collect(Collectors.toList());
            branchTotal = branchPeers.size();
            for (int i = 0; i < branchPeers.size(); i++) {
                if (Objects.equals(branchPeers.get(i).getId(), result.getId())) {
                    branchRank = i + 1;
                    break;
                }
            }
        }

        // Assemble response
        ResultAnalysisDto.Response resp = new ResultAnalysisDto.Response();

        ResultAnalysisDto.ExamSummary summary = new ResultAnalysisDto.ExamSummary();
        summary.examTitle = result.getExamTitle();
        summary.mode = result.getMode();
        summary.submittedAt = result.getSubmittedAt();
        summary.totalQuestions = totalQuestions;
        summary.maxMarks = result.getMaxScore();
        summary.passMarks = (int) Math.round(gradingService.resolvePassingPercentage(exam, result.getMaxScore()) * result.getMaxScore() / 100.0);
        summary.submitReason = result.getSubmitReason();
        summary.isFinalExam = result.isFinalExam();
        summary.passed = result.isPassed();
        resp.summary = summary;

        ResultAnalysisDto.Overall overall = new ResultAnalysisDto.Overall();
        overall.correct = correct;
        overall.wrong = wrong;
        overall.skipped = skipped;
        overall.accuracyPct = (correct + wrong) > 0
                ? GradingService.roundTwoDecimals((correct * 100.0) / (correct + wrong))
                : 0.0;
        overall.timeUsedSeconds = result.getTimeUsedSeconds();
        overall.grade = result.getGrade();
        overall.percentage = result.getPercentage();
        overall.rank = rank;
        overall.totalStudents = peers.size();
        overall.percentile = percentile;
        overall.branchRank = branchRank;
        overall.branchTotal = branchTotal;
        resp.overall = overall;

        resp.subjects = new ArrayList<>(subjectMap.values());
        resp.difficulty = new ArrayList<>(difficultyMap.values());

        int allowedSeconds = exam.getDuration() * 60;
        ResultAnalysisDto.TimeManagement tm = new ResultAnalysisDto.TimeManagement();
        tm.allowedSeconds = allowedSeconds;
        tm.usedSeconds = result.getTimeUsedSeconds();
        tm.savedSeconds = Math.max(0, allowedSeconds - result.getTimeUsedSeconds());
        tm.avgPerQuestionSeconds = totalQuestions > 0 ? result.getTimeUsedSeconds() / totalQuestions : 0;
        tm.perQuestion = perQuestionTimes;
        resp.time = tm;

        resp.insights = buildInsights(resp.subjects, tm, overall, skipped);
        resp.comparison = comparison;
        resp.questionReview = reviews;
        resp.examStatistics = stats;
        return resp;
    }

    private ResultAnalysisDto.ExamStatistics buildExamStatistics(List<ExamResult> peers) {
        ResultAnalysisDto.ExamStatistics stats = new ResultAnalysisDto.ExamStatistics();
        stats.appeared = peers.size();
        if (peers.isEmpty()) return stats;

        int passed = 0;
        double sum = 0.0;
        double max = Double.NEGATIVE_INFINITY;
        double min = Double.POSITIVE_INFINITY;

        for (ExamResult r : peers) {
            if (r.isPassed()) passed++;
            double p = r.getPercentage();
            sum += p;
            if (p > max) max = p;
            if (p < min) min = p;
        }
        stats.passedCount = passed;
        stats.failedCount = peers.size() - passed;
        stats.passRate = GradingService.roundTwoDecimals((passed * 100.0) / peers.size());
        stats.classAveragePct = GradingService.roundTwoDecimals(sum / peers.size());
        stats.highestPct = GradingService.roundTwoDecimals(max);
        stats.lowestPct = GradingService.roundTwoDecimals(min);
        return stats;
    }

    private ResultAnalysisDto.Comparison buildComparison(ExamResult result, ResultAnalysisDto.ExamStatistics stats) {
        ResultAnalysisDto.Comparison c = new ResultAnalysisDto.Comparison();
        c.you = result.getPercentage();
        if (stats.appeared > 0) {
            c.classAverage = stats.classAveragePct;
            c.topPerformer = stats.highestPct;
            c.vsClassAverage = GradingService.roundTwoDecimals(c.you - c.classAverage);
            c.vsTopPerformer = GradingService.roundTwoDecimals(c.you - c.topPerformer);
        }
        return c;
    }

    private ResultAnalysisDto.Insights buildInsights(
            List<ResultAnalysisDto.SubjectBreakdown> subjects,
            ResultAnalysisDto.TimeManagement tm,
            ResultAnalysisDto.Overall overall,
            int skipped
    ) {
        ResultAnalysisDto.Insights ins = new ResultAnalysisDto.Insights();
        ins.strengths = new ArrayList<>();
        ins.weaknesses = new ArrayList<>();
        ins.timeInsights = new ArrayList<>();
        ins.recommendations = new ArrayList<>();

        for (ResultAnalysisDto.SubjectBreakdown s : subjects) {
            if (s.accuracyPct >= 75.0) {
                ins.strengths.add("Strong mastery in " + s.subject + " (" + s.accuracyPct + "% accuracy).");
            } else if (s.accuracyPct < 50.0) {
                ins.weaknesses.add("Needs improvement in " + s.subject + " (" + s.accuracyPct + "% accuracy).");
                ins.recommendations.add("Review core concepts and practice more questions on " + s.subject + ".");
            }
        }
        if (ins.strengths.isEmpty() && overall.percentage >= 50.0) {
            ins.strengths.add("Solid overall performance with " + overall.percentage + "%.");
        }
        if (skipped > 0) {
            ins.recommendations.add("You skipped " + skipped + " question(s). Attempt all questions when there is no negative marking.");
        }
        if (tm.savedSeconds > tm.allowedSeconds * 0.3 && tm.allowedSeconds > 0) {
            ins.timeInsights.add("Finished early with " + (tm.savedSeconds / 60) + " min remaining — take time to double-check answers.");
        } else if (tm.allowedSeconds > 0 && tm.usedSeconds >= tm.allowedSeconds * 0.95) {
            ins.timeInsights.add("Used nearly all allotted time — practice pacing per question.");
        } else {
            ins.timeInsights.add("Good pacing at ~" + tm.avgPerQuestionSeconds + "s per question.");
        }
        return ins;
    }

    private Map<Long, Integer> parseIntMap(String json) {
        if (json == null || json.isBlank()) return Collections.emptyMap();
        try {
            Map<String, Integer> raw = objectMapper.readValue(json, new TypeReference<Map<String, Integer>>() {});
            Map<Long, Integer> result = new HashMap<>();
            for (Map.Entry<String, Integer> entry : raw.entrySet()) {
                try {
                    result.put(Long.parseLong(entry.getKey()), entry.getValue());
                } catch (NumberFormatException ignored) {
                }
            }
            return result;
        } catch (Exception e) {
            return Collections.emptyMap();
        }
    }
}
