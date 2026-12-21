package com.testnexus.module3_taking.repository;

import com.testnexus.module3_taking.entity.AttemptSqlSubmission;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AttemptSqlSubmissionRepository extends JpaRepository<AttemptSqlSubmission, Long> {
    List<AttemptSqlSubmission> findByAttemptId(Long attemptId);
    List<AttemptSqlSubmission> findByAttemptIdAndQuestionId(Long attemptId, Long questionId);
}