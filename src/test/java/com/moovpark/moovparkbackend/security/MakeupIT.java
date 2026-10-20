package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.LeaveRequest;
import com.moovpark.moovparkbackend.models.MakeupRight;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.AttendanceStatus;
import com.moovpark.moovparkbackend.models.enums.EnrollmentStatus;
import com.moovpark.moovparkbackend.models.enums.LeaveRequestStatus;
import com.moovpark.moovparkbackend.models.enums.MakeupRightSource;
import com.moovpark.moovparkbackend.models.enums.MakeupRightStatus;
import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.MakeupRightRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.services.MakeupRightExpiryJob;
import com.moovpark.moovparkbackend.services.MakeupService;
import com.moovpark.moovparkbackend.services.ScheduleService;
import com.moovpark.moovparkbackend.services.SessionLedgerService;
import com.moovpark.moovparkbackend.services.impl.AttendanceServiceImpl;
import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * docs/VONG_DOI_HOC_VIEN_PLAN.md L2 (migration V53): học bù. Nghỉ có phép báo trước đủ hạn hoặc trung tâm huỷ buổi sinh
 * quyền; đặt vào buổi cùng khoá của lớp khác; điểm danh học bù tiêu một buổi từ thẻ của lớp gốc.
 */
class MakeupIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired CourseRepository courseRepository;
    @Autowired AcademicProgramRepository programRepository;
    @Autowired MakeupRightRepository rightRepository;
    @Autowired MoovPassKeyRepository keyRepository;
    @Autowired SessionLedgerService ledger;
    @Autowired AttendanceServiceImpl attendanceService;
    @Autowired MakeupService makeupService;
    @Autowired com.moovpark.moovparkbackend.services.TenantClock tenantClock;
    @Autowired MakeupRightExpiryJob expiryJob;
    @Autowired ScheduleService scheduleService;

    private final class Setup {
        final Partner root = rootCenter("MK" + uid());
        final Course course = courseOf(root);
        final User teacherUser = teacherOf(root);
        final Integer teacherId = teacherIdOf(teacherUser);
        final User parentUser = parentOf(root);
        final Parent parent = parentRepository.findAll().stream()
                .filter(p -> parentUser.getId().equals(p.getUserId())).findFirst().orElseThrow();
        final ClassEntity home = classIn(root, course, 10, teacherId);
        final Student student = studentOf(root, parent.getId());
        final MoovPassKey key;

        Setup() {
            enrollStudent(student, home);
            key = keyRepository.save(MoovPassKey.builder()
                    .partnerId(root.getId()).classId(home.getId()).studentId(student.getId())
                    .passCategory(2).passType(3).durationDays(0).totalSessions(10).remainingSessions(10)
                    .keyCode("K" + uid()).generatedAt(LocalDateTime.now()).build());
            ledger.recordPurchase(key, 10, "TEST", null, null);
        }

        int remaining() {
            return keyRepository.findById(key.getId()).orElseThrow().getRemainingSessions();
        }
    }

    private Course courseOf(Partner root) {
        AcademicProgram program = programRepository.save(AcademicProgram.builder()
                .partnerId(root.getId()).name("Program " + uid()).build());
        return courseRepository.save(Course.builder().partnerId(root.getId()).programId(program.getId())
                .title("Course " + uid()).level("L1").build());
    }

    private ClassEntity classIn(Partner root, Course course, Integer capacity, Integer teacherId) {
        ClassEntity c = classOf(root);
        c.setCourseId(course.getId());
        c.setCapacity(capacity);
        c.setTeacherId(teacherId);
        return classRepository.save(c);
    }

    /**
     * {@code start} is written relative to the JVM clock (now + 3h); the service reads schedules in the tenant's time zone,
     * so shift by the gap between the two clocks. Without it the test only passes when the JVM runs in the tenant's zone
     * (it failed on CI, which runs in UTC).
     */
    private ClassSchedule scheduleAt(ClassEntity clazz, Integer teacherId, Partner root, LocalDateTime start) {
        start = start.plus(java.time.Duration.between(LocalDateTime.now(), tenantClock.now(root.getId())));
        ClassSchedule cs = scheduleOf(clazz, teacherId, root.getId());
        cs.setDate(start.toLocalDate());
        cs.setStartTime(start.toLocalTime().withNano(0));
        cs.setEndTime(start.toLocalTime().withNano(0).plusHours(1));
        return classScheduleRepository.save(cs);
    }

    /** Đơn xin nghỉ vừa gửi (createdAt = bây giờ) cho một buổi, rồi giáo viên duyệt. */
    private LeaveRequest approvedLeave(Setup s, ClassSchedule schedule) {
        LeaveRequest lr = leaveRequestRepository.save(LeaveRequest.builder()
                .classScheduleId(schedule.getId()).studentId(s.student.getId()).parentId(s.parent.getId())
                .status(LeaveRequestStatus.PENDING).build());
        attendanceService.approveLeaveRequest(lr.getId(), s.teacherId);
        return lr;
    }

    private java.util.List<MakeupRight> rightsOf(Student student) {
        return rightRepository.findByStudentIdOrderByExpiresOnAscIdAsc(student.getId());
    }

    private MvcResult call(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req, User caller)
            throws Exception {
        return mockMvc.perform(req.contentType(MediaType.APPLICATION_JSON).header("Authorization", bearer(caller))).andReturn();
    }

    @Test
    @DisplayName("L2: nghỉ có phép báo trước đủ 24 giờ → có quyền học bù hết hạn 30 ngày sau buổi nghỉ; báo muộn thì không")
    void excusedLeaveSentInTimeGrantsARight() {
        Setup s = new Setup();
        ClassSchedule early = scheduleAt(s.home, s.teacherId, s.root, LocalDateTime.now().plusDays(3));
        ClassSchedule late = scheduleAt(s.home, s.teacherId, s.root, LocalDateTime.now().plusHours(2));

        approvedLeave(s, early);
        approvedLeave(s, late);

        var rights = rightsOf(s.student);
        assertThat(rights).hasSize(1);
        assertThat(rights.get(0).getSource()).isEqualTo(MakeupRightSource.EXCUSED_ABSENCE);
        assertThat(rights.get(0).getSourceScheduleId()).isEqualTo(early.getId());
        assertThat(rights.get(0).getExpiresOn()).isEqualTo(early.getDate().plusDays(30));
        assertThat(rights.get(0).getStatus()).isEqualTo(MakeupRightStatus.AVAILABLE);
        assertThat(s.remaining()).as("nghỉ có phép không tiêu buổi").isEqualTo(10);
    }

    @Test
    @DisplayName("H3/L2: hạn và giới hạn học bù lấy từ academic policy")
    void makeupUsesAcademicPolicy() throws Exception {
        Setup s = new Setup();
        String policy = "{\"scope\":\"ROOT\",\"scopeId\":" + s.root.getId()
                + ",\"policy\":{\"makeup\":{\"enabled\":true,\"noticeHours\":1,\"expiryDays\":5,\"maxPerTerm\":1}}}";
        MvcResult draft = call(MockMvcRequestBuilders.post("/api/academic-policies").content(policy), ownerUserOf(s.root));
        int policyId = JSON.readTree(body(draft)).get("id").asInt();
        assertThat(call(MockMvcRequestBuilders.post("/api/academic-policies/" + policyId + "/publish"), ownerUserOf(s.root))
                .getResponse().getStatus()).isEqualTo(200);

        ClassSchedule first = scheduleAt(s.home, s.teacherId, s.root, LocalDateTime.now().plusHours(3));
        ClassSchedule second = scheduleAt(s.home, s.teacherId, s.root, LocalDateTime.now().plusDays(2));
        approvedLeave(s, first);
        approvedLeave(s, second);

        assertThat(rightsOf(s.student)).hasSize(1);
        assertThat(rightsOf(s.student).get(0).getExpiresOn()).isEqualTo(first.getDate().plusDays(5));
    }

    @Test
    @DisplayName("A4-05: hạn học bù = ngày muộn hơn giữa bế giảng và ngày nghỉ + 30 ngày")
    void expiryIsTheLaterOfClassEndAndThirtyDays() {
        Setup nearEnd = new Setup();
        ClassSchedule leaveDay = scheduleAt(nearEnd.home, nearEnd.teacherId, nearEnd.root, LocalDateTime.now().plusDays(3));
        nearEnd.home.setEndDate(leaveDay.getDate().plusDays(2)); // lớp kết thúc 2 ngày sau buổi nghỉ
        classRepository.save(nearEnd.home);
        approvedLeave(nearEnd, leaveDay);
        assertThat(rightsOf(nearEnd.student).get(0).getExpiresOn()).isEqualTo(leaveDay.getDate().plusDays(30));

        Setup longCourse = new Setup();
        ClassSchedule other = scheduleAt(longCourse.home, longCourse.teacherId, longCourse.root, LocalDateTime.now().plusDays(3));
        longCourse.home.setEndDate(other.getDate().plusDays(90));
        classRepository.save(longCourse.home);
        approvedLeave(longCourse, other);
        assertThat(rightsOf(longCourse.student).get(0).getExpiresOn()).isEqualTo(other.getDate().plusDays(90));
    }

    @Test
    @DisplayName("A4-05: bảo lưu dừng đồng hồ hạn học bù — quyền chưa đặt được dời đúng số ngày bảo lưu")
    void freezePausesTheMakeupClock() {
        Setup s = new Setup();
        approvedLeave(s, scheduleAt(s.home, s.teacherId, s.root, LocalDateTime.now().plusDays(3)));
        LocalDate before = rightsOf(s.student).get(0).getExpiresOn();
        LocalDate today = tenantClock.today(s.root.getId());

        int extended = makeupService.extendForFreeze(s.student.getId(), s.home.getId(), today.minusDays(10), today);

        assertThat(extended).isEqualTo(1);
        assertThat(rightsOf(s.student).get(0).getExpiresOn()).isEqualTo(before.plusDays(10));
        assertThat(makeupService.extendForFreeze(s.student.getId(), s.home.getId(), today, today)).isZero();
    }

    @Test
    @DisplayName("L2: tối đa 2 quyền học bù do nghỉ có phép mỗi ghi danh; buổi trung tâm huỷ không bị giới hạn")
    void excusedGrantsAreCappedButCentreCancellationsAreNot() {
        Setup s = new Setup();
        for (int i = 1; i <= 3; i++) {
            approvedLeave(s, scheduleAt(s.home, s.teacherId, s.root, LocalDateTime.now().plusDays(2 + i)));
        }
        assertThat(rightsOf(s.student)).as("quyền thứ 3 bị chặn").hasSize(2);

        // Mặc định trung tâm huỷ buổi thì thêm buổi bù cả lớp (A6-02); test này kiểm đường quyền học bù cá nhân.
        String policy = "{\"scope\":\"ROOT\",\"scopeId\":" + s.root.getId()
                + ",\"policy\":{\"makeup\":{\"centerCancelRule\":\"MAKEUP_RIGHT\"}}}";
        int policyId = 0;
        try {
            policyId = JSON.readTree(body(call(MockMvcRequestBuilders.post("/api/academic-policies").content(policy),
                    ownerUserOf(s.root)))).get("id").asInt();
            call(MockMvcRequestBuilders.post("/api/academic-policies/" + policyId + "/publish"), ownerUserOf(s.root));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }

        ClassSchedule cancelled = scheduleAt(s.home, s.teacherId, s.root, LocalDateTime.now().plusDays(10));
        scheduleService.updateSchedule(cancelled.getId(),
                new KidsmoovRequests.UpdateScheduleRequest(null, null, null, "CANCELLED", null));

        var rights = rightsOf(s.student);
        assertThat(rights).hasSize(3);
        assertThat(rights).anyMatch(r -> r.getSource() == MakeupRightSource.CENTER_CANCELLED
                && r.getSourceScheduleId().equals(cancelled.getId()));
        // Huỷ lại lần nữa không sinh thêm.
        scheduleService.updateSchedule(cancelled.getId(),
                new KidsmoovRequests.UpdateScheduleRequest(null, null, null, "CANCELLED", null));
        assertThat(rightsOf(s.student)).hasSize(3);
    }

    @Test
    @DisplayName("L2: đặt học bù vào buổi cùng khoá của lớp khác; lớp khác khoá, lớp đầy hoặc ngoài hạn không đặt được; phụ huynh khác 404")
    void bookingRules() throws Exception {
        Setup s = new Setup();
        approvedLeave(s, scheduleAt(s.home, s.teacherId, s.root, LocalDateTime.now().plusDays(3)));
        MakeupRight right = rightsOf(s.student).get(0);

        ClassEntity sameCourse = classIn(s.root, s.course, 5, s.teacherId);
        ClassSchedule target = scheduleAt(sameCourse, s.teacherId, s.root, LocalDateTime.now().plusDays(5));
        ClassEntity otherCourseClass = classIn(s.root, courseOf(s.root), 5, s.teacherId);
        ClassSchedule otherCourse = scheduleAt(otherCourseClass, s.teacherId, s.root, LocalDateTime.now().plusDays(5));
        ClassEntity full = classIn(s.root, s.course, 1, s.teacherId);
        enrollStudent(studentOf(s.root, null), full);
        ClassSchedule fullSchedule = scheduleAt(full, s.teacherId, s.root, LocalDateTime.now().plusDays(5));
        ClassSchedule tooLate = scheduleAt(sameCourse, s.teacherId, s.root, LocalDateTime.now().plusDays(60));

        MvcResult options = call(MockMvcRequestBuilders.get("/api/app/makeup/rights/" + right.getId() + "/options"), s.parentUser);
        assertThat(options.getResponse().getStatus()).as(body(options)).isEqualTo(200);
        java.util.Set<Integer> offered = new java.util.HashSet<>();
        JSON.readTree(body(options)).forEach(n -> offered.add(n.get("scheduleId").asInt()));
        assertThat(offered).contains(target.getId())
                .doesNotContain(otherCourse.getId(), fullSchedule.getId(), tooLate.getId());

        for (ClassSchedule bad : new ClassSchedule[]{otherCourse, fullSchedule, tooLate}) {
            MvcResult r = call(MockMvcRequestBuilders.post("/api/app/makeup/rights/" + right.getId() + "/book")
                    .content("{\"scheduleId\":" + bad.getId() + "}"), s.parentUser);
            assertThat(r.getResponse().getStatus()).as(body(r)).isEqualTo(400);
        }
        assertThat(rightRepository.findById(right.getId()).orElseThrow().getStatus()).isEqualTo(MakeupRightStatus.AVAILABLE);

        // Phụ huynh nhà khác không thấy, không đặt được.
        User stranger = parentOf(s.root);
        assertThat(call(MockMvcRequestBuilders.get("/api/app/makeup/rights/" + right.getId() + "/options"), stranger)
                .getResponse().getStatus()).isEqualTo(404);
        assertThat(call(MockMvcRequestBuilders.post("/api/app/makeup/rights/" + right.getId() + "/book")
                .content("{\"scheduleId\":" + target.getId() + "}"), stranger).getResponse().getStatus()).isEqualTo(404);
        assertThat(call(MockMvcRequestBuilders.get("/api/app/makeup/students/" + s.student.getId() + "/rights"), stranger)
                .getResponse().getStatus()).isBetween(403, 404);

        MvcResult booked = call(MockMvcRequestBuilders.post("/api/app/makeup/rights/" + right.getId() + "/book")
                .content("{\"scheduleId\":" + target.getId() + "}"), s.parentUser);
        assertThat(booked.getResponse().getStatus()).as(body(booked)).isEqualTo(200);
        assertThat(JSON.readTree(body(booked)).get("status").asText()).isEqualTo("BOOKED");

        MvcResult roster = call(MockMvcRequestBuilders.get("/api/app/schedules/students")
                .param("classIds", String.valueOf(sameCourse.getId()))
                .param("partnerId", String.valueOf(s.root.getId()))
                .param("scheduleId", String.valueOf(target.getId())), s.teacherUser);
        assertThat(roster.getResponse().getStatus()).as(body(roster)).isEqualTo(200);
        assertThat(JSON.readTree(body(roster))).anyMatch(node -> node.get("id").asInt() == s.student.getId());

        // Đặt rồi thì không đặt lần hai; bỏ đặt thì đặt lại được.
        assertThat(call(MockMvcRequestBuilders.post("/api/app/makeup/rights/" + right.getId() + "/book")
                .content("{\"scheduleId\":" + target.getId() + "}"), s.parentUser).getResponse().getStatus()).isEqualTo(400);
        MvcResult cancelled = call(MockMvcRequestBuilders.delete("/api/app/makeup/rights/" + right.getId() + "/booking"), s.parentUser);
        assertThat(cancelled.getResponse().getStatus()).as(body(cancelled)).isEqualTo(200);
        assertThat(rightRepository.findById(right.getId()).orElseThrow().getStatus()).isEqualTo(MakeupRightStatus.AVAILABLE);
    }

    @Test
    @DisplayName("L2: lớp đích đầy vì học bù đã đặt → người sau không đặt được; nhân viên đặt hộ được và báo phụ huynh")
    void bookedMakeupsCountTowardCapacityAndStaffCanBook() throws Exception {
        Setup s = new Setup();
        Setup other = new Setup();
        // Hai học viên cùng lớp đích 1 chỗ: dùng cùng trung tâm cho đơn giản bằng cách tạo quyền thủ công.
        approvedLeave(s, scheduleAt(s.home, s.teacherId, s.root, LocalDateTime.now().plusDays(3)));
        MakeupRight mine = rightsOf(s.student).get(0);
        Student sibling = studentOf(s.root, s.parent.getId());
        enrollStudent(sibling, s.home);
        MakeupRight second = rightRepository.save(MakeupRight.builder()
                .studentId(sibling.getId()).homeClassId(s.home.getId()).partnerId(s.root.getId())
                .source(MakeupRightSource.CENTER_CANCELLED).sourceScheduleId(mine.getSourceScheduleId())
                .expiresOn(LocalDate.now().plusDays(30)).build());
        MoovPassKey siblingKey = keyRepository.save(MoovPassKey.builder()
                .partnerId(s.root.getId()).classId(s.home.getId()).studentId(sibling.getId())
                .passCategory(2).passType(3).durationDays(0).totalSessions(5).remainingSessions(5)
                .keyCode("K" + uid()).generatedAt(LocalDateTime.now()).build());
        ledger.recordPurchase(siblingKey, 5, "TEST", null, null);

        ClassEntity tiny = classIn(s.root, s.course, 1, s.teacherId);
        ClassSchedule target = scheduleAt(tiny, s.teacherId, s.root, LocalDateTime.now().plusDays(4));
        User reception = staffOf(s.root, StaffRole.RECEPTION);

        MvcResult first = call(MockMvcRequestBuilders.post("/api/partner/enrollments/makeup/rights/" + mine.getId() + "/book")
                .content("{\"scheduleId\":" + target.getId() + "}"), reception);
        assertThat(first.getResponse().getStatus()).as(body(first)).isEqualTo(200);
        assertThat(notificationRepository.findAll().stream()
                .filter(n -> s.parentUser.getId().equals(n.getRecipientUserId()))
                .anyMatch(n -> n.getMessage() != null && n.getMessage().contains(tiny.getClassName())))
                .as("nhân viên đặt hộ thì báo phụ huynh").isTrue();

        MvcResult full = call(MockMvcRequestBuilders.post("/api/partner/enrollments/makeup/rights/" + second.getId() + "/book")
                .content("{\"scheduleId\":" + target.getId() + "}"), reception);
        assertThat(full.getResponse().getStatus()).as(body(full)).isEqualTo(400);

        // Trung tâm khác không đụng được quyền này.
        assertThat(call(MockMvcRequestBuilders.get("/api/partner/enrollments/makeup/rights/" + mine.getId() + "/options"),
                ownerUserOf(other.root)).getResponse().getStatus()).isEqualTo(404);
        assertThat(call(MockMvcRequestBuilders.get("/api/partner/enrollments/makeup/rights").param("studentId",
                String.valueOf(s.student.getId())), ownerUserOf(other.root)).getResponse().getStatus()).isEqualTo(404);
    }

    @Test
    @DisplayName("L2: điểm danh học bù tiêu một buổi từ thẻ LỚP GỐC; sửa thành vắng hoàn lại; quyền chuyển USED ↔ BOOKED")
    void makeupAttendanceConsumesFromTheHomeClass() throws Exception {
        Setup s = new Setup();
        approvedLeave(s, scheduleAt(s.home, s.teacherId, s.root, LocalDateTime.now().plusDays(3)));
        MakeupRight right = rightsOf(s.student).get(0);
        ClassEntity target = classIn(s.root, s.course, 5, s.teacherId);
        ClassSchedule schedule = scheduleAt(target, s.teacherId, s.root, LocalDateTime.now().plusDays(5));

        // Chưa đặt thì giáo viên lớp đích không điểm danh được học viên lớp khác.
        org.junit.jupiter.api.Assertions.assertThrows(RuntimeException.class,
                () -> attendanceService.recordAttendance(schedule.getId(), s.student.getId(), s.teacherId, "PRESENT", null));

        makeupService.book(right.getId(), schedule.getId(), false);
        // Booking needs a future session, but attendance is only taken on the day: move the booked session to today.
        schedule.setDate(tenantClock.today(s.root.getId()));
        classScheduleRepository.save(schedule);
        attendanceService.recordAttendance(schedule.getId(), s.student.getId(), s.teacherId, "PRESENT", null);

        assertThat(s.remaining()).as("thẻ lớp gốc −1").isEqualTo(9);
        assertThat(ledger.balanceOfEnrollment(s.student.getId(), s.home.getId())).isEqualTo(9);
        assertThat(ledger.balanceOfEnrollment(s.student.getId(), target.getId())).as("lớp đích không có sổ").isZero();
        assertThat(rightRepository.findById(right.getId()).orElseThrow().getStatus()).isEqualTo(MakeupRightStatus.USED);
        assertThat(studentClassRepository.findByStudentIdAndClassId(s.student.getId(), target.getId()))
                .as("học bù không tạo ghi danh").isEmpty();

        attendanceService.recordAttendance(schedule.getId(), s.student.getId(), s.teacherId, "ABSENT", null);
        assertThat(s.remaining()).isEqualTo(10);
        assertThat(rightRepository.findById(right.getId()).orElseThrow().getStatus()).isEqualTo(MakeupRightStatus.BOOKED);
    }

    @Test
    @DisplayName("L2: quyền chưa đặt sắp hết hạn được nhắc đúng một lần; quyền còn xa hạn hoặc đã đặt thì không nhắc")
    void expiringRightIsRemindedOnce() {
        Setup s = new Setup();
        MakeupRight soon = rightRepository.save(MakeupRight.builder()
                .studentId(s.student.getId()).homeClassId(s.home.getId()).partnerId(s.root.getId())
                .source(MakeupRightSource.EXCUSED_ABSENCE)
                .sourceScheduleId(scheduleAt(s.home, s.teacherId, s.root, LocalDateTime.now().plusDays(1)).getId())
                .expiresOn(LocalDate.now().plusDays(2)).build());
        MakeupRight far = rightRepository.save(MakeupRight.builder()
                .studentId(s.student.getId()).homeClassId(s.home.getId()).partnerId(s.root.getId())
                .source(MakeupRightSource.EXCUSED_ABSENCE)
                .sourceScheduleId(scheduleAt(s.home, s.teacherId, s.root, LocalDateTime.now().plusDays(2)).getId())
                .expiresOn(LocalDate.now().plusDays(25)).build());
        MakeupRight booked = rightRepository.save(MakeupRight.builder()
                .studentId(s.student.getId()).homeClassId(s.home.getId()).partnerId(s.root.getId())
                .source(MakeupRightSource.EXCUSED_ABSENCE)
                .sourceScheduleId(scheduleAt(s.home, s.teacherId, s.root, LocalDateTime.now().plusDays(3)).getId())
                .expiresOn(LocalDate.now().plusDays(2)).status(MakeupRightStatus.BOOKED).build());

        assertThat(expiryJob.remindUpTo(LocalDate.now())).isGreaterThanOrEqualTo(1);
        assertThat(rightRepository.findById(soon.getId()).orElseThrow().getExpiryRemindedAt()).isNotNull();
        assertThat(rightRepository.findById(far.getId()).orElseThrow().getExpiryRemindedAt()).isNull();
        assertThat(rightRepository.findById(booked.getId()).orElseThrow().getExpiryRemindedAt()).isNull();

        // Chạy lại không nhắc trùng.
        assertThat(rightRepository.findIdsNeedingExpiryReminder(LocalDate.now(), LocalDate.now().plusDays(3)))
                .doesNotContain(soon.getId());
    }

    @Test
    @DisplayName("L2: quyền hết hạn → EXPIRED (kể cả đã đặt mà không đến); rút lớp gốc → quyền còn sống bị huỷ")
    void expiryAndWithdrawal() throws Exception {
        Setup s = new Setup();
        ClassSchedule source = scheduleAt(s.home, s.teacherId, s.root, LocalDateTime.now().plusDays(3));
        MakeupRight stale = rightRepository.save(MakeupRight.builder()
                .studentId(s.student.getId()).homeClassId(s.home.getId()).partnerId(s.root.getId())
                .source(MakeupRightSource.EXCUSED_ABSENCE).sourceScheduleId(source.getId())
                .expiresOn(LocalDate.now().minusDays(1)).build());
        ClassSchedule source2 = scheduleAt(s.home, s.teacherId, s.root, LocalDateTime.now().plusDays(4));
        MakeupRight live = rightRepository.save(MakeupRight.builder()
                .studentId(s.student.getId()).homeClassId(s.home.getId()).partnerId(s.root.getId())
                .source(MakeupRightSource.EXCUSED_ABSENCE).sourceScheduleId(source2.getId())
                .expiresOn(LocalDate.now().plusDays(20)).build());

        assertThat(expiryJob.expireUpTo(LocalDate.now())).isGreaterThanOrEqualTo(1);
        assertThat(rightRepository.findById(stale.getId()).orElseThrow().getStatus()).isEqualTo(MakeupRightStatus.EXPIRED);
        assertThat(rightRepository.findById(live.getId()).orElseThrow().getStatus()).isEqualTo(MakeupRightStatus.AVAILABLE);

        String body = "{\"studentId\":" + s.student.getId() + ",\"classId\":" + s.home.getId()
                + ",\"outcome\":\"NO_REFUND\",\"reason\":\"Moving\"}";
        MvcResult exit = call(MockMvcRequestBuilders.post("/api/partner/enrollments/exit").content(body), ownerUserOf(s.root));
        assertThat(exit.getResponse().getStatus()).as(body(exit)).isEqualTo(200);
        assertThat(rightRepository.findById(live.getId()).orElseThrow().getStatus()).isEqualTo(MakeupRightStatus.CANCELLED);
        assertThat(studentClassRepository.findByStudentIdAndClassId(s.student.getId(), s.home.getId()).orElseThrow().getStatus())
                .isEqualTo(EnrollmentStatus.WITHDRAWN);
    }
}
