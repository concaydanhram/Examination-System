package com.testnexus.module5_grading.controller;

import com.testnexus.module5_grading.dto.ResultDto;
import com.testnexus.module5_grading.service.AnalyticsService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.NoSuchElementException;

/**
 * REST endpoints for platform-wide and per-exam analytics dashboards.
 */
@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('SUPERADMIN', 'FACULTY')")
    public ResponseEntity<AnalyticsService.DashboardStatsDto> getPlatformSummary() {
        return ResponseEntity.ok(analyticsService.getPlatformSummary());
    }

    @GetMapping("/exams/{examId}/summary")
    @PreAuthorize("hasAnyRole('SUPERADMIN', 'FACULTY')")
    public ResponseEntity<?> getExamSummary(@PathVariable Long examId) {
        try {
            ResultDto.AnalyticsSummary summary = analyticsService.getExamSummary(examId);
            return ResponseEntity.ok(summary);
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(404).body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/exams/{examId}")
    @PreAuthorize("hasAnyRole('SUPERADMIN', 'FACULTY')")
    public ResponseEntity<?> getFullExamAnalytics(@PathVariable Long examId) {
        try {
            return ResponseEntity.ok(analyticsService.getFullExamAnalytics(examId));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(404).body(Map.of("message", e.getMessage()));
        }
    }
}
