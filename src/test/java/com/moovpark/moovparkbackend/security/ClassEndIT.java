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
                attendanceService.recordAttendance(sessions.get(i).getId(), diligent.getId(), teacherId, "PRESENT", null);
                attendanceService.recordAttendance(sessions.get(i).getId(), absent.getId(), teacherId, i < 2 ? "PRESENT" : "ABSENT", null);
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
