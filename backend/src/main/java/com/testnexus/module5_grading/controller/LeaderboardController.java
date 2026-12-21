package com.testnexus.module5_grading.controller;

import com.testnexus.module5_grading.dto.LeaderboardDto;
import com.testnexus.module5_grading.service.LeaderboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.NoSuchElementException;

/**
 * REST endpoints for global and per-exam leaderboards.
 */
@RestController
@RequestMapping("/api/leaderboard")
public class LeaderboardController {

    private final LeaderboardService leaderboardService;

    public LeaderboardController(LeaderboardService leaderboardService) {
        this.leaderboardService = leaderboardService;
    }

    @GetMapping
    public ResponseEntity<LeaderboardDto.Response> getGlobalLeaderboard(
            @RequestParam(defaultValue = "20") int limit
    ) {
        return ResponseEntity.ok(leaderboardService.getGlobalLeaderboard(limit));
    }

    @GetMapping("/exam/{examId}")
    public ResponseEntity<?> getExamLeaderboard(
            @PathVariable Long examId,
            @RequestParam(defaultValue = "50") int limit
    ) {
        try {
            return ResponseEntity.ok(leaderboardService.getLeaderboardByExam(examId, limit));
        } catch (NoSuchElementException e) {
            return ResponseEntity.status(404).body(Map.of("message", e.getMessage()));
        }
    }
}
