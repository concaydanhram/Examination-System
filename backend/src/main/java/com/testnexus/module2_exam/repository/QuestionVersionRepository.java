package com.testnexus.module2_exam.repository;

import com.testnexus.module2_exam.entity.QuestionVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface QuestionVersionRepository extends JpaRepository<QuestionVersion, Long> {
    List<QuestionVersion> findByQuestionIdOrderByIdDesc(Long questionId);
    Optional<QuestionVersion> findByQuestionIdAndVersionNumber(Long questionId, int versionNumber);
}