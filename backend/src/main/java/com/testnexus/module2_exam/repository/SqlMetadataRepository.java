package com.testnexus.module2_exam.repository;

import com.testnexus.module2_exam.entity.SqlMetadata;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface SqlMetadataRepository extends JpaRepository<SqlMetadata, Long> {
    Optional<SqlMetadata> findByQuestionId(Long questionId);
}