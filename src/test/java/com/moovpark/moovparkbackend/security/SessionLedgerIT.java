package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.AttendanceStatus;
import com.moovpark.moovparkbackend.models.enums.LedgerEntryType;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.SessionLedgerRepository;
import com.moovpark.moovparkbackend.services.impl.AttendanceServiceImpl;
import com.moovpark.moovparkbackend.services.MoovPassService;
import com.moovpark.moovparkbackend.services.SessionLedgerService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * docs/VONG_DOI_HOC_VIEN_PLAN.md L2 (migration V50): sổ buổi học. Mọi nguồn điểm danh tiêu buổi qua một hàm; mỗi
 * (học viên, buổi) tiêu tối đa một buổi; số ghi trên thẻ luôn bằng tổng sổ.
 */
class SessionLedgerIT extends RoleAuditTestSupport {

    @Autowired SessionLedgerService ledger;
    @Autowired SessionLedgerRepository ledgerRepository;
    @Autowired MoovPassKeyRepository keyRepository;
    @Autowired AttendanceServiceImpl attendanceService;
    @Autowired MoovPassService moovPassService;
    @Autowired com.moovpark.moovparkbackend.services.AcademicPolicyService policies;
    @Autowired com.moovpark.moovparkbackend.services.SessionLedgerReconciliationJob reconciliationJob;

    private final class Setup {
        final Partner root = rootCenter("L2" + uid());
        final User teacherUser = teacherOf(root);
        final Integer teacherId = teacherIdOf(teacherUser);
        final ClassEntity clazz;
        final Student student;
        final ClassSchedule schedule;
        final MoovPassKey key;

        Setup(int sessions) {
            clazz = classOf(root);
            clazz.setTeacherId(teacherId);
            classRepository.save(clazz);
            student = studentOf(root, null);
            enrollStudent(student, clazz);
            schedule = scheduleOf(clazz, teacherId, root.getId());
            key = keyRepository.save(MoovPassKey.builder()
                    .partnerId(root.getId()).classId(clazz.getId()).studentId(student.getId())
                    .passCategory(2).passType(3).durationDays(0)
                    .totalSessions(sessions).remainingSessions(sessions)
                    .keyCode("K" + uid()).generatedAt(LocalDateTime.now()).build());
            ledger.recordPurchase(key, sessions, "TEST", null, null);
        }

        int remaining() {
            return keyRepository.findById(key.getId()).orElseThrow().getRemainingSessions();
        }

        void teacherMarks(String status) {
            attendanceService.recordAttendance(schedule.getId(), student.getId(), teacherId, status, null);
        }
    }

    @Test
    @DisplayName("L2: giáo viên điểm danh có mặt → trừ 1 buổi (trước đây chỉ quét cổng mới trừ); điểm danh lại không trừ lần hai")
    void teacherAttendanceConsumesASessionOnce() {
        Setup s = new Setup(10);

        s.teacherMarks("PRESENT");
        assertThat(s.remaining()).isEqualTo(9);
        s.teacherMarks("PRESENT");
        s.teacherMarks("LATE");
        assertThat(s.remaining()).isEqualTo(9);
        assertThat(ledger.balanceOfEnrollment(s.student.getId(), s.clazz.getId())).isEqualTo(9);
    }

    @Test
    @DisplayName("L2: sửa có mặt → vắng hoàn lại buổi bằng bút toán đảo; sửa lại có mặt thì tiêu lại")
    void correctingAnAttendanceRefundsAndReconsumes() {
        Setup s = new Setup(10);

        s.teacherMarks("PRESENT");
        s.teacherMarks("ABSENT");
        assertThat(s.remaining()).isEqualTo(10);
        s.teacherMarks("PRESENT");
        assertThat(s.remaining()).isEqualTo(9);

        var types = ledgerRepository.findByStudentIdAndClassIdOrderByCreatedAtAscIdAsc(s.student.getId(), s.clazz.getId())
                .stream().map(e -> e.getEntryType()).toList();
        assertThat(types).containsExactly(LedgerEntryType.PURCHASE, LedgerEntryType.CONSUME,
                LedgerEntryType.CONSUME_REVERSAL, LedgerEntryType.CONSUME);
    }

