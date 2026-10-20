package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.AcademicPolicyRequests.PolicyRequest;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.OutputGuarantee;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.AcademicPolicyScope;
import com.moovpark.moovparkbackend.models.enums.EnrollmentStatus;
import com.moovpark.moovparkbackend.models.enums.GuaranteeStatus;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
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
 * docs/VONG_DOI_HOC_VIEN_PLAN.md L4 (migration V73): cam kết đầu ra. Học viên được chốt hoàn thành khoá có cam kết khi khoá bật
 * {@code guarantee.enabled}; điều kiện được chụp lúc chốt; chưa đạt đầu ra mà đủ điều kiện thì có quyền học lại miễn phí.
 */
class OutputGuaranteeIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String CLASS_END = "/api/partner/enrollments/class-end";
    private static final String GUARANTEES = "/api/partner/enrollments/guarantees";

    @Autowired com.moovpark.moovparkbackend.services.AcademicPolicyService policies;
    @Autowired com.moovpark.moovparkbackend.services.TenantClock tenantClock;
    @Autowired com.moovpark.moovparkbackend.services.OutputGuaranteeService guaranteeService;
    @Autowired com.moovpark.moovparkbackend.repositories.OutputGuaranteeRepository guaranteeRepository;
    @Autowired com.moovpark.moovparkbackend.repositories.InvoiceRepository invoiceRepository;
    @Autowired com.moovpark.moovparkbackend.services.impl.AttendanceServiceImpl attendanceService;

    private final class Setup {
        final Partner root = rootCenter("GR" + uid());
        final User owner = ownerUserOf(root);
        final User teacherUser = teacherOf(root);
        final Integer teacherId = teacherIdOf(teacherUser);
        final ClassEntity clazz = endedClass(root);
        final Student diligent = studentOf(root, null);
        final Student absent = studentOf(root, null);

        Setup() {
            clazz.setTeacherId(teacherId);
            classRepository.save(clazz);
            enrollStudent(diligent, clazz);
            enrollStudent(absent, clazz);
            for (int i = 0; i < 5; i++) {
                ClassSchedule session = scheduleOf(clazz, teacherId, root.getId());
                session.setDate(LocalDate.now().minusDays(10 - i));
                classScheduleRepository.save(session);
                attendanceService.correctAttendance(root.getId(), null, session.getId(), diligent.getId(), "PRESENT", null, "test seed: historical session", 0);
                attendanceService.correctAttendance(root.getId(), null, session.getId(), absent.getId(), i < 4 ? "PRESENT" : "ABSENT", null, "test seed: historical session", 0);
            }
        }

        void enableGuarantee(String guaranteeJson) throws Exception {
            var draft = policies.create(root.getId(), null, new PolicyRequest(AcademicPolicyScope.ROOT, root.getId(), null,
                    JSON.readTree("{\"completion\":{\"minAttendancePct\":50},\"guarantee\":" + guaranteeJson + "}")));
            policies.publish(root.getId(), null, draft.id());
        }
    }

    private ClassEntity endedClass(Partner root) {
        ClassEntity c = classOf(root);
        c.setStartDate(LocalDate.now().minusDays(60));
        c.setEndDate(LocalDate.now().minusDays(1));
        return classRepository.save(c);
    }

    private MvcResult call(MockHttpServletRequestBuilder req, User caller, String json) throws Exception {
        req.header("Authorization", bearer(caller));
        if (json != null) req.contentType(MediaType.APPLICATION_JSON).content(json);
        return mockMvc.perform(req).andReturn();
    }

    private JsonNode guaranteeOf(Setup s, Student student) throws Exception {
        JsonNode list = JSON.readTree(body(call(get(GUARANTEES + "?classId=" + s.clazz.getId()), s.owner, null)));
        for (JsonNode g : list) if (g.get("studentId").asInt() == student.getId()) return g;
        return null;
    }

    private void complete(Setup s, String json) throws Exception {
        MvcResult res = call(post(CLASS_END + "/" + s.clazz.getId() + "/complete"), s.owner, json);
        assertThat(res.getResponse().getStatus()).as(body(res)).isEqualTo(200);
    }

    @Test
    @DisplayName("L4: chốt hoàn thành → cam kết theo dõi cho học viên hoàn thành; chưa đạt đầu ra mà đủ điều kiện → học lại miễn phí 0 đồng")
    void aMissedResultWithAllConditionsMetGrantsAFreeRetake() throws Exception {
        Setup s = new Setup();
        s.enableGuarantee("{\"enabled\":true,\"minAttendancePct\":90,\"retakeValidDays\":60}");

        complete(s, "{}");

        JsonNode tracked = guaranteeOf(s, s.diligent);
        assertThat(tracked.get("status").asText()).isEqualTo("TRACKING");
        assertThat(tracked.get("conditionsMet").asBoolean()).isTrue();
        assertThat(tracked.at("/conditions/attendancePct").asDouble()).isEqualTo(100.0);
        assertThat(tracked.at("/conditions/minAttendancePct").asInt()).isEqualTo(90);
        assertThat(tracked.get("resultDeadline").asText())
                .isEqualTo(LocalDate.now().minusDays(1).plusMonths(3).toString());
        // 80% >= ngưỡng hoàn thành 50% nên absent cũng hoàn thành, nhưng thiếu điều kiện chuyên cần 90% của cam kết.
        JsonNode lacking = guaranteeOf(s, s.absent);
        assertThat(lacking.get("conditionsMet").asBoolean()).isFalse();
        assertThat(lacking.at("/conditions/failed/0").asText()).isEqualTo("ATTENDANCE");

        int id = tracked.get("id").asInt();
        MvcResult miss = call(put(GUARANTEES + "/" + id + "/outcome"), s.owner,
                "{\"achieved\":false,\"note\":\"IELTS 5.5\",\"evidenceUrl\":\"https://example.test/score.pdf\"}");
        assertThat(miss.getResponse().getStatus()).as(body(miss)).isEqualTo(200);
        JsonNode granted = JSON.readTree(body(miss));
        assertThat(granted.get("status").asText()).isEqualTo("RETAKE_GRANTED");
        assertThat(granted.get("retakeValidUntil").asText()).isEqualTo(tenantClock.today(s.root.getId()).plusDays(60).toString());
        assertThat(granted.get("resultNote").asText()).isEqualTo("IELTS 5.5");

        ClassEntity retake = classOf(s.root);
        MvcResult redeem = call(post(GUARANTEES + "/" + id + "/redeem"), s.owner, "{\"classId\":" + retake.getId() + "}");
        assertThat(redeem.getResponse().getStatus()).as(body(redeem)).isEqualTo(200);
        JsonNode redeemed = JSON.readTree(body(redeem));
        assertThat(redeemed.get("status").asText()).isEqualTo("REDEEMED");
        Integer registrationId = redeemed.get("retakeRegistrationId").asInt();

        var registration = registrationRequestRepository.findById(registrationId).orElseThrow();
        assertThat(registration.getStatus()).isEqualTo(RegistrationStatus.CONFIRMED);
        var invoices = invoiceRepository.findByRegistrationRequestId(registrationId);
        assertThat(invoices).hasSize(1);
        assertThat(invoices.get(0).getAmount()).isEqualByComparingTo("0");
        assertThat(studentClassRepository.findByStudentIdAndClassId(s.diligent.getId(), retake.getId()).orElseThrow().getStatus())
                .isEqualTo(EnrollmentStatus.ACTIVE);

        assertThat(call(post(GUARANTEES + "/" + id + "/redeem"), s.owner, "{\"classId\":" + retake.getId() + "}")
                .getResponse().getStatus()).as("a retake can be used once").isEqualTo(400);
    }

    @Test
    @DisplayName("L4: chưa đạt đầu ra nhưng thiếu điều kiện cam kết → không có quyền học lại; đạt đầu ra thì đóng cam kết")
    void aMissWithAConditionMissingGrantsNothing_andAnAchievedResultClosesTheGuarantee() throws Exception {
        Setup s = new Setup();
        s.enableGuarantee("{\"enabled\":true,\"minAttendancePct\":90}");
        complete(s, "{}");

        int lackingId = guaranteeOf(s, s.absent).get("id").asInt();
        JsonNode notEligible = JSON.readTree(body(call(put(GUARANTEES + "/" + lackingId + "/outcome"), s.owner, "{\"achieved\":false}")));
        assertThat(notEligible.get("status").asText()).isEqualTo("NOT_ELIGIBLE");
        ClassEntity retake = classOf(s.root);
        assertThat(call(post(GUARANTEES + "/" + lackingId + "/redeem"), s.owner, "{\"classId\":" + retake.getId() + "}")
                .getResponse().getStatus()).isEqualTo(400);

        int okId = guaranteeOf(s, s.diligent).get("id").asInt();
        JsonNode achieved = JSON.readTree(body(call(put(GUARANTEES + "/" + okId + "/outcome"), s.owner, "{\"achieved\":true}")));
        assertThat(achieved.get("status").asText()).isEqualTo("ACHIEVED");
        assertThat(call(put(GUARANTEES + "/" + okId + "/outcome"), s.owner, "{\"achieved\":false}").getResponse().getStatus())
                .as("the result cannot be rewritten").isEqualTo(400);
    }

    @Test
    @DisplayName("L4: khoá không bật cam kết thì không tạo cam kết nào")
    void noPolicyMeansNoGuarantee() throws Exception {
        Setup s = new Setup();

        complete(s, "{}");

        assertThat(JSON.readTree(body(call(get(GUARANTEES + "?classId=" + s.clazz.getId()), s.owner, null)))).isEmpty();
    }

    @Test
    @DisplayName("L4: chốt lại thành chưa hoàn thành thì bỏ cam kết đang chờ; cam kết đã có kết quả giữ nguyên")
    void reCompletingDiscardsTrackingButKeepsRecordedOutcomes() throws Exception {
        Setup s = new Setup();
        s.enableGuarantee("{\"enabled\":true}");
        complete(s, "{}");
        int closedId = guaranteeOf(s, s.diligent).get("id").asInt();
        call(put(GUARANTEES + "/" + closedId + "/outcome"), s.owner, "{\"achieved\":true}");
        assertThat(guaranteeOf(s, s.absent)).isNotNull();

        complete(s, "{\"overrides\":{\"" + s.absent.getId() + "\":\"NOT_COMPLETED\",\"" + s.diligent.getId() + "\":\"NOT_COMPLETED\"}}");

        assertThat(guaranteeOf(s, s.absent)).as("tracking removed").isNull();
        assertThat(guaranteeOf(s, s.diligent).get("status").asText()).as("recorded outcome kept").isEqualTo("ACHIEVED");
    }

    @Test
    @DisplayName("L4: quá hạn nộp kết quả → job chuyển EXPIRED và không ghi kết quả được nữa; quyền học lại quá hạn cũng hết")
    void expiredGuaranteesCannotBeUsed() throws Exception {
        Setup s = new Setup();
        s.enableGuarantee("{\"enabled\":true}");
        complete(s, "{}");
        OutputGuarantee late = guaranteeRepository.findByStudentIdAndClassId(s.diligent.getId(), s.clazz.getId()).orElseThrow();
        late.setResultDeadline(LocalDate.now().minusDays(1));
        guaranteeRepository.save(late);

        assertThat(call(put(GUARANTEES + "/" + late.getId() + "/outcome"), s.owner, "{\"achieved\":false}")
                .getResponse().getStatus()).as("deadline passed").isEqualTo(400);
        assertThat(guaranteeService.expireDue(LocalDate.now())).isGreaterThanOrEqualTo(1);
        assertThat(guaranteeRepository.findById(late.getId()).orElseThrow().getStatus()).isEqualTo(GuaranteeStatus.EXPIRED);

        OutputGuarantee granted = guaranteeRepository.findByStudentIdAndClassId(s.absent.getId(), s.clazz.getId()).orElseThrow();
        granted.setStatus(GuaranteeStatus.RETAKE_GRANTED);
        granted.setConditionsMet(true);
        granted.setRetakeValidUntil(LocalDate.now().minusDays(1));
        guaranteeRepository.save(granted);
        ClassEntity retake = classOf(s.root);
        assertThat(call(post(GUARANTEES + "/" + granted.getId() + "/redeem"), s.owner, "{\"classId\":" + retake.getId() + "}")
                .getResponse().getStatus()).as("retake expired").isEqualTo(400);
        guaranteeService.expireDue(LocalDate.now());
        assertThat(guaranteeRepository.findById(granted.getId()).orElseThrow().getStatus()).isEqualTo(GuaranteeStatus.EXPIRED);
    }

    @Test
    @DisplayName("L4: cam kết chỉ hiện cho đúng trung tâm; phụ huynh chỉ thấy cam kết của con mình")
    void guaranteesAreIsolatedByTenantAndParent() throws Exception {
        Setup s = new Setup();
        s.enableGuarantee("{\"enabled\":true}");
        User parentUser = parentOf(s.root);
        Parent parent = parentRepository.findAll().stream()
                .filter(p -> parentUser.getId().equals(p.getUserId())).findFirst().orElseThrow();
        Student child = studentOf(s.root, parent.getId());
        enrollStudent(child, s.clazz);
        for (ClassSchedule session : classScheduleRepository.findAll().stream()
                .filter(c -> c.getClassId().equals(s.clazz.getId())).toList()) {
            attendanceService.correctAttendance(s.root.getId(), null, session.getId(), child.getId(), "PRESENT", null, "test seed: historical session", 0);
        }
        complete(s, "{}");

        User stranger = ownerUserOf(rootCenter("Other" + uid()));
        int diligentId = guaranteeOf(s, s.diligent).get("id").asInt();
        assertThat(call(put(GUARANTEES + "/" + diligentId + "/outcome"), stranger, "{\"achieved\":true}").getResponse().getStatus())
                .isEqualTo(404);
        assertThat(JSON.readTree(body(call(get(GUARANTEES), stranger, null)))).isEmpty();

        JsonNode mine = JSON.readTree(body(call(get("/api/app/guarantees"), parentUser, null)));
        assertThat(mine).hasSize(1);
        assertThat(mine.get(0).get("studentId").asInt()).isEqualTo(child.getId());
        List<Integer> ids = new java.util.ArrayList<>();
        mine.forEach(n -> ids.add(n.get("id").asInt()));
        assertThat(ids).doesNotContain(diligentId);
    }
}
