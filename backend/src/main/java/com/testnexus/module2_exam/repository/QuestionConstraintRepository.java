package com.testnexus.module2_exam.repository;

import com.testnexus.module2_exam.entity.QuestionConstraint;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface QuestionConstraintRepository extends JpaRepository<QuestionConstraint, Long> {
    List<QuestionConstraint> findByQuestionIdOrderBySortOrder(Long questionId);
}