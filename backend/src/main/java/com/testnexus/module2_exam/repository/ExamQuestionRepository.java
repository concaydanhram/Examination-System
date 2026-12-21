package com.testnexus.module2_exam.repository;

import com.testnexus.module2_exam.entity.ExamQuestion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ExamQuestionRepository extends JpaRepository<ExamQuestion, Long> {
    List<ExamQuestion> findByExamIdOrderBySortOrder(Long examId);
    List<ExamQuestion> findBySectionIdOrderBySortOrder(Long sectionId);
}