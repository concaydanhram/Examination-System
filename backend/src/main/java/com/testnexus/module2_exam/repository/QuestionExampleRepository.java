package com.testnexus.module2_exam.repository;

import com.testnexus.module2_exam.entity.QuestionExample;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface QuestionExampleRepository extends JpaRepository<QuestionExample, Long> {
    List<QuestionExample> findByQuestionIdOrderBySortOrder(Long questionId);
}