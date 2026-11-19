package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.AcademicPeriodRepository;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.ClassPeriodRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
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
 * docs/HOC_BA_DIEN_TU_PLAN.md H1a (migration V46): năm học, loại kỳ, kỳ, kỳ ↔ lớp. Chạy trên Postgres thật nên CHECK /
 * UNIQUE / FK của V46 được kiểm bằng migration thật.
 */
class AcademicCalendarIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired CourseRepository courseRepository;
    @Autowired AcademicProgramRepository programRepository;
    @Autowired AcademicPeriodRepository periodRepository;
    @Autowired ClassPeriodRepository classPeriodRepository;

    // ───────────────────────── helpers ─────────────────────────

    private MvcResult send(MockHttpServletRequestBuilder request, User caller, String json) throws Exception {
        request.header("Authorization", bearer(caller));
        if (json != null) request.contentType(MediaType.APPLICATION_JSON).content(json);
        return mockMvc.perform(request).andReturn();
    }

    private int idOf(MvcResult result) throws Exception {
        assertThat(result.getResponse().getStatus()).as(body(result)).isBetween(200, 201);
        JsonNode node = JSON.readTree(body(result));
        return node.get("id").asInt();
    }

    private int createYear(User owner, String from, String to) throws Exception {
        return idOf(send(post("/api/academic-years"), owner,
                "{\"name\":{\"vi\":\"Năm học\",\"en\":\"School year\"},\"startDate\":\"" + from + "\",\"endDate\":\"" + to + "\"}"));
    }

    private int createType(User owner, String code) throws Exception {
        return idOf(send(post("/api/period-types"), owner,
                "{\"code\":\"" + code + "\",\"label\":{\"vi\":\"Học kỳ\"},\"sortOrder\":1}"));
    }

    private String periodJson(Integer yearId, Integer parentId, int typeId, String from, String to) {
        return "{" + (yearId == null ? "" : "\"yearId\":" + yearId + ",")
                + (parentId == null ? "" : "\"parentId\":" + parentId + ",")
                + "\"periodTypeId\":" + typeId + ",\"name\":{\"vi\":\"Kỳ " + uid() + "\"},"
                + "\"startDate\":\"" + from + "\",\"endDate\":\"" + to + "\"}";
    }

    private MvcResult createPeriod(User owner, Integer yearId, Integer parentId, int typeId, String from, String to)
            throws Exception {
        return send(post("/api/academic-periods"), owner, periodJson(yearId, parentId, typeId, from, to));
    }

    private Course courseOf(Partner root) {
        AcademicProgram program = programRepository.save(AcademicProgram.builder()
                .partnerId(root.getId()).name("Program " + uid()).build());
        return courseRepository.save(Course.builder().partnerId(root.getId()).programId(program.getId())
                .title("Course " + uid()).level("L1").build());
    }

    private int status(MvcResult r) {
        return r.getResponse().getStatus();
    }

    // ───────────────────────── quyền ─────────────────────────

    @Test
    @DisplayName("H1a: chủ trung tâm dựng năm học → loại kỳ → kỳ; giáo viên và chi nhánh đọc được, không ghi được")
    void ownerWritesEveryoneInTheChainReads() throws Exception {
        Partner root = rootCenter("H1aperm");
        Partner branch = branchOf(root, "b");
        User owner = ownerUserOf(root);
        int yearId = createYear(owner, "2026-09-01", "2027-06-30");
        int typeId = createType(owner, "SEMESTER");
        int periodId = idOf(createPeriod(owner, yearId, null, typeId, "2026-09-01", "2027-01-15"));

        User teacher = teacherOf(root);
        User branchOwner = ownerUserOf(branch);
        for (User reader : new User[]{teacher, branchOwner, staffOf(root, StaffRole.ACADEMIC)}) {
            MvcResult list = send(get("/api/academic-periods"), reader, null);
            assertThat(status(list)).isEqualTo(200);
            assertThat(body(list)).contains("\"id\":" + periodId).contains("\"periodTypeCode\":\"SEMESTER\"");
            assertThat(status(send(get("/api/academic-years"), reader, null))).isEqualTo(200);
        }

        // Giáo viên và chi nhánh không được ghi lịch; phụ huynh không có quyền gì với lịch.
        assertThat(status(send(post("/api/academic-years"), teacher,
                "{\"name\":{\"vi\":\"x\"},\"startDate\":\"2027-01-01\",\"endDate\":\"2027-12-31\"}"))).isEqualTo(403);
        assertThat(status(send(post("/api/academic-years"), branchOwner,
                "{\"name\":{\"vi\":\"x\"},\"startDate\":\"2027-01-01\",\"endDate\":\"2027-12-31\"}"))).isEqualTo(403);
        assertThat(status(send(get("/api/academic-years"), parentOf(root), null))).isEqualTo(403);
    }

    @Test
    @DisplayName("H1a: lịch của trung tâm khác → 404, không lộ có hay không")
    void anotherCenterCannotTouchThePeriod() throws Exception {
        Partner root = rootCenter("H1aiso");
        User owner = ownerUserOf(root);
        int typeId = createType(owner, "TERM");
        int periodId = idOf(createPeriod(owner, null, null, typeId, "2026-09-01", "2026-12-20"));

        User stranger = ownerUserOf(rootCenter("H1astranger"));
        assertThat(status(send(get("/api/academic-periods/" + periodId), stranger, null))).isEqualTo(404);
        assertThat(status(send(patch("/api/academic-periods/" + periodId + "/status"), stranger,
                "{\"status\":\"GRADING\"}"))).isEqualTo(404);
        assertThat(body(send(get("/api/academic-periods"), stranger, null))).doesNotContain("\"id\":" + periodId);
        // Loại kỳ của người khác cũng không dùng được.
        int foreignType = createType(stranger, "OTHER");
        assertThat(status(createPeriod(owner, null, null, foreignType, "2027-01-01", "2027-03-01"))).isEqualTo(404);
    }

    // ───────────────────────── ràng buộc dữ liệu ─────────────────────────

    @Test
    @DisplayName("H1a: ngày kỳ phải nằm trong năm; kỳ con trong kỳ cha; ngày kết thúc không trước ngày bắt đầu")
    void periodDatesAreValidated() throws Exception {
        Partner root = rootCenter("H1adates");
        User owner = ownerUserOf(root);
        int yearId = createYear(owner, "2026-09-01", "2027-06-30");
        int typeId = createType(owner, "SEM");

        assertThat(status(createPeriod(owner, yearId, null, typeId, "2026-08-01", "2026-12-20"))).isEqualTo(400);
        assertThat(status(createPeriod(owner, yearId, null, typeId, "2027-01-10", "2027-01-01"))).isEqualTo(400);
        int semester = idOf(createPeriod(owner, yearId, null, typeId, "2026-09-01", "2027-01-15"));
        assertThat(status(createPeriod(owner, yearId, semester, typeId, "2026-12-01", "2027-02-01"))).isEqualTo(400);
        // Kỳ con không gửi năm thì kế thừa năm của kỳ cha.
        MvcResult child = createPeriod(owner, null, semester, typeId, "2026-10-20", "2026-10-30");
        assertThat(body(child)).contains("\"yearId\":" + yearId).contains("\"parentId\":" + semester);
        // Đổi ngày kỳ cha làm kỳ con tràn ra ngoài → 400.
        assertThat(status(send(put("/api/academic-periods/" + semester), owner,
                periodJson(yearId, null, typeId, "2026-11-01", "2027-01-15")))).isEqualTo(400);
    }

    @Test
    @DisplayName("H1a: không đặt kỳ dưới chính nó hay kỳ con của nó; mã loại kỳ trùng bị từ chối")
    void noCyclesAndNoDuplicateTypeCode() throws Exception {
        Partner root = rootCenter("H1acycle");
        User owner = ownerUserOf(root);
        int typeId = createType(owner, "YEAR");
        int parent = idOf(createPeriod(owner, null, null, typeId, "2026-09-01", "2027-06-30"));
        int child = idOf(createPeriod(owner, null, parent, typeId, "2026-09-01", "2026-12-31"));

        assertThat(status(send(put("/api/academic-periods/" + parent), owner,
                periodJson(null, child, typeId, "2026-09-01", "2027-06-30")))).isEqualTo(400);
        assertThat(status(send(put("/api/academic-periods/" + parent), owner,
                periodJson(null, parent, typeId, "2026-09-01", "2027-06-30")))).isEqualTo(400);
        assertThat(status(send(post("/api/period-types"), owner,
                "{\"code\":\"YEAR\",\"label\":{\"vi\":\"Năm\"}}"))).isEqualTo(400);
        // Không xoá được loại kỳ đang dùng, không xoá được kỳ còn kỳ con.
        assertThat(status(send(delete("/api/period-types/" + typeId), owner, null))).isEqualTo(400);
        assertThat(status(send(delete("/api/academic-periods/" + parent), owner, null))).isEqualTo(400);
        assertThat(status(send(delete("/api/academic-periods/" + child), owner, null))).isEqualTo(204);
        assertThat(status(send(delete("/api/academic-periods/" + parent), owner, null))).isEqualTo(204);
    }

    // ───────────────────────── khoá sổ ─────────────────────────

    @Test
    @DisplayName("H1a: OPEN → GRADING → LOCKED; không nhảy cóc; kỳ đã khoá không sửa, không xoá được (409)")
    void statusMovesInOrderAndLockedPeriodIsFrozen() throws Exception {
        Partner root = rootCenter("H1alock");
        User owner = ownerUserOf(root);
        int typeId = createType(owner, "TERM");
        int periodId = idOf(createPeriod(owner, null, null, typeId, "2026-09-01", "2026-12-20"));
        String url = "/api/academic-periods/" + periodId + "/status";

        assertThat(status(send(patch(url), owner, "{\"status\":\"LOCKED\"}"))).isEqualTo(400);
        assertThat(status(send(patch(url), owner, "{\"status\":\"GRADING\"}"))).isEqualTo(200);
        MvcResult locked = send(patch(url), owner, "{\"status\":\"LOCKED\"}");
        assertThat(status(locked)).isEqualTo(200);
        assertThat(body(locked)).contains("\"status\":\"LOCKED\"").doesNotContain("\"lockedAt\":null");

        assertThat(status(send(put("/api/academic-periods/" + periodId), owner,
                periodJson(null, null, typeId, "2026-09-01", "2026-12-25")))).isEqualTo(409);
        assertThat(status(send(delete("/api/academic-periods/" + periodId), owner, null))).isEqualTo(409);
    }

    @Test
    @DisplayName("H1a: mở khoá chỉ chủ trung tâm, bắt buộc lý do; nhân sự học vụ → 403")
    void onlyTheOwnerUnlocksAndNeedsAReason() throws Exception {
        Partner root = rootCenter("H1aunlock");
        User owner = ownerUserOf(root);
        User academic = staffOf(root, StaffRole.ACADEMIC);
        int typeId = createType(owner, "TERM");
        int periodId = idOf(createPeriod(owner, null, null, typeId, "2026-09-01", "2026-12-20"));
        String url = "/api/academic-periods/" + periodId + "/status";
        // Nhân sự học vụ khoá được (việc thường kỳ) ...
        assertThat(status(send(patch(url), academic, "{\"status\":\"GRADING\"}"))).isEqualTo(200);
        assertThat(status(send(patch(url), academic, "{\"status\":\"LOCKED\"}"))).isEqualTo(200);

        // ... nhưng không mở khoá được.
        assertThat(status(send(patch(url), academic, "{\"status\":\"GRADING\",\"reason\":\"fix\"}"))).isEqualTo(403);
        assertThat(status(send(patch(url), owner, "{\"status\":\"GRADING\"}"))).isEqualTo(400);
        assertThat(status(send(patch(url), owner, "{\"status\":\"OPEN\",\"reason\":\"x\"}"))).isEqualTo(400);
        MvcResult reopened = send(patch(url), owner, "{\"status\":\"GRADING\",\"reason\":\"Nhập nhầm điểm lớp A\"}");
        assertThat(status(reopened)).isEqualTo(200);
        assertThat(body(reopened)).contains("\"status\":\"GRADING\"").contains("Nhập nhầm điểm lớp A");
    }

    // ───────────────────────── lớp thuộc kỳ ─────────────────────────

    @Test
    @DisplayName("H1a: chỉ xếp lớp có khoá của đúng trung tâm vào kỳ OPEN; lớp khác trung tâm → 404; kỳ GRADING → 409")
    void classesJoinAnOpenPeriod() throws Exception {
        Partner root = rootCenter("H1aclasses");
        Partner branch = branchOf(root, "b");
        User owner = ownerUserOf(root);
        int typeId = createType(owner, "TERM");
        int periodId = idOf(createPeriod(owner, null, null, typeId, "2026-09-01", "2026-12-20"));
        String classesUrl = "/api/academic-periods/" + periodId + "/classes";

        ClassEntity withoutCourse = classOf(branch);
        assertThat(status(send(post(classesUrl), owner, "{\"classIds\":[" + withoutCourse.getId() + "]}"))).isEqualTo(400);

        ClassEntity ok = classOf(branch);
        ok.setCourseId(courseOf(root).getId());
        classRepository.save(ok);
        MvcResult added = send(post(classesUrl), owner, "{\"classIds\":[" + ok.getId() + "]}");
        assertThat(status(added)).isEqualTo(200);
        assertThat(body(added)).contains("\"classId\":" + ok.getId()).contains("\"courseTitle\":\"Course");
        // Thêm lần nữa không nhân đôi.
        assertThat(status(send(post(classesUrl), owner, "{\"classIds\":[" + ok.getId() + "]}"))).isEqualTo(200);
        assertThat(classPeriodRepository.findByPeriodId(periodId)).hasSize(1);

        Partner otherRoot = rootCenter("H1aother");
        ClassEntity foreign = classOf(otherRoot);
        foreign.setCourseId(courseOf(otherRoot).getId());
        classRepository.save(foreign);
        assertThat(status(send(post(classesUrl), owner, "{\"classIds\":[" + foreign.getId() + "]}"))).isEqualTo(404);

        // Chi nhánh khác chỉ thấy lớp của mình trong kỳ.
        Partner otherBranch = branchOf(root, "c");
        assertThat(body(send(get(classesUrl), ownerUserOf(otherBranch), null))).doesNotContain("\"classId\":" + ok.getId());
        assertThat(body(send(get(classesUrl), ownerUserOf(branch), null))).contains("\"classId\":" + ok.getId());
        assertThat(body(send(get("/api/academic-periods"), owner, null))).contains("\"classCount\":1");

        // Sang GRADING thì tập lớp đã chốt.
        send(patch("/api/academic-periods/" + periodId + "/status"), owner, "{\"status\":\"GRADING\"}");
        assertThat(status(send(post(classesUrl), owner, "{\"classIds\":[" + ok.getId() + "]}"))).isEqualTo(409);
        assertThat(status(send(delete(classesUrl + "/" + ok.getId()), owner, null))).isEqualTo(409);
    }

    // ───────────────────────── kỳ tự sinh theo lớp (Q2) ─────────────────────────

    @Test
    @DisplayName("H1a: lớp theo khoá có khoá + ngày tự có kỳ riêng; sửa ngày lớp kéo theo kỳ; lớp liên tục thì không")
    void cohortClassGetsItsOwnPeriod() throws Exception {
        Partner root = rootCenter("H1aauto");
        Partner branch = branchOf(root, "b");
        User owner = ownerUserOf(root);
        Course course = courseOf(root);
        String create = "{\"className\":\"Auto " + uid() + "\",\"capacity\":12,\"courseId\":" + course.getId()
                + ",\"startDate\":\"2027-01-10\",\"endDate\":\"2027-03-28\"}";

        MvcResult created = mockMvc.perform(post("/api/partner/classes").param("zoneId", String.valueOf(branch.getId()))
                .contentType(MediaType.APPLICATION_JSON).content(create)
                .header("Authorization", bearer(owner))).andReturn();
        assertThat(status(created)).isBetween(200, 201);
        int classId = JSON.readTree(body(created)).get("id").asInt();

        var period = periodRepository.findBySourceClassId(classId).orElseThrow();
        assertThat(period.getStartDate().toString()).isEqualTo("2027-01-10");
        assertThat(period.getEndDate().toString()).isEqualTo("2027-03-28");
        assertThat(period.getYearId()).isNull();
        assertThat(classPeriodRepository.findByClassIdAndPeriodId(classId, period.getId())).isPresent();
        assertThat(body(send(get("/api/period-types"), owner, null))).contains("\"code\":\"COURSE\"");

        // Sửa ngày lớp: kỳ tự sinh còn OPEN thì theo; lưu lại không sinh kỳ thứ hai.
        String update = "{\"className\":\"Auto renamed\",\"capacity\":12,\"courseId\":" + course.getId()
                + ",\"startDate\":\"2027-01-17\",\"endDate\":\"2027-04-04\"}";
        mockMvc.perform(put("/api/partner/classes/" + classId).param("zoneId", String.valueOf(branch.getId()))
                .contentType(MediaType.APPLICATION_JSON).content(update)
                .header("Authorization", bearer(owner))).andReturn();
        var synced = periodRepository.findBySourceClassId(classId).orElseThrow();
        assertThat(synced.getId()).isEqualTo(period.getId());
        assertThat(synced.getStartDate().toString()).isEqualTo("2027-01-17");
        assertThat(synced.getEndDate().toString()).isEqualTo("2027-04-04");
        assertThat(synced.getNameI18n().values()).contains("Auto renamed");
        assertThat(periodRepository.findAll().stream().filter(p -> Integer.valueOf(classId).equals(p.getSourceClassId())))
                .hasSize(1);

        // Đã sang GRADING thì ngày lớp đổi không kéo theo ngày kỳ (đã là một phần của học bạ).
        send(patch("/api/academic-periods/" + period.getId() + "/status"), owner, "{\"status\":\"GRADING\"}");
        mockMvc.perform(put("/api/partner/classes/" + classId).param("zoneId", String.valueOf(branch.getId()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(update.replace("2027-01-17", "2027-02-01"))
                .header("Authorization", bearer(owner))).andReturn();
        assertThat(periodRepository.findBySourceClassId(classId).orElseThrow().getStartDate().toString())
                .isEqualTo("2027-01-17");

        // Lớp liên tục: không có ngày kết thúc theo khoá nên không sinh kỳ.
        String rolling = "{\"className\":\"Rolling " + uid() + "\",\"capacity\":12,\"courseId\":" + course.getId()
                + ",\"startDate\":\"2027-01-10\",\"endDate\":\"2027-03-28\",\"classMode\":\"ROLLING\"}";
        MvcResult rollingResult = mockMvc.perform(post("/api/partner/classes").param("zoneId", String.valueOf(branch.getId()))
                .contentType(MediaType.APPLICATION_JSON).content(rolling)
                .header("Authorization", bearer(owner))).andReturn();
        int rollingId = JSON.readTree(body(rollingResult)).get("id").asInt();
        assertThat(periodRepository.findBySourceClassId(rollingId)).isEmpty();
    }

    @Test
    @DisplayName("H1a: giáo viên lọc kỳ theo lớp + trạng thái GRADING để chọn kỳ chấm")
    void periodsCanBeFilteredByClassAndStatus() throws Exception {
        Partner root = rootCenter("H1afilter");
        Partner branch = branchOf(root, "b");
        User owner = ownerUserOf(root);
        int typeId = createType(owner, "TERM");
        ClassEntity mine = classOf(branch);
        mine.setCourseId(courseOf(root).getId());
        classRepository.save(mine);
        ClassEntity other = classOf(branch);
        other.setCourseId(courseOf(root).getId());
        classRepository.save(other);

        int grading = idOf(createPeriod(owner, null, null, typeId, "2026-09-01", "2026-12-20"));
        int stillOpen = idOf(createPeriod(owner, null, null, typeId, "2027-01-10", "2027-04-30"));
        int forOther = idOf(createPeriod(owner, null, null, typeId, "2027-05-01", "2027-08-30"));
        for (int id : new int[]{grading, stillOpen}) {
            send(post("/api/academic-periods/" + id + "/classes"), owner, "{\"classIds\":[" + mine.getId() + "]}");
        }
        send(post("/api/academic-periods/" + forOther + "/classes"), owner, "{\"classIds\":[" + other.getId() + "]}");
        send(patch("/api/academic-periods/" + grading + "/status"), owner, "{\"status\":\"GRADING\"}");
        send(patch("/api/academic-periods/" + forOther + "/status"), owner, "{\"status\":\"GRADING\"}");

        User teacher = teacherOf(root);
        String body = body(send(get("/api/academic-periods?classId=" + mine.getId() + "&status=GRADING"), teacher, null));
        assertThat(body).contains("\"id\":" + grading)
                .doesNotContain("\"id\":" + stillOpen).doesNotContain("\"id\":" + forOther);
        // Không lọc → cả ba kỳ.
        String all = body(send(get("/api/academic-periods"), teacher, null));
        assertThat(all).contains("\"id\":" + grading).contains("\"id\":" + stillOpen).contains("\"id\":" + forOther);
    }

    @Test
    @DisplayName("H1a: xoá năm học còn kỳ → 400; đổi ngày năm làm kỳ tràn ra ngoài → 400")
    void yearCannotBeDeletedOrShrunkUnderItsPeriods() throws Exception {
        Partner root = rootCenter("H1ayear");
        User owner = ownerUserOf(root);
        int yearId = createYear(owner, "2026-09-01", "2027-06-30");
        int typeId = createType(owner, "TERM");
        idOf(createPeriod(owner, yearId, null, typeId, "2026-09-01", "2026-12-20"));

        assertThat(status(send(delete("/api/academic-years/" + yearId), owner, null))).isEqualTo(400);
        assertThat(status(send(put("/api/academic-years/" + yearId), owner,
                "{\"name\":{\"vi\":\"x\"},\"startDate\":\"2026-10-01\",\"endDate\":\"2027-06-30\"}"))).isEqualTo(400);
        assertThat(status(send(put("/api/academic-years/" + yearId), owner,
                "{\"name\":{\"vi\":\"x\"},\"startDate\":\"2026-08-15\",\"endDate\":\"2027-07-31\"}"))).isEqualTo(200);
    }

    @Test
    @DisplayName("H3: kỳ mới lấy cách phát hành và số bước duyệt từ reportSettings của policy; request chọn thì ưu tiên request")
    void newPeriodTakesWorkflowDefaultsFromPolicy() throws Exception {
        Partner root = rootCenter("H3wf");
        User owner = ownerUserOf(root);
        int yearId = createYear(owner, "2026-09-01", "2027-06-30");
        int typeId = createType(owner, "SEMESTER");

        JsonNode before = JSON.readTree(body(createPeriod(owner, yearId, null, typeId, "2026-09-01", "2027-01-15")));
        assertThat(before.get("releaseMode").asText()).isEqualTo("ON_APPROVE");

        assertThat(status(send(post("/api/report-packs/vn/apply"), owner, null))).isEqualTo(201);
        JsonNode after = JSON.readTree(body(createPeriod(owner, yearId, null, typeId, "2027-01-16", "2027-06-30")));
        assertThat(after.get("releaseMode").asText()).isEqualTo("MANUAL_BULK");

        String explicit = periodJson(yearId, null, typeId, "2026-09-01", "2027-06-30")
                .replaceFirst("}$", ",\"releaseMode\":\"ON_APPROVE\",\"approvalSteps\":2}");
        JsonNode chosen = JSON.readTree(body(send(post("/api/academic-periods"), owner, explicit)));
        assertThat(chosen.get("releaseMode").asText()).isEqualTo("ON_APPROVE");
        assertThat(chosen.get("approvalSteps").asInt()).isEqualTo(2);
    }
}
