package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.services.CourseRenewalService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** AI_INSIGHTS_PROPOSAL §3: lớp còn ≤ 2 buổi → gợi ý khóa tiếp theo bằng luật, không AI. */
class CourseRenewalIT extends RoleAuditTestSupport {

    @Autowired CourseRenewalService courseRenewalService;
    @Autowired CourseRepository courseRepository;
    @Autowired AcademicProgramRepository programRepository;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    @Test
    void suggestsAgeMatchedNextCourseOnlyForClassesAboutToEnd() {
        LocalDate today = LocalDate.now();
        Partner root = rootCenter("renewal");
        AcademicProgram program = programRepository.save(AcademicProgram.builder()
                .partnerId(root.getId()).name("Robotics").build());
        Course advanced = courseRepository.save(Course.builder().partnerId(root.getId()).programId(program.getId())
                .title("Robotics 2").level("L2").levelOrder(2).minAge(6).maxAge(10).build());
        Course teen = courseRepository.save(Course.builder().partnerId(root.getId()).programId(program.getId())
                .title("Teen Robotics").level("L3").levelOrder(3).minAge(12).maxAge(15).build());
        Course other = courseRepository.save(Course.builder().partnerId(root.getId()).programId(program.getId())
                .title("Drawing").level("L1").levelOrder(1).minAge(6).maxAge(10).build());
        Course current = courseRepository.save(Course.builder().partnerId(root.getId()).programId(program.getId())
                .title("Robotics 1").level("L1").levelOrder(1).minAge(6).maxAge(10)
                .nextCourseIds(List.of(advanced.getId())).build());

        Integer teacherId = teacherIdOf(teacherOf(root));
        ClassEntity ending = classOf(root);
        session(ending, current, teacherId, root, today.minusDays(14));
        session(ending, current, teacherId, root, today.minusDays(7));
        session(ending, current, teacherId, root, today.plusDays(7));
        ClassEntity running = classOf(root);
        for (int week = -1; week <= 3; week++) session(running, current, teacherId, root, today.plusWeeks(week));
        for (Course offered : List.of(advanced, teen, other)) {
            session(classOf(root), offered, teacherId, root, today.plusDays(10));
        }

        Student child = studentOf(root, null);
        child.setDateOfBirth(today.minusYears(8));
        studentRepository.save(child);
        enrollStudent(child, ending);
        Student noBirthDate = studentOf(root, null);
        enrollStudent(noBirthDate, ending);

        var classes = courseRenewalService.endingClasses(root.getId(), null, today);

        assertThat(classes).extracting(CourseRenewalService.EndingClass::classId)
                .contains(ending.getId()).doesNotContain(running.getId());
        var endingClass = classes.stream().filter(c -> c.classId().equals(ending.getId())).findFirst().orElseThrow();
        assertThat(endingClass.remainingSessions()).isEqualTo(1);
        assertThat(endingClass.courseTitle()).isEqualTo("Robotics 1");
        var renewal = endingClass.students().stream().filter(s -> s.studentId().equals(child.getId())).findFirst().orElseThrow();
        assertThat(renewal.age()).isEqualTo(8);
        // Khóa "tiếp theo" lên đầu; khóa sai tuổi bị loại; khóa đang học không gợi ý lại.
        assertThat(renewal.suggestions()).extracting(CourseRenewalService.CourseSuggestion::courseId)
                .containsExactly(advanced.getId(), other.getId());
        assertThat(renewal.suggestions().get(0).nextCourse()).isTrue();
        var missing = endingClass.students().stream().filter(s -> s.studentId().equals(noBirthDate.getId())).findFirst().orElseThrow();
        assertThat(missing.missingBirthDate()).isTrue();
        assertThat(missing.suggestions()).isEmpty();
    }

    @Test
    void recentlyClosedClassShowsParentSurveyIntent() {
        LocalDate today = LocalDate.now();
        Partner root = rootCenter("renewal-survey");
        AcademicProgram program = programRepository.save(AcademicProgram.builder()
                .partnerId(root.getId()).name("Art").build());
        Course current = courseRepository.save(Course.builder().partnerId(root.getId()).programId(program.getId())
                .title("Art 1").minAge(6).maxAge(10).build());
        Integer teacherId = teacherIdOf(teacherOf(root));
        ClassEntity closed = classOf(root);
        session(closed, current, teacherId, root, today.minusDays(10));
        closed.setClosedAt(today.minusDays(3).atStartOfDay());
        classRepository.save(closed);
        ClassEntity closedLongAgo = classOf(root);
        session(closedLongAgo, current, teacherId, root, today.minusDays(60));
        closedLongAgo.setClosedAt(today.minusDays(40).atStartOfDay());
        classRepository.save(closedLongAgo);
        User parentUser = parentOf(root);
        Integer parentId = parentRepository.findByUserId(parentUser.getId()).orElseThrow().getId();
        Student child = studentOf(root, parentId);
        enrollStudent(child, closed);
        enrollStudent(child, closedLongAgo);
        jdbcTemplate.update("""
                INSERT INTO course_end_surveys(root_tenant_id, class_id, student_id, parent_id, status, overall_rating,
                    teacher_rating, continue_intent, answered_at, expires_at)
                VALUES (?, ?, ?, ?, 'ANSWERED', 5, 5, 'YES', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP + INTERVAL '10 days')
                """, root.getId(), closed.getId(), child.getId(), parentId);

        var classes = courseRenewalService.endingClasses(root.getId(), null, today);

        assertThat(classes).extracting(CourseRenewalService.EndingClass::classId)
                .contains(closed.getId()).doesNotContain(closedLongAgo.getId());
        var endingClass = classes.stream().filter(c -> c.classId().equals(closed.getId())).findFirst().orElseThrow();
        assertThat(endingClass.closed()).isTrue();
        assertThat(endingClass.students()).singleElement().satisfies(student -> {
            assertThat(student.continueIntent()).isEqualTo("YES");
            assertThat(student.surveyStatus()).isEqualTo("ANSWERED");
        });
    }

    @Test
    void parentsAndTeachersCannotReadRenewalSuggestions() throws Exception {
        Partner root = rootCenter("renewal-guard");
        User parent = parentOf(root);
        User teacher = teacherOf(root);
        mockMvc.perform(get("/api/course-renewals/ending-classes").header("Authorization", bearer(parent)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/course-renewals/ending-classes").header("Authorization", bearer(teacher)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/course-renewals/ending-classes").header("Authorization", bearer(ownerUserOf(root))))
                .andExpect(status().isOk());
    }

    private void session(ClassEntity clazz, Course course, Integer teacherId, Partner root, LocalDate date) {
        ClassSchedule schedule = scheduleOf(clazz, teacherId, root.getId());
        schedule.setCourseId(course.getId());
        schedule.setDate(date);
        classScheduleRepository.save(schedule);
    }
}
