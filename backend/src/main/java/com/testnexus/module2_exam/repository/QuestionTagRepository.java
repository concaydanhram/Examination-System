package com.testnexus.module2_exam.repository;

import com.testnexus.module2_exam.entity.QuestionTag;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface QuestionTagRepository extends JpaRepository<QuestionTag, Long> {
    List<QuestionTag> findByQuestionId(Long questionId);
    List<QuestionTag> findByTagContainingIgnoreCase(String tag);
}