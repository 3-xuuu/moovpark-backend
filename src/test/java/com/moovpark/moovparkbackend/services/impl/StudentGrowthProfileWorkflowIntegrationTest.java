package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.GrowthProfileRequests.UpdateGrowthProfileRequest;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.Attendance;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentClass;
import com.moovpark.moovparkbackend.models.StudentGrowthProfile.RoadmapStep;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.AttendanceStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.AttendanceRepository;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentGrowthProfileRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.AiServiceClient;
import com.moovpark.moovparkbackend.services.StudentGrowthProfileWorkflowService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class StudentGrowthProfileWorkflowIntegrationTest {

    @Autowired StudentGrowthProfileWorkflowService workflowService;
    @Autowired StudentGrowthProfileRepository profileRepository;
    @Autowired PartnerRepository partnerRepository;
    @Autowired StudentRepository studentRepository;
    @Autowired UserRepository userRepository;
    @Autowired AcademicProgramRepository programRepository;
    @Autowired CourseRepository courseRepository;
    @Autowired ClassRepository classRepository;
    @Autowired ClassScheduleRepository scheduleRepository;
    @Autowired StudentClassRepository studentClassRepository;
    @Autowired AttendanceRepository attendanceRepository;
    @Autowired ObjectMapper objectMapper;
    @MockBean AiServiceClient aiServiceClient;

    @Test
    void generate_persistsPendingSnapshotWithDeterministicCandidateThenEditAndReview() throws Exception {
        Fixture fixture = fixture(true);
        when(aiServiceClient.growthProfile(any())).thenReturn(objectMapper.readTree("""
                {
                  "overview":"{{child}} phát triển tốt qua các hoạt động thực hành cùng giáo viên.",
                  "skill_insights":[],
                  "learning_style":["Con học tốt qua ví dụ trực quan và thực hành."],
                  "roadmap":[
                    {"horizon":"1-3m","goal":"Củng cố thói quen học tập.","in_class":["Thực hành theo bước."],"at_home":["Kể lại hoạt động."],"suggested_course_id":%d},
                    {"horizon":"3-6m","goal":"Áp dụng vào tình huống mới.","in_class":["Thử nhiệm vụ mở."],"at_home":["Chơi trò khám phá."],"suggested_course_id":null},
                    {"horizon":"6-12m","goal":"Tăng sự chủ động.","in_class":["Làm dự án nhóm."],"at_home":["Duy trì dự án nhỏ."],"suggested_course_id":%d}
                  ],
                  "parent_tips":["Hỏi con về cách làm.","Ghi nhận nỗ lực.","Giữ hoạt động nhẹ nhàng."],
                  "model":"mock-growth","usage":{"promptTokens":1200,"completionTokens":500}
                }
                """.formatted(fixture.candidateCourse().getId(), fixture.candidateCourse().getId())));

        assertThat(scheduleRepository.findGrowthCoursesForStudentInRoot(
                fixture.student().getId(), fixture.root().getId()))
                .extracting(ClassSchedule::getCourseId)
                .contains(currentCourseId(fixture));
        assertThat(scheduleRepository.findOpenGrowthCourseOfferingsInRoot(fixture.root().getId()))
                .extracting(ClassSchedule::getCourseId)
                .contains(fixture.candidateCourse().getId());

        var created = workflowService.generate(fixture.student().getId(), "en", fixture.root().getId(),
                null, fixture.user().getId());

        assertThat(created.status()).isEqualTo("PENDING");
        assertThat(created.lang()).isEqualTo("en");
        assertThat(created.overview()).contains(fixture.student().getFullName()).doesNotContain("{{child}}");
        assertThat(created.roadmap()).extracting(RoadmapStep::getSuggestedCourseId)
                .containsExactly(fixture.candidateCourse().getId(), null, fixture.candidateCourse().getId());
        assertThat(created.evidenceSnapshot()).containsKeys("readiness", "candidateCourses", "sessionNoteSampleSize");
        assertThat(created.model()).isEqualTo("mock-growth");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> body = ArgumentCaptor.forClass(Map.class);
        verify(aiServiceClient).growthProfile(body.capture());
        assertThat(body.getValue()).containsEntry("root_id", fixture.root().getId());
        assertThat((List<Map<String, Object>>) body.getValue().get("candidate_courses"))
                .extracting(item -> item.get("id"))
                .containsExactly(fixture.candidateCourse().getId());
        assertThat(String.valueOf(body.getValue().get("session_notes_sample")))
                .doesNotContain("Lan").contains("[classmate]");
        // §2.4: chuyên cần theo quý do BE đếm; fixture có 8 buổi PRESENT, không MoovPass.
        List<Map<String, Object>> attendance = (List<Map<String, Object>>) body.getValue().get("attendance_by_term");
        assertThat(attendance).isNotEmpty();
        assertThat(attendance.stream().mapToInt(term -> (Integer) term.get("present")).sum()).isEqualTo(8);
        assertThat(attendance).allSatisfy(term -> assertThat((Integer) term.get("absent")).isZero());
        assertThat(body.getValue()).containsKey("homework_by_term");
        assertThat(body.getValue().get("moovpass")).isNull();

        var invalidRoadmap = new ArrayList<>(created.roadmap());
        invalidRoadmap.set(0, new RoadmapStep("1-3m", "Củng cố.", List.of(""), List.of("Ôn tập."), null));
        assertThatThrownBy(() -> workflowService.update(created.id(), new UpdateGrowthProfileRequest(
                        created.overview(), created.skillInsights(), created.learningStyle(),
                        invalidRoadmap, created.parentTips()), fixture.root().getId(), null,
                fixture.user().getId(), false))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("invalid text");

        User anotherTeacher = userRepository.saveAndFlush(User.builder()
                .username("other-growth-" + System.nanoTime() + "@test.local")
                .password("x")
                .roles(Set.of(UserRole.TEACHER))
                .build());
        assertThatThrownBy(() -> workflowService.update(created.id(), new UpdateGrowthProfileRequest(
                        created.overview(), created.skillInsights(), created.learningStyle(),
                        created.roadmap(), created.parentTips()), fixture.root().getId(), null,
                anotherTeacher.getId(), true))
                .isInstanceOf(com.moovpark.moovparkbackend.exceptions.ForbiddenException.class);

        var updated = workflowService.update(created.id(), new UpdateGrowthProfileRequest(
                        created.overview() + " Gia đình tiếp tục đồng hành.", created.skillInsights(),
                        created.learningStyle(), created.roadmap(), created.parentTips()),
                fixture.root().getId(), null, fixture.user().getId(), false);
        assertThat(updated.status()).isEqualTo("PENDING");

        var approved = workflowService.review(created.id(), "APPROVED", fixture.root().getId(),
                null, fixture.user().getId());
        assertThat(approved.status()).isEqualTo("APPROVED");
        assertThat(approved.approvedByUserId()).isEqualTo(fixture.user().getId());
        assertThat(approved.approvedAt()).isNotNull();
    }

    @Test
    void generate_notReadyNeverCallsAiAndNeverPersists() {
        Fixture fixture = fixture(false);
        assertThatThrownBy(() -> workflowService.generate(fixture.student().getId(), "vi",
                fixture.root().getId(), null, fixture.user().getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Not enough evidence");
        verify(aiServiceClient, never()).growthProfile(any());
        assertThat(profileRepository.findAll()).isEmpty();
    }

    @Test
    void generate_rejectsInventedCourseIdAndDoesNotPersist() throws Exception {
        Fixture fixture = fixture(true);
        when(aiServiceClient.growthProfile(any())).thenReturn(objectMapper.readTree("""
                {"overview":"{{child}} học tốt qua hoạt động thực hành.","skill_insights":[],
                 "learning_style":["Học qua thực hành."],
                 "roadmap":[
                   {"horizon":"1-3m","goal":"Củng cố.","in_class":["Thực hành."],"at_home":["Ôn tập."],"suggested_course_id":999999},
                   {"horizon":"3-6m","goal":"Mở rộng.","in_class":["Khám phá."],"at_home":["Trò chơi."],"suggested_course_id":null},
                   {"horizon":"6-12m","goal":"Chủ động.","in_class":["Dự án."],"at_home":["Duy trì."],"suggested_course_id":null}],
                 "parent_tips":["Hỏi cách làm.","Ghi nhận nỗ lực.","Giữ nhẹ nhàng."]}
                """));
        assertThatThrownBy(() -> workflowService.generate(fixture.student().getId(), "vi",
                fixture.root().getId(), null, fixture.user().getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("outside the deterministic candidate list");
        assertThat(profileRepository.findAll()).isEmpty();
    }

    @Test
    void generate_rejectsScoreLanguageDefenseInDepthAndDoesNotPersist() throws Exception {
        Fixture fixture = fixture(true);
        when(aiServiceClient.growthProfile(any())).thenReturn(objectMapper.readTree("""
                {"overview":"{{child}} đạt 85% và học tốt qua hoạt động thực hành.","skill_insights":[],
                 "learning_style":["Học qua thực hành."],
                 "roadmap":[
                   {"horizon":"1-3m","goal":"Củng cố.","in_class":["Thực hành."],"at_home":["Ôn tập."],"suggested_course_id":null},
                   {"horizon":"3-6m","goal":"Mở rộng.","in_class":["Khám phá."],"at_home":["Trò chơi."],"suggested_course_id":null},
                   {"horizon":"6-12m","goal":"Chủ động.","in_class":["Dự án."],"at_home":["Duy trì."],"suggested_course_id":null}],
                 "parent_tips":["Hỏi cách làm.","Ghi nhận nỗ lực.","Giữ nhẹ nhàng."]}
                """));
        assertThatThrownBy(() -> workflowService.generate(fixture.student().getId(), "vi",
                fixture.root().getId(), null, fixture.user().getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("scores or percentages");
        assertThat(profileRepository.findAll()).isEmpty();
    }

    private Fixture fixture(boolean ready) {
        User user = userRepository.saveAndFlush(User.builder()
                .username("growth-" + System.nanoTime() + "@test.local")
                .password("x")
                .roles(Set.of(UserRole.ACADEMIC))
                .build());
        Partner root = partnerRepository.saveAndFlush(Partner.builder()
                .userId(user.getId())
                .name("Growth Workflow Root " + System.nanoTime())
                .type(PartnerType.CENTER)
                .sourceLang("vi")
                .build());
        Student student = studentRepository.saveAndFlush(Student.builder()
                .rootTenantId(root.getId())
                .fullName("Bé Minh")
                .dateOfBirth(LocalDate.now().minusYears(8))
                .build());
        AcademicProgram program = programRepository.saveAndFlush(AcademicProgram.builder()
                .partnerId(root.getId()).name("STEM").build());
        Course current = courseRepository.saveAndFlush(Course.builder()
                .partnerId(root.getId()).programId(program.getId()).title("Starter")
                .minAge(7).maxAge(10).levelOrder(1).targetSkills(List.of("logic")).build());
        Course candidate = courseRepository.saveAndFlush(Course.builder()
                .partnerId(root.getId()).programId(program.getId()).title("Next Robotics")
                .minAge(7).maxAge(10).levelOrder(2).prerequisiteCourseIds(List.of(current.getId()))
                .targetSkills(List.of("logic")).build());
        current.setNextCourseIds(List.of(candidate.getId()));
        courseRepository.saveAndFlush(current);

        ClassEntity currentClass = classRepository.saveAndFlush(ClassEntity.builder()
                .partnerId(root.getId()).className("Current Class").capacity(20).build());
        currentClass.close();
        classRepository.saveAndFlush(currentClass);
        studentClassRepository.saveAndFlush(StudentClass.builder()
                .studentId(student.getId()).classId(currentClass.getId()).build());
        ClassEntity candidateClass = classRepository.saveAndFlush(ClassEntity.builder()
                .partnerId(root.getId()).className("Candidate Class").capacity(10).build());
        scheduleRepository.saveAndFlush(ClassSchedule.builder()
                .classId(candidateClass.getId()).partnerId(root.getId()).courseId(candidate.getId())
                .date(LocalDate.now().plusDays(10)).status(ScheduleStatus.SCHEDULED).build());

        int noteCount = ready ? 8 : 7;
        for (int i = 0; i < noteCount; i++) {
            LocalDate date = LocalDate.now().minusDays(20L - i);
            ClassSchedule schedule = scheduleRepository.saveAndFlush(ClassSchedule.builder()
                    .classId(currentClass.getId()).partnerId(root.getId()).courseId(current.getId())
                    .date(date).status(ScheduleStatus.COMPLETED).build());
            attendanceRepository.saveAndFlush(Attendance.builder()
                    .studentId(student.getId()).classScheduleId(schedule.getId()).partnerId(root.getId())
                    .sessionDate(date).status(AttendanceStatus.PRESENT)
                    .note("Lan helped Bé Minh with the activity " + i).build());
        }
        Student classmate = studentRepository.saveAndFlush(Student.builder()
                .rootTenantId(root.getId()).fullName("Lan").build());
        studentClassRepository.saveAndFlush(StudentClass.builder()
                .studentId(classmate.getId()).classId(currentClass.getId()).build());
        return new Fixture(root, student, user, current.getId(), candidate);
    }

    private record Fixture(Partner root, Student student, User user, Integer currentCourseId,
                           Course candidateCourse) {}

    private Integer currentCourseId(Fixture fixture) {
        return fixture.currentCourseId();
    }
}
