package com.testnexus;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.testnexus.module2_exam.entity.Exam;
import com.testnexus.module3_taking.entity.ExamAttempt;
import com.testnexus.module1_auth.entity.User;
import com.testnexus.common.config.LoginRateLimitFilter;
import com.testnexus.module4_proctoring.repository.ActivityLogRepository;
import com.testnexus.module2_exam.repository.ExamRepository;
import com.testnexus.module1_auth.repository.UserRepository;
import com.testnexus.module4_proctoring.service.AntiCheatingService;
import com.testnexus.module3_taking.service.ExamAttemptService;
import com.testnexus.module4_proctoring.service.NotificationService;
import com.testnexus.module3_taking.service.SqlSandboxService;
import com.testnexus.module4_proctoring.websocket.ExamSessionMessage;
import com.testnexus.module4_proctoring.websocket.ExamWebSocketHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class TestNexusIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private SqlSandboxService sqlSandboxService;
    @Autowired private ExamAttemptService examAttemptService;
    @Autowired private AntiCheatingService antiCheatingService;
    @Autowired private NotificationService notificationService;
    @Autowired private UserRepository userRepository;
    @Autowired private ExamRepository examRepository;
    @Autowired private ActivityLogRepository activityLogRepository;
    @Autowired private ExamWebSocketHandler examWebSocketHandler;
    @Autowired private LoginRateLimitFilter loginRateLimitFilter;

    private String blankJpegDataUrl() throws Exception {
        BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "jpg", out);
        return "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(out.toByteArray());
    }

    @Test
    void healthEndpointAndSecurityHeadersWork() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.database").value("UP"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"));
    }

    @Test
    void loginRateLimiterReturns429AfterThreshold() throws Exception {
        loginRateLimitFilter.reset();
        String body = objectMapper.writeValueAsString(Map.of("email", "nobody@testnexus.com", "password", "wrong"));
        for (int i = 0; i < 20; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .header("X-Forwarded-For", "198.51.100.77")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", "198.51.100.77")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isTooManyRequests());
        loginRateLimitFilter.reset();
    }

    @Test
    void websocketSockJsAllowsConfiguredFrontendOrigins() throws Exception {
        mockMvc.perform(get("/ws/info").header("Origin", "http://localhost:3000"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
        mockMvc.perform(get("/ws/info").header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }

    private String login(String email, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();
        JsonNode node = objectMapper.readTree(res.getResponse().getContentAsString());
        return node.get("token").asText();
    }

    @Test
    void sqlSandboxAllowsSelectAndBlocksDrop() {
        String seed = "CREATE TABLE emp (id INT, name VARCHAR(50)); INSERT INTO emp VALUES (1, 'Alice'), (2, 'Bob');";
        SqlSandboxService.SqlResult ok = sqlSandboxService.run(seed, "SELECT name FROM emp WHERE id = 1");
        assertThat(ok.error()).isNull();
        assertThat(ok.rows()).hasSize(1);

        SqlSandboxService.SqlResult blocked = sqlSandboxService.run(seed, "DROP TABLE emp");
        assertThat(blocked.error()).isNotNull();
    }

    @Test
    void fullEndToEndFlowAcrossAllFiveModules() throws Exception {
        // ── Module 1: Authentication, RBAC, Audit Logs & Settings ──────────────
        String adminToken = login("headadmin@testnexus.com", "TestNexus@123");
        String facultyToken = login("faculty@testnexus.com", "TestNexus@123");
        String studentToken = login("student@testnexus.com", "TestNexus@123");

        mockMvc.perform(get("/api/users/profile").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("student@testnexus.com"));

        mockMvc.perform(get("/api/audit-logs").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/audit-logs").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/settings").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        // ── Module 2: Question Bank & Exam Creation / Approval ─────────────────
        Map<String, Object> qPayload = Map.of(
                "type", "MCQ",
                "topic", "Algorithms",
                "difficulty", "Easy",
                "marks", 10,
                "questionText", "What is the time complexity of binary search?",
                "options", List.of("O(n)", "O(log n)", "O(n^2)", "O(1)"),
                "correctIndex", 1
        );
        MvcResult qRes = mockMvc.perform(post("/api/questions")
                        .header("Authorization", "Bearer " + facultyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(qPayload)))
                .andExpect(status().isCreated())
                .andReturn();
        long questionId = objectMapper.readTree(qRes.getResponse().getContentAsString()).get("id").asLong();

        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        Map<String, Object> examPayload = new java.util.HashMap<>();
        examPayload.put("title", "Midterm Algorithms");
        examPayload.put("mode", "MCQ");
        examPayload.put("duration", 30);
        examPayload.put("startTime", now.minusMinutes(5).toString());
        examPayload.put("endTime", now.plusHours(1).toString());
        examPayload.put("showResult", true);
        examPayload.put("finalExam", true);
        examPayload.put("webcamEnabled", true);
        examPayload.put("maxTabSwitches", 5);
        examPayload.put("mcqQuestionIds", List.of(questionId));
        MvcResult examRes = mockMvc.perform(post("/api/exams/create")
                        .header("Authorization", "Bearer " + facultyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(examPayload)))
                .andExpect(status().isCreated())
                .andReturn();
        long examId = objectMapper.readTree(examRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(patch("/api/exams/" + examId + "/submit-for-approval")
                        .header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/exams/" + examId + "/approve")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));

        // ── Module 3: Exam Taking & Timer Start ────────────────────────────────
        mockMvc.perform(post("/api/exams/" + examId + "/start")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remainingSeconds").isNumber());

        // ── Module 4: Proctoring, OpenCV Snapshot, WebSocket Events & Notifications ──
        User student = userRepository.findByEmail("student@testnexus.com").orElseThrow();
        Exam exam = examRepository.findById(examId).orElseThrow();

        mockMvc.perform(get("/api/proctoring/timer/" + examId)
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remainingSeconds").isNumber());

        // Real OpenCV face detection snapshot upload (blank image -> no_face)
        mockMvc.perform(post("/api/proctoring/snapshot/" + examId)
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("image", blankJpegDataUrl()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.faceStatus").value("no_face"));

        // WebSocket TAB_SWITCH & FULLSCREEN_EXIT event handling -> persisted to activity_logs
        examWebSocketHandler.handleExamEvent(ExamSessionMessage.builder()
                .type("TAB_SWITCH").examId(examId).studentId(student.getId()).violationCount(1).build());
        examWebSocketHandler.handleExamEvent(ExamSessionMessage.builder()
                .type("FULLSCREEN_EXIT").examId(examId).studentId(student.getId()).build());
        assertThat(activityLogRepository.findByStudentIdAndExamId(student.getId(), examId).size()).isGreaterThanOrEqualTo(3);

        // Faculty can view snapshots (RBAC fix verified); student cannot
        mockMvc.perform(get("/api/proctoring/snapshots/" + examId + "/" + student.getId())
                        .header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].faceStatus").value("no_face"));
        mockMvc.perform(get("/api/proctoring/snapshots/" + examId + "/" + student.getId())
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        ExamAttempt attempt = examAttemptService.startAttempt(examId, student);
        antiCheatingService.logEvent(attempt, student, exam, "TAB_SWITCH", "Switched tab", 2, 15);
        assertThat(antiCheatingService.getSuspiciousScoreForAttempt(attempt.getId())).isEqualTo(15);

        notificationService.send(student, "PROCTORING_ALERT", "Warning", "Stay on exam tab", "EXAM", examId);
        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Warning"));
        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(1));

        // ── Module 5: Grading, Results, Analysis, Certificates & Analytics ─────
        Map<String, Object> submitPayload = Map.of(
                "mcqAnswers", Map.of(String.valueOf(questionId), 1),
                "submitReason", "manual",
                "tabSwitchCount", 1,
                "timeUsedSeconds", 120
        );
        MvcResult submitRes = mockMvc.perform(post("/api/exams/" + examId + "/submit")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(submitPayload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mcqScore").value(10))
                .andExpect(jsonPath("$.percentage").value(100.0))
                .andExpect(jsonPath("$.passed").value(true))
                .andReturn();
        long resultId = objectMapper.readTree(submitRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/results/my").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(resultId));

        mockMvc.perform(get("/api/results/" + resultId + "/analysis").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overall.correct").value(1));

        MvcResult certRes = mockMvc.perform(post("/api/certificates")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("examResultId", resultId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.certId").isNotEmpty())
                .andReturn();
        String certId = objectMapper.readTree(certRes.getResponse().getContentAsString()).get("certId").asText();

        mockMvc.perform(get("/api/certificates/" + certId).header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentName").value("Student Demo"));

        mockMvc.perform(get("/api/analytics/summary").header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalSubmissions").value(1));

        mockMvc.perform(get("/api/analytics/exams/" + examId).header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.passCount").value(1));

        mockMvc.perform(get("/api/leaderboard/exam/" + examId).header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entries[0].studentName").value("Student Demo"));

        // Module 5 CSV export + Module 2 exam clone (creates DRAFT) & preview + Module 1 logout
        mockMvc.perform(get("/api/results/export?examId=" + examId).header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk());

        MvcResult cloneRes = mockMvc.perform(post("/api/exams/" + examId + "/clone").header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isCreated())
                .andReturn();
        long clonedExamId = objectMapper.readTree(cloneRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/exams/" + clonedExamId + "/preview").header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk());

        // Module 2 CSV import/export & FileUpload endpoints
        mockMvc.perform(post("/api/csv/import/users")
                        .header("Authorization", "Bearer " + facultyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("csvContent", "name,email\nDemo,demo@hust.edu.vn"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parsedRows").value(1));

        mockMvc.perform(get("/api/csv/export/users").header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk());

        MvcResult uploadRes = mockMvc.perform(post("/api/uploads")
                        .header("Authorization", "Bearer " + facultyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fileName", "diagram.png", "originalFileName", "diagram.png",
                                "fileType", "image/png", "fileSize", "1024",
                                "filePath", "/uploads/diagram.png", "uploadCategory", "QUESTION"))))
                .andExpect(status().isCreated())
                .andReturn();
        long uploadId = objectMapper.readTree(uploadRes.getResponse().getContentAsString()).get("id").asLong();
        mockMvc.perform(get("/api/uploads/my").header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(uploadId));

        mockMvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());
    }
}
