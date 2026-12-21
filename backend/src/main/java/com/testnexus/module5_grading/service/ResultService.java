package com.testnexus.module5_grading.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.testnexus.module5_grading.dto.ResultDto;
import com.testnexus.module2_exam.entity.Exam;
import com.testnexus.module5_grading.entity.ExamResult;
import com.testnexus.module1_auth.entity.User;
import com.testnexus.module2_exam.repository.ExamRepository;
import com.testnexus.module5_grading.repository.ExamResultRepository;
import com.testnexus.module1_auth.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Manages persistence, querying, CSV export, and DTO mapping of ExamResult records.
 */
@Service
public class ResultService {

    private final ExamResultRepository examResultRepository;
    private final ExamRepository examRepository;
    private final UserRepository userRepository;
    private final GradingService gradingService;
    private final ObjectMapper objectMapper;

    public ResultService(
            ExamResultRepository examResultRepository,
            ExamRepository examRepository,
            UserRepository userRepository,
            GradingService gradingService,
            ObjectMapper objectMapper
    ) {
        this.examResultRepository = examResultRepository;
        this.examRepository = examRepository;
        this.userRepository = userRepository;
        this.gradingService = gradingService;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<ResultDto.Response> getAllResults() {
        return examResultRepository.findAll().stream()
                .sorted(Comparator.comparing(ExamResult::getSubmittedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(r -> toDto(r, true))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ResultDto.Response> getResultsByStudent(Long studentId) {
        return examResultRepository.findByStudentId(studentId).stream()
                .sorted(Comparator.comparing(ExamResult::getSubmittedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(r -> toDto(r, true))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ResultDto.Response> getResultsByExam(Long examId) {
        return examResultRepository.findByExamId(examId).stream()
                .sorted(Comparator.comparingDouble(ExamResult::getPercentage).reversed())
                .map(r -> toDto(r, true))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ResultDto.Response getResultById(Long resultId, boolean includeSnapshot) {
        ExamResult result = examResultRepository.findById(resultId)
                .orElseThrow(() -> new NoSuchElementException("ExamResult not found with id: " + resultId));
        return toDto(result, includeSnapshot);
    }

    @Transactional(readOnly = true)
    public ResultDto.Response getById(Long resultId, boolean includeSnapshot) {
        return getResultById(resultId, includeSnapshot);
    }

    @Transactional(readOnly = true)
    public ExamResult getResultEntity(Long resultId) {
        return examResultRepository.findById(resultId)
                .orElseThrow(() -> new NoSuchElementException("ExamResult not found with id: " + resultId));
    }

    @Transactional(readOnly = true)
    public List<ResultDto.Response> getResultsForCurrentUser(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + email));
        if (user.getRole() == User.Role.ROLE_STUDENT) {
            return getResultsByStudent(user.getId());
        }
        return getAllResults();
    }

    /**
     * Grades and stores a new ExamResult for a student's submission.
     */
    @Transactional
    public ResultDto.Response gradeAndSaveResult(
            Long examId,
            Long studentId,
            Map<Long, Integer> mcqAnswers,
            Map<Long, GradingService.CodingEvaluation> codingResults,
            Map<Long, Boolean> sqlPassedMap,
            Map<Long, Boolean> webSubmittedMap,
            String submitReason,
            int tabSwitchCount,
            String faceViolationsJson,
            int timeUsedSeconds,
            List<String> reviewedQuestionIds,
            String answerSnapshot,
            Map<Long, Integer> questionTimes
    ) {
        Exam exam = examRepository.findById(examId)
                .orElseThrow(() -> new NoSuchElementException("Exam not found with id: " + examId));
        User student = userRepository.findById(studentId)
                .orElseThrow(() -> new NoSuchElementException("Student not found with id: " + studentId));

        GradingService.GradeOutcome outcome = gradingService.gradeExam(
                exam, mcqAnswers, codingResults, sqlPassedMap, webSubmittedMap
        );

        ExamResult result = ExamResult.builder()
                .exam(exam)
                .student(student)
                .examTitle(exam.getTitle())
                .mode(exam.getMode())
                .showResult(exam.isShowResult())
                .isFinalExam(exam.isFinalExam())
                .mcqScore(outcome.mcqScore)
                .codingScore(outcome.codingScore)
                .sqlScore(outcome.sqlScore)
                .webScore(outcome.webScore)
                .totalScore(outcome.totalScore)
                .maxScore(outcome.maxScore)
                .percentage(outcome.percentage)
                .passed(outcome.passed)
                .grade(outcome.grade)
                .submitReason(submitReason != null ? submitReason : "manual")
                .tabSwitchCount(tabSwitchCount)
                .faceViolations(faceViolationsJson)
                .timeUsedSeconds(timeUsedSeconds)
                .notAttempted(false)
                .mcqAnswersSnapshot(toJson(mcqAnswers != null ? mcqAnswers : Collections.emptyMap()))
                .reviewsSnapshot(toJson(reviewedQuestionIds != null ? reviewedQuestionIds : Collections.emptyList()))
                .answerSnapshot(answerSnapshot)
                .questionTimesSnapshot(questionTimes != null && !questionTimes.isEmpty() ? toJson(questionTimes) : null)
                .certificateIssued(false)
                .build();

        return toDto(examResultRepository.save(result), true);
    }

    /**
     * Generates a UTF-8 CSV report of results (optionally filtered by examId).
     */
    @Transactional(readOnly = true)
    public byte[] exportResultsCsv(Long examId) {
        List<ExamResult> results = examId != null
                ? examResultRepository.findByExamId(examId)
                : examResultRepository.findAll();

        StringBuilder sb = new StringBuilder();
        sb.append("Result ID,Exam Title,Student Name,Roll,Branch,MCQ Score,Coding Score,SQL Score,Web Score,Total Score,Max Score,Percentage,Grade,Passed,Tab Switches,Submit Reason,Time Used (s),Certificate ID,Submitted At\n");

        for (ExamResult r : results) {
            User s = r.getStudent();
            sb.append(r.getId()).append(',')
              .append(csvEscape(r.getExamTitle())).append(',')
              .append(csvEscape(s != null ? s.getName() : "")).append(',')
              .append(csvEscape(s != null ? s.getRoll() : "")).append(',')
              .append(csvEscape(s != null ? s.getBranch() : "")).append(',')
              .append(r.getMcqScore()).append(',')
              .append(r.getCodingScore()).append(',')
              .append(r.getSqlScore()).append(',')
              .append(r.getWebScore()).append(',')
              .append(r.getTotalScore()).append(',')
              .append(r.getMaxScore()).append(',')
              .append(r.getPercentage()).append(',')
              .append(csvEscape(r.getGrade())).append(',')
              .append(r.isPassed() ? "PASS" : "FAIL").append(',')
              .append(r.getTabSwitchCount()).append(',')
              .append(csvEscape(r.getSubmitReason())).append(',')
              .append(r.getTimeUsedSeconds()).append(',')
              .append(csvEscape(r.getCertId())).append(',')
              .append(csvEscape(r.getSubmittedAt() != null ? r.getSubmittedAt().toString() : ""))
              .append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public ResultDto.Response toDto(ExamResult r, boolean includeSnapshot) {
        return ResultDto.Response.builder()
                .id(r.getId())
                .examId(r.getExam() != null ? r.getExam().getId() : null)
                .examTitle(r.getExamTitle())
                .mode(r.getMode())
                .studentId(r.getStudent() != null ? r.getStudent().getId() : null)
                .studentName(r.getStudent() != null ? r.getStudent().getName() : null)
                .mcqScore(r.getMcqScore())
                .codingScore(r.getCodingScore())
                .sqlScore(r.getSqlScore())
                .webScore(r.getWebScore())
                .totalScore(r.getTotalScore())
                .maxScore(r.getMaxScore())
                .percentage(r.getPercentage())
                .passed(r.isPassed())
                .grade(r.getGrade())
                .submitReason(r.getSubmitReason())
                .tabSwitchCount(r.getTabSwitchCount())
                .faceViolations(r.getFaceViolations())
                .timeUsedSeconds(r.getTimeUsedSeconds())
                .showResult(r.isShowResult())
                .isFinalExam(r.isFinalExam())
                .submittedAt(r.getSubmittedAt())
                .answerSnapshot(includeSnapshot ? r.getAnswerSnapshot() : null)
                .mcqAnswersSnapshot(includeSnapshot ? r.getMcqAnswersSnapshot() : null)
                .reviewsSnapshot(includeSnapshot ? r.getReviewsSnapshot() : null)
                .certificateIssued(r.isCertificateIssued())
                .certId(r.getCertId())
                .certIssuedDate(r.getCertIssuedDate())
                .build();
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return null;
        }
    }

    private String csvEscape(String value) {
        if (value == null) return "";
        String escaped = value.replace("\"", "\"\"");
        if (escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n")) {
            return "\"" + escaped + "\"";
        }
        return escaped;
    }
}
