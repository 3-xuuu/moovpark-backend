package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.AcademicPolicyRequests.PolicyRequest;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.AcademicPolicyScope;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import com.moovpark.moovparkbackend.services.AcademicPolicyService;
import com.moovpark.moovparkbackend.services.EnrollmentTerms;
import com.moovpark.moovparkbackend.services.SessionLedgerService;
import com.moovpark.moovparkbackend.services.impl.AttendanceServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A11-02 / A7-02 / C3: các luật theo ghi danh đọc từ bản chụp chính sách của đơn đăng ký, nên trung tâm đổi chính sách giữa
 * khoá không đổi quyền lợi của học viên đang học. Ghi danh không có bản chụp dùng chính sách hiện hành.
 */
class EnrollmentTermsIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired EnrollmentTerms terms;
    @Autowired AcademicPolicyService policies;
    @Autowired RegistrationRequestRepository registrationRepository;
    @Autowired MoovPassKeyRepository keyRepository;
    @Autowired SessionLedgerService ledger;
    @Autowired AttendanceServiceImpl attendanceService;

    private final class Setup {
        final Partner root = rootCenter("ET" + uid());
        final User teacher = teacherOf(root);
        final Integer teacherId = teacherIdOf(teacher);
        final ClassEntity clazz;

        Setup() {
            clazz = classOf(root);
            clazz.setTeacherId(teacherId);
            classRepository.save(clazz);
        }

        void publish(String json) throws Exception {
            var draft = policies.create(root.getId(), null, new PolicyRequest(AcademicPolicyScope.ROOT, root.getId(), null,
                    JSON.readTree(json)));
            policies.publish(root.getId(), null, draft.id());
        }

        /** Học viên có đơn đăng ký mang bản chụp chính sách {@code snapshotJson}; null = đơn cũ không có bản chụp. */
        Student studentWithSnapshot(String snapshotJson) throws Exception {
            Student student = studentOf(root, null);
            enrollStudent(student, clazz);
            RegistrationRequest registration = registrationRepository.save(RegistrationRequest.builder()
                    .studentId(student.getId()).classId(clazz.getId()).partnerId(root.getId())
                    .status(RegistrationStatus.PAID)
                    .policySnapshot(snapshotJson == null ? null : JSON.readTree(snapshotJson))
                    .termsVersion(snapshotJson == null ? null : "v-signed")
                    .build());
            var enrollment = studentClassRepository.findByStudentIdAndClassId(student.getId(), clazz.getId()).orElseThrow();
            enrollment.setRegistrationRequestId(registration.getId());
            studentClassRepository.save(enrollment);
            return student;
        }
    }

    @Test
    @DisplayName("C3: bản chụp của đơn thắng chính sách hiện hành; ghi danh không có bản chụp dùng chính sách hiện hành và đánh dấu preContract")
    void snapshotBeatsTheCurrentPolicy() throws Exception {
        Setup s = new Setup();
        Student signed = s.studentWithSnapshot("{\"withdrawal\":{\"creditMinRemainingPercent\":50}}");
        Student legacy = s.studentWithSnapshot(null);
        s.publish("{\"withdrawal\":{\"creditMinRemainingPercent\":70}}");

        var forSigned = terms.of(signed.getId(), s.clazz.getId(), s.root.getId(), null, null);
        var forLegacy = terms.of(legacy.getId(), s.clazz.getId(), s.root.getId(), null, null);

        assertThat(forSigned.intValue("withdrawal", "creditMinRemainingPercent", 0)).isEqualTo(50);
        assertThat(forSigned.preContract()).isFalse();
        assertThat(forSigned.termsVersion()).isEqualTo("v-signed");
        assertThat(forLegacy.intValue("withdrawal", "creditMinRemainingPercent", 0)).isEqualTo(70);
        assertThat(forLegacy.preContract()).isTrue();
    }

    @Test
    @DisplayName("A11-02: vắng có trừ buổi hay không theo điều khoản lúc đăng ký, không theo chính sách hiện hành")
    void absenceRuleFollowsTheSignedTerms() throws Exception {
        Setup s = new Setup();
        Student chargedAtSigning = s.studentWithSnapshot("{\"attendance\":{\"absenceConsumesSession\":true}}");
        Student freeAtSigning = s.studentWithSnapshot("{\"attendance\":{\"absenceConsumesSession\":false}}");
        // Giữa khoá trung tâm đổi sang "vắng không trừ buổi" cho mọi người.
        s.publish("{\"attendance\":{\"absenceConsumesSession\":false}}");

        ClassSchedule session = scheduleOf(s.clazz, s.teacherId, s.root.getId());
        int[] remaining = new int[2];
        Student[] students = {chargedAtSigning, freeAtSigning};
        for (int i = 0; i < 2; i++) {
            MoovPassKey key = keyRepository.save(MoovPassKey.builder()
                    .partnerId(s.root.getId()).classId(s.clazz.getId()).studentId(students[i].getId())
                    .passCategory(2).passType(3).durationDays(0).totalSessions(10).remainingSessions(10)
                    .keyCode("K" + uid()).generatedAt(LocalDateTime.now()).build());
            ledger.recordPurchase(key, 10, "TEST", null, null);
            attendanceService.recordAttendance(session.getId(), students[i].getId(), s.teacherId, "ABSENT", null);
            remaining[i] = keyRepository.findById(key.getId()).orElseThrow().getRemainingSessions();
        }

        assertThat(remaining[0]).as("ký khi vắng bị trừ buổi → vẫn bị trừ").isEqualTo(9);
        assertThat(remaining[1]).as("ký khi vắng không trừ → không trừ").isEqualTo(10);
    }

    @Test
    @DisplayName("C3: phụ huynh và nhân viên trung tâm xem được điều khoản đã ký; phụ huynh khác và trung tâm khác bị chặn")
    void termsAreViewableByTheRightPeople() throws Exception {
        Setup s = new Setup();
        User parentUser = parentOf(s.root);
        var parent = parentRepository.findAll().stream().filter(p -> parentUser.getId().equals(p.getUserId())).findFirst().orElseThrow();
        Student child = s.studentWithSnapshot("{\"withdrawal\":{\"creditMinRemainingPercent\":50}}");
        child.setParentId(parent.getId());
        studentRepository.save(child);
        String url = "/api/app/students/" + child.getId() + "/classes/" + s.clazz.getId() + "/terms";
        String staffUrl = "/api/partner/enrollments/students/" + child.getId() + "/classes/" + s.clazz.getId() + "/terms";

        var own = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(url)
                .header("Authorization", bearer(parentUser))).andReturn();
        var stranger = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(url)
                .header("Authorization", bearer(parentOf(s.root)))).andReturn();
        var staff = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(staffUrl)
                .header("Authorization", bearer(ownerUserOf(s.root)))).andReturn();
        var otherCenter = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(staffUrl)
                .header("Authorization", bearer(ownerUserOf(rootCenter("ETother"))))).andReturn();

        assertThat(own.getResponse().getStatus()).isEqualTo(200);
        assertThat(own.getResponse().getContentAsString()).contains("\"termsVersion\":\"v-signed\"")
                .contains("\"preContract\":false").contains("\"creditMinRemainingPercent\":50");
        assertThat(stranger.getResponse().getStatus()).isBetween(400, 404);
        assertThat(staff.getResponse().getStatus()).isEqualTo(200);
        assertThat(otherCenter.getResponse().getStatus()).isBetween(400, 404);
    }
}
