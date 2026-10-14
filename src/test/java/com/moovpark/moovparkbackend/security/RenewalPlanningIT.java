package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentClass;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CompletionResult;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * docs/VONG_DOI_HOC_VIEN_PLAN.md L5b (migration V66): gợi ý lớp tiếp theo lộ trình khoá, đề nghị tự động và bảng theo dõi tái tục.
 */
class RenewalPlanningIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String BASE = "/api/partner/enrollments/renewals";

    @Autowired CourseRepository courseRepository;
    @Autowired AcademicProgramRepository programRepository;

    private final class Setup {
        final Partner root = rootCenter("L5b" + uid());
        final User owner = ownerUserOf(root);
        final AcademicProgram program = programRepository.save(AcademicProgram.builder().partnerId(root.getId()).name("Program " + uid()).build());
        final Course level1;
        final Course level2;
        final ClassEntity from;
        final ClassEntity nextOpen;
        final ClassEntity nextFull;
        final ClassEntity retake;
        final Student passed = studentOf(root, null);
        final Student failed = studentOf(root, null);
        final Student undecided = studentOf(root, null);

        Setup() {
            level2 = courseRepository.save(Course.builder().partnerId(root.getId()).programId(program.getId()).title("Level 2").level("L2").levelOrder(2).build());
            level1 = courseRepository.save(Course.builder().partnerId(root.getId()).programId(program.getId()).title("Level 1").level("L1").levelOrder(1)
                    .nextCourseIds(List.of(level2.getId())).build());
            from = classWith(level1, 10, LocalDate.now().minusDays(1));
            nextOpen = classWith(level2, 5, null);
            nextFull = classWith(level2, 1, null);
            retake = classWith(level1, 5, null);
            enrollStudent(studentOf(root, null), nextFull);
            for (Student s : new Student[]{passed, failed, undecided}) enrollStudent(s, from);
            setResult(passed, CompletionResult.COMPLETED);
            setResult(failed, CompletionResult.NOT_COMPLETED);
        }

        private ClassEntity classWith(Course course, int capacity, LocalDate endDate) {
            ClassEntity c = classOf(root);
            c.setCourseId(course.getId());
            c.setCapacity(capacity);
            c.setEndDate(endDate);
            return classRepository.save(c);
        }

        private void setResult(Student student, CompletionResult result) {
            StudentClass sc = studentClassRepository.findByStudentIdAndClassId(student.getId(), from.getId()).orElseThrow();
            sc.setCompletionResult(result);
            studentClassRepository.save(sc);
        }
    }

    private MvcResult call(MockHttpServletRequestBuilder req, User caller, String json) throws Exception {
        req.header("Authorization", bearer(caller));
        if (json != null) req.contentType(MediaType.APPLICATION_JSON).content(json);
        return mockMvc.perform(req).andReturn();
    }

    private JsonNode suggestionOf(JsonNode all, Integer studentId) {
        for (JsonNode n : all) if (n.get("studentId").asInt() == studentId) return n;
        throw new AssertionError("no suggestion for " + studentId);
    }

    @Test
    @DisplayName("L5: hoàn thành → khoá tiếp theo của lộ trình; chưa hoàn thành → học lại cùng khoá; bỏ lớp đầy")
    void suggestionsFollowTheCoursePath() throws Exception {
        Setup s = new Setup();

        MvcResult res = call(get(BASE + "/suggestions").param("classId", s.from.getId().toString()), s.owner, null);
        assertThat(res.getResponse().getStatus()).as(body(res)).isEqualTo(200);
        JsonNode all = JSON.readTree(body(res));

        JsonNode passed = suggestionOf(all, s.passed.getId());
        assertThat(passed.get("candidates")).hasSize(1);
        assertThat(passed.at("/candidates/0/classId").asInt()).isEqualTo(s.nextOpen.getId());
        assertThat(passed.at("/candidates/0/reason").asText()).isEqualTo("NEXT_COURSE");
        JsonNode failed = suggestionOf(all, s.failed.getId());
        assertThat(failed.findValuesAsText("classId")).containsExactly(s.retake.getId().toString());
        assertThat(failed.at("/candidates/0/reason").asText()).isEqualTo("RETAKE");
    }

    @Test
    @DisplayName("L5: đề nghị tự động giữ chỗ cho từng học viên có gợi ý; bảng theo dõi gộp đề nghị, khảo sát và kết quả ghi tay")
    void autoOfferAndBoard() throws Exception {
        Setup s = new Setup();

        MvcResult res = call(post(BASE + "/offers/auto"), s.owner, "{\"classId\":" + s.from.getId() + "}");
        assertThat(res.getResponse().getStatus()).as(body(res)).isEqualTo(201);
        JsonNode result = JSON.readTree(body(res));
        // Cả ba học viên (kể cả người chưa chốt kết quả, được coi như hoàn thành khi gợi ý) có lớp còn chỗ.
        assertThat(result.get("created")).hasSize(3);
        assertThat(result.get("failures")).isEmpty();

        JsonNode board = JSON.readTree(body(call(get(BASE + "/board").param("classId", s.from.getId().toString()), s.owner, null)));
        JsonNode passedRow = boardRow(board, s.passed.getId());
        assertThat(passedRow.get("state").asText()).isEqualTo("OFFERED");
        assertThat(passedRow.at("/offer/toClassId").asInt()).isEqualTo(s.nextOpen.getId());

        MvcResult outcome = call(put(BASE + "/outcomes"), s.owner, "{\"studentId\":" + s.undecided.getId() + ",\"fromClassId\":"
                + s.from.getId() + ",\"outcome\":\"NOT_CONTINUING\",\"reason\":\"Moving abroad\"}");
        assertThat(outcome.getResponse().getStatus()).as(body(outcome)).isEqualTo(200);
        JsonNode undecided = JSON.readTree(body(outcome));
        assertThat(undecided.get("state").asText()).isEqualTo("NOT_CONTINUING");
        assertThat(undecided.get("outcomeReason").asText()).isEqualTo("Moving abroad");
    }

    @Test
    @DisplayName("L5: trung tâm khác không xem được gợi ý, bảng theo dõi hay ghi kết quả")
    void tenantIsolation() throws Exception {
        Setup s = new Setup();
        User stranger = ownerUserOf(rootCenter("L5bstranger" + uid()));

        assertThat(call(get(BASE + "/suggestions").param("classId", s.from.getId().toString()), stranger, null).getResponse().getStatus()).isEqualTo(404);
        assertThat(call(get(BASE + "/board").param("classId", s.from.getId().toString()), stranger, null).getResponse().getStatus()).isEqualTo(404);
        assertThat(call(put(BASE + "/outcomes"), stranger, "{\"studentId\":" + s.passed.getId() + ",\"fromClassId\":" + s.from.getId()
                + ",\"outcome\":\"CONTINUING\"}").getResponse().getStatus()).isEqualTo(404);
    }

    private JsonNode boardRow(JsonNode board, Integer studentId) {
        for (JsonNode n : board) if (n.get("studentId").asInt() == studentId) return n;
        throw new AssertionError("no board row for " + studentId);
    }

    @Test
    @DisplayName("L5: KPI hoàn thành / tái tục theo lớp, giáo viên và chi nhánh trên các lớp kết thúc trong khoảng ngày")
    void kpiCountsCompletionAndRenewal() throws Exception {
        Setup s = new Setup();
        call(post(BASE + "/offers/auto"), s.owner, "{\"classId\":" + s.from.getId() + "}");
        // failed được nhân viên ghi "sẽ học tiếp"; đề nghị của hai người còn lại chưa ai nhận.
        call(put(BASE + "/outcomes"), s.owner, "{\"studentId\":" + s.failed.getId() + ",\"fromClassId\":" + s.from.getId()
                + ",\"outcome\":\"CONTINUING\"}");

        String range = "&from=" + LocalDate.now().minusDays(10) + "&to=" + LocalDate.now();
        JsonNode byClass = JSON.readTree(body(call(get(BASE + "/kpi?groupBy=class" + range), s.owner, null)));
        assertThat(byClass.at("/total/decided").asInt()).isEqualTo(2);
        assertThat(byClass.at("/total/completed").asInt()).isEqualTo(1);
        assertThat(byClass.at("/total/completionRate").asDouble()).isEqualTo(50.0);
        assertThat(byClass.at("/total/offered").asInt()).isEqualTo(3);
        assertThat(byClass.at("/total/renewed").asInt()).as("only the student recorded as continuing").isEqualTo(1);
        assertThat(byClass.get("groups")).hasSize(1);

        assertThat(JSON.readTree(body(call(get(BASE + "/kpi?groupBy=branch" + range), s.owner, null))).get("groups")).hasSize(1);
        assertThat(call(get(BASE + "/kpi?groupBy=nonsense" + range), s.owner, null).getResponse().getStatus()).isEqualTo(400);
        assertThat(call(get(BASE + "/kpi?from=2020-01-01&to=2026-01-01"), s.owner, null).getResponse().getStatus()).isEqualTo(400);
    }
}
