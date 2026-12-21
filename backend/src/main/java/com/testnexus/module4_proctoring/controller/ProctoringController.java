package com.testnexus.module4_proctoring.controller;

import com.testnexus.module2_exam.dto.ExamDto;
import com.testnexus.module1_auth.entity.User;
import com.testnexus.module4_proctoring.entity.WebcamSnapshot;
import com.testnexus.module2_exam.service.ExamService;
import com.testnexus.module4_proctoring.service.ProctoringService;
import com.testnexus.module3_taking.websocket.ExamTimerStore;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/proctoring")
public class ProctoringController {
    private final ProctoringService proctoringService;
    private final ExamTimerStore timerStore;
    private final ExamService examService;

    public ProctoringController(ProctoringService proctoringService, ExamTimerStore timerStore, ExamService examService) {
        this.proctoringService = proctoringService; this.timerStore = timerStore; this.examService = examService;
    }

    /** Delegates to ExamService.startAttempt so late-join capping is applied consistently
     *  whether the student's client calls this endpoint or POST /api/exams/{id}/start. */
    @PostMapping("/start/{examId}")
    @PreAuthorize("hasAuthority('ROLE_STUDENT')")
    public ResponseEntity<ExamDto.StartResponse> startSession(@PathVariable Long examId, @AuthenticationPrincipal User student) {
        return ResponseEntity.ok(examService.startAttempt(examId, student));
    }

    @PostMapping("/snapshot/{examId}")
    @PreAuthorize("hasAuthority('ROLE_STUDENT')")
    public ResponseEntity<Map<String, String>> uploadSnapshot(@PathVariable Long examId, @RequestBody Map<String, String> body, @AuthenticationPrincipal User student) {
        String base64Image = body.get("image");
        if (base64Image == null || base64Image.isBlank()) return ResponseEntity.badRequest().body(Map.of("error", "No image provided"));
        String faceStatus = proctoringService.processSnapshot(examId, student.getId(), base64Image);
        return ResponseEntity.ok(Map.of("faceStatus", faceStatus));
    }

    @PostMapping("/end/{examId}")
    @PreAuthorize("hasAuthority('ROLE_STUDENT')")
    public ResponseEntity<Void> endSession(@PathVariable Long examId, @AuthenticationPrincipal User student) {
        timerStore.endSession(examId, student.getId()); return ResponseEntity.noContent().build();
    }

    @GetMapping("/snapshots/{examId}/{studentId}")
    @PreAuthorize("hasAnyAuthority('ROLE_FACULTY','ROLE_SUPERADMIN')")
    public ResponseEntity<List<WebcamSnapshot>> getSnapshots(@PathVariable Long examId, @PathVariable Long studentId) {
        return ResponseEntity.ok(proctoringService.getSnapshots(examId, studentId));
    }

    @GetMapping("/timer/{examId}")
    @PreAuthorize("hasAuthority('ROLE_STUDENT')")
    public ResponseEntity<Map<String, Long>> getTimer(@PathVariable Long examId, @AuthenticationPrincipal User student) {
        return ResponseEntity.ok(Map.of("remainingSeconds", timerStore.getRemainingSeconds(examId, student.getId())));
    }
}
