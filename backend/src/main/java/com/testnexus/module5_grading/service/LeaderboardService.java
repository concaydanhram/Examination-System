package com.testnexus.module5_grading.service;

import com.testnexus.module5_grading.dto.LeaderboardDto;
import com.testnexus.module2_exam.entity.Exam;
import com.testnexus.module5_grading.entity.ExamResult;
import com.testnexus.module1_auth.entity.User;
import com.testnexus.module2_exam.repository.ExamRepository;
import com.testnexus.module5_grading.repository.ExamResultRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * Computes per-exam and overall leaderboards ordered by score percentage
 * (tie-broken by shorter time used).
 */
@Service
public class LeaderboardService {

    private final ExamResultRepository examResultRepository;
    private final ExamRepository examRepository;

    public LeaderboardService(ExamResultRepository examResultRepository, ExamRepository examRepository) {
        this.examResultRepository = examResultRepository;
        this.examRepository = examRepository;
    }

    @Transactional(readOnly = true)
    public LeaderboardDto.Response getLeaderboardByExam(Long examId, int limit) {
        Exam exam = examRepository.findById(examId)
                .orElseThrow(() -> new NoSuchElementException("Exam not found with id: " + examId));
        List<ExamResult> results = examResultRepository.findLeaderboardByExamId(examId);

        List<ExamResult> sorted = new ArrayList<>(results);
        sorted.sort(Comparator
                .comparingDouble(ExamResult::getPercentage).reversed()
                .thenComparingInt(ExamResult::getTimeUsedSeconds));

        int maxRows = limit > 0 ? Math.min(limit, sorted.size()) : sorted.size();
        List<LeaderboardDto.Entry> entries = new ArrayList<>(maxRows);

        for (int i = 0; i < maxRows; i++) {
            ExamResult r = sorted.get(i);
            User s = r.getStudent();
            entries.add(LeaderboardDto.Entry.builder()
                    .rank((long) (i + 1))
                    .studentId(s != null ? s.getId() : null)
                    .studentName(s != null ? s.getName() : "Unknown")
                    .roll(s != null ? s.getRoll() : null)
                    .branch(s != null ? s.getBranch() : null)
                    .percentage(r.getPercentage())
                    .totalScore(r.getTotalScore())
                    .maxScore(r.getMaxScore())
                    .grade(r.getGrade())
                    .passed(r.isPassed())
                    .submittedAt(r.getSubmittedAt())
                    .build());
        }

        return LeaderboardDto.Response.builder()
                .examId(exam.getId())
                .examTitle(exam.getTitle())
                .entries(entries)
                .totalSubmissions(results.size())
                .build();
    }

    @Transactional(readOnly = true)
    public LeaderboardDto.Response getGlobalLeaderboard(int limit) {
        List<ExamResult> all = examResultRepository.findAll();
        Map<Long, List<ExamResult>> byStudent = new HashMap<>();
        for (ExamResult r : all) {
            if (r.getStudent() == null || r.isNotAttempted()) continue;
            byStudent.computeIfAbsent(r.getStudent().getId(), k -> new ArrayList<>()).add(r);
        }

        List<LeaderboardDto.Entry> entries = new ArrayList<>();
        for (List<ExamResult> studentResults : byStudent.values()) {
            User student = studentResults.get(0).getStudent();
            double avgPct = studentResults.stream().mapToDouble(ExamResult::getPercentage).average().orElse(0.0);
            int totalScore = studentResults.stream().mapToInt(ExamResult::getTotalScore).sum();
            int maxScore = studentResults.stream().mapToInt(ExamResult::getMaxScore).sum();
            ExamResult latest = studentResults.stream()
                    .max(Comparator.comparing(ExamResult::getSubmittedAt, Comparator.nullsFirst(Comparator.naturalOrder())))
                    .orElse(studentResults.get(0));

            entries.add(LeaderboardDto.Entry.builder()
                    .studentId(student.getId())
                    .studentName(student.getName())
                    .roll(student.getRoll())
                    .branch(student.getBranch())
                    .percentage(GradingService.roundTwoDecimals(avgPct))
                    .totalScore(totalScore)
                    .maxScore(maxScore)
                    .grade(computeGrade(avgPct))
                    .passed(avgPct >= 40.0)
                    .submittedAt(latest.getSubmittedAt())
                    .build());
        }

        entries.sort(Comparator.comparingDouble(LeaderboardDto.Entry::getPercentage).reversed());
        int maxRows = limit > 0 ? Math.min(limit, entries.size()) : entries.size();
        List<LeaderboardDto.Entry> ranked = new ArrayList<>(maxRows);
        for (int i = 0; i < maxRows; i++) {
            LeaderboardDto.Entry e = entries.get(i);
            ranked.add(LeaderboardDto.Entry.builder()
                    .rank((long) (i + 1))
                    .studentId(e.getStudentId())
                    .studentName(e.getStudentName())
                    .roll(e.getRoll())
                    .branch(e.getBranch())
                    .percentage(e.getPercentage())
                    .totalScore(e.getTotalScore())
                    .maxScore(e.getMaxScore())
                    .grade(e.getGrade())
                    .passed(e.isPassed())
                    .submittedAt(e.getSubmittedAt())
                    .build());
        }

        return LeaderboardDto.Response.builder()
                .examId(null)
                .examTitle("Global Leaderboard")
                .entries(ranked)
                .totalSubmissions(all.size())
                .build();
    }

    private String computeGrade(double pct) {
        if (pct >= 85.0) return "A";
        if (pct >= 70.0) return "B";
        if (pct >= 55.0) return "C";
        if (pct >= 40.0) return "D";
        return "F";
    }
}
