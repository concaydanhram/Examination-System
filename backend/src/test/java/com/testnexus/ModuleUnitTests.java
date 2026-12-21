package com.testnexus;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.testnexus.module1_auth.entity.User;
import com.testnexus.module2_exam.service.CsvImportExportService;
import com.testnexus.module3_taking.service.SqlSandboxService;
import com.testnexus.module3_taking.util.ShuffleUtil;
import com.testnexus.module3_taking.websocket.ExamTimerStore;
import com.testnexus.module5_grading.service.GradingService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ModuleUnitTests {

    @Test
    void shuffleUtilIsDeterministicAndReversible() {
        long studentId = 42L;
        long questionId = 7L;
        int size = 4;
        List<Integer> perm1 = ShuffleUtil.optionPermutation(studentId, questionId, size);
        List<Integer> perm2 = ShuffleUtil.optionPermutation(studentId, questionId, size);
        assertThat(perm1).isEqualTo(perm2).containsExactlyInAnyOrder(0, 1, 2, 3);

        for (int displayIdx = 0; displayIdx < size; displayIdx++) {
            int orig = ShuffleUtil.toOriginalIndex(studentId, questionId, size, displayIdx);
            int back = ShuffleUtil.toDisplayIndex(studentId, questionId, size, orig);
            assertThat(back).isEqualTo(displayIdx);
        }
    }

    @Test
    void examTimerStoreTracksAndEndsSessions() {
        ExamTimerStore store = new ExamTimerStore();
        assertThat(store.hasSession(10L, 20L)).isFalse();
        assertThat(store.getRemainingSeconds(10L, 20L)).isEqualTo(-1);

        store.startSession(10L, 20L, 15);
        assertThat(store.hasSession(10L, 20L)).isTrue();
        assertThat(store.getRemainingSeconds(10L, 20L)).isBetween(890L, 900L);

        store.endSession(10L, 20L);
        assertThat(store.hasSession(10L, 20L)).isFalse();
    }

    @Test
    void csvImportExportParsesAndExportsProperly() {
        CsvImportExportService svc = new CsvImportExportService();
        String csv = "name,email,role\nNguyen An,an@test.edu,ROLE_STUDENT\nTran Binh,binh@test.edu,ROLE_FACULTY\n";
        List<Map<String, String>> rows = svc.parseCsvUsers(csv);
        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).get("email")).isEqualTo("an@test.edu");

        User u = User.builder().name("Le, Hoang").email("hoang@test.edu").role(User.Role.ROLE_STUDENT).build();
        String exported = svc.exportUsersCsv(List.of(u));
        assertThat(exported).contains("\"Le, Hoang\"").contains("ROLE_STUDENT");
    }

    @Test
    void sqlSandboxGradesOrderInsensitiveAndBlocksWrites() {
        SqlSandboxService svc = new SqlSandboxService(new ObjectMapper());
        String seed = "CREATE TABLE scores (id INT, val INT); INSERT INTO scores VALUES (1, 90), (2, 80);";
        String expected = "[{\"id\":2,\"val\":80},{\"id\":1,\"val\":90}]";

        SqlSandboxService.SqlGrade grade = svc.grade(seed, expected, "SELECT id, val FROM scores ORDER BY id ASC");
        assertThat(grade.allMatch()).isTrue();
        assertThat(grade.matchedRows()).isEqualTo(2);

        SqlSandboxService.SqlResult blocked = svc.run(seed, "DELETE FROM scores");
        assertThat(blocked.error()).contains("Only SELECT");
    }

    @Test
    void gradingServiceComputesGradesAndParsesIds() {
        GradingService svc = new GradingService(null, null, new ObjectMapper(), null, null);
        assertThat(svc.computeGrade(90.0)).isEqualTo("A");
        assertThat(svc.computeGrade(72.0)).isEqualTo("B");
        assertThat(svc.computeGrade(58.0)).isEqualTo("C");
        assertThat(svc.computeGrade(42.0)).isEqualTo("D");
        assertThat(svc.computeGrade(20.0)).isEqualTo("F");
        assertThat(svc.parseIdList("[1, 2, 5]")).containsExactly(1L, 2L, 5L);
    }
}
