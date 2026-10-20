package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.AcademicPolicyRequests.PolicyRequest;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.CheckIn;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.AcademicPolicyScope;
import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.services.AcademicPolicyService;
import com.moovpark.moovparkbackend.services.PayrollSessionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * A10-01 / Q16 (migration V89): lương theo buổi chỉ trả buổi đã kết thúc có check-in của giáo viên được xếp lịch; ngoại lệ do
 * học vụ xác nhận kèm lý do (quên check-in, dạy thay).
 */
class PayrollSessionIT extends RoleAuditTestSupport {

    @Autowired PayrollSessionService sessions;
    @Autowired AcademicPolicyService policies;

    private final class Setup {
        final Partner root = rootCenter("PS" + uid());
        final User owner = ownerUserOf(root);
        final Integer teacherA = teacherIdOf(teacherOf(root));
        final Integer teacherB = teacherIdOf(teacherOf(root));
        final ClassEntity clazz;
        final LocalDate today;

        Setup() {
            clazz = classOf(root);
            clazz.setTeacherId(teacherA);
            classRepository.save(clazz);
            today = supportClock.today(root.getId());
        }

        ClassSchedule session(LocalDate date, LocalTime start, LocalTime end) {
            ClassSchedule cs = scheduleOf(clazz, teacherA, root.getId());
            cs.setDate(date);
            cs.setStartTime(start);
            cs.setEndTime(end);
            return classScheduleRepository.save(cs);
        }

        ClassSchedule endedSession() {
            return session(today.minusDays(1), LocalTime.of(9, 0), LocalTime.of(10, 0));
        }

        void checkIn(ClassSchedule cs, Integer teacherId) {
            checkInRepository.save(CheckIn.builder().scheduleId(cs.getId()).teacherId(teacherId).build());
        }

        long paid(Integer teacherId) {
            return sessions.paidSessions(root.getId(), root.getId(), List.of(teacherId), List.copyOf(sessions.treeNodes(root.getId())),
                    today.minusDays(30), today.plusDays(30)).getOrDefault(teacherId, 0L);
        }
    }

    @Test
    @DisplayName("A10-01: chỉ buổi đã kết thúc và có check-in của giáo viên được xếp lịch mới được trả")
    void onlyEndedCheckedInSessionsArePaid() {
        Setup s = new Setup();
        ClassSchedule future = s.session(s.today.plusDays(2), LocalTime.of(9, 0), LocalTime.of(10, 0));
        s.checkIn(future, s.teacherA); // có check-in nhưng chưa diễn ra
        s.endedSession();               // đã diễn ra, chưa check-in
        ClassSchedule ok = s.endedSession();
        s.checkIn(ok, s.teacherA);
        ClassSchedule cancelled = s.endedSession();
        s.checkIn(cancelled, s.teacherA);
        cancelled.setStatus(ScheduleStatus.CANCELLED);
        classScheduleRepository.save(cancelled);

        assertThat(s.paid(s.teacherA)).isEqualTo(1);
    }

    @Test
    @DisplayName("A10-01: buổi quên check-in nằm trong danh sách chờ; học vụ xác nhận kèm lý do thì được trả")
    void academicConfirmsAForgottenCheckIn() {
        Setup s = new Setup();
        ClassSchedule forgot = s.endedSession();

        assertThat(sessions.pending(s.root.getId(), null, java.time.YearMonth.from(forgot.getDate())))
                .extracting(PayrollSessionService.PendingSession::scheduleId).contains(forgot.getId());
        assertThatThrownBy(() -> sessions.confirm(s.root.getId(), null, forgot.getId(), null, " ", 1))
                .isInstanceOf(BusinessException.class);

        sessions.confirm(s.root.getId(), null, forgot.getId(), null, "Teacher forgot to check in", 1);

        assertThat(s.paid(s.teacherA)).isEqualTo(1);
        assertThat(sessions.pending(s.root.getId(), null, java.time.YearMonth.from(forgot.getDate())))
                .extracting(PayrollSessionService.PendingSession::scheduleId).doesNotContain(forgot.getId());
    }

