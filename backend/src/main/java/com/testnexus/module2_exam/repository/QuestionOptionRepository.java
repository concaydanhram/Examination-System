package com.testnexus.module2_exam.repository;

import com.testnexus.module2_exam.entity.QuestionOption;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface QuestionOptionRepository extends JpaRepository<QuestionOption, Long> {
    List<QuestionOption> findByQuestionIdOrderById(Long questionId);
    List<QuestionOption> findByQuestionIdAndCorrectTrueOrderById(Long questionId);
}