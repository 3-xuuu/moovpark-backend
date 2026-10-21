package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.PeriodReportRepository;
import com.moovpark.moovparkbackend.services.EnrollmentService;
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
 * docs/HOC_BA_DIEN_TU_PLAN.md H4: lưới chấm cả lớp — một lần đọc khung + mọi học viên, lưu nhiều dòng (dòng lỗi không chặn dòng
 * khác), nộp cả lớp (phiếu thiếu điểm bị từ chối riêng).
 */
class PeriodReportGridIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired CourseRepository courseRepository;
    @Autowired AcademicProgramRepository programRepository;
    @Autowired PeriodReportRepository periodReportRepository;
    @Autowired EnrollmentService enrollmentService;

    private static final String FRAMEWORK = """
            {"scales":[{"code":"ten","kind":"NUMERIC","min":0,"max":10}],
             "rounding":{"decimals":1,"stage":"FINAL_ONLY"},
             "items":[{"code":"overall","type":"GROUP","scale":"ten","aggregation":"AVERAGE","children":[
                {"code":"listening","scale":"ten"},{"code":"writing","scale":"ten"}]}]}""";

    private final class Fixture {
        final Partner root = rootCenter("H4" + uid());
        final User owner = ownerUserOf(root);
        final User teacher = teacherOf(root);
        final Course course;
        final ClassEntity clazz;
        final Student ann;
        final Student bob;
        final Student cara;
        int periodId;
        String base;

        Fixture(boolean withFramework) throws Exception {
            AcademicProgram program = programRepository.save(AcademicProgram.builder()
                    .partnerId(root.getId()).name("Program " + uid()).build());
            course = courseRepository.save(Course.builder().partnerId(root.getId()).programId(program.getId())
                    .title("Course " + uid()).level("L1").build());
            clazz = classOf(root);
            clazz.setCourseId(course.getId());
            classRepository.save(clazz);
            ann = student("Ann");
            bob = student("Bob");
            cara = student("Cara");
            if (withFramework) {
                int fw = idOf(send(post("/api/assessment-frameworks"), owner,
                        "{\"name\":\"FW\",\"courseId\":" + course.getId() + ",\"definition\":" + FRAMEWORK + "}"));
                assertThat(status(send(post("/api/assessment-frameworks/" + fw + "/publish"), owner, null))).isEqualTo(200);
            }
            int typeId = idOf(send(post("/api/period-types"), owner, "{\"code\":\"T" + uid() + "\",\"label\":{\"vi\":\"Kỳ\"}}"));
            periodId = idOf(send(post("/api/academic-periods"), owner, "{\"periodTypeId\":" + typeId
                    + ",\"name\":{\"vi\":\"Kỳ " + uid() + "\"},\"startDate\":\"2026-09-01\",\"endDate\":\"2026-12-20\","
                    + "\"approvalSteps\":1,\"releaseMode\":\"ON_APPROVE\"}"));
            send(post("/api/academic-periods/" + periodId + "/classes"), owner, "{\"classIds\":[" + clazz.getId() + "]}");
            send(patch("/api/academic-periods/" + periodId + "/status"), owner, "{\"status\":\"GRADING\"}");
            base = "/api/academic-periods/" + periodId + "/classes/" + clazz.getId() + "/report-grid";
        }

        Student student(String name) {
            Student s = studentOf(root, null);
            s.setFullName(name + " " + uid());
            studentRepository.save(s);
            enrollStudent(s, clazz);
            return s;
        }

        String row(Student s, String comment, String entries) {
            return "{\"studentId\":" + s.getId() + (comment == null ? "" : ",\"comment\":\"" + comment + "\"")
                    + (entries == null ? "" : ",\"entries\":" + entries) + "}";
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

    private JsonNode rowOf(JsonNode array, Student s) {
        for (JsonNode n : array) if (n.get("studentId").asInt() == s.getId()) return n;
        throw new AssertionError("no row for student " + s.getId() + " in " + array);
    }

    // ───────────────────────── tests ─────────────────────────

    @Test
    @DisplayName("H4: đọc lưới có khung đã chốt và mọi học viên đang học; học viên đã rút không có phiếu thì không hiện")
    void gridListsTheFrameworkAndTheStudents() throws Exception {
        Fixture f = new Fixture(true);
        Student gone = f.student("Gone");
        enrollmentService.withdraw(gone.getId(), f.clazz.getId(), "left", null);

        MvcResult result = send(get(f.base), f.teacher, null);

        assertThat(status(result)).as(body(result)).isEqualTo(200);
        JsonNode grid = json(result);
        assertThat(grid.get("framework").get("items").get(0).get("code").asText()).isEqualTo("overall");
        assertThat(grid.get("periodStatus").asText()).isEqualTo("GRADING");
        JsonNode rows = grid.get("rows");
        assertThat(rows).hasSize(3);
        assertThat(rows.get(0).get("studentName").asText()).startsWith("Ann");
        assertThat(rows.get(0).get("editable").asBoolean()).isTrue();
        assertThat(rows.get(0).get("reportId").isNull()).isTrue();
    }

    @Test
    @DisplayName("H4: lưu nhiều dòng — dòng đúng tạo / sửa phiếu và có kết quả tính, dòng sai điểm báo lỗi riêng, dòng trống không tạo phiếu")
    void savingManyRowsAtOnce() throws Exception {
        Fixture f = new Fixture(true);
        String body = "{\"rows\":[" + f.row(f.ann, "Good", "[{\"item\":\"listening\",\"score\":8},{\"item\":\"writing\",\"score\":9}]")
                + "," + f.row(f.bob, null, "[{\"item\":\"listening\",\"score\":11}]")
                + "," + f.row(f.cara, null, "[]") + "]}";

        MvcResult saved = send(put(f.base), f.teacher, body);

        assertThat(status(saved)).as(body(saved)).isEqualTo(200);
        JsonNode result = json(saved);
        assertThat(result.get("ok").asInt()).isEqualTo(2);
        assertThat(result.get("failed").asInt()).isEqualTo(1);
        JsonNode ann = rowOf(result.get("rows"), f.ann);
        assertThat(ann.get("reportId").asInt()).isPositive();
        assertThat(ann.get("calc").get("items").get("overall").get("score").decimalValue()).isEqualByComparingTo("8.5");
        JsonNode bob = rowOf(result.get("rows"), f.bob);
        assertThat(bob.get("errorCode").asText()).isEqualTo("ENTRIES_INVALID");
        assertThat(rowOf(result.get("rows"), f.cara).get("reportId").isNull()).as("dòng trống không tạo phiếu").isTrue();
        assertThat(periodReportRepository.findLiveByPeriod(f.periodId, null)).hasSize(1);

        // Lưu lần hai sửa phiếu đã có (thay toàn bộ điểm), giữ nhận xét nếu không gửi.
        MvcResult again = send(put(f.base), f.teacher,
                "{\"rows\":[" + f.row(f.ann, null, "[{\"item\":\"listening\",\"score\":4}]") + "]}");
        JsonNode updated = rowOf(json(again).get("rows"), f.ann);
        assertThat(updated.get("calc").get("items").get("listening").get("score").decimalValue()).isEqualByComparingTo("4");
        assertThat(updated.get("calc").get("items").get("overall").get("status").asText()).isEqualTo("INCOMPLETE");

        JsonNode grid = json(send(get(f.base), f.teacher, null));
        JsonNode annRow = rowOf(grid.get("rows"), f.ann);
        assertThat(annRow.get("comment").asText()).isEqualTo("Good");
        assertThat(annRow.get("entries")).hasSize(1);
    }

    @Test
    @DisplayName("H4: nộp cả lớp — phiếu đủ điểm được nộp, phiếu thiếu bị từ chối riêng (REPORT_INCOMPLETE); nộp xong thì dòng khoá")
    void submittingTheWholeClass() throws Exception {
        Fixture f = new Fixture(true);
        send(put(f.base), f.teacher, "{\"rows\":["
                + f.row(f.ann, null, "[{\"item\":\"listening\",\"score\":8},{\"item\":\"writing\",\"score\":9}]") + ","
                + f.row(f.bob, null, "[{\"item\":\"listening\",\"score\":5}]") + "]}");

        MvcResult submitted = send(post(f.base + "/submit"), f.teacher, null);

        assertThat(status(submitted)).as(body(submitted)).isEqualTo(200);
        JsonNode result = json(submitted);
        assertThat(result.get("ok").asInt()).isEqualTo(1);
        assertThat(result.get("failed").asInt()).isEqualTo(1);
        assertThat(rowOf(result.get("rows"), f.ann).get("status").asText()).isEqualTo("SUBMITTED");
        assertThat(rowOf(result.get("rows"), f.bob).get("errorCode").asText()).isEqualTo("REPORT_INCOMPLETE");

        JsonNode grid = json(send(get(f.base), f.teacher, null));
        assertThat(rowOf(grid.get("rows"), f.ann).get("editable").asBoolean()).as("đã nộp thì khoá").isFalse();
        assertThat(rowOf(grid.get("rows"), f.bob).get("editable").asBoolean()).isTrue();

        // Sửa phiếu đã nộp qua lưới: dòng báo CONFLICT, không đổi gì.
        MvcResult tamper = send(put(f.base), f.teacher, "{\"rows\":[" + f.row(f.ann, null, "[{\"item\":\"listening\",\"score\":1}]") + "]}");
        assertThat(rowOf(json(tamper).get("rows"), f.ann).get("errorCode").asText()).isEqualTo("CONFLICT");
    }

    @Test
    @DisplayName("H4: nộp theo danh sách chỉ nộp học viên được chọn")
    void submittingASelection() throws Exception {
        Fixture f = new Fixture(true);
        String full = "[{\"item\":\"listening\",\"score\":7},{\"item\":\"writing\",\"score\":7}]";
        send(put(f.base), f.teacher, "{\"rows\":[" + f.row(f.ann, null, full) + "," + f.row(f.bob, null, full) + "]}");

        MvcResult submitted = send(post(f.base + "/submit"), f.teacher, "{\"studentIds\":[" + f.bob.getId() + "]}");

        JsonNode result = json(submitted);
        assertThat(result.get("rows")).hasSize(1);
        assertThat(result.get("rows").get(0).get("studentId").asInt()).isEqualTo(f.bob.getId());
        JsonNode grid = json(send(get(f.base), f.teacher, null));
        assertThat(rowOf(grid.get("rows"), f.ann).get("status").asText()).isEqualTo("DRAFT");
    }

    @Test
    @DisplayName("H4: lớp chưa có khung → 400 NO_FRAMEWORK; kỳ đã khoá → dòng không sửa được; phụ huynh / lễ tân bị chặn; trung tâm khác 404")
    void guards() throws Exception {
        Fixture none = new Fixture(false);
        MvcResult noFw = send(get(none.base), none.teacher, null);
        assertThat(status(noFw)).isEqualTo(400);
        assertThat(body(noFw)).contains("NO_FRAMEWORK");

        Fixture f = new Fixture(true);
        send(put(f.base), f.teacher, "{\"rows\":[" + f.row(f.ann, "ok", "[{\"item\":\"listening\",\"score\":7},{\"item\":\"writing\",\"score\":7}]") + "]}");
        send(post(f.base + "/submit"), f.teacher, null);
        send(post("/api/period-reports/" + periodReportRepository.findLiveByPeriod(f.periodId, null).get(0).getId() + "/approve"), f.owner, null);
        assertThat(status(send(patch("/api/academic-periods/" + f.periodId + "/status"), f.owner, "{\"status\":\"LOCKED\"}"))).isEqualTo(200);
        JsonNode locked = json(send(get(f.base), f.teacher, null));
        assertThat(locked.get("periodStatus").asText()).isEqualTo("LOCKED");
        assertThat(rowOf(locked.get("rows"), f.bob).get("editable").asBoolean()).isFalse();
        MvcResult lockedSave = send(put(f.base), f.teacher, "{\"rows\":[" + f.row(f.bob, "late", "[{\"item\":\"listening\",\"score\":7}]") + "]}");
        assertThat(rowOf(json(lockedSave).get("rows"), f.bob).get("errorCode").asText()).isEqualTo("CONFLICT");

        assertThat(status(send(get(f.base), parentOf(f.root), null))).isEqualTo(403);
        assertThat(status(send(get(f.base), staffOf(f.root, StaffRole.RECEPTION), null))).isEqualTo(403);
        assertThat(status(send(get(f.base), ownerUserOf(rootCenter("H4stranger")), null))).isEqualTo(404);
    }

    private static final String FULL = "[{\"item\":\"listening\",\"score\":8},{\"item\":\"writing\",\"score\":9}]";

    @Test
    @DisplayName("H4: tiến độ theo lớp đếm đúng từng trạng thái; ZIP chỉ gồm phiếu đã duyệt; giáo viên không xem tiến độ cả kỳ")
    void progressAndZip() throws Exception {
        Fixture f = new Fixture(true);
        send(put(f.base), f.teacher, "{\"rows\":[" + f.row(f.ann, null, FULL) + "," + f.row(f.bob, null, FULL) + ","
                + f.row(f.cara, "draft", "[{\"item\":\"listening\",\"score\":3}]") + "]}");
        send(post(f.base + "/submit"), f.teacher, "{\"studentIds\":[" + f.ann.getId() + "," + f.bob.getId() + "]}");
        int annReport = periodReportRepository.findLiveByPeriod(f.periodId, null).stream()
                .filter(r -> r.getStudentId().equals(f.ann.getId())).findFirst().orElseThrow().getId();
        assertThat(status(send(post("/api/period-reports/" + annReport + "/approve"), f.owner, null))).isEqualTo(200);

        MvcResult progress = send(get("/api/academic-periods/" + f.periodId + "/report-progress"), f.owner, null);

        assertThat(status(progress)).as(body(progress)).isEqualTo(200);
        JsonNode row = json(progress).get(0);
        assertThat(row.get("students").asInt()).isEqualTo(3);
        assertThat(row.get("noReport").asInt()).isZero();
        assertThat(row.get("draft").asInt()).isEqualTo(1);
        assertThat(row.get("submitted").asInt()).isEqualTo(1);
        assertThat(row.get("approved").asInt()).isEqualTo(1);
        assertThat(row.get("released").asInt()).isEqualTo(1);
        assertThat(status(send(get("/api/academic-periods/" + f.periodId + "/report-progress"), f.teacher, null))).isEqualTo(403);

        MvcResult zip = mockMvc.perform(get("/api/academic-periods/" + f.periodId + "/classes/" + f.clazz.getId() + "/report-cards.zip")
                .header("Authorization", bearer(f.owner))).andReturn();
        assertThat(status(zip)).isEqualTo(200);
        java.util.List<String> names = new java.util.ArrayList<>();
        try (var in = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(zip.getResponse().getContentAsByteArray()))) {
            for (var entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) {
                names.add(entry.getName());
                assertThat(in.readAllBytes()).startsWith("%PDF".getBytes());
            }
        }
        assertThat(names).hasSize(1);
        assertThat(names.get(0)).startsWith("Ann").endsWith("-" + annReport + ".pdf");

        MvcResult merged = send(get("/api/academic-periods/" + f.periodId + "/classes/" + f.clazz.getId() + "/report-cards.pdf"), f.owner, null);
        assertThat(status(merged)).as(body(merged)).isEqualTo(200);
        assertThat(merged.getResponse().getContentType()).isEqualTo("application/pdf");
        try (org.apache.pdfbox.pdmodel.PDDocument pdf = org.apache.pdfbox.pdmodel.PDDocument.load(
                merged.getResponse().getContentAsByteArray())) {
            assertThat(pdf.getNumberOfPages()).isPositive();
        }

        MvcResult all = send(get("/api/academic-periods/" + f.periodId + "/classes/" + f.clazz.getId()
                + "/report-cards.zip?includeUnapproved=true"), f.owner, null);
        java.util.List<String> allNames = new java.util.ArrayList<>();
        try (var in = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(all.getResponse().getContentAsByteArray()))) {
            for (var entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) allNames.add(entry.getName());
        }
        assertThat(allNames).hasSize(3);
    }

    @Test
    @DisplayName("H4: phụ huynh bấm \"Đã xem\" gắn với bản phát hành — đính chính rồi duyệt lại thì phải xác nhận lại; phụ huynh khác 404")
    void parentAcknowledgement() throws Exception {
        Fixture f = new Fixture(true);
        User parentUser = parentOf(f.root);
        Integer parentId = parentRepository.findAll().stream()
                .filter(p -> parentUser.getId().equals(p.getUserId())).findFirst().orElseThrow().getId();
        Student kid = studentOf(f.root, parentId);
        enrollStudent(kid, f.clazz);
        send(put(f.base), f.teacher, "{\"rows\":[" + f.row(kid, null, FULL) + "]}");
        send(post(f.base + "/submit"), f.teacher, null);
        int id = periodReportRepository.findLiveByPeriod(f.periodId, null).stream()
                .filter(r -> r.getStudentId().equals(kid.getId())).findFirst().orElseThrow().getId();
        send(post("/api/period-reports/" + id + "/approve"), f.owner, null);
        String list = "{\"studentIds\":[" + kid.getId() + "]}";

        assertThat(json(send(post("/api/app/period-reports/by-parent"), parentUser, list)).get(0).get("acknowledgedAt").isNull()).isTrue();
        MvcResult acked = send(post("/api/app/period-reports/" + id + "/acknowledge"), parentUser, null);
        assertThat(status(acked)).as(body(acked)).isEqualTo(200);
        assertThat(json(acked).get("acknowledgedAt").isNull()).isFalse();
        assertThat(status(send(post("/api/app/period-reports/" + id + "/acknowledge"), parentUser, null))).as("idempotent").isEqualTo(200);
        JsonNode staffRow = json(send(get("/api/period-reports?periodId=" + f.periodId + "&classId=" + f.clazz.getId()), f.owner, null)).get(0);
        assertThat(staffRow.get("acknowledged").asBoolean()).isTrue();

        // Đính chính xong, duyệt lại: bản mới chưa được xác nhận.
        send(post("/api/period-reports/" + id + "/reopen"), f.owner, "{\"reason\":\"Fix\"}");
        send(put(f.base), f.teacher, "{\"rows\":[" + f.row(kid, null, "[{\"item\":\"listening\",\"score\":2},{\"item\":\"writing\",\"score\":9}]") + "]}");
        send(post(f.base + "/submit"), f.teacher, null);
        send(post("/api/period-reports/" + id + "/approve"), f.owner, null);
        assertThat(json(send(post("/api/app/period-reports/by-parent"), parentUser, list)).get(0).get("acknowledgedAt").isNull()).isTrue();
        assertThat(json(send(get("/api/period-reports?periodId=" + f.periodId + "&classId=" + f.clazz.getId()), f.owner, null))
                .get(0).get("acknowledged").asBoolean()).isFalse();

        User stranger = parentOf(f.root);
        assertThat(status(send(post("/api/app/period-reports/" + id + "/acknowledge"), stranger, null))).isEqualTo(404);
        assertThat(status(send(post("/api/app/period-reports/" + id + "/acknowledge"), f.teacher, null))).isEqualTo(403);
    }
}
