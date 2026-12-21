package com.testnexus.module3_taking.repository;

import com.testnexus.module3_taking.entity.AttemptMcqAnswer;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AttemptMcqAnswerRepository extends JpaRepository<AttemptMcqAnswer, Long> {
    List<AttemptMcqAnswer> findByAttemptId(Long attemptId);
    List<AttemptMcqAnswer> findByAttemptIdAndQuestionId(Long attemptId, Long questionId);
}