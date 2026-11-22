package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.AcademicPolicyRequests.PolicyRequest;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentClass;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.AcademicPolicyScope;
import com.moovpark.moovparkbackend.models.enums.CompletionResult;
import com.moovpark.moovparkbackend.models.enums.EnrollmentStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * docs/VONG_DOI_HOC_VIEN_PLAN.md L4 (migration V63): rà soát cuối khoá. Job mở đợt khi lớp theo khoá qua ngày kết thúc;
 * học vụ đối chiếu chuyên cần với ngưỡng policy rồi chốt kết quả mà không đổi trạng thái ghi danh.
 */
class ClassEndIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String BASE = "/api/partner/enrollments/class-end";

    @Autowired com.moovpark.moovparkbackend.services.ClassEndService classEndService;
    @Autowired com.moovpark.moovparkbackend.services.ClassEndDetectionJob endJob;
    @Autowired com.moovpark.moovparkbackend.services.AcademicPolicyService policies;
    @Autowired com.moovpark.moovparkbackend.services.impl.AttendanceServiceImpl attendanceService;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    private final class Setup {
        final Partner root = rootCenter("L4" + uid());
        final User owner = ownerUserOf(root);
        final User teacherUser = teacherOf(root);
        final Integer teacherId = teacherIdOf(teacherUser);
        final ClassEntity clazz = endedClass(root, LocalDate.now().minusDays(1));
        final Student diligent = studentOf(root, null);
        final Student absent = studentOf(root, null);
        final List<ClassSchedule> sessions = new java.util.ArrayList<>();

        Setup() {
            clazz.setTeacherId(teacherId);
            classRepository.save(clazz);
            enrollStudent(diligent, clazz);
            enrollStudent(absent, clazz);
            for (int i = 0; i < 5; i++) {
                ClassSchedule s = scheduleOf(clazz, teacherId, root.getId());
                s.setDate(LocalDate.now().minusDays(10 - i));
                sessions.add(classScheduleRepository.save(s));
            }
            // diligent: 5/5. absent: 2 có mặt + 3 vắng = 40%.
            for (int i = 0; i < 5; i++) {
                attendanceService.correctAttendance(root.getId(), null, sessions.get(i).getId(), diligent.getId(), "PRESENT", null, "test seed: historical session", 0);
                attendanceService.correctAttendance(root.getId(), null, sessions.get(i).getId(), absent.getId(), i < 2 ? "PRESENT" : "ABSENT", null, "test seed: historical session", 0);
            }
        }
    }

    private ClassEntity endedClass(Partner root, LocalDate endDate) {
        ClassEntity c = classOf(root);
        c.setStartDate(endDate.minusDays(60));
        c.setEndDate(endDate);
        return classRepository.save(c);
    }

    private MvcResult call(MockHttpServletRequestBuilder req, User caller, String json) throws Exception {
        req.header("Authorization", bearer(caller));
        if (json != null) req.contentType(MediaType.APPLICATION_JSON).content(json);
        return mockMvc.perform(req).andReturn();
    }

    private JsonNode row(JsonNode review, Integer studentId) {
        for (JsonNode r : review.get("students")) if (r.get("studentId").asInt() == studentId) return r;
        throw new AssertionError("student " + studentId + " missing from " + review);
    }

    @Test
    @DisplayName("L4: chuyên cần dưới ngưỡng 80% → gợi ý NOT_COMPLETED; học vụ ghi đè được; trạng thái ghi danh vẫn ACTIVE")
    void reviewSuggestsAndCompleteKeepsEnrollmentActive() throws Exception {
        Setup s = new Setup();

        MvcResult res = call(get(BASE + "/" + s.clazz.getId()), s.owner, null);
        assertThat(res.getResponse().getStatus()).as(body(res)).isEqualTo(200);
        JsonNode review = JSON.readTree(body(res));
        assertThat(review.get("minAttendancePct").asInt()).isEqualTo(80);
        assertThat(review.get("heldSessions").asInt()).isEqualTo(5);
        assertThat(row(review, s.diligent.getId()).get("attendancePct").asDouble()).isEqualTo(100.0);
        assertThat(row(review, s.diligent.getId()).get("suggested").asText()).isEqualTo("COMPLETED");
        assertThat(row(review, s.absent.getId()).get("attendancePct").asDouble()).isEqualTo(40.0);
        assertThat(row(review, s.absent.getId()).get("suggested").asText()).isEqualTo("NOT_COMPLETED");
        assertThat(review.at("/checklist/0/key").asText()).isEqualTo("RESULTS_CONFIRMED");
        assertThat(review.at("/checklist/0/done").asBoolean()).isFalse();

        MvcResult done = call(post(BASE + "/" + s.clazz.getId() + "/complete"), s.owner, "{}");
        assertThat(done.getResponse().getStatus()).as(body(done)).isEqualTo(200);
        JsonNode summary = JSON.readTree(body(done));
        assertThat(summary.get("completed").asInt()).isEqualTo(1);
        assertThat(summary.get("notCompleted").asInt()).isEqualTo(1);

        JsonNode afterConfirm = JSON.readTree(body(call(get(BASE + "/" + s.clazz.getId()), s.owner, null)));
        assertThat(afterConfirm.at("/checklist/0/done").asBoolean()).isTrue();
        assertThat(afterConfirm.at("/checklist/1/done").asBoolean()).as("no certificate yet").isFalse();

        StudentClass kept = studentClassRepository.findByStudentIdAndClassId(s.absent.getId(), s.clazz.getId()).orElseThrow();
        assertThat(kept.getCompletionResult()).isEqualTo(CompletionResult.NOT_COMPLETED);
        assertThat(kept.getStatus()).isEqualTo(EnrollmentStatus.ACTIVE);

        String override = "{\"overrides\":{\"" + s.absent.getId() + "\":\"COMPLETED\"},\"note\":\"Catch-up exam passed\"}";
        JsonNode again = JSON.readTree(body(call(post(BASE + "/" + s.clazz.getId() + "/complete"), s.owner, override)));
        assertThat(again.get("overridden").asInt()).isEqualTo(1);
        StudentClass overridden = studentClassRepository.findByStudentIdAndClassId(s.absent.getId(), s.clazz.getId()).orElseThrow();
        assertThat(overridden.getCompletionResult()).isEqualTo(CompletionResult.COMPLETED);
        assertThat(overridden.getCompletionDetail().get("overridden").asBoolean()).isTrue();
        assertThat(overridden.getCompletionDetail().get("note").asText()).isEqualTo("Catch-up exam passed");
    }

    @Test
    @DisplayName("TC-B-06: GET review names the unattended sessions before the class is completed")
    void reviewWarnsAboutUnattendedSessionsBeforeCompleting() throws Exception {
        Setup s = new Setup();
        JsonNode clean = JSON.readTree(body(call(get(BASE + "/" + s.clazz.getId()), s.owner, null)));
        assertThat(clean.get("missingSessionIds")).isEmpty();
        assertThat(clean.get("warnings")).isEmpty();

        ClassSchedule gap = scheduleOf(s.clazz, s.teacherId, s.root.getId());
        gap.setDate(LocalDate.now().minusDays(1));
        gap = classScheduleRepository.save(gap);

        JsonNode review = JSON.readTree(body(call(get(BASE + "/" + s.clazz.getId()), s.owner, null)));
        assertThat(review.get("missingSessionIds")).hasSize(1);
        assertThat(review.at("/missingSessionIds/0").asInt()).isEqualTo(gap.getId());
        assertThat(review.at("/warnings/0").asText()).isEqualTo("UNATTENDED_SESSIONS");
        assertThat(review.at("/status").isNull() || !"COMPLETED".equals(review.at("/status").asText())).isTrue();
    }

    @Test
    @DisplayName("L4: ngưỡng chuyên cần lấy từ academic policy")
    void thresholdComesFromPolicy() throws Exception {
        Setup s = new Setup();
        var draft = policies.create(s.root.getId(), null, new PolicyRequest(AcademicPolicyScope.ROOT, s.root.getId(), null,
                JSON.readTree("{\"completion\":{\"minAttendancePct\":30}}")));
        policies.publish(s.root.getId(), null, draft.id());

        JsonNode review = JSON.readTree(body(call(get(BASE + "/" + s.clazz.getId()), s.owner, null)));

        assertThat(review.get("minAttendancePct").asInt()).isEqualTo(30);
        assertThat(row(review, s.absent.getId()).get("suggested").asText()).isEqualTo("COMPLETED");
    }

    @Test
    @DisplayName("L4: policy đòi phiếu kỳ cuối + mã xếp loại → chỉ học viên có phiếu đã duyệt đúng mức mới được gợi ý hoàn thành")
    void completionCanRequireTheFinalReportClassification() throws Exception {
        Setup s = new Setup();
        Student wrongLevel = studentOf(s.root, null);
        Student unapproved = studentOf(s.root, null);
        Student noReport = studentOf(s.root, null);
        for (Student st : List.of(wrongLevel, unapproved, noReport)) {
            enrollStudent(st, s.clazz);
            for (ClassSchedule session : s.sessions) {
                attendanceService.correctAttendance(s.root.getId(), null, session.getId(), st.getId(), "PRESENT", null, "test seed: historical session", 0);
            }
        }
        int typeId = JSON.readTree(body(call(post("/api/period-types"), s.owner,
                "{\"code\":\"T" + uid() + "\",\"label\":{\"vi\":\"Học kỳ\"}}"))).get("id").asInt();
        int periodId = JSON.readTree(body(call(post("/api/academic-periods"), s.owner, "{\"periodTypeId\":" + typeId
                + ",\"name\":{\"vi\":\"Kỳ " + uid() + "\"},\"startDate\":\"2026-09-01\",\"endDate\":\"2026-12-20\"}"))).get("id").asInt();
        report(s, periodId, s.diligent, "APPROVED", "good");
        report(s, periodId, wrongLevel, "APPROVED", "ok");
        report(s, periodId, unapproved, "SUBMITTED", "good");

        // Chưa đòi gì: cả bốn người đủ chuyên cần đều được gợi ý hoàn thành.
        JsonNode before = JSON.readTree(body(call(get(BASE + "/" + s.clazz.getId()), s.owner, null)));
        assertThat(row(before, noReport.getId()).get("suggested").asText()).isEqualTo("COMPLETED");

        var draft = policies.create(s.root.getId(), null, new PolicyRequest(AcademicPolicyScope.ROOT, s.root.getId(), null,
                JSON.readTree("{\"completion\":{\"requireFinalReport\":true,\"requiredClassificationCodes\":[\"GOOD\"]}}")));
        policies.publish(s.root.getId(), null, draft.id());

        JsonNode review = JSON.readTree(body(call(get(BASE + "/" + s.clazz.getId()), s.owner, null)));
        assertThat(review.get("requireFinalReport").asBoolean()).isTrue();
        assertThat(review.get("requiredClassificationCodes").get(0).asText()).isEqualTo("GOOD");
        assertThat(row(review, s.diligent.getId()).get("suggested").asText()).isEqualTo("COMPLETED");
        assertThat(row(review, s.diligent.getId()).get("classificationLevel").asText()).isEqualTo("good");
        assertThat(row(review, wrongLevel.getId()).get("suggested").asText()).isEqualTo("NOT_COMPLETED");
        assertThat(row(review, wrongLevel.getId()).get("meetsAttendance").asBoolean()).isTrue();
        assertThat(row(review, unapproved.getId()).get("suggested").asText()).isEqualTo("NOT_COMPLETED");
        assertThat(row(review, unapproved.getId()).get("finalReportStatus").asText()).isEqualTo("SUBMITTED");
        assertThat(row(review, noReport.getId()).get("suggested").asText()).isEqualTo("NOT_COMPLETED");
        assertThat(review.at("/checklist").findValuesAsText("key")).contains("FINAL_REPORTS");
        for (JsonNode item : review.get("checklist")) {
            if ("FINAL_REPORTS".equals(item.get("key").asText())) assertThat(item.get("done").asBoolean()).isFalse();
        }

        var bad = call(post("/api/academic-policies"), s.owner,
                "{\"scope\":\"ROOT\",\"scopeId\":" + s.root.getId() + ",\"policy\":{\"completion\":{\"requiredClassificationCodes\":\"good\"}}}");
        assertThat(bad.getResponse().getStatus()).isEqualTo(400);
    }

    private void report(Setup s, int periodId, Student student, String status, String level) {
        jdbc.update("INSERT INTO period_reports(root_tenant_id, period_id, class_id, student_id, status, framework_results, created_at, updated_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, NOW(), NOW())", s.root.getId(), periodId, s.clazz.getId(), student.getId(), status,
                "{\"items\":{},\"classifications\":{\"standing\":{\"set\":\"standing\",\"level\":\"" + level + "\",\"label\":{},\"promote\":true}}}");
    }

    @Test
    @DisplayName("L4: lớp chưa qua ngày kết thúc không chốt được; học viên lạ trong overrides bị từ chối")
    void rejectsEarlyCompletionAndUnknownStudents() throws Exception {
        Partner root = rootCenter("L4early" + uid());
        User owner = ownerUserOf(root);
        ClassEntity running = endedClass(root, LocalDate.now().plusDays(5));

        MvcResult early = call(post(BASE + "/" + running.getId() + "/complete"), owner, "{}");
        assertThat(early.getResponse().getStatus()).isEqualTo(400);
        assertThat(body(early)).contains("CLASS_NOT_ENDED");

        Setup s = new Setup();
        MvcResult unknown = call(post(BASE + "/" + s.clazz.getId() + "/complete"), s.owner,
                "{\"overrides\":{\"999999\":\"COMPLETED\"}}");
        assertThat(unknown.getResponse().getStatus()).isEqualTo(400);
        assertThat(body(unknown)).contains("STUDENT_NOT_IN_CLASS");
    }

    @Test
    @DisplayName("L4: job mở đợt rà soát cho lớp vừa kết thúc, danh sách có lớp đó; chốt xong vẫn còn (để cấp chứng chỉ) tới khi lớp đóng")
    void jobOpensReviewAndPendingListFollows() throws Exception {
        Setup s = new Setup();

        endJob.run();

        JsonNode pending = JSON.readTree(body(call(get(BASE + "/pending"), s.owner, null)));
        assertThat(pending.findValuesAsText("classId")).contains(String.valueOf(s.clazz.getId()));
        endJob.run();
        assertThat(JSON.readTree(body(call(get(BASE + "/pending"), s.owner, null))).findValuesAsText("classId"))
                .as("job idempotent").containsOnlyOnce(String.valueOf(s.clazz.getId()));

        call(post(BASE + "/" + s.clazz.getId() + "/complete"), s.owner, "{}");
        JsonNode afterComplete = JSON.readTree(body(call(get(BASE + "/pending"), s.owner, null)));
        assertThat(afterComplete.findValuesAsText("classId")).contains(String.valueOf(s.clazz.getId()));
        assertThat(afterComplete.findValuesAsText("status")).contains("COMPLETED");

        ClassEntity reloaded = classRepository.findById(s.clazz.getId()).orElseThrow();
        reloaded.close();
        classRepository.save(reloaded);
        assertThat(JSON.readTree(body(call(get(BASE + "/pending"), s.owner, null))).findValuesAsText("classId"))
                .as("closed class leaves the list").doesNotContain(String.valueOf(s.clazz.getId()));
    }

    @Test
    @DisplayName("L4: trung tâm khác không thấy lớp; lớp tự đóng sau autoCloseDays ngày kể từ lúc chốt")
    void tenantIsolationAndAutoClose() throws Exception {
        Setup s = new Setup();
        User stranger = ownerUserOf(rootCenter("L4stranger" + uid()));
        assertThat(call(get(BASE + "/" + s.clazz.getId()), stranger, null).getResponse().getStatus()).isEqualTo(404);
        assertThat(call(post(BASE + "/" + s.clazz.getId() + "/complete"), stranger, "{}").getResponse().getStatus()).isEqualTo(404);

        var draft = policies.create(s.root.getId(), null, new PolicyRequest(AcademicPolicyScope.ROOT, s.root.getId(), null,
                JSON.readTree("{\"completion\":{\"autoCloseDays\":3}}")));
        policies.publish(s.root.getId(), null, draft.id());
        call(post(BASE + "/" + s.clazz.getId() + "/complete"), s.owner, "{}");

        classEndService.autoCloseCompleted(LocalDateTime.now().plusDays(1));
        assertThat(classRepository.findById(s.clazz.getId()).orElseThrow().isClosed()).isFalse();
        classEndService.autoCloseCompleted(LocalDateTime.now().plusDays(4));
        assertThat(classRepository.findById(s.clazz.getId()).orElseThrow().isClosed()).isTrue();
    }
}
