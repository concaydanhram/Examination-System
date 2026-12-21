package com.testnexus.module4_proctoring.repository;

import com.testnexus.module4_proctoring.entity.AntiCheatingEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AntiCheatingEventRepository extends JpaRepository<AntiCheatingEvent, Long> {
    List<AntiCheatingEvent> findByAttemptIdOrderByLoggedAtAsc(Long attemptId);
    List<AntiCheatingEvent> findByExamIdOrderByLoggedAtAsc(Long examId);
    List<AntiCheatingEvent> findByStudentIdOrderByLoggedAtAsc(Long studentId);
}