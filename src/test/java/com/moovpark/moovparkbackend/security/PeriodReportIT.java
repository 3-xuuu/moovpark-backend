package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PeriodReport;
import com.moovpark.moovparkbackend.models.ReportTemplate;
import com.moovpark.moovparkbackend.models.ReportRevision;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.PeriodReportRepository;
import com.moovpark.moovparkbackend.repositories.ReportRevisionRepository;
import com.moovpark.moovparkbackend.repositories.ReportTemplateRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * docs/HOC_BA_DIEN_TU_PLAN.md H1 (migration V47): vòng đời phiếu kỳ, duyệt nhiều bước, bản chụp đã phát hành, khoá kỳ.
 * Chạy trên Postgres thật với migration thật.
 */
class PeriodReportIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired CourseRepository courseRepository;
    @Autowired AcademicProgramRepository programRepository;
    @Autowired PeriodReportRepository periodReportRepository;
    @Autowired ReportRevisionRepository revisionRepository;
    @Autowired ReportTemplateRepository templateRepository;
    @Autowired com.moovpark.moovparkbackend.services.impl.AttendanceServiceImpl attendanceService;

    /** Một trung tâm có đủ: chủ, học vụ, giáo viên, lớp có khoá, học viên của một phụ huynh, kỳ đang GRADING. */
    private final class Fixture {
        final Partner root = rootCenter("H1b" + uid());
        final User owner = ownerUserOf(root);
        final User academic = staffOf(root, StaffRole.ACADEMIC);
        final User teacher = teacherOf(root);
        final Integer teacherId = teacherIdOf(teacher);
        final User parentUser = parentOf(root);
        final Course course;
        final ClassEntity clazz;
        final Student student;
        int periodId;

        Fixture(int approvalSteps, String releaseMode) throws Exception {
            AcademicProgram program = programRepository.save(AcademicProgram.builder()
                    .partnerId(root.getId()).name("Program " + uid()).build());
            course = courseRepository.save(Course.builder().partnerId(root.getId()).programId(program.getId())
                    .title("Course " + uid()).level("L1").build());
            clazz = classOf(root);
            clazz.setCourseId(course.getId());
            classRepository.save(clazz);
            Parent parent = parentRepository.findAll().stream()
                    .filter(p -> parentUser.getId().equals(p.getUserId())).findFirst().orElseThrow();
            student = studentOf(root, parent.getId());
            enrollStudent(student, clazz);
            // The end date follows the clock: A7-01 puts a class session on LocalDate.now(), which must fall inside
            // the period. A fixed end date (it was 2026-12-20) turns the test red the day after. The start stays
            // fixed so the "earlier" and "summer" periods below keep their order.
            periodId = newPeriod("2026-09-01", java.time.LocalDate.now().plusDays(30).toString(), approvalSteps, releaseMode, null);
            send(post("/api/academic-periods/" + periodId + "/classes"), owner, "{\"classIds\":[" + clazz.getId() + "]}");
            send(patch("/api/academic-periods/" + periodId + "/status"), owner, "{\"status\":\"GRADING\"}");
        }

        int newPeriod(String from, String to, int steps, String mode, String releaseAt) throws Exception {
            int typeId = typeId();
            String json = "{\"periodTypeId\":" + typeId + ",\"name\":{\"vi\":\"Kỳ " + uid() + "\"},\"startDate\":\"" + from
                    + "\",\"endDate\":\"" + to + "\",\"approvalSteps\":" + steps + ",\"releaseMode\":\"" + mode + "\""
                    + (releaseAt == null ? "" : ",\"releaseAt\":\"" + releaseAt + "\"") + "}";
            return idOf(send(post("/api/academic-periods"), owner, json));
        }

        private Integer cachedType;

        int typeId() throws Exception {
            if (cachedType == null) {
                cachedType = idOf(send(post("/api/period-types"), owner,
                        "{\"code\":\"T" + uid() + "\",\"label\":{\"vi\":\"Học kỳ\"}}"));
            }
            return cachedType;
        }

        String createJson(String comment) {
            return createJson(periodId, clazz.getId(), student.getId(), comment, null);
        }

        String createJson(int period, int classId, int studentId, String comment, Integer templateId) {
            return "{\"periodId\":" + period + ",\"classId\":" + classId + ",\"studentId\":" + studentId
                    + (templateId == null ? "" : ",\"reportTemplateId\":" + templateId)
                    + ",\"comment\":\"" + comment + "\"}";
        }

        /** Giáo viên tạo + nộp, trả về id phiếu. */
        int draftAndSubmit(String comment) throws Exception {
            int id = idOf(send(post("/api/period-reports"), teacher, createJson(comment)));
            assertThat(status(send(post("/api/period-reports/" + id + "/submit"), teacher, null))).isEqualTo(200);
            return id;
        }

        MvcResult parentList() throws Exception {
            return send(post("/api/app/period-reports/by-parent"), parentUser, "{\"studentIds\":[" + student.getId() + "]}");
        }
    }

    // ───────────────────────── helpers ─────────────────────────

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

    private String statusOf(MvcResult r) throws Exception {
        return JSON.readTree(body(r)).get("summary").get("status").asText();
    }

    // ───────────────────────── tạo phiếu ─────────────────────────

    @Test
    @DisplayName("H1b: giáo viên tạo nháp trong kỳ GRADING; phiếu thứ hai cùng học viên + lớp + kỳ → 409")
    void oneReportPerStudentClassPeriod() throws Exception {
        Fixture f = new Fixture(1, "ON_APPROVE");
        MvcResult created = send(post("/api/period-reports"), f.teacher, f.createJson("Tiến bộ tốt"));
        assertThat(status(created)).isEqualTo(201);
        assertThat(statusOf(created)).isEqualTo("DRAFT");
        assertThat(status(send(post("/api/period-reports"), f.teacher, f.createJson("Lần hai")))).isEqualTo(409);
        // Thiếu lớp → 400 (bean validation), không tới được service.
        assertThat(status(send(post("/api/period-reports"), f.teacher,
                "{\"periodId\":" + f.periodId + ",\"studentId\":" + f.student.getId() + "}"))).isEqualTo(400);
    }

    @Test
    @DisplayName("H1b: kỳ chưa sang GRADING chưa tạo được phiếu; lớp ngoài kỳ → 400; mẫu của trung tâm khác → 403 (cả lúc sửa)")
    void creationRules() throws Exception {
        Fixture f = new Fixture(1, "ON_APPROVE");
        int openPeriod = f.newPeriod("2027-01-10", "2027-04-30", 1, "ON_APPROVE", null);
        send(post("/api/academic-periods/" + openPeriod + "/classes"), f.owner, "{\"classIds\":[" + f.clazz.getId() + "]}");
        assertThat(status(send(post("/api/period-reports"), f.teacher,
                f.createJson(openPeriod, f.clazz.getId(), f.student.getId(), "x", null)))).isEqualTo(409);

        // Lớp không thuộc kỳ GRADING này.
        ClassEntity stray = classOf(f.root);
        stray.setCourseId(f.course.getId());
        classRepository.save(stray);
        enrollStudent(f.student, stray);
        assertThat(status(send(post("/api/period-reports"), f.owner,
                f.createJson(f.periodId, stray.getId(), f.student.getId(), "x", null)))).isEqualTo(400);

        // Mẫu của trung tâm khác (L4): tạo và sửa đều bị chặn.
        Partner other = rootCenter("H1bother");
        ReportTemplate foreign = templateRepository.save(ReportTemplate.builder()
                .rootTenantId(other.getId()).title("Foreign").status("PUBLISHED").build());
        assertThat(status(send(post("/api/period-reports"), f.teacher,
                f.createJson(f.periodId, f.clazz.getId(), f.student.getId(), "x", foreign.getId())))).isEqualTo(403);
        int id = idOf(send(post("/api/period-reports"), f.teacher, f.createJson("ok")));
        assertThat(status(send(put("/api/period-reports/" + id), f.teacher,
                "{\"reportTemplateId\":" + foreign.getId() + "}"))).isEqualTo(403);
    }

    @Test
    @DisplayName("H1b: tạo nháp hàng loạt cho cả lớp chỉ tạo cho học viên chưa có phiếu")
    void bulkDrafts() throws Exception {
        Fixture f = new Fixture(1, "ON_APPROVE");
        Student second = studentOf(f.root, null);
        enrollStudent(second, f.clazz);
        send(post("/api/period-reports"), f.teacher, f.createJson("đã có"));

        MvcResult result = send(post("/api/academic-periods/" + f.periodId + "/classes/" + f.clazz.getId()
                + "/report-drafts"), f.teacher, null);
        assertThat(status(result)).isEqualTo(200);
        assertThat(body(result)).contains("\"created\":1").contains("\"alreadyExisting\":1");
        assertThat(periodReportRepository.findLiveByPeriod(f.periodId, null)).hasSize(2);
    }

    // ───────────────────────── vòng đời + phụ huynh ─────────────────────────

    @Test
    @DisplayName("H1b: phụ huynh không thấy DRAFT / SUBMITTED / RETURNED; thấy sau khi duyệt, kèm đúng nội dung")
    void parentSeesOnlyApprovedReports() throws Exception {
        Fixture f = new Fixture(1, "ON_APPROVE");
        int id = idOf(send(post("/api/period-reports"), f.teacher, f.createJson("Bản nháp")));
        assertThat(body(f.parentList())).doesNotContain("\"id\":" + id);

        send(post("/api/period-reports/" + id + "/submit"), f.teacher, null);
        assertThat(body(f.parentList())).doesNotContain("\"id\":" + id);
        assertThat(status(send(get("/api/app/period-reports/" + id), f.parentUser, null))).isEqualTo(404);

        send(post("/api/period-reports/" + id + "/return"), f.academic, "{\"reason\":\"Thêm ví dụ cụ thể\"}");
        assertThat(body(f.parentList())).doesNotContain("\"id\":" + id);

        send(put("/api/period-reports/" + id), f.teacher, "{\"comment\":\"Bản đã sửa\"}");
        send(post("/api/period-reports/" + id + "/submit"), f.teacher, null);
        assertThat(status(send(post("/api/period-reports/" + id + "/approve"), f.academic, null))).isEqualTo(200);

        String visible = body(f.parentList());
        assertThat(visible).contains("\"id\":" + id).contains("Bản đã sửa")
                .doesNotContain("returnedReason").doesNotContain("Thêm ví dụ cụ thể");
        JsonNode published = JSON.readTree(visible).get(0);
        assertThat(published.at("/signatures/0/action").asText()).isEqualTo("SUBMIT");
        assertThat(published.at("/signatures/1/action").asText()).isEqualTo("APPROVE");
        assertThat(published.get("contentHash").asText()).hasSize(64);
        String verificationCode = published.get("verificationCode").asText();
        assertThat(verificationCode).hasSize(36);

        MvcResult verification = mockMvc.perform(get("/api/public/report-cards/verify/" + verificationCode)).andReturn();
        assertThat(status(verification)).isEqualTo(200);
        assertThat(body(verification)).contains("\"valid\":true", "\"action\":\"SUBMIT\"", "\"action\":\"APPROVE\"")
                .doesNotContain("results", "comment");
        ReportRevision publishedRevision = revisionRepository.findByVerificationCode(verificationCode).orElseThrow();
        assertThat(publishedRevision.getLayoutSnapshot()).isNotBlank();
        assertThat(status(send(get("/api/app/period-reports/" + id), f.parentUser, null))).isEqualTo(200);
    }

    @Test
    @DisplayName("A7-01: chuyên cần được chụp lúc duyệt; sửa điểm danh sau đó không đổi học bạ đã duyệt và mã xác minh vẫn hợp lệ")
    void attendanceIsFrozenAtApproval() throws Exception {
        Fixture f = new Fixture(1, "ON_APPROVE");
        var schedule = scheduleOf(f.clazz, f.teacherId, f.root.getId());
        schedule.setDate(java.time.LocalDate.now());
        classScheduleRepository.save(schedule);
        attendanceService.recordAttendance(schedule.getId(), f.student.getId(), f.teacherId, "PRESENT", null);
        int id = f.draftAndSubmit("Chốt chuyên cần");
        send(post("/api/period-reports/" + id + "/approve"), f.owner, null);

        var before = periodReportService.layoutViewReleased(id, "vi").attendance();
        assertThat(before.present()).isEqualTo(1);

        // Tháng sau giáo viên sửa điểm danh buổi cũ thành vắng.
        attendanceService.recordAttendance(schedule.getId(), f.student.getId(), f.teacherId, "ABSENT", null);

        var after = periodReportService.layoutViewReleased(id, "vi").attendance();
        assertThat(after.present()).isEqualTo(1);
        assertThat(after.absent()).isZero();
        String code = revisionRepository.findByReportIdOrderByRevisionNoDesc(id).stream()
                .filter(r -> r.getVerificationCode() != null).findFirst().orElseThrow().getVerificationCode();
        assertThat(periodReportService.verify(code).valid()).isTrue();
    }

    @Test
    @DisplayName("H1b: đính chính — phụ huynh vẫn thấy bản cũ cho tới khi bản mới được duyệt; giáo viên sửa được (RETURNED)")
    void correctionKeepsTheReleasedSnapshotVisible() throws Exception {
        Fixture f = new Fixture(1, "ON_APPROVE");
        int id = f.draftAndSubmit("Bản đầu tiên");
        send(post("/api/period-reports/" + id + "/approve"), f.owner, null);

        assertThat(status(send(post("/api/period-reports/" + id + "/reopen"), f.owner, "{\"reason\":\"Sai tên bạn\"}")))
                .isEqualTo(200);
        MvcResult working = send(get("/api/period-reports/" + id), f.teacher, null);
        assertThat(statusOf(working)).isEqualTo("RETURNED");
        assertThat(status(send(put("/api/period-reports/" + id), f.teacher, "{\"comment\":\"Bản đính chính\"}"))).isEqualTo(200);

        // Đang đính chính: phụ huynh còn thấy bản cũ, không thấy bản đang sửa.
        String during = body(f.parentList());
        assertThat(during).contains("Bản đầu tiên").doesNotContain("Bản đính chính");

        send(post("/api/period-reports/" + id + "/submit"), f.teacher, null);
        assertThat(body(f.parentList())).contains("Bản đầu tiên");   // chưa duyệt lại
        send(post("/api/period-reports/" + id + "/approve"), f.owner, null);
        String after = body(f.parentList());
        assertThat(after).contains("Bản đính chính").doesNotContain("Bản đầu tiên");

        // Nhật ký đầy đủ: SUBMIT, APPROVE, REOPEN, SUBMIT, APPROVE.
        String history = body(send(get("/api/period-reports/" + id + "/revisions"), f.owner, null));
        assertThat(history).contains("\"action\":\"REOPEN\"").contains("Sai tên bạn").contains("Bản đầu tiên");
        assertThat(revisionRepository.findByReportIdOrderByRevisionNoDesc(id)).hasSize(5);
    }

    @Test
    @DisplayName("Chữ ký tay: nét ký của giáo viên và người duyệt được lưu vào chuỗi chữ ký; nét sai bị từ chối")
    void handwrittenSignaturesAreStoredInTheSignatureChain() throws Exception {
        Fixture f = new Fixture(1, "ON_APPROVE");
        int id = idOf(send(post("/api/period-reports"), f.teacher, f.createJson("Ký tay")));
        String stroke = "{\"signature\":{\"width\":400,\"height\":150,\"strokes\":[[[10,100],[120,30],[230,110]]]}}";

        // Nét ngoài khung bị từ chối và không ký.
        String outside = "{\"signature\":{\"width\":400,\"height\":150,\"strokes\":[[[9999,1]]]}}";
        assertThat(status(send(post("/api/period-reports/" + id + "/submit"), f.teacher, outside))).isEqualTo(400);
        assertThat(statusOf(send(get("/api/period-reports/" + id), f.teacher, null))).isEqualTo("DRAFT");

        assertThat(status(send(post("/api/period-reports/" + id + "/submit"), f.teacher, stroke))).isEqualTo(200);
        assertThat(status(send(post("/api/period-reports/" + id + "/approve"), f.owner, stroke))).isEqualTo(200);

        String history = body(send(get("/api/period-reports/" + id + "/revisions"), f.owner, null));
        // Cả chữ ký nộp lẫn chữ ký duyệt mang ảnh PNG do máy chủ dựng.
        assertThat(history.split("data:image/png;base64,").length - 1).isGreaterThanOrEqualTo(2);

        // Phụ huynh chỉ thấy tên + giờ ký, không thấy ảnh chữ ký.
        assertThat(body(f.parentList())).doesNotContain("data:image/png");
    }

    @Test
    @DisplayName("H1b: duyệt 2 bước — học vụ chỉ bước 1, bước 2 chỉ chủ; trả lại ở bước 2 về RETURNED")
    void twoStepApproval() throws Exception {
        Fixture f = new Fixture(2, "ON_APPROVE");
        int id = f.draftAndSubmit("Hai bước");

        assertThat(status(send(post("/api/period-reports/" + id + "/approve"), f.academic, null))).isEqualTo(200);
        MvcResult afterStep1 = send(get("/api/period-reports/" + id), f.owner, null);
        assertThat(statusOf(afterStep1)).isEqualTo("SUBMITTED");
        assertThat(body(f.parentList())).doesNotContain("Hai bước");

        // Bước 2: học vụ không được duyệt thay chủ, cũng không trả lại phiếu đang ở bước chủ.
        assertThat(status(send(post("/api/period-reports/" + id + "/approve"), f.academic, null))).isEqualTo(403);
        assertThat(status(send(post("/api/period-reports/" + id + "/return"), f.academic, "{\"reason\":\"x\"}"))).isEqualTo(403);

        assertThat(status(send(post("/api/period-reports/" + id + "/return"), f.owner, "{\"reason\":\"Chưa rõ mục 3\"}")))
                .isEqualTo(200);
        assertThat(statusOf(send(get("/api/period-reports/" + id), f.teacher, null))).isEqualTo("RETURNED");
        // Nộp lại thì quay lại bước 1.
        send(post("/api/period-reports/" + id + "/submit"), f.teacher, null);
        send(post("/api/period-reports/" + id + "/approve"), f.academic, null);
        assertThat(status(send(post("/api/period-reports/" + id + "/approve"), f.owner, null))).isEqualTo(200);
        assertThat(body(f.parentList())).contains("Hai bước");
    }

    @Test
    @DisplayName("H1b: kỳ không có bước duyệt — nộp là duyệt luôn")
    void zeroStepsApprovesOnSubmit() throws Exception {
        Fixture f = new Fixture(0, "ON_APPROVE");
        f.draftAndSubmit("Không cần duyệt");
        assertThat(body(f.parentList())).contains("Không cần duyệt");
    }

    @Test
    @DisplayName("H1b: giáo viên không duyệt được, không sửa phiếu của giáo viên khác; chi nhánh chưa được uỷ quyền → 403")
    void whoMayDoWhat() throws Exception {
        Fixture f = new Fixture(1, "ON_APPROVE");
        int id = f.draftAndSubmit("Của cô Lan");

        assertThat(status(send(post("/api/period-reports/" + id + "/approve"), f.teacher, null))).isEqualTo(403);
        User otherTeacher = teacherOf(f.root);
        assertThat(status(send(get("/api/period-reports/" + id), otherTeacher, null))).isEqualTo(404);
        assertThat(status(send(post("/api/period-reports/" + id + "/approve"), staffOf(f.root, StaffRole.RECEPTION), null)))
                .isEqualTo(403);
        Partner branch = branchOf(f.root, "b");
        assertThat(status(send(get("/api/period-reports/" + id), ownerUserOf(branch), null))).isEqualTo(403);
        // Trung tâm khác không thấy.
        assertThat(status(send(get("/api/period-reports/" + id), ownerUserOf(rootCenter("H1bstranger")), null))).isEqualTo(404);
    }

    // ───────────────────────── xoá và khoá ─────────────────────────

    @Test
    @DisplayName("H1b: phiếu đã từng duyệt không xoá được (giáo viên lẫn chủ); phiếu chưa duyệt xoá mềm được")
    void approvedReportsCannotBeDeleted() throws Exception {
        Fixture f = new Fixture(1, "ON_APPROVE");
        int approved = f.draftAndSubmit("Đã duyệt");
        send(post("/api/period-reports/" + approved + "/approve"), f.owner, null);

        assertThat(status(send(delete("/api/period-reports/" + approved), f.teacher, null))).isEqualTo(409);
        assertThat(status(send(delete("/api/period-reports/" + approved), f.owner, null))).isEqualTo(409);
        // Kể cả khi đang đính chính (bản đã phát hành vẫn tồn tại).
        send(post("/api/period-reports/" + approved + "/reopen"), f.owner, "{\"reason\":\"x\"}");
        assertThat(status(send(delete("/api/period-reports/" + approved), f.owner, null))).isEqualTo(409);

        Student second = studentOf(f.root, null);
        enrollStudent(second, f.clazz);
        int draft = idOf(send(post("/api/period-reports"), f.teacher,
                f.createJson(f.periodId, f.clazz.getId(), second.getId(), "bỏ", null)));
        assertThat(status(send(delete("/api/period-reports/" + draft), f.teacher, null))).isEqualTo(204);
        assertThat(periodReportRepository.findById(draft).orElseThrow().getDeletedAt()).isNotNull();
        // Đã xoá mềm thì tạo lại được (unique chỉ tính phiếu còn sống).
        assertThat(status(send(post("/api/period-reports"), f.teacher,
                f.createJson(f.periodId, f.clazz.getId(), second.getId(), "tạo lại", null)))).isEqualTo(201);
    }

    @Test
    @DisplayName("H1b: khoá kỳ khi còn phiếu chưa duyệt → 409; chọn \"không phát hành\" thì khoá được; kỳ khoá chặn mọi thao tác phiếu")
    void lockedPeriodFreezesReports() throws Exception {
        Fixture f = new Fixture(1, "ON_APPROVE");
        int pending = f.draftAndSubmit("Chưa duyệt");
        Student second = studentOf(f.root, null);
        enrollStudent(second, f.clazz);
        int done = idOf(send(post("/api/period-reports"), f.teacher,
                f.createJson(f.periodId, f.clazz.getId(), second.getId(), "Sẽ duyệt", null)));
        send(post("/api/period-reports/" + done + "/submit"), f.teacher, null);
        send(post("/api/period-reports/" + done + "/approve"), f.owner, null);

        String lockUrl = "/api/academic-periods/" + f.periodId + "/status";
        assertThat(status(send(patch(lockUrl), f.owner, "{\"status\":\"LOCKED\"}"))).isEqualTo(409);
        assertThat(status(send(patch(lockUrl), f.owner, "{\"status\":\"LOCKED\",\"markUnfinishedNotReleased\":true}")))
                .isEqualTo(200);

        PeriodReport unreleased = periodReportRepository.findById(pending).orElseThrow();
        assertThat(unreleased.isNotReleased()).isTrue();
        assertThat(periodReportRepository.findById(done).orElseThrow().isNotReleased()).isFalse();

        // Mọi thao tác trên phiếu của kỳ khoá → 409.
        assertThat(status(send(put("/api/period-reports/" + pending), f.teacher, "{\"comment\":\"sửa\"}"))).isEqualTo(409);
        assertThat(status(send(post("/api/period-reports/" + pending + "/approve"), f.owner, null))).isEqualTo(409);
        assertThat(status(send(post("/api/period-reports/" + done + "/reopen"), f.owner, "{\"reason\":\"x\"}"))).isEqualTo(409);
        Student third = studentOf(f.root, null);
        enrollStudent(third, f.clazz);
        assertThat(status(send(post("/api/period-reports"), f.owner,
                f.createJson(f.periodId, f.clazz.getId(), third.getId(), "muộn", null)))).isEqualTo(409);
        // Không xoá được kỳ / không gỡ được lớp khỏi kỳ khi đã có phiếu.
        assertThat(status(send(delete("/api/academic-periods/" + f.periodId), f.owner, null))).isEqualTo(409);
    }

    // ───────────────────────── công bố ─────────────────────────

    @Test
    @DisplayName("H1b: công bố thủ công — duyệt xong phụ huynh chưa thấy, chủ bấm công bố cả kỳ thì thấy")
    void manualBulkRelease() throws Exception {
        Fixture f = new Fixture(1, "MANUAL_BULK");
        int id = f.draftAndSubmit("Chờ công bố");
        send(post("/api/period-reports/" + id + "/approve"), f.owner, null);
        assertThat(body(f.parentList())).doesNotContain("Chờ công bố");

        assertThat(status(send(post("/api/academic-periods/" + f.periodId + "/release"), f.teacher, null))).isEqualTo(403);
        MvcResult release = send(post("/api/academic-periods/" + f.periodId + "/release"), f.owner, null);
        assertThat(body(release)).contains("\"released\":1");
        assertThat(body(f.parentList())).contains("Chờ công bố");
    }

    @Test
    @DisplayName("H1b: công bố theo ngày — ngày công bố ở tương lai thì phụ huynh chưa thấy")
    void scheduledReleaseInTheFutureStaysHidden() throws Exception {
        Fixture f = new Fixture(1, "ON_APPROVE");
        int future = f.newPeriod("2027-01-10", "2027-04-30", 1, "SCHEDULED_DATE", "2099-01-01T08:00:00");
        send(post("/api/academic-periods/" + future + "/classes"), f.owner, "{\"classIds\":[" + f.clazz.getId() + "]}");
        send(patch("/api/academic-periods/" + future + "/status"), f.owner, "{\"status\":\"GRADING\"}");
        int id = idOf(send(post("/api/period-reports"), f.teacher,
                f.createJson(future, f.clazz.getId(), f.student.getId(), "Hẹn ngày", null)));
        send(post("/api/period-reports/" + id + "/submit"), f.teacher, null);
        send(post("/api/period-reports/" + id + "/approve"), f.owner, null);

        assertThat(periodReportRepository.findById(id).orElseThrow().getReleasedAt()).isNotNull();
        assertThat(body(f.parentList())).doesNotContain("Hẹn ngày");
    }

    // ───────────────────────── phụ huynh: IDOR ─────────────────────────

    @Test
    @DisplayName("H1b: phụ huynh khác không đọc được phiếu của con người khác (404), không liệt kê được học viên lạ (403)")
    void parentCannotReadAnotherFamilysReport() throws Exception {
        Fixture f = new Fixture(1, "ON_APPROVE");
        int id = f.draftAndSubmit("Riêng tư");
        send(post("/api/period-reports/" + id + "/approve"), f.owner, null);

        User intruder = parentOf(f.root);
        assertThat(status(send(get("/api/app/period-reports/" + id), intruder, null))).isEqualTo(404);
        assertThat(status(send(get("/api/app/period-reports/" + id + "/report.pdf"), intruder, null))).isEqualTo(404);
        assertThat(status(send(post("/api/app/period-reports/by-parent"), intruder,
                "{\"studentIds\":[" + f.student.getId() + "]}"))).isEqualTo(403);
        // Giáo viên và nhân sự không dùng được endpoint của phụ huynh.
        assertThat(status(send(get("/api/app/period-reports/" + id), f.teacher, null))).isEqualTo(403);
    }

    // ───────────────────────── "kỳ trước" (luật 7) ─────────────────────────

    @Test
    @DisplayName("H1b: \"kỳ trước\" bỏ qua phiếu chưa phát hành, khác chương trình và kỳ sau")
    void previousReportRules() throws Exception {
        Fixture f = new Fixture(1, "ON_APPROVE");
        // Kỳ trước (đã duyệt, cùng chương trình) — đặt SAU kỳ hiện tại về thời gian nên kỳ "Thu" ban đầu là kỳ hiện tại.
        int earlier = f.newPeriod("2026-01-05", "2026-05-30", 1, "ON_APPROVE", null);
        send(post("/api/academic-periods/" + earlier + "/classes"), f.owner, "{\"classIds\":[" + f.clazz.getId() + "]}");
        send(patch("/api/academic-periods/" + earlier + "/status"), f.owner, "{\"status\":\"GRADING\"}");
        int prev = idOf(send(post("/api/period-reports"), f.teacher,
                f.createJson(earlier, f.clazz.getId(), f.student.getId(), "Kỳ xuân", null)));
        send(post("/api/period-reports/" + prev + "/submit"), f.teacher, null);
        send(post("/api/period-reports/" + prev + "/approve"), f.owner, null);

        // Phiếu của chương trình khác ở kỳ ngay trước đó (không được chọn).
        AcademicProgram otherProgram = programRepository.save(AcademicProgram.builder()
                .partnerId(f.root.getId()).name("Other " + uid()).build());
        Course otherCourse = courseRepository.save(Course.builder().partnerId(f.root.getId())
                .programId(otherProgram.getId()).title("Other course").level("L1").build());
        ClassEntity otherClass = classOf(f.root);
        otherClass.setCourseId(otherCourse.getId());
        classRepository.save(otherClass);
        enrollStudent(f.student, otherClass);
        int summer = f.newPeriod("2026-06-01", "2026-08-30", 1, "ON_APPROVE", null);
        send(post("/api/academic-periods/" + summer + "/classes"), f.owner, "{\"classIds\":[" + otherClass.getId() + "]}");
        send(patch("/api/academic-periods/" + summer + "/status"), f.owner, "{\"status\":\"GRADING\"}");
        int foreignProgram = idOf(send(post("/api/period-reports"), f.owner,
                f.createJson(summer, otherClass.getId(), f.student.getId(), "Chương trình khác", null)));
        send(post("/api/period-reports/" + foreignProgram + "/submit"), f.owner, null);
        send(post("/api/period-reports/" + foreignProgram + "/approve"), f.owner, null);

        var current = idOf(send(post("/api/period-reports"), f.teacher, f.createJson("Kỳ thu")));
        var service = periodReportServiceBean();
        var actor = new com.moovpark.moovparkbackend.services.PeriodReportService.ReportActor(
                null, f.root.getId(), null, null, true, false);

        var previous = service.previousPublished(f.student.getId(), f.clazz.getId(), f.periodId, actor);
        assertThat(previous).isNotNull();
        assertThat(previous.comment()).isEqualTo("Kỳ xuân");

        // Kỳ sớm nhất không có kỳ nào trước nó.
        assertThat(service.previousPublished(f.student.getId(), f.clazz.getId(), earlier, actor)).isNull();
        assertThat(current).isPositive();
    }

    @Test
    @DisplayName("H3: trường tuỳ biến — chỉ trung tâm mẹ định nghĩa; giá trị kiểm kiểu; thiếu trường bắt buộc không nộp được; phụ huynh thấy bản đã phát hành")
    void customFieldsFlowThroughTheReport() throws Exception {
        Fixture f = new Fixture(1, "ON_APPROVE");
        assertThat(status(send(post("/api/custom-field-defs"), f.teacher,
                "{\"code\":\"homeroom\",\"type\":\"TEXT\",\"label\":{\"en\":\"Homeroom teacher\"}}"))).isEqualTo(403);
        assertThat(status(send(post("/api/custom-field-defs"), f.owner,
                "{\"code\":\"homeroom\",\"type\":\"TEXT\",\"label\":{\"en\":\"Homeroom teacher\",\"vi\":\"Giáo viên chủ nhiệm\"},\"required\":true}"))).isEqualTo(201);
        assertThat(status(send(post("/api/custom-field-defs"), f.owner,
                "{\"code\":\"activity\",\"type\":\"SELECT\",\"label\":{\"en\":\"Activity\"},\"options\":[{\"value\":\"club\",\"label\":{\"en\":\"Club\"}}]}"))).isEqualTo(201);
        assertThat(status(send(post("/api/custom-field-defs"), f.owner,
                "{\"code\":\"student_name\",\"type\":\"TEXT\",\"source\":\"student.full_name\",\"label\":{\"en\":\"Student name\"},\"required\":true}"))).isEqualTo(201);
        assertThat(status(send(post("/api/custom-field-defs"), f.owner,
                "{\"code\":\"homeroom\",\"type\":\"TEXT\",\"label\":{\"en\":\"Again\"}}"))).as("duplicate code").isEqualTo(400);
        assertThat(JSON.readTree(body(send(get("/api/custom-field-defs"), f.teacher, null)))).hasSize(3);

        int id = idOf(send(post("/api/period-reports"), f.teacher, f.createJson("Good term")));
        MvcResult missing = send(post("/api/period-reports/" + id + "/submit"), f.teacher, null);
        assertThat(status(missing)).isEqualTo(400);
        assertThat(body(missing)).contains("REPORT_FIELDS_MISSING");

        String path = "/api/period-reports/" + id;
        assertThat(body(send(put(path), f.teacher, "{\"customFields\":{\"nonsense\":\"x\"}}"))).contains("FIELD_UNKNOWN");
        assertThat(body(send(put(path), f.teacher, "{\"customFields\":{\"homeroom\":\"Ms Lan\",\"activity\":\"chess\"}}"))).contains("FIELD_VALUE_INVALID");
        MvcResult saved = send(put(path), f.teacher, "{\"customFields\":{\"homeroom\":\"Ms Lan\",\"activity\":\"club\"}}");
        assertThat(status(saved)).as(body(saved)).isEqualTo(200);
        assertThat(JSON.readTree(body(saved)).at("/customFields/homeroom").asText()).isEqualTo("Ms Lan");
        assertThat(JSON.readTree(body(saved)).at("/customFields/student_name").asText()).isEqualTo(f.student.getFullName());

        assertThat(status(send(post(path + "/submit"), f.teacher, null))).isEqualTo(200);
        assertThat(status(send(post(path + "/approve"), f.academic, null))).isEqualTo(200);

        JsonNode released = JSON.readTree(body(f.parentList()));
        assertThat(released.at("/0/customFields/0/code").asText()).isEqualTo("homeroom");
        assertThat(released.at("/0/customFields/0/value").asText()).isEqualTo("Ms Lan");
        assertThat(released.at("/0/customFields/0/label/vi").asText()).isEqualTo("Giáo viên chủ nhiệm");
        assertThat(released.at("/0/customFields/1/value/en").asText()).as("select shows its option label").isEqualTo("Club");
    }

    @Autowired com.moovpark.moovparkbackend.services.ReportLayoutService layoutService;

    @Test
    @DisplayName("H3: trung tâm có layout khối đang công bố thì PDF phiếu kỳ in theo layout (ngôn ngữ chính + phụ), chưa có thì giữ bộ dựng cũ")
    void activeLayoutDrivesThePdf() throws Exception {
        Fixture f = new Fixture(1, "ON_APPROVE");
        int id = idOf(send(post("/api/period-reports"), f.teacher, f.createJson("Good term")));

        MvcResult legacy = send(get("/api/period-reports/" + id + "/report.pdf"), f.teacher, null);
        assertThat(status(legacy)).isEqualTo(200);

        var doc = (com.fasterxml.jackson.databind.node.ObjectNode) layoutService.defaultLayout();
        doc.set("locale", JSON.readTree("{\"primary\":\"vi\",\"secondary\":\"en\",\"mode\":\"STACKED\"}"));
        var layout = layoutService.create(f.root.getId(), null, "Card", doc);
        layoutService.publish(f.root.getId(), null, layout.getId());

        MvcResult styled = send(get("/api/period-reports/" + id + "/report.pdf"), f.teacher, null);
        assertThat(status(styled)).isEqualTo(200);
        try (org.apache.pdfbox.pdmodel.PDDocument pdf = org.apache.pdfbox.pdmodel.PDDocument.load(styled.getResponse().getContentAsByteArray())) {
            String text = new org.apache.pdfbox.text.PDFTextStripper().getText(pdf);
            assertThat(text).contains("Lớp").contains("Class").contains("Good term");
        }
    }

    @Autowired com.moovpark.moovparkbackend.services.PeriodReportService periodReportService;

    private com.moovpark.moovparkbackend.services.PeriodReportService periodReportServiceBean() {
        return periodReportService;
    }
}
