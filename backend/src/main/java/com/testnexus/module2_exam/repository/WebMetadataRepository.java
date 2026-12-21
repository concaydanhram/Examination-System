package com.testnexus.module2_exam.repository;

import com.testnexus.module2_exam.entity.WebMetadata;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface WebMetadataRepository extends JpaRepository<WebMetadata, Long> {
    Optional<WebMetadata> findByQuestionId(Long questionId);
}