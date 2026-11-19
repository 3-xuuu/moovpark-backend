package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.LeaveReasonType;
import com.moovpark.moovparkbackend.models.enums.LeaveRequestStatus;
import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.AttendanceCorrectionRepository;
import com.moovpark.moovparkbackend.services.TenantClock;
import com.moovpark.moovparkbackend.services.impl.AttendanceServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * A4-03 / A4-04 (migration V87): vòng đời điểm danh (cửa sổ sửa, buổi huỷ/tương lai, sửa của nhân viên có nhật ký) và
 * đơn nghỉ (chặn buổi đã qua/đã huỷ, gửi lại sau khi bị từ chối, tự duyệt khi báo trước đủ giờ, học vụ duyệt).
 */
class AttendanceGovernanceIT extends RoleAuditTestSupport {

    @Autowired AttendanceServiceImpl attendanceService;
    @Autowired AttendanceCorrectionRepository correctionRepository;
    @Autowired TenantClock tenantClock;

    private final class Setup {
        final Partner root = rootCenter("AG" + uid());
        final User teacherUser = teacherOf(root);
        final Integer teacherId = teacherIdOf(teacherUser);
        final User parentUser = parentOf(root);
        final Parent parent = parentRepository.findAll().stream()
                .filter(p -> parentUser.getId().equals(p.getUserId())).findFirst().orElseThrow();
        final ClassEntity clazz;
        final Student student;

        Setup() {
            clazz = classOf(root);
            clazz.setTeacherId(teacherId);
            classRepository.save(clazz);
            student = studentOf(root, parent.getId());
            enrollStudent(student, clazz);
        }

        /** Buổi bắt đầu {@code hoursFromNow} giờ nữa (âm = đã qua), kéo dài 1 giờ, theo giờ của trung tâm. */
        ClassSchedule scheduleAt(long hoursFromNow) {
            LocalDateTime start = tenantClock.now(root.getId()).plusHours(hoursFromNow).withNano(0);
            ClassSchedule cs = scheduleOf(clazz, teacherId, root.getId());
            cs.setDate(start.toLocalDate());
            cs.setStartTime(start.toLocalTime());
            // Bắt đầu sau 23:00 thì +1 giờ quấn về sáng cùng ngày, buổi thành "đã kết thúc": chặn ở cuối ngày.
            LocalTime end = start.toLocalTime().plusHours(1);
            cs.setEndTime(end.isAfter(start.toLocalTime()) ? end : LocalTime.of(23, 59, 59));
            return classScheduleRepository.save(cs);
        }

        void mark(ClassSchedule cs, String status) {
            attendanceService.recordAttendance(cs.getId(), student.getId(), teacherId, status, null);
        }

        com.moovpark.moovparkbackend.dto.response.LeaveRequestResponse.LeaveRequestDto submit(ClassSchedule cs) {
            return attendanceService.submitLeaveRequest(cs.getId(), student.getId(), parent.getId(),
                    LeaveReasonType.OTHER, "Sick", null);
        }
    }

    private String codeOf(Runnable action) {
        try {
            action.run();
        } catch (BusinessException ex) {
            return ex.getErrorCode();
        } catch (com.moovpark.moovparkbackend.exceptions.ForbiddenException ex) {
            return ex.getErrorCode();
        }
        return null;
    }

    // ───────────────────────────── A4-04: vòng đời điểm danh ─────────────────────────────

    @Test
    @DisplayName("A4-04: buổi đã huỷ không điểm danh được")
    void cancelledSessionRejectsAttendance() {
        Setup s = new Setup();
        ClassSchedule cs = s.scheduleAt(-1);
        cs.setStatus(ScheduleStatus.CANCELLED);
        classScheduleRepository.save(cs);

        assertThat(codeOf(() -> s.mark(cs, "PRESENT"))).isEqualTo("ATTENDANCE_SESSION_CANCELLED");
    }

    @Test
    @DisplayName("A4-04: buổi ở ngày chưa tới không điểm danh được")
    void futureSessionRejectsAttendance() {
        Setup s = new Setup();
        ClassSchedule cs = s.scheduleAt(48);

        assertThat(codeOf(() -> s.mark(cs, "PRESENT"))).isEqualTo("ATTENDANCE_SESSION_IN_FUTURE");
    }

    @Test
    @DisplayName("A4-04: trong 48 giờ giáo viên sửa tự do; sau đó bị chặn")
    void teacherWindowCloses() {
        Setup s = new Setup();
        ClassSchedule recent = s.scheduleAt(-40);
        ClassSchedule old = s.scheduleAt(-60);

        s.mark(recent, "PRESENT");
        s.mark(recent, "ABSENT");
        assertThat(codeOf(() -> s.mark(old, "PRESENT"))).isEqualTo("ATTENDANCE_WINDOW_CLOSED");
    }

    @Test
    @DisplayName("A4-04: nhân viên sửa ngoài cửa sổ phải có lý do và để lại nhật ký; thiếu lý do bị từ chối")
    void staffCorrectionNeedsAReasonAndIsLogged() {
        Setup s = new Setup();
        ClassSchedule old = s.scheduleAt(-60);

        assertThat(codeOf(() -> attendanceService.correctAttendance(s.root.getId(), null, old.getId(), s.student.getId(),
                "PRESENT", null, " ", 7))).isEqualTo("ATTENDANCE_REASON_REQUIRED");

        attendanceService.correctAttendance(s.root.getId(), null, old.getId(), s.student.getId(),
                "PRESENT", null, "Teacher forgot to mark", 7);

        var log = correctionRepository.findByClassScheduleIdAndStudentIdOrderByIdDesc(old.getId(), s.student.getId());
        assertThat(log).hasSize(1);
        assertThat(log.get(0).getOldStatus()).isNull();
        assertThat(log.get(0).getNewStatus()).isEqualTo("PRESENT");
        assertThat(log.get(0).getReason()).isEqualTo("Teacher forgot to mark");
        assertThat(log.get(0).getCorrectedByUserId()).isEqualTo(7);
    }