    @Test
    @DisplayName("H3: vắng không phép tiêu buổi khi academic policy bật; policy khoá ghi đè policy gốc")
    void absenceConsumesWhenPolicyAllows() throws Exception {
        Setup s = new Setup(10);
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        var rootPolicy = policies.create(s.root.getId(), null, new com.moovpark.moovparkbackend.dto.request.AcademicPolicyRequests.PolicyRequest(
                com.moovpark.moovparkbackend.models.enums.AcademicPolicyScope.ROOT, s.root.getId(), null,
                mapper.readTree("{\"attendance\":{\"absenceConsumesSession\":true}}")));
        policies.publish(s.root.getId(), null, rootPolicy.id());

        s.teacherMarks("ABSENT");

        assertThat(s.remaining()).isEqualTo(9);
        s.teacherMarks("PRESENT");
        assertThat(s.remaining()).isEqualTo(9);
        s.teacherMarks("LEAVE_APPROVED");
        assertThat(s.remaining()).isEqualTo(10);
    }

    private void enableAbsenceConsumes(Setup s) throws Exception {
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        var p = policies.create(s.root.getId(), null, new com.moovpark.moovparkbackend.dto.request.AcademicPolicyRequests.PolicyRequest(
                com.moovpark.moovparkbackend.models.enums.AcademicPolicyScope.ROOT, s.root.getId(), null,
                mapper.readTree("{\"attendance\":{\"absenceConsumesSession\":true}}")));
        policies.publish(s.root.getId(), null, p.id());
    }

    private com.moovpark.moovparkbackend.models.LeaveRequest leaveFor(Setup s) {
        return leaveRequestRepository.save(com.moovpark.moovparkbackend.models.LeaveRequest.builder()
                .classScheduleId(s.schedule.getId()).studentId(s.student.getId()).build());
    }

    private AttendanceStatus statusOf(Setup s) {
        return attendanceService.getBySchedule(s.schedule.getId()).stream()
                .filter(a -> a.getStudentId() == s.student.getId()).findFirst().orElseThrow().getStatus();
    }

    @Test
    @DisplayName("A4-01: giáo viên chấm vắng (trừ buổi), sau đó duyệt đơn nghỉ → điểm danh thành LEAVE_APPROVED và buổi được hoàn")
    void approvingALeaveAfterAbsentRefundsTheSession() throws Exception {
        Setup s = new Setup(10);
        enableAbsenceConsumes(s);
        s.teacherMarks("ABSENT");
        assertThat(s.remaining()).isEqualTo(9);
        var lr = leaveFor(s);

        attendanceService.approveLeaveRequest(lr.getId(), s.teacherId);

        assertThat(statusOf(s)).isEqualTo(AttendanceStatus.LEAVE_APPROVED);
        assertThat(s.remaining()).isEqualTo(10);
    }

    @Test
    @DisplayName("A4-01: bé đã được chấm có mặt thì duyệt đơn nghỉ không đổi điểm danh và không hoàn buổi")
    void approvingALeaveKeepsAPresentStudent() {
        Setup s = new Setup(10);
        s.teacherMarks("PRESENT");
        var lr = leaveFor(s);

        attendanceService.approveLeaveRequest(lr.getId(), s.teacherId);

        assertThat(statusOf(s)).isEqualTo(AttendanceStatus.PRESENT);
        assertThat(s.remaining()).isEqualTo(9);
    }

    @Test
    @DisplayName("A4-02: có đơn đang chờ → chấm vắng ghi LEAVE_REQUESTED (không trừ); đơn bị từ chối → ABSENT và áp chính sách vắng")
    void pendingLeaveIsRecordedAndRejectionAppliesTheAbsencePolicy() throws Exception {
        Setup s = new Setup(10);
        enableAbsenceConsumes(s);
        var lr = leaveFor(s);

        s.teacherMarks("ABSENT");
        assertThat(statusOf(s)).isEqualTo(AttendanceStatus.LEAVE_REQUESTED);
        assertThat(s.remaining()).isEqualTo(10);

        attendanceService.rejectLeaveRequest(lr.getId(), s.teacherId, null);

        assertThat(statusOf(s)).isEqualTo(AttendanceStatus.ABSENT);
        assertThat(s.remaining()).isEqualTo(9);
    }

