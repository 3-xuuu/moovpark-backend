package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentClass;
import com.moovpark.moovparkbackend.models.StudentGrowthProfile;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.StudentGrowthProfileRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GrowthProfileAccessIT extends RoleAuditTestSupport {

    @Autowired StudentGrowthProfileRepository growthProfileRepository;

    @Test
    void academicReadsOwnStudentButNeverAnotherTenantsStudent() throws Exception {
        Partner rootA = rootCenter("growth-access-a");
        Partner rootB = rootCenter("growth-access-b");
        User academicA = staffOf(rootA, StaffRole.ACADEMIC);
        Student ownStudent = studentOf(rootA, null);
        Student otherStudent = studentOf(rootB, null);

        mockMvc.perform(get("/api/growth-profiles/students/{id}/context", ownStudent.getId())
                        .header("Authorization", bearer(academicA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentId").value(ownStudent.getId()))
                .andExpect(jsonPath("$.readiness.ready").value(false));

        mockMvc.perform(get("/api/growth-profiles/students/{id}/context", otherStudent.getId())
                        .header("Authorization", bearer(academicA)))
                .andExpect(status().isForbidden());
    }

    @Test
    void teacherNeedsAnActiveClassWithStudentAndParentCannotUseInternalContext() throws Exception {
        Partner root = rootCenter("growth-access-teacher");
        User teacher = teacherOf(root);
        User parent = parentOf(root);
        Integer parentId = parentRepository.findByUserId(parent.getId()).orElseThrow().getId();
        Student student = studentOf(root, parentId);

        mockMvc.perform(get("/api/growth-profiles/students/{id}/context", student.getId())
                        .header("Authorization", bearer(teacher)))
                .andExpect(status().isForbidden());

        ClassEntity clazz = classOf(root);
        clazz.setTeacherId(teacherIdOf(teacher));
        classRepository.saveAndFlush(clazz);
        studentClassRepository.saveAndFlush(StudentClass.builder()
                .studentId(student.getId())
                .classId(clazz.getId())
                .registrationDate(LocalDateTime.now())
                .build());

        mockMvc.perform(get("/api/growth-profiles/students/{id}/context", student.getId())
                        .header("Authorization", bearer(teacher)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/growth-profiles/students/{id}/context", student.getId())
                        .header("Authorization", bearer(parent)))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminAndAcademicCanApproveWhileTenantScopeFailsClosed() throws Exception {
        Partner rootA = rootCenter("growth-review-a");
        Partner rootB = rootCenter("growth-review-b");
        User academicA = staffOf(rootA, StaffRole.ACADEMIC);
        User academicB = staffOf(rootB, StaffRole.ACADEMIC);
        User teacherA = teacherOf(rootA);
        User parentA = parentOf(rootA);
        Student student = studentOf(rootA, parentRepository.findByUserId(parentA.getId()).orElseThrow().getId());
        ClassEntity clazz = classOf(rootA);
        clazz.setTeacherId(teacherIdOf(teacherA));
        classRepository.saveAndFlush(clazz);
        enrollStudent(student, clazz);

        StudentGrowthProfile profile = growthProfileRepository.saveAndFlush(StudentGrowthProfile.builder()
                .rootTenantId(rootA.getId())
                .studentId(student.getId())
                .status("PENDING")
                .lang("vi")
                .overview("Quan sát phát triển dài hạn của học viên.")
                .skillInsights(List.of())
                .learningStyle(List.of("Học tốt qua thực hành."))
                .roadmap(List.of(
                        new StudentGrowthProfile.RoadmapStep("1-3m", "Củng cố.", List.of("Thực hành."), List.of("Ôn tập."), null),
                        new StudentGrowthProfile.RoadmapStep("3-6m", "Mở rộng.", List.of("Khám phá."), List.of("Trò chơi."), null),
                        new StudentGrowthProfile.RoadmapStep("6-12m", "Chủ động.", List.of("Dự án."), List.of("Duy trì."), null)))
                .parentTips(List.of("Hỏi cách làm.", "Ghi nhận nỗ lực.", "Giữ nhẹ nhàng."))
                .evidenceSnapshot(Map.of())
                .skillTrends(Map.of())
                .candidateCourseIds(List.of())
                .generatedByUserId(academicA.getId())
                .build());

        String approval = "{\"status\":\"APPROVED\"}";
        mockMvc.perform(patch("/api/growth-profiles/{id}/approval", profile.getId())
                        .header("Authorization", bearer(teacherA))
                        .contentType(MediaType.APPLICATION_JSON).content(approval))
                .andExpect(status().isForbidden());
        User adminA = ownerUserOf(rootA);
        mockMvc.perform(patch("/api/growth-profiles/{id}/approval", profile.getId())
                        .header("Authorization", bearer(adminA))
                        .contentType(MediaType.APPLICATION_JSON).content(approval))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.approvedByUserId").value(adminA.getId()));
        mockMvc.perform(get("/api/growth-profiles/{id}", profile.getId())
                        .header("Authorization", bearer(parentA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/growth-profiles/{id}", profile.getId())
                        .header("Authorization", bearer(academicB)))
                .andExpect(status().isForbidden());

        String pending = "{\"status\":\"PENDING\"}";
        mockMvc.perform(patch("/api/growth-profiles/{id}/approval", profile.getId())
                        .header("Authorization", bearer(academicA))
                        .contentType(MediaType.APPLICATION_JSON).content(pending))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));

        mockMvc.perform(patch("/api/growth-profiles/{id}/approval", profile.getId())
                        .header("Authorization", bearer(academicA))
                        .contentType(MediaType.APPLICATION_JSON).content(approval))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.approvedByUserId").value(academicA.getId()));
    }
}