    @Test
    @DisplayName("A10-01: dạy thay — xác nhận cho giáo viên B thì B được trả, A (được xếp lịch, có check-in) không còn được trả")
    void substituteTeacherIsPaidInsteadOfTheScheduledOne() {
        Setup s = new Setup();
        ClassSchedule cs = s.endedSession();
        s.checkIn(cs, s.teacherA);

        sessions.confirm(s.root.getId(), null, cs.getId(), s.teacherB, "Teacher A was sick, B covered", 1);

        assertThat(s.paid(s.teacherB)).isEqualTo(1);
        assertThat(s.paid(s.teacherA)).isZero();
    }

    @Test
    @DisplayName("A10-01: không xác nhận buổi chưa kết thúc, buổi đã huỷ hay giáo viên của trung tâm khác")
    void confirmationGuards() {
        Setup s = new Setup();
        Setup other = new Setup();
        ClassSchedule future = s.session(s.today.plusDays(2), LocalTime.of(9, 0), LocalTime.of(10, 0));
        ClassSchedule cancelled = s.endedSession();
        cancelled.setStatus(ScheduleStatus.CANCELLED);
        classScheduleRepository.save(cancelled);
        ClassSchedule ended = s.endedSession();

        assertThatThrownBy(() -> sessions.confirm(s.root.getId(), null, future.getId(), null, "x", 1))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> sessions.confirm(s.root.getId(), null, cancelled.getId(), null, "x", 1))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> sessions.confirm(s.root.getId(), null, ended.getId(), other.teacherA, "x", 1))
                .isInstanceOf(com.moovpark.moovparkbackend.exceptions.ForbiddenException.class);
        assertThatThrownBy(() -> sessions.confirm(other.root.getId(), null, ended.getId(), null, "x", 1))
                .isInstanceOf(com.moovpark.moovparkbackend.exceptions.ForbiddenException.class);
    }

    @Test
    @DisplayName("Q16: payroll.sessionBasis = SCHEDULE giữ cách cũ (theo lịch, kể cả buổi chưa diễn ra)")
    void scheduleBasisKeepsTheOldBehaviour() throws Exception {
        Setup s = new Setup();
        s.session(s.today.plusDays(2), LocalTime.of(9, 0), LocalTime.of(10, 0));
        s.endedSession();
        var draft = policies.create(s.root.getId(), null, new PolicyRequest(AcademicPolicyScope.ROOT, s.root.getId(), null,
                new ObjectMapper().readTree("{\"payroll\":{\"sessionBasis\":\"SCHEDULE\"}}")));
        policies.publish(s.root.getId(), null, draft.id());

        assertThat(s.paid(s.teacherA)).isEqualTo(2);
    }

    @Test
    @DisplayName("A10-01: API — học vụ xem danh sách chờ và xác nhận; lễ tân bị chặn; kế toán chỉ xem")
    void apiRoles() throws Exception {
        Setup s = new Setup();
        User academic = staffOf(s.root, StaffRole.ACADEMIC);
        User reception = staffOf(s.root, StaffRole.RECEPTION);
        User accountant = staffOf(s.root, StaffRole.ACCOUNTANT);
        ClassSchedule forgot = s.endedSession();
        String month = java.time.YearMonth.from(forgot.getDate()).toString();
        String confirm = "/api/partner/payroll/sessions/" + forgot.getId() + "/confirm";
        String body = "{\"reason\":\"forgot\"}";

        var listed = mockMvc.perform(get("/api/partner/payroll/sessions/pending?month=" + month)
                .header("Authorization", bearer(accountant))).andReturn();
        var denied = mockMvc.perform(post(confirm).header("Authorization", bearer(accountant))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
        var receptionDenied = mockMvc.perform(post(confirm).header("Authorization", bearer(reception))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
        var ok = mockMvc.perform(post(confirm).header("Authorization", bearer(academic))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();

        assertThat(listed.getResponse().getStatus()).isEqualTo(200);
        assertThat(listed.getResponse().getContentAsString()).contains("\"scheduleId\":" + forgot.getId());
        assertThat(denied.getResponse().getStatus()).isEqualTo(403);
        assertThat(receptionDenied.getResponse().getStatus()).isEqualTo(403);
        assertThat(ok.getResponse().getStatus()).isEqualTo(200);
        assertThat(s.paid(s.teacherA)).isEqualTo(1);
    }
}
