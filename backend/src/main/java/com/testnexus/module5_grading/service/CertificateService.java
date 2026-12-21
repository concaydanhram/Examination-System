package com.testnexus.module5_grading.service;

import com.testnexus.module5_grading.entity.Certificate;
import com.testnexus.module5_grading.entity.ExamResult;
import com.testnexus.module1_auth.entity.User;
import com.testnexus.module5_grading.repository.CertificateRepository;
import com.testnexus.module5_grading.repository.ExamResultRepository;
import com.testnexus.module1_auth.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Manages issuance, listing, lookup, and verification of exam completion certificates.
 */
@Service
public class CertificateService {

    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final CertificateRepository certificateRepository;
    private final ExamResultRepository examResultRepository;
    private final UserRepository userRepository;

    public CertificateService(
            CertificateRepository certificateRepository,
            ExamResultRepository examResultRepository,
            UserRepository userRepository
    ) {
        this.certificateRepository = certificateRepository;
        this.examResultRepository = examResultRepository;
        this.userRepository = userRepository;
    }

    public static class CertificateResponseDto {
        public Long id;
        public String certId;
        public Long examResultId;
        public Long studentId;
        public String studentName;
        public String examTitle;
        public String grade;
        public double percentage;
        public String issuedByName;
        public LocalDateTime issuedAt;
    }

    @Transactional(readOnly = true)
    public List<CertificateResponseDto> getAllCertificates() {
        return certificateRepository.findAll().stream()
                .sorted(Comparator.comparing(Certificate::getIssuedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<CertificateResponseDto> getCertificatesForStudent(Long studentId) {
        return certificateRepository.findByExamResult_Student_Id(studentId).stream()
                .sorted(Comparator.comparing(Certificate::getIssuedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<CertificateResponseDto> getMyCertificates(String email) {
        User student = userRepository.findByEmail(email)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + email));
        return getCertificatesForStudent(student.getId());
    }

    @Transactional(readOnly = true)
    public CertificateResponseDto verifyByCertId(String certId) {
        Certificate cert = certificateRepository.findByCertId(certId)
                .orElseThrow(() -> new NoSuchElementException("Certificate not found: " + certId));
        return toDto(cert);
    }

    @Transactional
    public CertificateResponseDto issueCertificate(Long examResultId, String issuerEmail) {
        if (certificateRepository.existsByExamResultId(examResultId)) {
            throw new IllegalStateException("Certificate already issued for exam result: " + examResultId);
        }

        ExamResult result = examResultRepository.findById(examResultId)
                .orElseThrow(() -> new NoSuchElementException("ExamResult not found: " + examResultId));
        if (!result.isPassed()) {
            throw new IllegalArgumentException("Cannot issue a certificate for a failed attempt.");
        }

        User issuer = issuerEmail != null ? userRepository.findByEmail(issuerEmail).orElse(null) : null;
        String certId = generateUniqueCertId();

        Certificate cert = Certificate.builder()
                .certId(certId)
                .examResult(result)
                .studentName(result.getStudent() != null ? result.getStudent().getName() : "Student")
                .examTitle(result.getExamTitle())
                .grade(result.getGrade())
                .percentage(result.getPercentage())
                .issuedBy(issuer)
                .build();

        Certificate saved = certificateRepository.save(cert);

        result.setCertificateIssued(true);
        result.setCertId(certId);
        result.setCertIssuedDate(saved.getIssuedAt() != null ? saved.getIssuedAt() : LocalDateTime.now());
        examResultRepository.save(result);

        return toDto(saved);
    }

    private String generateUniqueCertId() {
        int year = LocalDateTime.now().getYear();
        for (int attempt = 0; attempt < 10; attempt++) {
            String candidate = "TN-" + year + "-" + randomBlock(5) + "-" + randomBlock(4);
            if (certificateRepository.findByCertId(candidate).isEmpty()) {
                return candidate;
            }
        }
        return "TN-" + year + "-" + System.currentTimeMillis();
    }

    private String randomBlock(int len) {
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) {
            sb.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
        }
        return sb.toString();
    }

    private CertificateResponseDto toDto(Certificate c) {
        CertificateResponseDto dto = new CertificateResponseDto();
        dto.id = c.getId();
        dto.certId = c.getCertId();
        dto.examResultId = c.getExamResult() != null ? c.getExamResult().getId() : null;
        dto.studentId = (c.getExamResult() != null && c.getExamResult().getStudent() != null)
                ? c.getExamResult().getStudent().getId() : null;
        dto.studentName = c.getStudentName();
        dto.examTitle = c.getExamTitle();
        dto.grade = c.getGrade();
        dto.percentage = c.getPercentage();
        dto.issuedByName = c.getIssuedBy() != null ? c.getIssuedBy().getName() : "System";
        dto.issuedAt = c.getIssuedAt();
        return dto;
    }
}
