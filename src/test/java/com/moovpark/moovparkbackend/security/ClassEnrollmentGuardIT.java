package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Lead;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.LeadRepository;
import com.moovpark.moovparkbackend.services.RegistrationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** TC-B-02 / B-03 / B-08 / B-10: session times, class deletion, clashing enrolment, queue position, placement score. */
class ClassEnrollmentGuardIT extends RoleAuditTestSupport {
    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired CourseRepository courseRepository;
    @Autowired AcademicProgramRepository programRepository;
    @Autowired LeadRepository leadRepository;
    @Autowired RegistrationService registrationService;

    private Course courseOf(Partner root) {
        AcademicProgram program = programRepository.save(AcademicProgram.builder()
                .partnerId(root.getId()).name("Program " + uid()).build());
        return courseRepository.save(Course.builder().partnerId(root.getId()).programId(program.getId())
                .title("Course " + uid()).level("L1").build());
    }

    private MvcResult send(MockHttpServletRequestBuilder request, User caller, String json) throws Exception {
        request.header("Authorization", bearer(caller));
        if (json != null) request.contentType(MediaType.APPLICATION_JSON).content(json);
        return mockMvc.perform(request).andReturn();
    }

    private static int status(MvcResult r) {
        return r.getResponse().getStatus();
    }

    private ClassSchedule session(ClassEntity clazz, Integer teacherId, LocalDate date, int from, int to) {
        ClassSchedule cs = scheduleOf(clazz, teacherId, clazz.getPartnerId());
        cs.setDate(date);
        cs.setStartTime(LocalTime.of(from, 0));
        cs.setEndTime(LocalTime.of(to, 0));
        cs.setStatus(com.moovpark.moovparkbackend.models.enums.ScheduleStatus.SCHEDULED);
        return classScheduleRepository.save(cs);
    }

    @Test
    void sessionsMustEndAfterTheyStart() throws Exception {
        Partner root = rootCenter("B02times");
        Partner branch = branchOf(root, "b");
        User owner = ownerUserOf(root);
        Course course = courseOf(root);
        Integer teacherId = teacherIdOf(teacherOf(root));

        MvcResult created = send(post("/api/partner/classes").param("zoneId", String.valueOf(branch.getId())), owner, """
                {"className":"Inverted %s","capacity":12,"courseId":%d,"teacherId":%d,"startDate":"2027-01-12",
                 "endDate":"2027-01-22","generateSessions":true,
                 "weeklySlots":[{"dayOfWeek":"TUESDAY","startTime":"10:00","endTime":"09:00"}]}"""
                .formatted(uid(), course.getId(), teacherId));
        assertThat(status(created)).as(body(created)).isEqualTo(400);
        assertThat(classRepository.findAll().stream().filter(c -> branch.getId().equals(c.getPartnerId())).count()).isZero();

        ClassEntity clazz = classOf(root);
        clazz.setTeacherId(teacherId);
        classRepository.save(clazz);
        String single = """
                {"classId":%d,"courseId":%d,"partnerId":%d,"date":"2027-02-02","startTime":"%s","endTime":"%s"}""";
        MvcResult inverted = send(post("/api/schedules"), owner,
                single.formatted(clazz.getId(), course.getId(), root.getId(), "15:00", "14:00"));
        assertThat(status(inverted)).as(body(inverted)).isEqualTo(400);

        // teacherId is optional: the class teacher is used.
        MvcResult noTeacher = send(post("/api/schedules"), owner,
                single.formatted(clazz.getId(), course.getId(), root.getId(), "14:00", "15:00"));
        assertThat(status(noTeacher)).as(body(noTeacher)).isEqualTo(200);
        int scheduleId = JSON.readTree(body(noTeacher)).get("data").get("id").asInt();

        MvcResult moved = send(patch("/api/schedules/" + scheduleId), owner, "{\"endTime\":\"13:00\"}");
        assertThat(status(moved)).as(body(moved)).isEqualTo(400);
    }

    @Test
    void aClassWithSessionsCannotBeDeletedAndSaysWhy() throws Exception {
        Partner root = rootCenter("B02delete");
        Partner branch = branchOf(root, "b");
        User owner = ownerUserOf(branch);
        ClassEntity used = classOf(branch);
        session(used, teacherIdOf(teacherOf(root)), LocalDate.of(2027, 3, 1), 9, 10);

        MvcResult refused = send(delete("/api/partner/classes/" + used.getId()), owner, null);
        assertThat(status(refused)).as(body(refused)).isEqualTo(409);
        assertThat(body(refused)).contains("CLASS_IN_USE");

        ClassEntity empty = classOf(branch);
        MvcResult deleted = send(delete("/api/partner/classes/" + empty.getId()), owner, null);
        assertThat(status(deleted)).as(body(deleted)).isBetween(200, 204);
    }

