package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentClass;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GrowthProfileAccessIT extends RoleAuditTestSupport {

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
}
