package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * P1-11 (ROLE-AUDIT PHẦN 4) — sửa lại 22/09/2026 sau khi anh chỉ ra mâu thuẫn với
 * P1-4: thao tác CẮT QUYỀN TRUY CẬP (khoá tài khoản) không được phép phụ thuộc/bị
 * chặn bởi dữ liệu vận hành (lịch dạy) — nếu không, một GV cần khoá GẤP (ví dụ nghi
 * lộ tài khoản) lại bị kẹt vì còn lịch chưa xếp lại người khác, đúng lúc cấp thiết
 * nhất lại không khoá được.
 * <ul>
 *   <li>a) Xếp lịch mới cho lớp có chủ nhiệm ĐANG inactive vẫn bị từ chối — giữ
 *       nguyên như bản trước, không đổi.</li>
 *   <li>b) Khoá (deactivate) giáo viên ĐANG có lịch trong tương lai LUÔN thành công
 *       (200) — không còn 409. Trả kèm danh sách lịch tương lai (id, lớp, ngày) để
 *       quản lý biết cần xếp người thay, thay vì chặn hành động khoá.</li>
 * </ul>
 */
class P111TeacherInactiveScheduleIT extends RoleAuditTestSupport {

    @Autowired TeacherRepository teacherRepository;
    @Autowired AcademicProgramRepository academicProgramRepository;
    @Autowired CourseRepository courseRepository;

    @Test
    @DisplayName("P1-11a: không xếp được lịch mới cho lớp có GV chủ nhiệm inactive")
    void cannotCreateScheduleForClassWithInactiveHomeroomTeacher() throws Exception {
        Partner center = rootCenter("A");
        User owner = ownerUserOf(center);
        User teacherUser = teacherOf(center);
        Integer teacherId = teacherIdOf(teacherUser);

        Teacher teacher = teacherRepository.findById(teacherId).orElseThrow();
        teacher.setActive(false);
        teacherRepository.saveAndFlush(teacher);

        ClassEntity clazz = classOf(center);
        clazz.setTeacherId(teacherId);
        classRepository.save(clazz);

        Course course = courseOf(center);

        // teacherId truyền tường minh (không để null nhờ ScheduleController tự resolve
        // theo chủ nhiệm) — ScheduleController.assertTeacherInScope gọi thẳng
        // teacherRepository.findById(request.teacherId()) không kiểm null trước, một lỗi
        // tiền tồn tại KHÁC (500 thay vì tự resolve) không thuộc phạm vi P1-11, tránh nó
        // che lấp tín hiệu cần kiểm ở đây.
        String body = ("{\"teacherId\":%d,\"classId\":%d,\"courseId\":%d,\"partnerId\":%d,"
                + "\"date\":\"%s\",\"startTime\":\"09:00\",\"endTime\":\"10:00\"}")
                .formatted(teacherId, clazz.getId(), course.getId(), center.getId(),
                        LocalDate.now().plusDays(7));

        MvcResult r = mockMvc.perform(post("/api/schedules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(owner)))
                .andReturn();

        System.out.println("[P1-11a] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(409, r.getResponse().getStatus(),
                "GV inactive không được xếp lịch mới (P1-11) — phải 409, không tạo được buổi học.");
    }

    @Test
    @DisplayName("P1-11b: khoá GV đang có lịch tương lai vẫn PHẢI thành công (200) + trả kèm danh sách lịch; token GV cũ 401 ngay")
    void deactivatingTeacherWithFutureScheduleSucceedsAndListsSchedules() throws Exception {
        Partner center = rootCenter("B");
        User owner = ownerUserOf(center);
        User teacherUser = teacherOf(center);
        Integer teacherId = teacherIdOf(teacherUser);
        String teacherOldToken = bearer(teacherUser);
        ClassEntity clazz = classOf(center);

        ClassSchedule schedule = scheduleAt(clazz, teacherId, center.getId(), LocalDate.now().plusDays(3));

        MvcResult r = mockMvc.perform(patch("/api/partner/teachers/" + teacherId + "/status")
                        .param("active", "false")
                        .header("Authorization", bearer(owner)))
                .andReturn();

        System.out.println("[P1-11b] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(200, r.getResponse().getStatus(),
                "Khoá GV KHÔNG được phụ thuộc dữ liệu vận hành (mâu thuẫn P1-4: cắt quyền truy cập "
                        + "phải luôn thực hiện được ngay, kể cả khi còn lịch chưa xếp lại người).");
        String responseBody = body(r);
        assertTrue(responseBody.contains(String.valueOf(schedule.getId())),
                "Response phải kèm id lịch tương lai để quản lý biết cần xếp người thay: " + responseBody);
        assertTrue(responseBody.contains(clazz.getClassName()),
                "Response phải kèm tên lớp: " + responseBody);
        assertFalse(teacherRepository.findById(teacherId).orElseThrow().isActive(),
                "GV phải thực sự chuyển sang inactive.");

        // P1-4: cắt quyền phải có hiệu lực NGAY — token cũ của GV vừa khoá phải 401.
        MvcResult afterToken = mockMvc.perform(get("/api/partners/me/capabilities")
                        .header("Authorization", teacherOldToken))
                .andReturn();
        assertEquals(401, afterToken.getResponse().getStatus(),
                "Token cũ của GV vừa khoá phải bị từ chối ngay (401), khớp P1-4.");
    }

    @Test
    @DisplayName("P1-11c: khoá GV KHÔNG có lịch tương lai vẫn 200, danh sách lịch rỗng")
    void deactivatingTeacherWithoutFutureScheduleReturnsEmptyList() throws Exception {
        Partner center = rootCenter("C");
        User owner = ownerUserOf(center);
        User teacherUser = teacherOf(center);
        Integer teacherId = teacherIdOf(teacherUser);

        MvcResult r = mockMvc.perform(patch("/api/partner/teachers/" + teacherId + "/status")
                        .param("active", "false")
                        .header("Authorization", bearer(owner)))
                .andReturn();

        System.out.println("[P1-11c] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(200, r.getResponse().getStatus(),
                "GV không có lịch tương lai vẫn phải khoá được bình thường.");
        assertTrue(body(r).contains("\"futureSchedules\":[]"),
                "Danh sách lịch tương lai phải rỗng khi GV không có lịch nào: " + body(r));
    }

    private Course courseOf(Partner partner) {
        AcademicProgram program = AcademicProgram.builder()
                .partnerId(partner.getId())
                .name("Program " + uid())
                .build();
        program = academicProgramRepository.saveAndFlush(program);
        Course course = Course.builder()
                .partnerId(partner.getId())
                .programId(program.getId())
                .title("Course " + uid())
                .build();
        return courseRepository.saveAndFlush(course);
    }

    private ClassSchedule scheduleAt(ClassEntity clazz, Integer teacherId, Integer partnerId, LocalDate date) {
        ClassSchedule cs = new ClassSchedule();
        cs.setClassId(clazz.getId());
        cs.setTeacherId(teacherId);
        cs.setPartnerId(partnerId);
        cs.setDate(date);
        cs.setStartTime(java.time.LocalTime.of(9, 0));
        cs.setEndTime(java.time.LocalTime.of(10, 0));
        cs.setStatus(com.moovpark.moovparkbackend.models.enums.ScheduleStatus.SCHEDULED);
        return classScheduleRepository.save(cs);
    }
}