    @Test
    void approvingAnOverlappingClassForTheSameStudentIsRefused() throws Exception {
        Partner root = rootCenter("B03student");
        User owner = ownerUserOf(root);
        Student student = studentOf(root, null);
        Integer t1 = teacherIdOf(teacherOf(root));
        Integer t2 = teacherIdOf(teacherOf(root));
        LocalDate day = LocalDate.now().plusDays(7);
        ClassEntity first = classOf(root);
        ClassEntity second = classOf(root);
        ClassEntity later = classOf(root);
        session(first, t1, day, 8, 9);
        session(second, t2, day, 8, 9);
        session(later, t2, day, 9, 10);

        for (ClassEntity clazz : new ClassEntity[]{first, second, later}) {
            MvcResult saved = send(post("/api/partner/registrations"), owner,
                    "{\"studentId\":%d,\"classId\":%d}".formatted(student.getId(), clazz.getId()));
            assertThat(status(saved)).as(body(saved)).isBetween(200, 201);
        }
        MvcResult ok = send(patch("/api/partner/registrations/" + idOf(student, first) + "/approve"), owner, null);
        assertThat(status(ok)).as(body(ok)).isEqualTo(200);

        MvcResult clash = send(patch("/api/partner/registrations/" + idOf(student, second) + "/approve"), owner, null);
        assertThat(status(clash)).as(body(clash)).isEqualTo(400);
        assertThat(body(clash)).contains("STUDENT_SCHEDULE_CONFLICT").contains(first.getClassName());

        MvcResult adjacent = send(patch("/api/partner/registrations/" + idOf(student, later) + "/approve"), owner, null);
        assertThat(status(adjacent)).as(body(adjacent)).isEqualTo(200);
    }

    private Integer idOf(Student student, ClassEntity clazz) {
        return registrationRequestRepository.findAll().stream()
                .filter(r -> student.getId().equals(r.getStudentId()) && clazz.getId().equals(r.getClassId()))
                .findFirst().orElseThrow().getId();
    }

    @Test
    void waitlistedRegistrationsReportTheirPlaceInTheQueue() throws Exception {
        Partner root = rootCenter("B08queue");
        User owner = ownerUserOf(root);
        ClassEntity clazz = classOf(root);
        clazz.setCapacity(1);
        classRepository.save(clazz);
        enrollStudent(studentOf(root, null), clazz);

        RegistrationRequest first = queue(root, clazz);
        RegistrationRequest second = queue(root, clazz);
        assertThat(second.getStatus()).isEqualTo(RegistrationStatus.WAITLISTED);

        MvcResult one = send(get("/api/partner/registrations/" + first.getId()), owner, null);
        assertThat(JSON.readTree(body(one)).path("waitlistPosition").asInt()).as(body(one)).isEqualTo(1);
        MvcResult two = send(get("/api/partner/registrations/" + second.getId() + "/detail"), owner, null);
        assertThat(JSON.readTree(body(two)).path("waitlistPosition").asInt()).as(body(two)).isEqualTo(2);
        MvcResult page = send(get("/api/partner/registrations/page"), owner, null);
        for (JsonNode row : JSON.readTree(body(page)).get("content")) {
            int expected = row.get("id").asInt() == first.getId() ? 1 : 2;
            assertThat(row.path("waitlistPosition").asInt()).as(body(page)).isEqualTo(expected);
        }
    }

    private RegistrationRequest queue(Partner root, ClassEntity clazz) {
        User parentUser = parentOf(root);
        Parent parent = parentRepository.findByUserId(parentUser.getId()).orElseThrow();
        Student student = studentOf(root, parent.getId());
        return registrationService.registerClass(student.getId(), clazz.getId(), parent.getId());
    }

    @Test
    void placementScoreCannotBeNegative() throws Exception {
        Partner root = rootCenter("B10score");
        User sales = staffOf(root, StaffRole.SALES);
        Integer staffId = staffRepository.findByUserId(sales.getId()).orElseThrow().getId();
        Lead lead = leadRepository.save(Lead.builder()
                .partnerId(root.getId()).sourcePartnerId(root.getId()).assignedPartnerId(root.getId())
                .assignedStaffId(staffId).parentName("P " + uid()).parentPhone("0901234567").childName("C " + uid()).build());
        MvcResult scheduled = send(post("/api/admissions/leads/" + lead.getId() + "/placement-tests"), sales,
                "{\"scheduledAt\":\"" + LocalDateTime.now().plusDays(2).withNano(0) + "\",\"courseId\":" + courseOf(root).getId() + "}");
        assertThat(status(scheduled)).as(body(scheduled)).isEqualTo(200);
        int testId = JSON.readTree(body(scheduled)).get("id").asInt();

        MvcResult negative = send(put("/api/admissions/placement-tests/" + testId + "/result"), sales, "{\"score\":-5}");
        assertThat(status(negative)).as(body(negative)).isEqualTo(400);
    }
}
