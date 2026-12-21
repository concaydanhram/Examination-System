package com.testnexus.module5_grading.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.testnexus.module5_grading.dto.ResultDto;
import com.testnexus.module2_exam.entity.Exam;
import com.testnexus.module5_grading.entity.ExamResult;
import com.testnexus.module1_auth.entity.User;
import com.testnexus.module2_exam.repository.ExamRepository;
import com.testnexus.module5_grading.repository.ExamResultRepository;
import com.testnexus.module2_exam.repository.QuestionRepository;
import com.testnexus.module1_auth.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * Computes platform-wide dashboard statistics and detailed per-exam analytics
 * (grade distribution, score histogram, pass/fail rates, proctoring metrics,
 * and per-question difficulty analysis).
 */
@Service
public class AnalyticsService {

    private final ExamResultRepository examResultRepository;
    private final ExamRepository examRepository;
    private final UserRepository userRepository;
    private final QuestionRepository questionRepository;
    private final GradingService gradingService;
    private final ObjectMapper objectMapper;

    public AnalyticsService(
            ExamResultRepository examResultRepository,
            ExamRepository examRepository,
            UserRepository userRepository,
            QuestionRepository questionRepository,
            GradingService gradingService,
            ObjectMapper objectMapper
    ) {
        this.examResultRepository = examResultRepository;
        this.examRepository = examRepository;
        this.userRepository = userRepository;
        this.questionRepository = questionRepository;
        this.gradingService = gradingService;
        this.objectMapper = objectMapper;
    }

    public static class DashboardStatsDto {
        public long totalExams;
        public long totalStudents;
        public long totalSubmissions;
        public double overallPassRate;
        public List<RecentSubmissionDto> recentSubmissions;
    }

    public static class RecentSubmissionDto {
        public Long resultId;
        public String studentName;
        public String examTitle;
        public double percentage;
        public boolean passed;
        public String grade;
    }

    public static class QuestionAnalyticsDto {
        public Long questionId;
        public int correct;
        public int wrong;
        public int skipped;
        public double percentage;
    }

    public static class StudentResultRowDto {
        public Long studentId;
        public String studentName;
        public int totalScore;
        public int maxScore;
        public double percentage;
        public String grade;
        public boolean passed;
        public int tabSwitches;
        public String submitReason;
        public String submittedAt;
    }

    public static class FullExamAnalyticsDto {
        public Long examId;
        public String examTitle;
        public int totalSubmissions;
        public int passCount;
        public int failCount;
        public double passRate;
        public double averagePercentage;
        public int highestScore;
        public int lowestScore;
        public Map<String, Integer> gradeDistribution;
        public Map<String, Integer> scoreHistogram;
        public double averageTabSwitches;
        public int suspiciousSubmissions;
        public int totalTabSwitchEvents;
        public int totalFaceViolations;
        public List<StudentResultRowDto> studentResults;
        public List<QuestionAnalyticsDto> questionAnalytics;
    }

    @Transactional(readOnly = true)
    public DashboardStatsDto getPlatformSummary() {
        DashboardStatsDto dto = new DashboardStatsDto();
        dto.totalExams = examRepository.count();
        dto.totalStudents = userRepository.countByRole(User.Role.ROLE_STUDENT);
        dto.totalSubmissions = examResultRepository.count();
        long passed = examResultRepository.countByPassedTrue();
        dto.overallPassRate = dto.totalSubmissions > 0
                ? GradingService.roundTwoDecimals((passed * 100.0) / dto.totalSubmissions)
                : 0.0;

        List<RecentSubmissionDto> recent = new ArrayList<>();
        for (ExamResult r : examResultRepository.findTop5ByOrderBySubmittedAtDesc()) {
            RecentSubmissionDto item = new RecentSubmissionDto();
            item.resultId = r.getId();
            item.studentName = r.getStudent() != null ? r.getStudent().getName() : "Unknown";
            item.examTitle = r.getExamTitle();
            item.percentage = r.getPercentage();
            item.passed = r.isPassed();
            item.grade = r.getGrade();
            recent.add(item);
        }
        dto.recentSubmissions = recent;
        return dto;
    }

    @Transactional(readOnly = true)
    public ResultDto.AnalyticsSummary getExamSummary(Long examId) {
        Exam exam = examRepository.findById(examId)
                .orElseThrow(() -> new NoSuchElementException("Exam not found with id: " + examId));
        List<ExamResult> results = examResultRepository.findByExamId(examId);

        int total = results.size();
        int passCount = 0;
        double sumPct = 0.0;
        int highest = 0;
        int lowest = total > 0 ? Integer.MAX_VALUE : 0;

        for (ExamResult r : results) {
            if (r.isPassed()) passCount++;
            sumPct += r.getPercentage();
            if (r.getTotalScore() > highest) highest = r.getTotalScore();
            if (r.getTotalScore() < lowest) lowest = r.getTotalScore();
        }

        return ResultDto.AnalyticsSummary.builder()
                .examId(exam.getId())
                .examTitle(exam.getTitle())
                .totalSubmissions(total)
                .passCount(passCount)
                .failCount(total - passCount)
                .averagePercentage(total > 0 ? GradingService.roundTwoDecimals(sumPct / total) : 0.0)
                .passRate(total > 0 ? GradingService.roundTwoDecimals((passCount * 100.0) / total) : 0.0)
                .highestScore(highest)
                .lowestScore(lowest)
                .build();
    }

