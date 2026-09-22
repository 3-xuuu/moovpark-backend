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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * P1-11 (ROLE-AUDIT PHẦN 4) — hai chiều của cùng một bất biến "giáo viên inactive
 * không được đứng lớp buổi học nào":
 * <ul>
 *   <li>a) Xếp lịch mới cho lớp có chủ nhiệm ĐANG inactive phải bị từ chối.</li>
 *   <li>b) Khoá (deactivate) giáo viên ĐANG có lịch trong tương lai phải bị từ chối
 *       — tránh việc khoá xong để lại buổi học "mồ côi" GV.</li>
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
    @DisplayName("P1-11b: không khoá được GV đang có lịch trong tương lai")
    void cannotDeactivateTeacherWithFutureSchedule() throws Exception {
        Partner center = rootCenter("B");
        User owner = ownerUserOf(center);
        User teacherUser = teacherOf(center);
        Integer teacherId = teacherIdOf(teacherUser);
        ClassEntity clazz = classOf(center);

        scheduleAt(clazz, teacherId, center.getId(), LocalDate.now().plusDays(3));

        MvcResult r = mockMvc.perform(patch("/api/partner/teachers/" + teacherId + "/status")
                        .param("active", "false")
                        .header("Authorization", bearer(owner)))
                .andReturn();

        System.out.println("[P1-11b] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(409, r.getResponse().getStatus(),
                "Không được khoá GV đang có lịch trong tương lai (P1-11) — phải huỷ/chuyển lịch trước.");
        assertNotEquals(false, teacherRepository.findById(teacherId).orElseThrow().isActive(),
                "GV không được đổi thành inactive khi bị chặn.");
    }

    @Test
    @DisplayName("P1-11c: vẫn khoá được GV KHÔNG có lịch trong tương lai (không siết nhầm)")
    void canStillDeactivateTeacherWithoutFutureSchedule() throws Exception {
        Partner center = rootCenter("C");
        User owner = ownerUserOf(center);
        User teacherUser = teacherOf(center);
        Integer teacherId = teacherIdOf(teacherUser);

        MvcResult r = mockMvc.perform(patch("/api/partner/teachers/" + teacherId + "/status")
                        .param("active", "false")
                        .header("Authorization", bearer(owner)))
                .andReturn();

        System.out.println("[P1-11c] status=" + r.getResponse().getStatus());
        assertNotEquals(409, r.getResponse().getStatus(),
                "GV không có lịch tương lai vẫn phải khoá được bình thường.");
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