    @Test
    @DisplayName("A4-02: có đơn đang chờ → duyệt đơn đổi LEAVE_REQUESTED thành LEAVE_APPROVED")
    void approvingAPendingLeaveUpgradesTheRequestedRow() {
        Setup s = new Setup(10);
        var lr = leaveFor(s);
        s.teacherMarks("ABSENT");

        attendanceService.approveLeaveRequest(lr.getId(), s.teacherId);

        assertThat(statusOf(s)).isEqualTo(AttendanceStatus.LEAVE_APPROVED);
        assertThat(s.remaining()).isEqualTo(10);
    }

    @Autowired com.moovpark.moovparkbackend.repositories.NotificationRepository notificationRepository;

    private ClassSchedule extraSession(Setup s) {
        return scheduleOf(s.clazz, s.teacherId, s.root.getId());
    }

    private String errorCode(Runnable action) {
        try {
            action.run();
        } catch (com.moovpark.moovparkbackend.exceptions.BusinessException ex) {
            return ex.getErrorCode();
        }
        return null;
    }

    @Test
    @DisplayName("A3-01: hết buổi đã đóng vẫn học nợ tối đa 2 buổi, mỗi buổi nợ báo lễ tân; buổi thứ 3 bị chặn; nạp thêm trừ nợ trước")
    void studentMayOweUpToTwoSessions() {
        Setup s = new Setup(1);
        ClassSchedule second = extraSession(s);
        ClassSchedule third = extraSession(s);
        ClassSchedule fourth = extraSession(s);

        s.teacherMarks("PRESENT");
        assertThat(s.remaining()).isZero();
        attendanceService.recordAttendance(second.getId(), s.student.getId(), s.teacherId, "PRESENT", null);
        attendanceService.recordAttendance(third.getId(), s.student.getId(), s.teacherId, "PRESENT", null);
        assertThat(s.remaining()).isEqualTo(-2);

        assertThat(errorCode(() -> attendanceService.recordAttendance(fourth.getId(), s.student.getId(), s.teacherId,
                "PRESENT", null))).isEqualTo("SESSION_DEBT_LIMIT");
        assertThat(s.remaining()).as("buổi bị chặn không được ghi").isEqualTo(-2);
        assertThat(notificationRepository.findAll().stream()
                .filter(n -> "session_debt".equals(n.getType()) && s.root.getId().equals(n.getPartnerId())).count())
                .as("một thông báo cho mỗi buổi nợ").isEqualTo(2);

        var key = keyRepository.findById(s.key.getId()).orElseThrow();
        key.addSessions(5);
        keyRepository.save(key);
        ledger.recordPurchase(key, 5, "TEST_TOPUP", null, null);
        assertThat(s.remaining()).as("nạp 5 buổi trừ 2 buổi nợ trước").isEqualTo(3);
        attendanceService.recordAttendance(fourth.getId(), s.student.getId(), s.teacherId, "PRESENT", null);
        assertThat(s.remaining()).isEqualTo(2);
    }

    @Test
    @DisplayName("A3-01: học viên chưa từng có buổi được cấp (không dùng thẻ) không bị giới hạn nợ")
    void untrackedStudentIsNotLimited() {
        Partner root = rootCenter("L2free");
        User teacherUser = teacherOf(root);
        Integer teacherId = teacherIdOf(teacherUser);
        ClassEntity clazz = classOf(root);
        clazz.setTeacherId(teacherId);
        classRepository.save(clazz);
        Student student = studentOf(root, null);
        enrollStudent(student, clazz);
        for (int i = 0; i < 4; i++) {
            ClassSchedule cs = scheduleOf(clazz, teacherId, root.getId());
            attendanceService.recordAttendance(cs.getId(), student.getId(), teacherId, "PRESENT", null);
        }

        assertThat(ledger.balanceOfEnrollment(student.getId(), clazz.getId())).isEqualTo(-4);
    }

    @Test
    @DisplayName("A3-01 (UAT 8.1.7): mặc định tắt debt allowance — quét cổng khi hết buổi bị chặn")
    void gateBlocksAtZeroByDefault() {
        Setup s = new Setup(1);
        User gateStaff = staffOf(s.root, StaffRole.RECEPTION);
        Integer staffId = staffRepository.findAll().stream()
                .filter(st -> gateStaff.getId().equals(st.getUserId())).findFirst().orElseThrow().getId();
        s.teacherMarks("PRESENT");
        assertThat(s.remaining()).isZero();

        var blocked = moovPassService.checkIn(s.key.getKeyCode(), staffId, s.clazz.getId());
        assertThat(blocked.success()).as(blocked.message()).isFalse();
        assertThat(s.remaining()).isZero();
    }

