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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A11-02 / A7-02 / C3: các luật theo ghi danh đọc từ bản chụp chính sách của đơn đăng ký, nên trung tâm đổi chính sách giữa
 * khoá không đổi quyền lợi của học viên đang học. Ghi danh không có bản chụp dùng chính sách hiện hành.
 */
class EnrollmentTermsIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired com.moovpark.moovparkbackend.services.ClassEndService classEnd;
    @Autowired com.moovpark.moovparkbackend.services.RenewalCarryService carry;
    @Autowired com.moovpark.moovparkbackend.repositories.RenewalOfferRepository offers;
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

    private MoovPassKey key(Setup s, Student student, ClassEntity clazz, int sessions) {
        MoovPassKey key = keyRepository.save(MoovPassKey.builder()
                .partnerId(s.root.getId()).classId(clazz.getId()).studentId(student.getId())
                .passCategory(2).passType(3).durationDays(0).totalSessions(sessions).remainingSessions(sessions)
                .keyCode("K" + uid()).generatedAt(LocalDateTime.now()).build());
        ledger.recordPurchase(key, sessions, "TEST", null, null);
        return key;
    }

    @Test
    @DisplayName("C3: cùng lớp, ngưỡng chuyên cần và yêu cầu học bạ theo từng hợp đồng; chốt lưu đúng tiêu chí đã áp dụng")
    void completionCriteriaFollowEachSignedContract() throws Exception {
        Setup s = new Setup();
        s.clazz.setEndDate(LocalDate.now().minusDays(1));
        classRepository.save(s.clazz);
        Student lenient = s.studentWithSnapshot("{\"completion\":{\"minAttendancePct\":0}}");
        Student strict = s.studentWithSnapshot("{\"completion\":{\"minAttendancePct\":100}}");
        Student reportRequired = s.studentWithSnapshot("{\"completion\":{\"minAttendancePct\":0,\"requireFinalReport\":true}}");
        Student codesRequired = s.studentWithSnapshot("{\"completion\":{\"minAttendancePct\":0,\"requiredClassificationCodes\":[\"GOOD\"]}}");
        Student legacy = s.studentWithSnapshot(null);
        ClassSchedule session = scheduleOf(s.clazz, s.teacherId, s.root.getId());
        session.setDate(LocalDate.now().minusDays(2));
        classScheduleRepository.save(session);
        s.publish("{\"completion\":{\"minAttendancePct\":0,\"requireFinalReport\":false}}");

        var review = classEnd.review(s.clazz.getId(), s.root.getId(), null);
        var byId = review.students().stream().collect(java.util.stream.Collectors.toMap(r -> r.studentId(), r -> r));
        assertThat(byId.get(lenient.getId()).suggested().name()).isEqualTo("COMPLETED");
        assertThat(byId.get(strict.getId()).suggested().name()).isEqualTo("NOT_COMPLETED");
        assertThat(byId.get(strict.getId()).minAttendancePct()).isEqualTo(100);
        assertThat(byId.get(reportRequired.getId()).meetsAssessment()).isFalse();
        assertThat(byId.get(codesRequired.getId()).meetsAssessment()).isFalse();
        assertThat(byId.get(codesRequired.getId()).requiredClassificationCodes()).containsExactly("GOOD");
        assertThat(byId.get(legacy.getId()).suggested().name()).isEqualTo("COMPLETED");

        classEnd.complete(s.clazz.getId(), null, s.root.getId(), null, null);
        var detail = studentClassRepository.findByStudentIdAndClassId(strict.getId(), s.clazz.getId())
                .orElseThrow().getCompletionDetail();
        assertThat(detail.path("minAttendancePct").asInt()).isEqualTo(100);
        assertThat(detail.path("suggested").asText()).isEqualTo("NOT_COMPLETED");
    }

    @Test
    @DisplayName("C3: đổi luật buổi dư sang FORFEIT không xoá buổi đã hứa KEEP; hợp đồng FORFEIT vẫn được áp dụng")
    void forfeitureUsesTheSignedRulePerStudent() throws Exception {
        Setup s = new Setup();
        s.clazz.setEndDate(LocalDate.now().minusDays(1));
        classRepository.save(s.clazz);
        Student keep = s.studentWithSnapshot("{\"completion\":{\"leftoverRule\":\"KEEP\"}}");
        Student forfeit = s.studentWithSnapshot("{\"completion\":{\"leftoverRule\":\"FORFEIT\"}}");
        Student legacy = s.studentWithSnapshot(null);
        MoovPassKey kept = key(s, keep, s.clazz, 3);
        MoovPassKey lost = key(s, forfeit, s.clazz, 3);
        MoovPassKey old = key(s, legacy, s.clazz, 3);
        s.publish("{\"completion\":{\"leftoverRule\":\"FORFEIT\"}}");

        classEnd.complete(s.clazz.getId(), null, s.root.getId(), null, null);

        assertThat(keyRepository.findById(kept.getId()).orElseThrow().getRemainingSessions()).isEqualTo(3);
        assertThat(keyRepository.findById(lost.getId()).orElseThrow().getRemainingSessions()).isZero();
        assertThat(keyRepository.findById(old.getId()).orElseThrow().getRemainingSessions()).isZero();
    }

    @Test
    @DisplayName("C3: chuyển buổi dư dựa vào hợp đồng lớp cũ, kể cả khi trung tâm đã đổi sang KEEP")
    void carryUsesTheSourceEnrollmentTerms() throws Exception {
        Setup s = new Setup();
        Student promised = s.studentWithSnapshot("{\"completion\":{\"leftoverRule\":\"CARRY_TO_NEXT\"}}");
        Student keep = s.studentWithSnapshot("{\"completion\":{\"leftoverRule\":\"KEEP\"}}");
        ClassEntity next = classOf(s.root);
        s.publish("{\"completion\":{\"leftoverRule\":\"KEEP\"}}");
        for (Student student : List.of(promised, keep)) {
            MoovPassKey old = key(s, student, s.clazz, 3);
            MoovPassKey target = key(s, student, next, 10);
            RegistrationRequest registration = registrationRepository.save(RegistrationRequest.builder()
                    .studentId(student.getId()).classId(next.getId()).partnerId(s.root.getId())
                    .status(RegistrationStatus.PAID).policySnapshot(JSON.readTree("{\"completion\":{\"leftoverRule\":\"FORFEIT\"}}"))
                    .build());
            offers.save(com.moovpark.moovparkbackend.models.RenewalOffer.builder()
                    .rootTenantId(s.root.getId()).studentId(student.getId()).fromClassId(s.clazz.getId())
                    .toClassId(next.getId()).status(com.moovpark.moovparkbackend.models.enums.RenewalOfferStatus.ACCEPTED)
                    .registrationRequestId(registration.getId()).priorityHoldUntil(LocalDateTime.now().plusDays(1)).build());

            int expected = student.getId().equals(promised.getId()) ? 3 : 0;
            assertThat(carry.carryInto(target, registration)).isEqualTo(expected);
            assertThat(keyRepository.findById(old.getId()).orElseThrow().getRemainingSessions()).isEqualTo(3 - expected);
            assertThat(keyRepository.findById(target.getId()).orElseThrow().getRemainingSessions()).isEqualTo(10 + expected);
            assertThat(carry.carryInto(target, registration)).as("retry does not transfer twice").isZero();
        }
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
