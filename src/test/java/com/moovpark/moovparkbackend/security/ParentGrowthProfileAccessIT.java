package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentGrowthProfile;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.GrowthProfileConsultationRepository;
import com.moovpark.moovparkbackend.repositories.LeadRepository;
import com.moovpark.moovparkbackend.repositories.StudentGrowthProfileRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ParentGrowthProfileAccessIT extends RoleAuditTestSupport {

    @Autowired StudentGrowthProfileRepository profileRepository;
    @Autowired GrowthProfileConsultationRepository consultationRepository;
    @Autowired AcademicProgramRepository programRepository;
    @Autowired CourseRepository courseRepository;
    @Autowired LeadRepository leadRepository;

    @Test
    void parentListsOnlyOwnApprovedProfilesThroughSanitizedProjection() throws Exception {
        Fixture fixture = fixture();

        mockMvc.perform(get("/api/app/growth-profiles/students/{studentId}", fixture.child().getId())
                        .header("Authorization", bearer(fixture.parent())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(fixture.approved().getId()))
                .andExpect(jsonPath("$[0].studentName").value(fixture.child().getFullName()))
                .andExpect(jsonPath("$[0].roadmap[0].suggestedCourse.id").value(fixture.course().getId()))
                .andExpect(jsonPath("$[0].skillSeries[0].skillKey").value("logic"))
                .andExpect(jsonPath("$[0].evidenceSnapshot").doesNotExist())
                .andExpect(jsonPath("$[0].model").doesNotExist())
                .andExpect(jsonPath("$[0].generatedByUserId").doesNotExist())
                .andExpect(jsonPath("$[0].approvedByUserId").doesNotExist());

        mockMvc.perform(get("/api/app/growth-profiles/students/{studentId}/profiles/{profileId}",
                                fixture.child().getId(), fixture.pending().getId())
                        .header("Authorization", bearer(fixture.parent())))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/app/growth-profiles/students/{studentId}", fixture.otherChild().getId())
                        .header("Authorization", bearer(fixture.parent())))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/app/growth-profiles/students/{studentId}/profiles/{profileId}",
                                fixture.child().getId(), fixture.otherApproved().getId())
                        .header("Authorization", bearer(fixture.parent())))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/app/growth-profiles/students/{studentId}", fixture.child().getId())
                        .header("Authorization", bearer(teacherOf(fixture.root()))))
                .andExpect(status().isForbidden());
    }

    @Test
    void pdfIsAvailableOnlyForOwnApprovedProfile() throws Exception {
        Fixture fixture = fixture();
        byte[] pdf = mockMvc.perform(get(
                                "/api/app/growth-profiles/students/{studentId}/profiles/{profileId}/profile.pdf",
                                fixture.child().getId(), fixture.approved().getId())
                        .header("Authorization", bearer(fixture.parent())))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(pdf).startsWith((byte) '%', (byte) 'P', (byte) 'D', (byte) 'F');

        mockMvc.perform(get("/api/app/growth-profiles/students/{studentId}/profiles/{profileId}/profile.pdf",
                                fixture.child().getId(), fixture.pending().getId())
                        .header("Authorization", bearer(fixture.parent())))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/app/growth-profiles/students/{studentId}/profiles/{profileId}/profile.pdf",
                                fixture.otherChild().getId(), fixture.otherApproved().getId())
                        .header("Authorization", bearer(fixture.parent())))
                .andExpect(status().isForbidden());
    }

    @Test
    void consultationAllowsOnlyApprovedAllowListedCourseAndIsIdempotent() throws Exception {
        Fixture fixture = fixture();
        long leadsBefore = leadRepository.count();

        String path = "/api/app/growth-profiles/students/{studentId}/profiles/{profileId}/courses/{courseId}/consultations";
        mockMvc.perform(post(path, fixture.child().getId(), fixture.approved().getId(), fixture.course().getId())
                        .header("Authorization", bearer(fixture.parent())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.alreadyRequested").value(false))
                .andExpect(jsonPath("$.courseId").value(fixture.course().getId()));
        mockMvc.perform(post(path, fixture.child().getId(), fixture.approved().getId(), fixture.course().getId())
                        .header("Authorization", bearer(fixture.parent())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alreadyRequested").value(true));

        assertThat(leadRepository.count()).isEqualTo(leadsBefore + 1);
        assertThat(consultationRepository.findByProfileIdAndParentId(
                fixture.approved().getId(), fixture.parentId())).hasSize(1);

        mockMvc.perform(post(path, fixture.child().getId(), fixture.approved().getId(), 999999)
                        .header("Authorization", bearer(fixture.parent())))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(path, fixture.child().getId(), fixture.pending().getId(), fixture.course().getId())
                        .header("Authorization", bearer(fixture.parent())))
                .andExpect(status().isNotFound());
        mockMvc.perform(post(path, fixture.otherChild().getId(), fixture.otherApproved().getId(), fixture.course().getId())
                        .header("Authorization", bearer(fixture.parent())))
                .andExpect(status().isForbidden());
        assertThat(leadRepository.count()).isEqualTo(leadsBefore + 1);
    }

    private Fixture fixture() {
        Partner root = rootCenter("parent-growth");
        User parent = parentOf(root);
        Integer parentId = parentRepository.findByUserId(parent.getId()).orElseThrow().getId();
        Student child = studentOf(root, parentId);
        User otherParent = parentOf(root);
        Integer otherParentId = parentRepository.findByUserId(otherParent.getId()).orElseThrow().getId();
        Student otherChild = studentOf(root, otherParentId);

        AcademicProgram program = programRepository.save(AcademicProgram.builder()
                .partnerId(root.getId()).name("Growth course program").build());
        Course course = courseRepository.save(Course.builder()
                .partnerId(root.getId()).programId(program.getId()).title("Next Robotics")
                .level("Level 2").minAge(7).maxAge(10).targetSkills(List.of("logic")).build());
        User reviewer = staffOf(root, com.moovpark.moovparkbackend.models.enums.StaffRole.ACADEMIC);

        StudentGrowthProfile approved = profile(child, root, reviewer, course, "APPROVED");
        StudentGrowthProfile pending = profile(child, root, reviewer, course, "PENDING");
        StudentGrowthProfile otherApproved = profile(otherChild, root, reviewer, course, "APPROVED");
        return new Fixture(root, parent, parentId, child, otherChild, course, approved, pending, otherApproved);
    }

    private StudentGrowthProfile profile(Student student, Partner root, User reviewer, Course course, String status) {
        boolean approved = "APPROVED".equals(status);
        return profileRepository.saveAndFlush(StudentGrowthProfile.builder()
                .rootTenantId(root.getId())
                .studentId(student.getId())
                .status(status)
                .lang("en")
                .overview("The child grows through practical, age-appropriate learning experiences.")
                .skillInsights(List.of(new StudentGrowthProfile.SkillInsight(
                        "Logic", "UP", "The child applies familiar strategies in new activities.")))
                .learningStyle(List.of("Learns well through hands-on examples."))
                .roadmap(List.of(
                        new StudentGrowthProfile.RoadmapStep("1-3m", "Build a steady routine.",
                                List.of("Practice in small steps."), List.of("Retell the activity."), course.getId()),
                        new StudentGrowthProfile.RoadmapStep("3-6m", "Apply skills in new settings.",
                                List.of("Try open tasks."), List.of("Play exploration games."), null),
                        new StudentGrowthProfile.RoadmapStep("6-12m", "Grow independence.",
                                List.of("Join group projects."), List.of("Maintain a small project."), null)))
                .parentTips(List.of("Ask about the process.", "Notice effort.", "Keep practice light."))
                .evidenceSnapshot(Map.of("skillSeries", List.of(Map.of(
                        "skillKey", "logic", "skillName", "Logic", "trend", "UP", "points", List.of(Map.of(
                                "date", LocalDate.now().minusDays(5).toString(), "score", 72.5, "reportCount", 2))))))
                .skillTrends(Map.of("logic", "UP"))
                .candidateCourseIds(List.of(course.getId()))
                .model("private-model")
                .generatedByUserId(reviewer.getId())
                .approvedByUserId(approved ? reviewer.getId() : null)
                .approvedAt(approved ? LocalDateTime.now() : null)
                .build());
    }

    private record Fixture(Partner root, User parent, Integer parentId, Student child, Student otherChild,
                           Course course, StudentGrowthProfile approved, StudentGrowthProfile pending,
                           StudentGrowthProfile otherApproved) {}
}
