package com.testnexus.module4_proctoring.repository;

import com.testnexus.module4_proctoring.entity.WebcamSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface WebcamSnapshotRepository extends JpaRepository<WebcamSnapshot, Long> {
    List<WebcamSnapshot> findByStudentIdAndExamId(Long studentId, Long examId);
    List<WebcamSnapshot> findByFaceStatus(String faceStatus);
    long countByStudentIdAndExamIdAndFaceStatus(Long studentId, Long examId, String faceStatus);
}
