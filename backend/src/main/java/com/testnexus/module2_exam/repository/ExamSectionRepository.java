package com.testnexus.module2_exam.repository;

import com.testnexus.module2_exam.entity.ExamSection;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ExamSectionRepository extends JpaRepository<ExamSection, Long> {
    List<ExamSection> findByExamIdOrderById(Long examId);
}