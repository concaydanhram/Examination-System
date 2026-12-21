package com.testnexus.module3_taking.repository;

import com.testnexus.module3_taking.entity.AttemptWebSubmission;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AttemptWebSubmissionRepository extends JpaRepository<AttemptWebSubmission, Long> {
    List<AttemptWebSubmission> findByAttemptId(Long attemptId);
    List<AttemptWebSubmission> findByAttemptIdAndQuestionId(Long attemptId, Long questionId);
}