    @Transactional(readOnly = true)
    public FullExamAnalyticsDto getFullExamAnalytics(Long examId) {
        Exam exam = examRepository.findById(examId)
                .orElseThrow(() -> new NoSuchElementException("Exam not found with id: " + examId));
        List<ExamResult> results = examResultRepository.findByExamId(examId);

        FullExamAnalyticsDto dto = new FullExamAnalyticsDto();
        dto.examId = exam.getId();
        dto.examTitle = exam.getTitle();
        dto.totalSubmissions = results.size();

        Map<String, Integer> gradeDist = new LinkedHashMap<>();
        for (String g : new String[]{"A", "B", "C", "D", "F"}) gradeDist.put(g, 0);

        Map<String, Integer> histogram = new LinkedHashMap<>();
        for (String bucket : new String[]{"0-20", "21-40", "41-60", "61-80", "81-100"}) histogram.put(bucket, 0);

        int passCount = 0;
        double sumPct = 0.0;
        int highest = 0;
        int lowest = results.isEmpty() ? 0 : Integer.MAX_VALUE;
        int totalTabs = 0;
        int totalFace = 0;
        int suspicious = 0;

        List<StudentResultRowDto> rows = new ArrayList<>();
        for (ExamResult r : results) {
            if (r.isPassed()) passCount++;
            double pct = r.getPercentage();
            sumPct += pct;
            if (r.getTotalScore() > highest) highest = r.getTotalScore();
            if (r.getTotalScore() < lowest) lowest = r.getTotalScore();

            String grade = r.getGrade() != null ? r.getGrade() : gradingService.computeGrade(pct);
            gradeDist.put(grade, gradeDist.getOrDefault(grade, 0) + 1);

            String bucket = scoreBucket(pct);
            histogram.put(bucket, histogram.getOrDefault(bucket, 0) + 1);

            totalTabs += r.getTabSwitchCount();
            int faceCount = countFaceViolations(r.getFaceViolations());
            totalFace += faceCount;
            if (r.getTabSwitchCount() >= Math.max(1, exam.getMaxTabSwitches()) || faceCount > 0) {
                suspicious++;
            }

            StudentResultRowDto row = new StudentResultRowDto();
            row.studentId = r.getStudent() != null ? r.getStudent().getId() : null;
            row.studentName = r.getStudent() != null ? r.getStudent().getName() : "Unknown";
            row.totalScore = r.getTotalScore();
            row.maxScore = r.getMaxScore();
            row.percentage = pct;
            row.grade = grade;
            row.passed = r.isPassed();
            row.tabSwitches = r.getTabSwitchCount();
            row.submitReason = r.getSubmitReason();
            row.submittedAt = r.getSubmittedAt() != null ? r.getSubmittedAt().toString() : "";
            rows.add(row);
        }

        rows.sort(Comparator.comparingDouble((StudentResultRowDto r) -> r.percentage).reversed());

        dto.passCount = passCount;
        dto.failCount = results.size() - passCount;
        dto.passRate = results.isEmpty() ? 0.0 : GradingService.roundTwoDecimals((passCount * 100.0) / results.size());
        dto.averagePercentage = results.isEmpty() ? 0.0 : GradingService.roundTwoDecimals(sumPct / results.size());
        dto.highestScore = highest;
        dto.lowestScore = lowest;
        dto.gradeDistribution = gradeDist;
        dto.scoreHistogram = histogram;
        dto.totalTabSwitchEvents = totalTabs;
        dto.totalFaceViolations = totalFace;
        dto.averageTabSwitches = results.isEmpty() ? 0.0 : GradingService.roundTwoDecimals((double) totalTabs / results.size());
        dto.suspiciousSubmissions = suspicious;
        dto.studentResults = rows;
        dto.questionAnalytics = computeQuestionAnalytics(exam, results);
        return dto;
    }

    private List<QuestionAnalyticsDto> computeQuestionAnalytics(Exam exam, List<ExamResult> results) {
        List<Long> mcqIds = gradingService.parseIdList(exam.getMcqQuestionIds());
        if (mcqIds.isEmpty() || results.isEmpty()) return Collections.emptyList();

        List<QuestionAnalyticsDto> list = new ArrayList<>();
        for (Long qId : mcqIds) {
            var qOpt = questionRepository.findById(qId);
            if (qOpt.isEmpty()) continue;
            Integer correctIdx = gradingService.findCorrectOptionIndex(qOpt.get());

            int correct = 0;
            int wrong = 0;
            int skipped = 0;

            for (ExamResult r : results) {
                Map<String, Integer> answers = parseAnswers(r.getMcqAnswersSnapshot());
                Integer sel = answers.get(String.valueOf(qId));
                if (sel == null || sel < 0) {
                    skipped++;
                } else if (correctIdx != null && correctIdx.equals(sel)) {
                    correct++;
                } else {
                    wrong++;
                }
            }

            QuestionAnalyticsDto qa = new QuestionAnalyticsDto();
            qa.questionId = qId;
            qa.correct = correct;
            qa.wrong = wrong;
            qa.skipped = skipped;
            qa.percentage = GradingService.roundTwoDecimals((correct * 100.0) / results.size());
            list.add(qa);
        }
        return list;
    }

    private String scoreBucket(double pct) {
        if (pct <= 20) return "0-20";
        if (pct <= 40) return "21-40";
        if (pct <= 60) return "41-60";
        if (pct <= 80) return "61-80";
        return "81-100";
    }

    private int countFaceViolations(String json) {
        if (json == null || json.isBlank()) return 0;
        try {
            Map<String, Object> map = objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
            int noFace = map.get("noFace") instanceof Number n ? n.intValue() : 0;
            int multi = map.get("multi") instanceof Number n ? n.intValue() : 0;
            return noFace + multi;
        } catch (Exception e) {
            return 0;
        }
    }

    private Map<String, Integer> parseAnswers(String json) {
        if (json == null || json.isBlank()) return Collections.emptyMap();
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Integer>>() {});
        } catch (Exception e) {
            return Collections.emptyMap();
        }
    }
}