    @Test
    @DisplayName("A3-01: bật debt allowance thủ công — cổng cho quét khi còn trong hạn nợ; chặn khi đủ 2 buổi")
    void gateAllowsDebtUntilTheLimitWhenEnabled() {
        Setup s = new Setup(1);
        User gateStaff = staffOf(s.root, StaffRole.RECEPTION);
        Integer staffId = staffRepository.findAll().stream()
                .filter(st -> gateStaff.getId().equals(st.getUserId())).findFirst().orElseThrow().getId();
        s.teacherMarks("PRESENT");
        assertThat(s.remaining()).isZero();

        Object target = org.springframework.test.util.AopTestUtils.getUltimateTargetObject(moovPassService);
        org.springframework.test.util.ReflectionTestUtils.setField(target, "debtAllowanceEnabled", true);
        try {
            // Buổi thứ hai trong ngày: quét cổng ghi nợ 1 buổi.
            extraSession(s);
            var scan = moovPassService.checkIn(s.key.getKeyCode(), staffId, s.clazz.getId());
            assertThat(scan.success()).as(scan.message()).isTrue();
            assertThat(s.remaining()).isEqualTo(-1);

            ClassSchedule third = extraSession(s);
            attendanceService.recordAttendance(third.getId(), s.student.getId(), s.teacherId, "PRESENT", null);
            assertThat(s.remaining()).isEqualTo(-2);
            var blocked = moovPassService.checkIn(s.key.getKeyCode(), staffId, s.clazz.getId());
            assertThat(blocked.success()).isFalse();
        } finally {
            org.springframework.test.util.ReflectionTestUtils.setField(target, "debtAllowanceEnabled", false);
        }
    }

    @Test
    @DisplayName("C-12/H-08: một lần quét cổng chỉ trừ 1 buổi và chỉ điểm danh 1 buổi dù lớp có 3 buổi trong ngày")
    void oneGateScanConsumesExactlyOneSession() {
        Setup s = new Setup(10);
        ClassSchedule second = extraSession(s);
        ClassSchedule third = extraSession(s);
        User gateStaff = staffOf(s.root, StaffRole.RECEPTION);
        Integer staffId = staffRepository.findAll().stream()
                .filter(st -> gateStaff.getId().equals(st.getUserId())).findFirst().orElseThrow().getId();

        var scan = moovPassService.checkIn(s.key.getKeyCode(), staffId, s.clazz.getId());

        assertThat(scan.success()).as(scan.message()).isTrue();
        assertThat(s.remaining()).isEqualTo(9);
        long attended = java.util.stream.Stream.of(s.schedule, second, third)
                .flatMap(sc -> attendanceService.getBySchedule(sc.getId()).stream())
                .filter(a -> a.getStudentId() == s.student.getId())
                .count();
        assertThat(attended).isEqualTo(1);
    }

    @Test
    @DisplayName("H3: chưa có policy thì vắng không tiêu buổi (fallback cấu hình app)")
    void absenceDoesNotConsumeWithoutPolicy() {
        Setup s = new Setup(10);

        s.teacherMarks("ABSENT");

        assertThat(s.remaining()).isEqualTo(10);
    }

    @Test
    @DisplayName("L2: nghỉ có phép không tiêu buổi")
    void excusedAbsenceDoesNotConsume() {
        Setup s = new Setup(10);

        s.teacherMarks("LEAVE_APPROVED");

        assertThat(s.remaining()).isEqualTo(10);
    }

    @Test
    @DisplayName("L2: quét cổng rồi giáo viên điểm danh cùng buổi → chỉ tiêu 1 buổi")
    void gateThenTeacherConsumesOnce() {
        Setup s = new Setup(10);
        User gateStaff = staffOf(s.root, StaffRole.RECEPTION);
        Integer staffId = staffRepository.findAll().stream()
                .filter(st -> gateStaff.getId().equals(st.getUserId())).findFirst().orElseThrow().getId();

        var scan = moovPassService.checkIn(s.key.getKeyCode(), staffId, s.clazz.getId());

        assertThat(scan.success()).as(scan.message()).isTrue();
        assertThat(s.remaining()).isEqualTo(9);
        s.teacherMarks("PRESENT");
        assertThat(s.remaining()).isEqualTo(9);
    }

