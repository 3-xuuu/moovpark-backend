package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.Attendance;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.AttendanceStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.AttendanceRepository;
import com.moovpark.moovparkbackend.repositories.ClassPeriodRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.PeriodReportRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * docs/HOC_BA_DIEN_TU_PLAN.md H2b (migration V56): phiếu kỳ tính điểm theo khung đánh giá — khung chốt lúc kỳ sang GRADING,
 * điểm nhập được kiểm, BE tính điểm tổng / xếp loại, chuyên cần tự lấy, bản chụp đã phát hành giữ kết quả cũ.
 */
class PeriodReportFrameworkIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired CourseRepository courseRepository;
    @Autowired AcademicProgramRepository programRepository;
    @Autowired ClassPeriodRepository classPeriodRepository;
    @Autowired PeriodReportRepository periodReportRepository;
    @Autowired AttendanceRepository attendanceRepository;
    @Autowired com.moovpark.moovparkbackend.services.GrowthProfileService growthProfileService;

    private static final String FRAMEWORK = """
            {"scales":[{"code":"ten","kind":"NUMERIC","direction":"HIGHER_IS_BETTER","min":0,"max":10},
                       {"code":"pct","kind":"NUMERIC","min":0,"max":100}],
             "rounding":{"mode":"HALF_UP","decimals":1,"stage":"FINAL_ONLY"},
             "items":[
               {"code":"overall","type":"GROUP","scale":"ten","aggregation":"AVERAGE","children":[
                 {"code":"math","scale":"ten","componentMode":"COMPONENT_PERCENT","components":[
                    {"code":"hw","weight":20,"dropLowestN":1},{"code":"mid","weight":30,"required":true},{"code":"fin","weight":50,"required":true}]},
                 {"code":"eng","scale":"ten"}]},
               {"code":"attendance","type":"AUTO","source":"attendance.present_pct","scale":"pct","required":false}],
             "classifications":[{"code":"standing","rules":[
               {"level":"good","when":{"op":"gte","args":[{"ref":"overall"},8]}},
               {"level":"ok","when":{"op":"gte","args":[{"ref":"overall"},5]}}]}]}""";

    private final class Fixture {
        final Partner root = rootCenter("H2b" + uid());
        final User owner = ownerUserOf(root);
        final User teacher = teacherOf(root);
        final Integer teacherId = teacherIdOf(teacher);
        final User parentUser = parentOf(root);
        final Course course;
        final ClassEntity clazz;
        final Student student;
        int frameworkId;
        int periodId;

        /** @param withFramework công bố khung của khoá TRƯỚC khi kỳ sang GRADING */
        Fixture(boolean withFramework) throws Exception {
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
            if (withFramework) frameworkId = publishFramework(FRAMEWORK);

            int typeId = idOf(send(post("/api/period-types"), owner, "{\"code\":\"T" + uid() + "\",\"label\":{\"vi\":\"Học kỳ\"}}"));
            periodId = idOf(send(post("/api/academic-periods"), owner, "{\"periodTypeId\":" + typeId
                    + ",\"name\":{\"vi\":\"Kỳ " + uid() + "\"},\"startDate\":\"2026-09-01\",\"endDate\":\"2026-12-20\","
                    + "\"approvalSteps\":1,\"releaseMode\":\"ON_APPROVE\"}"));
            send(post("/api/academic-periods/" + periodId + "/classes"), owner, "{\"classIds\":[" + clazz.getId() + "]}");
            send(patch("/api/academic-periods/" + periodId + "/status"), owner, "{\"status\":\"GRADING\"}");
        }

        int publishFramework(String definition) throws Exception {
            int id = idOf(send(post("/api/assessment-frameworks"), owner,
                    "{\"name\":\"FW " + uid() + "\",\"courseId\":" + course.getId() + ",\"definition\":" + definition + "}"));
            assertThat(status(send(post("/api/assessment-frameworks/" + id + "/publish"), owner, null))).isEqualTo(200);
            return id;
        }

        String create(String entries) {
            return "{\"periodId\":" + periodId + ",\"classId\":" + clazz.getId() + ",\"studentId\":" + student.getId()
                    + (entries == null ? "" : ",\"entries\":" + entries) + "}";
        }
    }

    private static final String ALL_SCORES = """
            [{"item":"math","component":"hw","score":4},{"item":"math","component":"hw","score":8},{"item":"math","component":"hw","score":10},
             {"item":"math","component":"mid","score":6},{"item":"math","component":"fin","score":8},{"item":"eng","score":9}]""";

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

    private JsonNode json(MvcResult r) throws Exception {
        return JSON.readTree(body(r));
    }

    // ───────────────────────── tests ─────────────────────────

    @Test
    @DisplayName("H2b: kỳ sang GRADING chốt khung đã công bố của khoá; phiếu tạo ra mang đúng khung và BE tính điểm tổng / xếp loại")
    void frameworkIsLockedAndScoresAreCalculated() throws Exception {
        Fixture f = new Fixture(true);
        assertThat(classPeriodRepository.findByClassIdAndPeriodId(f.clazz.getId(), f.periodId).orElseThrow().getFrameworkId())
                .isEqualTo(f.frameworkId);

        // Giáo viên đọc được khung đã chốt của lớp trong kỳ để dựng form chấm.
        MvcResult locked = send(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/academic-periods/" + f.periodId + "/classes/" + f.clazz.getId() + "/framework"), f.teacher, null);
        assertThat(status(locked)).as(body(locked)).isEqualTo(200);
        assertThat(json(locked).get("id").asInt()).isEqualTo(f.frameworkId);
        assertThat(json(locked).get("definition").get("items")).isNotEmpty();

        MvcResult created = send(post("/api/period-reports"), f.teacher, f.create(ALL_SCORES));

        assertThat(status(created)).as(body(created)).isEqualTo(201);
        JsonNode detail = json(created);
        assertThat(detail.get("frameworkId").asInt()).isEqualTo(f.frameworkId);
        JsonNode items = detail.get("calc").get("items");
        // hw: bỏ 4 → (8+10)/2 = 9; math = 9×0,2 + 6×0,3 + 8×0,5 = 7,6; overall = (7,6 + 9)/2 = 8,3
        assertThat(items.get("math").get("score").decimalValue()).isEqualByComparingTo("7.6");
        assertThat(items.get("overall").get("score").decimalValue()).isEqualByComparingTo("8.3");
        assertThat(detail.get("calc").get("classifications").get("standing").get("level").asText()).isEqualTo("good");
        assertThat(detail.get("entries")).hasSize(6);
    }

    @Autowired com.moovpark.moovparkbackend.services.PeriodReportService periodReportService;

    @Test
    @DisplayName("H4: tiêu chí cho nháp AI lấy từ các mục đã chấm theo khung (điểm → SCALE kèm thang, kèm xếp loại); chưa có phiếu thì rỗng")
    void aiCriteriaComeFromTheFrameworkResults() throws Exception {
        Fixture f = new Fixture(true);
        var actor = new com.moovpark.moovparkbackend.services.PeriodReportService.ReportActor(null, f.root.getId(), null, null, false, false);
        assertThat(periodReportService.aiCriteria(f.student.getId(), f.clazz.getId(), f.periodId, actor)).isEmpty();

        send(post("/api/period-reports"), f.teacher, f.create(ALL_SCORES));

        var criteria = periodReportService.aiCriteria(f.student.getId(), f.clazz.getId(), f.periodId, actor);
        assertThat(criteria).extracting(c -> c.label()).contains("math", "eng", "standing");
        var eng = criteria.stream().filter(c -> c.label().equals("eng")).findFirst().orElseThrow();
        assertThat(eng.type()).isEqualTo("SCALE");
        assertThat(eng.value()).isEqualTo("9");
        assertThat(eng.max()).isEqualTo(10);
        var standing = criteria.stream().filter(c -> c.label().equals("standing")).findFirst().orElseThrow();
        assertThat(standing.type()).isEqualTo("TEXT");
        assertThat(standing.value()).isEqualTo("good");

        var stranger = new com.moovpark.moovparkbackend.services.PeriodReportService.ReportActor(null, rootCenter("Other" + uid()).getId(), null, null, false, false);
        assertThat(periodReportService.aiCriteria(f.student.getId(), f.clazz.getId(), f.periodId, stranger)).as("other tenant").isEmpty();
    }

    @Test
    @DisplayName("H2b: điểm sai khung bị từ chối cả lô (mục không chấm được, cột lạ, ngoài thang); client không đặt được điểm tổng")
    void invalidEntriesAndClientCannotSetTotals() throws Exception {
        Fixture f = new Fixture(true);
        int id = idOf(send(post("/api/period-reports"), f.teacher, f.create(null)));

        for (String bad : new String[]{
                "[{\"item\":\"overall\",\"score\":9}]",
                "[{\"item\":\"ghost\",\"score\":9}]",
                "[{\"item\":\"math\",\"component\":\"nope\",\"score\":9}]",
                "[{\"item\":\"eng\",\"score\":11}]",
                "[{\"item\":\"eng\",\"score\":5},{\"item\":\"eng\",\"seq\":1,\"score\":6}]"}) {
            MvcResult r = send(put("/api/period-reports/" + id), f.teacher, "{\"entries\":" + bad + "}");
            assertThat(status(r)).as(bad + " → " + body(r)).isEqualTo(400);
        }
        assertThat(periodReportRepository.findById(id).orElseThrow().getFrameworkEntries()).as("không lưu một phần").isEmpty();

        // Gửi kèm điểm tổng giả: bị bỏ qua, kết quả vẫn do engine tính.
        MvcResult r = send(put("/api/period-reports/" + id), f.teacher,
                "{\"entries\":[{\"item\":\"eng\",\"score\":5}],\"calc\":{\"items\":{\"overall\":{\"score\":10}}}}");
        assertThat(status(r)).as(body(r)).isEqualTo(200);
        assertThat(json(r).get("calc").get("items").get("eng").get("score").decimalValue()).isEqualByComparingTo("5");
        assertThat(json(r).get("calc").get("items").get("overall").get("status").asText()).isEqualTo("INCOMPLETE");
    }

    @Test
    @DisplayName("H2b: chưa chấm đủ thì không nộp được (REPORT_INCOMPLETE); đủ rồi nộp, duyệt, phụ huynh thấy điểm + khung")
    void submitNeedsCompleteGradingAndParentSeesTheSnapshot() throws Exception {
        Fixture f = new Fixture(true);
        int id = idOf(send(post("/api/period-reports"), f.teacher, f.create("[{\"item\":\"eng\",\"score\":9}]")));

        MvcResult early = send(post("/api/period-reports/" + id + "/submit"), f.teacher, null);
        assertThat(status(early)).isEqualTo(400);
        assertThat(body(early)).contains("REPORT_INCOMPLETE").contains("math");

        assertThat(status(send(put("/api/period-reports/" + id), f.teacher, "{\"entries\":" + ALL_SCORES + "}"))).isEqualTo(200);
        assertThat(status(send(post("/api/period-reports/" + id + "/submit"), f.teacher, null))).isEqualTo(200);
        assertThat(status(send(post("/api/period-reports/" + id + "/approve"), f.owner, null))).isEqualTo(200);

        MvcResult parent = send(post("/api/app/period-reports/by-parent"), f.parentUser, "{\"studentIds\":[" + f.student.getId() + "]}");
        assertThat(status(parent)).as(body(parent)).isEqualTo(200);
        JsonNode released = json(parent).get(0);
        assertThat(released.get("frameworkId").asInt()).isEqualTo(f.frameworkId);
        assertThat(released.get("framework").get("items").get(0).get("code").asText()).isEqualTo("overall");
        assertThat(released.get("calc").get("items").get("overall").get("score").decimalValue()).isEqualByComparingTo("8.3");

        // PDF phụ huynh tải có điểm do engine tính (renderer cũ nhận các dòng dựng từ kết quả khung).
        MvcResult pdf = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/app/period-reports/" + id + "/report.pdf").header("Authorization", bearer(f.parentUser))).andReturn();
        assertThat(status(pdf)).isEqualTo(200);
        try (org.apache.pdfbox.pdmodel.PDDocument document = org.apache.pdfbox.pdmodel.PDDocument.load(pdf.getResponse().getContentAsByteArray())) {
            String text = new org.apache.pdfbox.text.PDFTextStripper().getText(document);
            assertThat(text).contains("overall").contains("8.3").contains("math").contains("7.6").contains("standing").contains("good");
        }

        // Đính chính: sửa điểm thì phụ huynh vẫn thấy bản cũ cho tới khi duyệt lại (luật 1).
        assertThat(status(send(post("/api/period-reports/" + id + "/reopen"), f.owner, "{\"reason\":\"Fix eng score\"}"))).isEqualTo(200);
        assertThat(status(send(put("/api/period-reports/" + id), f.teacher,
                "{\"entries\":[{\"item\":\"eng\",\"score\":2},{\"item\":\"math\",\"component\":\"mid\",\"score\":6},"
                        + "{\"item\":\"math\",\"component\":\"fin\",\"score\":8}]}"))).isEqualTo(200);
        MvcResult still = send(post("/api/app/period-reports/by-parent"), f.parentUser, "{\"studentIds\":[" + f.student.getId() + "]}");
        assertThat(json(still).get(0).get("calc").get("items").get("overall").get("score").decimalValue())
                .as("bản đã phát hành giữ nguyên").isEqualByComparingTo("8.3");
    }

    @Test
    @DisplayName("H2b: khung mới công bố sau khi kỳ đã GRADING không đổi khung của lớp; phiếu mới trong kỳ vẫn dùng phiên bản đã chốt")
    void laterFrameworkVersionsDoNotChangeTheLock() throws Exception {
        Fixture f = new Fixture(true);
        int v2 = idOf(send(post("/api/assessment-frameworks/" + f.frameworkId + "/new-version"), f.owner, null));
        assertThat(status(send(post("/api/assessment-frameworks/" + v2 + "/publish"), f.owner, null))).isEqualTo(200);

        MvcResult created = send(post("/api/period-reports"), f.teacher, f.create("[{\"item\":\"eng\",\"score\":7}]"));

        assertThat(status(created)).as(body(created)).isEqualTo(201);
        assertThat(json(created).get("frameworkId").asInt()).as("vẫn là v1 (đã ARCHIVED)").isEqualTo(f.frameworkId);
        assertThat(json(created).get("calc").get("items").get("eng").get("score").decimalValue()).isEqualByComparingTo("7");
    }

    @Test
    @DisplayName("H2b: mục AUTO lấy chuyên cần trong kỳ từ sổ điểm danh; tạo nháp hàng loạt cũng gắn khung và có chuyên cần ngay")
    void attendanceFeedsAutoItems() throws Exception {
        Fixture f = new Fixture(true);
        AttendanceStatus[] statuses = {AttendanceStatus.PRESENT, AttendanceStatus.LATE, AttendanceStatus.PRESENT, AttendanceStatus.ABSENT,
                AttendanceStatus.LEAVE_APPROVED};
        for (int i = 0; i < statuses.length; i++) {
            ClassSchedule schedule = scheduleOf(f.clazz, f.teacherId, f.root.getId());
            schedule.setDate(LocalDate.of(2026, 10, 1 + i));
            classScheduleRepository.save(schedule);
            attendanceRepository.save(Attendance.builder().classScheduleId(schedule.getId()).studentId(f.student.getId())
                    .partnerId(f.root.getId()).status(statuses[i]).sessionDate(LocalDate.of(2026, 10, 1 + i)).build());
        }

        MvcResult drafts = send(post("/api/academic-periods/" + f.periodId + "/classes/" + f.clazz.getId() + "/report-drafts"), f.teacher, null);
        assertThat(status(drafts)).as(body(drafts)).isEqualTo(200);

        var report = periodReportRepository.findLiveByPeriod(f.periodId, null).get(0);
        assertThat(report.getFrameworkId()).isEqualTo(f.frameworkId);
        // 3 buổi có mặt / (3 + 1 vắng); nghỉ có phép không vào mẫu số → 75
        assertThat(report.getFrameworkResults().items().get("attendance").score()).isEqualByComparingTo("75");
    }

    @Test
    @DisplayName("H2b: lớp không có khung đã công bố lúc GRADING → phiếu theo mẫu cũ, nhập điểm theo khung bị 400 NO_FRAMEWORK")
    void classWithoutAFrameworkKeepsTheLegacyFlow() throws Exception {
        Fixture f = new Fixture(false);
        assertThat(classPeriodRepository.findByClassIdAndPeriodId(f.clazz.getId(), f.periodId).orElseThrow().getFrameworkId()).isNull();
        assertThat(status(send(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/academic-periods/" + f.periodId + "/classes/" + f.clazz.getId() + "/framework"), f.teacher, null)))
                .as("lớp không có khung").isEqualTo(204);

        MvcResult plain = send(post("/api/period-reports"), f.teacher,
                "{\"periodId\":" + f.periodId + ",\"classId\":" + f.clazz.getId() + ",\"studentId\":" + f.student.getId()
                        + ",\"comment\":\"Legacy\"}");
        assertThat(status(plain)).isEqualTo(201);
        assertThat(json(plain).get("frameworkId").isNull()).isTrue();
        int id = json(plain).get("summary").get("id").asInt();

        MvcResult withEntries = send(put("/api/period-reports/" + id), f.teacher, "{\"entries\":[{\"item\":\"eng\",\"score\":5}]}");
        assertThat(status(withEntries)).isEqualTo(400);
        assertThat(body(withEntries)).contains("NO_FRAMEWORK");
        assertThat(status(send(post("/api/period-reports/" + id + "/submit"), f.teacher, null))).as("luồng cũ vẫn nộp được").isEqualTo(200);
    }

    @Test
    @DisplayName("H2b: học vụ cũng chấm được; chỉ khung của khoá khớp mới được chốt (khoá khác không ảnh hưởng)")
    void onlyTheMatchingCourseFrameworkIsPicked() throws Exception {
        Fixture f = new Fixture(false);
        // Khung gắn một khoá khác của cùng trung tâm: không được chốt cho lớp này.
        AcademicProgram program = programRepository.save(AcademicProgram.builder().partnerId(f.root.getId()).name("P" + uid()).build());
        Course other = courseRepository.save(Course.builder().partnerId(f.root.getId()).programId(program.getId())
                .title("Other " + uid()).level("L1").build());
        int otherId = idOf(send(post("/api/assessment-frameworks"), f.owner,
                "{\"name\":\"Other\",\"courseId\":" + other.getId() + ",\"definition\":" + FRAMEWORK + "}"));
        send(post("/api/assessment-frameworks/" + otherId + "/publish"), f.owner, null);

        // Kỳ mới: khung của khoá khác không khớp, khung dùng chung (không gắn khoá) thì khớp.
        int shared = idOf(send(post("/api/assessment-frameworks"), f.owner, "{\"name\":\"Shared\",\"definition\":" + FRAMEWORK + "}"));
        assertThat(status(send(post("/api/assessment-frameworks/" + shared + "/publish"), f.owner, null))).isEqualTo(200);
        int typeId = idOf(send(post("/api/period-types"), f.owner, "{\"code\":\"X" + uid() + "\",\"label\":{\"vi\":\"Kỳ\"}}"));
        int period2 = idOf(send(post("/api/academic-periods"), f.owner, "{\"periodTypeId\":" + typeId
                + ",\"name\":{\"vi\":\"Kỳ 2\"},\"startDate\":\"2027-01-10\",\"endDate\":\"2027-04-30\",\"approvalSteps\":1,\"releaseMode\":\"ON_APPROVE\"}"));
        send(post("/api/academic-periods/" + period2 + "/classes"), f.owner, "{\"classIds\":[" + f.clazz.getId() + "]}");
        send(patch("/api/academic-periods/" + period2 + "/status"), f.owner, "{\"status\":\"GRADING\"}");

        assertThat(classPeriodRepository.findByClassIdAndPeriodId(f.clazz.getId(), period2).orElseThrow().getFrameworkId())
                .as("khung dùng chung, không phải khung của khoá khác").isEqualTo(shared);

        User academic = staffOf(f.root, StaffRole.ACADEMIC);
        MvcResult byAcademic = send(post("/api/period-reports"), academic,
                "{\"periodId\":" + period2 + ",\"classId\":" + f.clazz.getId() + ",\"studentId\":" + f.student.getId()
                        + ",\"entries\":[{\"item\":\"eng\",\"score\":6}]}");
        assertThat(status(byAcademic)).as(body(byAcademic)).isEqualTo(201);
    }

    @Test
    @DisplayName("H2b: chọn tay khung cho lớp trong kỳ; khung nháp / của trung tâm khác bị từ chối; có phiếu rồi thì không đổi được; giáo viên không chọn được")
    void pickingTheFrameworkByHand() throws Exception {
        Fixture f = new Fixture(false);
        String url = "/api/academic-periods/" + f.periodId + "/classes/" + f.clazz.getId() + "/framework";
        int published = f.publishFramework(FRAMEWORK);
        int draft = idOf(send(post("/api/assessment-frameworks"), f.owner, "{\"name\":\"Draft\",\"definition\":" + FRAMEWORK + "}"));
        Partner other = rootCenter("H2bother");
        int foreign = idOf(send(post("/api/assessment-frameworks"), ownerUserOf(other), "{\"name\":\"Foreign\",\"definition\":" + FRAMEWORK + "}"));
        send(post("/api/assessment-frameworks/" + foreign + "/publish"), ownerUserOf(other), null);

        assertThat(status(send(put(url), f.teacher, "{\"frameworkId\":" + published + "}"))).isEqualTo(403);
        assertThat(status(send(put(url), f.owner, "{\"frameworkId\":" + draft + "}"))).as("khung nháp").isEqualTo(400);
        assertThat(status(send(put(url), f.owner, "{\"frameworkId\":" + foreign + "}"))).as("khung của trung tâm khác").isEqualTo(404);

        assertThat(status(send(put(url), f.owner, "{\"frameworkId\":" + published + "}"))).isEqualTo(204);
        MvcResult listed = send(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/academic-periods/" + f.periodId + "/classes"), f.owner, null);
        assertThat(json(listed).get(0).get("frameworkId").asInt()).isEqualTo(published);

        // Phiếu tạo sau đó theo khung vừa chọn; có phiếu rồi thì không đổi / bỏ khung được nữa.
        MvcResult report = send(post("/api/period-reports"), f.teacher, f.create("[{\"item\":\"eng\",\"score\":6}]"));
        assertThat(status(report)).as(body(report)).isEqualTo(201);
        assertThat(json(report).get("frameworkId").asInt()).isEqualTo(published);
        assertThat(status(send(put(url), f.owner, "{\"frameworkId\":null}"))).isEqualTo(409);
    }

    private static final String SKILL_FRAMEWORK = """
            {"scales":[{"code":"ten","kind":"NUMERIC","min":0,"max":10}],
             "items":[{"code":"eng","scale":"ten","skillKey":"language_communication"},
                      {"code":"math","scale":"ten","skillKey":"logic"}]}""";

    @Test
    @DisplayName("H2b: khoá kỹ năng phải thuộc taxonomy nền tảng khi công bố khung")
    void skillKeysMustBeCanonical() throws Exception {
        Fixture f = new Fixture(false);
        int id = idOf(send(post("/api/assessment-frameworks"), f.owner, "{\"name\":\"Skills\",\"definition\":"
                + "{\"scales\":[{\"code\":\"s\",\"kind\":\"NUMERIC\",\"min\":0,\"max\":10}],\"items\":[{\"code\":\"a\",\"scale\":\"s\",\"skillKey\":\"telepathy\"}]}}"));

        MvcResult publish = send(post("/api/assessment-frameworks/" + id + "/publish"), f.owner, null);

        assertThat(status(publish)).isEqualTo(400);
        assertThat(body(publish)).contains("FRAMEWORK_INVALID").contains("telepathy");
    }

    @Test
    @DisplayName("H2b: hồ sơ phát triển đọc điểm kỹ năng của học bạ kỳ đã phát hành (hai kỳ → đủ bằng chứng, xu hướng đi lên)")
    void growthProfileUsesPublishedFrameworkSkills() throws Exception {
        Fixture f = new Fixture(false);
        int framework = f.publishFramework(SKILL_FRAMEWORK);
        assertThat(status(send(put("/api/academic-periods/" + f.periodId + "/classes/" + f.clazz.getId() + "/framework"), f.owner,
                "{\"frameworkId\":" + framework + "}"))).isEqualTo(204);

        int first = idOf(send(post("/api/period-reports"), f.teacher,
                f.create("[{\"item\":\"eng\",\"score\":8},{\"item\":\"math\",\"score\":6}]")));
        assertThat(status(send(post("/api/period-reports/" + first + "/submit"), f.teacher, null))).isEqualTo(200);
        assertThat(status(send(post("/api/period-reports/" + first + "/approve"), f.owner, null))).isEqualTo(200);

        // Chưa đủ: một học bạ → một ngày.
        assertThat(growthProfileService.getContext(f.student.getId(), f.root.getId(), null).readiness().reportPathReady()).isFalse();

        int typeId = idOf(send(post("/api/period-types"), f.owner, "{\"code\":\"G" + uid() + "\",\"label\":{\"vi\":\"Kỳ\"}}"));
        int period2 = idOf(send(post("/api/academic-periods"), f.owner, "{\"periodTypeId\":" + typeId
                + ",\"name\":{\"vi\":\"Kỳ 2\"},\"startDate\":\"2027-01-10\",\"endDate\":\"2027-04-30\",\"approvalSteps\":1,\"releaseMode\":\"ON_APPROVE\"}"));
        send(post("/api/academic-periods/" + period2 + "/classes"), f.owner, "{\"classIds\":[" + f.clazz.getId() + "]}");
        send(patch("/api/academic-periods/" + period2 + "/status"), f.owner, "{\"status\":\"GRADING\"}");
        int second = idOf(send(post("/api/period-reports"), f.teacher, "{\"periodId\":" + period2 + ",\"classId\":" + f.clazz.getId()
                + ",\"studentId\":" + f.student.getId() + ",\"entries\":[{\"item\":\"eng\",\"score\":9},{\"item\":\"math\",\"score\":7}]}"));
        assertThat(status(send(post("/api/period-reports/" + second + "/submit"), f.teacher, null))).isEqualTo(200);
        assertThat(status(send(post("/api/period-reports/" + second + "/approve"), f.owner, null))).isEqualTo(200);

        var context = growthProfileService.getContext(f.student.getId(), f.root.getId(), null);

        assertThat(context.readiness().approvedReportCount()).isEqualTo(2);
        assertThat(context.readiness().distinctReportDates()).isEqualTo(2);
        assertThat(context.readiness().reportPathReady()).isTrue();
        var language = context.skillSeries().stream().filter(s -> s.skillKey().equals("language_communication")).findFirst().orElseThrow();
        assertThat(language.points()).extracting(pt -> pt.score()).containsExactly(0.8, 0.9);
        assertThat(language.trend()).isEqualTo("UP");
        assertThat(context.skillSeries().stream().filter(s -> s.skillKey().equals("logic")).findFirst().orElseThrow().points())
                .extracting(pt -> pt.score()).containsExactly(0.6, 0.7);
    }
}
