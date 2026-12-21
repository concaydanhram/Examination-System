package com.testnexus.module2_exam.repository;

import com.testnexus.module2_exam.entity.CodingMetadata;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface CodingMetadataRepository extends JpaRepository<CodingMetadata, Long> {
    Optional<CodingMetadata> findByQuestionId(Long questionId);
}