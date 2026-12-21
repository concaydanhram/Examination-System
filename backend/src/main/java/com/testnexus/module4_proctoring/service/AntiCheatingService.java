package com.testnexus.module4_proctoring.service;

import com.testnexus.module4_proctoring.entity.AntiCheatingEvent;
import com.testnexus.module3_taking.entity.ExamAttempt;
import com.testnexus.module2_exam.entity.Exam;
import com.testnexus.module1_auth.entity.User;
import com.testnexus.module4_proctoring.repository.AntiCheatingEventRepository;
import com.testnexus.module3_taking.repository.ExamAttemptRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class AntiCheatingService {
    private final AntiCheatingEventRepository antiCheatingEventRepository;
    private final ExamAttemptRepository examAttemptRepository;

    public AntiCheatingService(AntiCheatingEventRepository antiCheatingEventRepository,
                               ExamAttemptRepository examAttemptRepository) {
        this.antiCheatingEventRepository = antiCheatingEventRepository;
        this.examAttemptRepository = examAttemptRepository;
    }

    @Transactional
    public AntiCheatingEvent logEvent(ExamAttempt attempt, User student, Exam exam,
                                      String eventType, String details, int severity, int scoreDelta) {
        AntiCheatingEvent event = new AntiCheatingEvent();
        event.setAttempt(attempt);
        event.setStudent(student);
        event.setExam(exam);
        event.setEventType(eventType);
        event.setDetails(details);
        event.setSeverity(severity);
        event.setSuspiciousScoreDelta(scoreDelta);
        antiCheatingEventRepository.save(event);

        attempt.setSuspiciousScore(attempt.getSuspiciousScore() + scoreDelta);
        examAttemptRepository.save(attempt);
        return event;
    }

    public List<AntiCheatingEvent> getEventsForAttempt(Long attemptId) {
        return antiCheatingEventRepository.findByAttemptIdOrderByLoggedAtAsc(attemptId);
    }

    public List<AntiCheatingEvent> getEventsForExam(Long examId) {
        return antiCheatingEventRepository.findByExamIdOrderByLoggedAtAsc(examId);
    }

    public List<AntiCheatingEvent> getEventsForStudent(Long studentId) {
        return antiCheatingEventRepository.findByStudentIdOrderByLoggedAtAsc(studentId);
    }

    public int getSuspiciousScoreForAttempt(Long attemptId) {
        return antiCheatingEventRepository.findByAttemptIdOrderByLoggedAtAsc(attemptId)
                .stream().mapToInt(AntiCheatingEvent::getSuspiciousScoreDelta).sum();
    }
}