    @Test
    @DisplayName("L2: giáo viên điểm danh rồi quét cổng cùng buổi → chỉ tiêu 1 buổi")
    void teacherThenGateConsumesOnce() {
        Setup s = new Setup(10);
        User gateStaff = staffOf(s.root, StaffRole.RECEPTION);
        Integer staffId = staffRepository.findAll().stream()
                .filter(st -> gateStaff.getId().equals(st.getUserId())).findFirst().orElseThrow().getId();

        s.teacherMarks("PRESENT");
        var scan = moovPassService.checkIn(s.key.getKeyCode(), staffId, s.clazz.getId());

        assertThat(scan.success()).as(scan.message()).isTrue();
        assertThat(s.remaining()).isEqualTo(9);
    }

    @Test
    @DisplayName("L2: nạp thêm buổi vào sổ; số ghi trên thẻ luôn bằng tổng sổ (đối chiếu)")
    void topUpsAndTheKeyCopyStayInBalance() {
        Setup s = new Setup(2);
        s.teacherMarks("PRESENT");

        var key = keyRepository.findById(s.key.getId()).orElseThrow();
        key.addSessions(5);
        keyRepository.save(key);
        ledger.recordPurchase(key, 5, "TEST_TOPUP", null, null);

        assertThat(s.remaining()).isEqualTo(6);
        assertThat(ledger.balanceOfEnrollment(s.student.getId(), s.clazz.getId())).isEqualTo(6);
        assertThat(ledger.findKeysOutOfBalance()).noneMatch(row -> s.key.getId().equals(row[0]));
    }

    @Test
    @DisplayName("L2: job đối chiếu phát hiện thẻ bị sửa số buổi ngoài sổ và báo đúng trung tâm; thẻ khớp thì không báo")
    void reconciliationJobFlagsAKeyEditedOutsideTheLedger() {
        Setup tampered = new Setup(10);
        Setup healthy = new Setup(10);
        var key = keyRepository.findById(tampered.key.getId()).orElseThrow();
        key.setRemainingSessions(7);
        keyRepository.save(key);

        var perTenant = reconciliationJob.reconcile();

        assertThat(perTenant).containsEntry(tampered.root.getId(), 1);
        assertThat(perTenant).doesNotContainKey(healthy.root.getId());
        assertThat(tampered.remaining()).as("job chỉ báo, không tự sửa").isEqualTo(7);

        key.setRemainingSessions(10);
        keyRepository.save(key);
        assertThat(reconciliationJob.reconcile()).doesNotContainKey(tampered.root.getId());
    }

    @Test
    @DisplayName("L2: học viên chưa có thẻ vẫn được điểm danh; bút toán ghi vào sổ không gắn thẻ (số dư âm = nợ buổi)")
    void aStudentWithoutAKeyStillGetsALedgerEntry() {
        Partner root = rootCenter("L2nokey");
        User teacherUser = teacherOf(root);
        Integer teacherId = teacherIdOf(teacherUser);
        ClassEntity clazz = classOf(root);
        clazz.setTeacherId(teacherId);
        classRepository.save(clazz);
        Student student = studentOf(root, null);
        enrollStudent(student, clazz);
        ClassSchedule schedule = scheduleOf(clazz, teacherId, root.getId());

        attendanceService.recordAttendance(schedule.getId(), student.getId(), teacherId, "PRESENT", null);

        assertThat(ledger.balanceOfEnrollment(student.getId(), clazz.getId())).isEqualTo(-1);
    }

    @Test
    @DisplayName("L2: sổ không tiêu buổi cho trạng thái null hay thiếu buổi/lớp")
    void ignoresIncompleteInput() {
        Setup s = new Setup(3);

        assertThat(ledger.applyAttendance(s.student.getId(), s.clazz.getId(), null, AttendanceStatus.PRESENT, null, null, "x")).isZero();
        assertThat(ledger.applyAttendance(s.student.getId(), s.clazz.getId(), s.schedule.getId(), null, null, null, "x")).isZero();
        assertThat(s.remaining()).isEqualTo(3);
    }
}
