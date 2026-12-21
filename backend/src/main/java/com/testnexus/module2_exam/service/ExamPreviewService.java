package com.testnexus.module2_exam.service;

import com.testnexus.module2_exam.entity.Exam;
import com.testnexus.module2_exam.repository.ExamRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class ExamPreviewService {
    private final ExamRepository examRepository;

    public ExamPreviewService(ExamRepository examRepository) {
        this.examRepository = examRepository;
    }

    public Exam preview(Long examId) {
        Exam exam = examRepository.findById(examId)
                .orElseThrow(() -> new EntityNotFoundException("Exam not found: " + examId));
        if (exam.getStatus() != Exam.ExamStatus.DRAFT && exam.getStatus() != Exam.ExamStatus.REJECTED) {
            throw new IllegalStateException("Only DRAFT or REJECTED exams can be previewed");
        }
        return exam;
    }
}