    @Test
    @DisplayName("A4-04: nhân viên trung tâm khác không sửa được điểm danh")
    void staffOfAnotherCenterIsRejected() {
        Setup s = new Setup();
        Partner other = rootCenter("AGother" + uid());
        ClassSchedule old = s.scheduleAt(-60);

        assertThatThrownBy(() -> attendanceService.correctAttendance(other.getId(), null, old.getId(),
                s.student.getId(), "PRESENT", null, "x", 7))
                .isInstanceOf(com.moovpark.moovparkbackend.exceptions.ForbiddenException.class);
    }

    // ───────────────────────────── A4-03: đơn nghỉ ─────────────────────────────

    @Test
    @DisplayName("A4-03: không xin nghỉ buổi đã kết thúc hoặc đã huỷ")
    void leaveForEndedOrCancelledSessionIsRejected() {
        Setup s = new Setup();
        ClassSchedule ended = s.scheduleAt(-5);
        ClassSchedule cancelled = s.scheduleAt(72);
        cancelled.setStatus(ScheduleStatus.CANCELLED);
        classScheduleRepository.save(cancelled);

        assertThat(codeOf(() -> s.submit(ended))).isEqualTo("LEAVE_SESSION_ENDED");
        assertThat(codeOf(() -> s.submit(cancelled))).isEqualTo("LEAVE_SESSION_CANCELLED");
    }

    @Test
    @DisplayName("Q8: báo trước từ 24 giờ thì tự duyệt; báo muộn hơn thì chờ duyệt")
    void autoApprovalDependsOnNotice() {
        Setup s = new Setup();
        ClassSchedule early = s.scheduleAt(72);
        ClassSchedule late = s.scheduleAt(5);

        var auto = s.submit(early);
        var pending = s.submit(late);

        assertThat(auto.status()).isEqualTo("APPROVED");
        assertThat(leaveRequestRepository.findById(auto.id()).orElseThrow().isAutoApproved()).isTrue();
        assertThat(pending.status()).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("A4-03: đơn bị từ chối được gửi lại; đơn đang chờ hoặc đã duyệt thì không gửi trùng")
    void rejectedLeaveCanBeResubmitted() {
        Setup s = new Setup();
        ClassSchedule cs = s.scheduleAt(5);

        var first = s.submit(cs);
        assertThatThrownBy(() -> s.submit(cs)).isInstanceOf(IllegalStateException.class);
        attendanceService.rejectLeaveRequest(first.id(), s.teacherId, null);

        var again = s.submit(cs);

        assertThat(again.id()).isEqualTo(first.id());
        assertThat(again.status()).isEqualTo("PENDING");
        assertThat(leaveRequestRepository.findById(again.id()).orElseThrow().getStatus())
                .isEqualTo(LeaveRequestStatus.PENDING);
    }

    @Test
    @DisplayName("Q8: học vụ thấy hàng đợi và duyệt được đơn qua API; học vụ trung tâm khác bị chặn")
    void academicStaffApprovesThroughTheApi() throws Exception {
        Setup s = new Setup();
        User academic = staffOf(s.root, StaffRole.ACADEMIC);
        User reception = staffOf(s.root, StaffRole.RECEPTION);
        User outsider = staffOf(rootCenter("AGout" + uid()), StaffRole.ACADEMIC);
        ClassSchedule cs = s.scheduleAt(5);
        var leave = s.submit(cs);

        var queue = mockMvc.perform(get("/api/partner/attendance/leave-requests/pending")
                .header("Authorization", bearer(reception))).andReturn();
        assertThat(queue.getResponse().getStatus()).isEqualTo(200);
        assertThat(queue.getResponse().getContentAsString()).contains("\"id\":" + leave.id());

        var blocked = mockMvc.perform(put("/api/partner/attendance/leave-requests/" + leave.id() + "/approve")
                .header("Authorization", bearer(outsider))).andReturn();
        assertThat(blocked.getResponse().getStatus()).isEqualTo(403);

        var ok = mockMvc.perform(put("/api/partner/attendance/leave-requests/" + leave.id() + "/approve")
                .header("Authorization", bearer(academic))).andReturn();
        assertThat(ok.getResponse().getStatus()).isEqualTo(200);
        var saved = leaveRequestRepository.findById(leave.id()).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(LeaveRequestStatus.APPROVED);
        assertThat(saved.getRespondedByUserId()).isEqualTo(academic.getId());
        assertThat(saved.getApprovedByTeacherId()).isNull();
    }

    @Test
    @DisplayName("A4-04: sửa điểm danh qua API chỉ cho học vụ/chủ, lễ tân bị chặn")
    void receptionCannotCorrectAttendance() throws Exception {
        Setup s = new Setup();
        User academic = staffOf(s.root, StaffRole.ACADEMIC);
        User reception = staffOf(s.root, StaffRole.RECEPTION);
        ClassSchedule old = s.scheduleAt(-60);
        String url = "/api/partner/attendance/schedules/" + old.getId() + "/students/" + s.student.getId();
        String body = "{\"status\":\"PRESENT\",\"reason\":\"Forgot\"}";

        var denied = mockMvc.perform(put(url).header("Authorization", bearer(reception))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
        var ok = mockMvc.perform(put(url).header("Authorization", bearer(academic))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();

        assertThat(denied.getResponse().getStatus()).isEqualTo(403);
        assertThat(ok.getResponse().getStatus()).isEqualTo(200);
    }
}
