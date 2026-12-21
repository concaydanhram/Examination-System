package com.testnexus.module5_grading.controller;

import com.testnexus.module5_grading.dto.ResultAnalysisDto;
import com.testnexus.module5_grading.dto.ResultDto;
import com.testnexus.module5_grading.service.CertificateService;
import com.testnexus.module5_grading.service.ResultAnalysisService;
import com.testnexus.module5_grading.service.ResultService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * REST endpoints for exam results, per-question analysis, and CSV export.
 */
@RestController
@RequestMapping("/api/results")
public class ResultController {

    private final ResultService resultService;
    private final ResultAnalysisService resultAnalysisService;
    private final CertificateService certificateService;

    public ResultController(
            ResultService resultService,
            ResultAnalysisService resultAnalysisService,
            CertificateService certificateService
    ) {
        this.resultService = resultService;
        this.resultAnalysisService = resultAnalysisService;
        this.certificateService = certificateService;
    }

    @GetMapping
    public ResponseEntity<List<ResultDto.Response>> getAllResults(Authentication auth) {
        if (auth != null && auth.getName() != null) {
            return ResponseEntity.ok(resultService.getResultsForCurrentUser(auth.getName()));
        }
        return ResponseEntity.ok(resultService.getAllResults());
    }

    @GetMapping("/my")
    public ResponseEntity<List<ResultDto.Response>> getMyResults(Authentication auth) {
        if (auth == null || auth.getName() == null) {
            return ResponseEntity.status(401).build();
        }
        return ResponseEntity.ok(resultService.getResultsForCurrentUser(auth.getName()));
    }

    @GetMapping("/student/{studentId}")
    @PreAuthorize("hasAnyRole('SUPERADMIN', 'FACULTY')")
    public ResponseEntity<List<ResultDto.Response>> getResultsByStudent(@PathVariable Long studentId) {
        return ResponseEntity.ok(resultService.getResultsByStudent(studentId));
    }

    @GetMapping("/exam/{examId}")
    @PreAuthorize("hasAnyRole('SUPERADMIN', 'FACULTY')")
    public ResponseEntity<List<ResultDto.Response>> getResultsByExam(@PathVariable Long examId) {
        return ResponseEntity.ok(resultService.getResultsByExam(examId));
    }

    @GetMapping("/{resultId}")
    public ResponseEntity<?> getResultById(@PathVariable Long resultId) {
        try {
            return ResponseEntity.ok(resultService.getResultById(resultId, true));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(404).body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/{resultId}/analysis")
    public ResponseEntity<?> getResultAnalysis(@PathVariable Long resultId) {
        try {
            ResultAnalysisDto.Response analysis = resultAnalysisService.analyzeResult(resultId);
            return ResponseEntity.ok(analysis);
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(404).body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/{resultId}/certificate")
    public ResponseEntity<?> getResultCertificate(@PathVariable Long resultId) {
        try {
            ResultDto.Response result = resultService.getResultById(resultId, false);
            if (!result.isCertificateIssued() || result.getCertId() == null) {
                return ResponseEntity.status(404).body(Map.of("message", "No certificate issued for this result."));
            }
            return ResponseEntity.ok(certificateService.verifyByCertId(result.getCertId()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(404).body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/export")
    @PreAuthorize("hasAnyRole('SUPERADMIN', 'FACULTY')")
    public ResponseEntity<byte[]> exportResultsCsv(@RequestParam(required = false) Long examId) {
        byte[] csv = resultService.exportResultsCsv(examId);
        String filename = examId != null ? "exam-" + examId + "-results.csv" : "all-exam-results.csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }
}
