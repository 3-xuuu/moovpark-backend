package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * docs/HOC_BA_DIEN_TU_PLAN.md Q9 (§15): một lớp nhiều giáo viên môn. Môn = mục cấp 1 của khung; mỗi giáo viên chỉ ghi phần mình,
 * giáo viên chủ nhiệm chấm phần chưa giao và là người duy nhất nộp phiếu.
 */
class PeriodReportGraderIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired CourseRepository courseRepository;
    @Autowired AcademicProgramRepository programRepository;

    private static final String FRAMEWORK = """
            {"scales":[{"code":"ten","kind":"NUMERIC","min":0,"max":10}],
             "rounding":{"decimals":1,"stage":"FINAL_ONLY"},
             "items":[{"code":"math","scale":"ten"},{"code":"eng","scale":"ten"},{"code":"art","scale":"ten"}]}""";

    private final class Fixture {
        final Partner root = rootCenter("Q9" + uid());
        final User owner = ownerUserOf(root);
        final User homeroom = teacherOf(root);
        final User mathTeacher = teacherOf(root);
        final User engTeacher = teacherOf(root);
        final Course course;
        final ClassEntity clazz;
        final Student ann;
        int periodId;
        int frameworkId;
        String base;

        Fixture() throws Exception {
            AcademicProgram program = programRepository.save(AcademicProgram.builder()
                    .partnerId(root.getId()).name("Program " + uid()).build());
            course = courseRepository.save(Course.builder().partnerId(root.getId()).programId(program.getId())
                    .title("Course " + uid()).level("L1").build());
            clazz = classOf(root);
            clazz.setCourseId(course.getId());
            clazz.setTeacherId(teacherIdOf(homeroom));
            classRepository.save(clazz);
            ann = studentOf(root, null);
            ann.setFullName("Ann " + uid());
            studentRepository.save(ann);
            enrollStudent(ann, clazz);
            frameworkId = idOf(send(post("/api/assessment-frameworks"), owner,
                    "{\"name\":\"FW\",\"courseId\":" + course.getId() + ",\"definition\":" + FRAMEWORK + "}"));
            assertThat(status(send(post("/api/assessment-frameworks/" + frameworkId + "/publish"), owner, null))).isEqualTo(200);
            periodId = newPeriod("2026-09-01", "2026-12-20");
            base = "/api/academic-periods/" + periodId + "/classes/" + clazz.getId();
        }

        int newPeriod(String from, String to) throws Exception {
            int typeId = idOf(send(post("/api/period-types"), owner, "{\"code\":\"T" + uid() + "\",\"label\":{\"vi\":\"Kỳ\"}}"));
            int id = idOf(send(post("/api/academic-periods"), owner, "{\"periodTypeId\":" + typeId
                    + ",\"name\":{\"vi\":\"Kỳ " + uid() + "\"},\"startDate\":\"" + from + "\",\"endDate\":\"" + to + "\","
                    + "\"approvalSteps\":1,\"releaseMode\":\"ON_APPROVE\"}"));
            send(post("/api/academic-periods/" + id + "/classes"), owner, "{\"classIds\":[" + clazz.getId() + "]}");
            return id;
        }

        void startGrading(int id) throws Exception {
            assertThat(status(send(patch("/api/academic-periods/" + id + "/status"), owner, "{\"status\":\"GRADING\"}"))).isEqualTo(200);
        }

        void assign() throws Exception {
            MvcResult r = send(put(base + "/graders"), owner, "{\"assignments\":["
                    + "{\"itemCode\":\"math\",\"teacherId\":" + teacherIdOf(mathTeacher) + "},"
                    + "{\"itemCode\":\"eng\",\"teacherId\":" + teacherIdOf(engTeacher) + "}]}");
            assertThat(status(r)).as(body(r)).isEqualTo(200);
        }

        String row(String comment, String entries, String subjectComments) {
            return "{\"studentId\":" + ann.getId() + (comment == null ? "" : ",\"comment\":\"" + comment + "\"")
                    + (entries == null ? "" : ",\"entries\":" + entries)
                    + (subjectComments == null ? "" : ",\"subjectComments\":" + subjectComments) + "}";
        }

        MvcResult save(User caller, String row) throws Exception {
            return send(put(base + "/report-grid"), caller, "{\"rows\":[" + row + "]}");
        }

        JsonNode grid(User caller) throws Exception {
            MvcResult r = send(get(base + "/report-grid"), caller, null);
            assertThat(status(r)).as(body(r)).isEqualTo(200);
            return JSON.readTree(body(r));
        }
    }

    private MvcResult send(MockHttpServletRequestBuilder request, User caller, String json) throws Exception {
        request.header("Authorization", bearer(caller));
        if (json != null) request.contentType(MediaType.APPLICATION_JSON).content(json);
        return mockMvc.perform(request).andReturn();
    }

    private int idOf(MvcResult result) throws Exception {
        assertThat(result.getResponse().getStatus()).as(body(result)).isBetween(200, 201);
        JsonNode node = JSON.readTree(body(result));
        return node.has("id") ? node.get("id").asInt() : node.get("summary").get("id").asInt();
    }

    private int status(MvcResult r) {
        return r.getResponse().getStatus();
    }

    private JsonNode json(MvcResult r) throws Exception {
        return JSON.readTree(body(r));
    }

    private static String entry(String item, int score) {
        return "{\"item\":\"" + item + "\",\"score\":" + score + "}";
    }

    private static String entries(String... items) {
        return "[" + String.join(",", items) + "]";
    }

    private JsonNode firstRow(JsonNode grid) {
        return grid.get("rows").get(0);
    }

    private boolean hasEntry(JsonNode row, String item) {
        for (JsonNode e : row.get("entries")) if (item.equals(e.get("item").asText())) return true;
        return false;
    }

    // ───────────────────────── tests ─────────────────────────

    @Test
    @DisplayName("Q9: chỉ chủ / học vụ gán giáo viên môn; môn lạ, giáo viên trung tâm khác bị từ chối")
    void assignmentRules() throws Exception {
        Fixture f = new Fixture();
        f.startGrading(f.periodId);   // the framework is locked for the class when the period starts grading
        String body = "{\"assignments\":[{\"itemCode\":\"math\",\"teacherId\":" + teacherIdOf(f.mathTeacher) + "}]}";

        assertThat(status(send(put(f.base + "/graders"), f.homeroom, body))).isEqualTo(403);
        assertThat(status(send(put(f.base + "/graders"), f.owner,
                "{\"assignments\":[{\"itemCode\":\"nope\",\"teacherId\":" + teacherIdOf(f.mathTeacher) + "}]}"))).isEqualTo(400);
        Partner other = rootCenter("Q9o" + uid());
        User stranger = teacherOf(other);
        assertThat(status(send(put(f.base + "/graders"), f.owner,
                "{\"assignments\":[{\"itemCode\":\"math\",\"teacherId\":" + teacherIdOf(stranger) + "}]}"))).isEqualTo(404);

        MvcResult ok = send(put(f.base + "/graders"), f.owner, body);
        assertThat(status(ok)).as(body(ok)).isEqualTo(200);
        assertThat(json(ok)).hasSize(1);
        assertThat(json(ok).get(0).get("itemCode").asText()).isEqualTo("math");
        assertThat(status(send(get(f.base + "/graders"), f.mathTeacher, null))).isEqualTo(200);
    }

    @Test
    @DisplayName("Q9: giáo viên môn thấy lưới, chỉ ghi môn mình; điểm môn khác bị từ chối và không đè điểm người khác")
    void subjectTeachersWriteOnlyTheirOwnPart() throws Exception {
        Fixture f = new Fixture();
        f.startGrading(f.periodId);
        f.assign();

        JsonNode mathGrid = f.grid(f.mathTeacher);
        assertThat(mathGrid.get("role").asText()).isEqualTo("SUBJECT");
        assertThat(mathGrid.get("editableItemCodes")).hasSize(1);
        assertThat(mathGrid.get("editableItemCodes").get(0).asText()).isEqualTo("math");

        MvcResult mathSaved = f.save(f.mathTeacher, f.row(null, entries(entry("math", 8)), null));
        assertThat(json(mathSaved).get("failed").asInt()).as(body(mathSaved)).isZero();

        MvcResult trespass = f.save(f.mathTeacher, f.row(null, entries(entry("math", 8), entry("eng", 10)), null));
        assertThat(json(trespass).get("rows").get(0).get("errorCode").asText()).isEqualTo("ENTRIES_INVALID");

        MvcResult engSaved = f.save(f.engTeacher, f.row(null, entries(entry("eng", 7)), null));
        assertThat(json(engSaved).get("failed").asInt()).as(body(engSaved)).isZero();

        JsonNode row = firstRow(f.grid(f.homeroom));
        assertThat(hasEntry(row, "math")).as("math kept after eng teacher saved").isTrue();
        assertThat(hasEntry(row, "eng")).isTrue();
        assertThat(row.get("parts")).hasSize(3);
        for (JsonNode part : row.get("parts")) {
            assertThat(part.get("complete").asBoolean()).as(part.get("itemCode").asText())
                    .isEqualTo(!"art".equals(part.get("itemCode").asText()));
        }
    }

    @Test
    @DisplayName("Q9: giáo viên chủ nhiệm chỉ chấm phần chưa giao, là người duy nhất nộp; nộp thiếu môn thì báo môn nào thiếu")
    void homeroomTeacherSubmitsOnceEveryPartIsDone() throws Exception {
        Fixture f = new Fixture();
        f.startGrading(f.periodId);
        f.assign();
        f.save(f.mathTeacher, f.row(null, entries(entry("math", 8)), null));
        f.save(f.engTeacher, f.row(null, entries(entry("eng", 7)), null));

        JsonNode homeGrid = f.grid(f.homeroom);
        assertThat(homeGrid.get("role").asText()).isEqualTo("MAIN");
        assertThat(homeGrid.get("editableItemCodes")).hasSize(1);
        assertThat(homeGrid.get("editableItemCodes").get(0).asText()).isEqualTo("art");

        MvcResult takingOver = f.save(f.homeroom, f.row(null, entries(entry("math", 1)), null));
        assertThat(json(takingOver).get("rows").get(0).get("errorCode").asText()).isEqualTo("ENTRIES_INVALID");

        int reportId = firstRow(homeGrid).get("reportId").asInt();
        // Giáo viên môn không nộp được, kể cả khi phần của mình đã xong.
        assertThat(status(send(post("/api/period-reports/" + reportId + "/submit"), f.mathTeacher, null))).isEqualTo(403);
        // Chủ nhiệm nộp khi còn thiếu môn art → bị chặn, thông báo nêu môn thiếu.
        MvcResult early = send(post("/api/period-reports/" + reportId + "/submit"), f.homeroom, null);
        assertThat(status(early)).isEqualTo(400);
        assertThat(body(early)).contains("REPORT_INCOMPLETE").contains("art");

        MvcResult art = f.save(f.homeroom, f.row("Good term", entries(entry("art", 9)), null));
        assertThat(json(art).get("failed").asInt()).as(body(art)).isZero();
        MvcResult submitted = send(post("/api/period-reports/" + reportId + "/submit"), f.homeroom, null);
        assertThat(status(submitted)).as(body(submitted)).isEqualTo(200);
    }

    @Test
    @DisplayName("Q9: giáo viên môn không sửa nhận xét chung; nhận xét môn chỉ ghi được ở môn mình và vào bản chụp khi nộp")
    void subjectCommentsStayInTheirOwnSubject() throws Exception {
        Fixture f = new Fixture();
        f.startGrading(f.periodId);
        f.assign();

        MvcResult general = f.save(f.mathTeacher, f.row("Overall comment", entries(entry("math", 8)), null));
        assertThat(json(general).get("rows").get(0).get("errorCode").asText()).isEqualTo("FORBIDDEN");

        MvcResult wrongSubject = f.save(f.engTeacher, f.row(null, entries(entry("eng", 7)), "{\"math\":\"Nice\"}"));
        assertThat(json(wrongSubject).get("rows").get(0).get("errorCode").asText()).isEqualTo("FORBIDDEN");

        MvcResult mine = f.save(f.mathTeacher, f.row(null, entries(entry("math", 8)), "{\"math\":\"Strong algebra\"}"));
        assertThat(json(mine).get("failed").asInt()).as(body(mine)).isZero();
        int reportId = firstRow(f.grid(f.mathTeacher)).get("reportId").asInt();
        MvcResult detail = send(get("/api/period-reports/" + reportId), f.owner, null);
        assertThat(json(detail).get("subjectComments").get("math").asText()).isEqualTo("Strong algebra");
        assertThat(json(detail).get("graders")).hasSize(2);
        // PDF dựng được khi phiếu có giáo viên môn + nhận xét môn (dòng thụt dưới môn).
        MvcResult pdf = send(get("/api/period-reports/" + reportId + "/report.pdf"), f.owner, null);
        assertThat(status(pdf)).isEqualTo(200);
        assertThat(pdf.getResponse().getContentAsByteArray()).startsWith("%PDF".getBytes());
    }

    @Test
    @DisplayName("Q9: grading-scopes cho biết vai trò MAIN / SUBJECT; giáo viên môn thấy phiếu trong danh sách của mình")
    void gradingScopesAndMineIncludeSubjectTeachers() throws Exception {
        Fixture f = new Fixture();
        f.startGrading(f.periodId);
        f.assign();
        f.save(f.mathTeacher, f.row(null, entries(entry("math", 8)), null));

        JsonNode math = json(send(get("/api/period-reports/grading-scopes"), f.mathTeacher, null));
        assertThat(math).hasSize(1);
        assertThat(math.get(0).get("role").asText()).isEqualTo("SUBJECT");
        assertThat(math.get(0).get("itemCodes").get(0).asText()).isEqualTo("math");
        JsonNode home = json(send(get("/api/period-reports/grading-scopes"), f.homeroom, null));
        assertThat(home.get(0).get("role").asText()).isEqualTo("MAIN");

        assertThat(json(send(get("/api/period-reports/mine"), f.mathTeacher, null))).hasSize(1);
    }

    @Test
    @DisplayName("Q9: kỳ sau cùng dòng khung kế thừa giáo viên môn của kỳ trước khi sang GRADING")
    void nextPeriodInheritsTheSubjectTeachers() throws Exception {
        Fixture f = new Fixture();
        f.startGrading(f.periodId);
        f.assign();

        int next = f.newPeriod("2027-01-10", "2027-04-20");
        f.startGrading(next);

        MvcResult carried = send(get("/api/academic-periods/" + next + "/classes/" + f.clazz.getId() + "/graders"), f.owner, null);
        assertThat(json(carried)).as(body(carried)).hasSize(2);
    }
}
