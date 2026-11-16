package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentClass;
import com.moovpark.moovparkbackend.models.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Retest production 16/11, H-02/H-10: danh sách học sinh của giáo viên còn học sinh đã rút, nên điểm danh cả lớp
 * bị 403 vì có dòng của người không còn trong lớp. Danh sách chỉ gồm học sinh đang học.
 */
class TeacherRosterWithdrawnIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Test
    @DisplayName("H-02/H-10: roster giáo viên bỏ học sinh đã rút, giữ học sinh đang học")
    void rosterExcludesWithdrawnStudents() throws Exception {
        Partner root = rootCenter("RW" + uid());
        User teacherUser = teacherOf(root);
        Integer teacherId = teacherIdOf(teacherUser);
        ClassEntity base = classOf(root);
        base.setTeacherId(teacherId);
        final ClassEntity clazz = classRepository.save(base);

        Student active = studentOf(root, null);
        Student gone = studentOf(root, null);
        enrollStudent(active, clazz);
        enrollStudent(gone, clazz);
        StudentClass row = studentClassRepository.findAll().stream()
                .filter(sc -> sc.getStudentId() == gone.getId() && sc.getClassId() == clazz.getId())
                .findFirst().orElseThrow();
        row.withdraw("QA: rút lớp");
        studentClassRepository.saveAndFlush(row);

        MvcResult res = mockMvc.perform(MockMvcRequestBuilders.get("/api/app/schedules/students")
                        .param("classIds", String.valueOf(clazz.getId()))
                        .param("partnerId", String.valueOf(root.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", bearer(teacherUser)))
                .andReturn();
        String body = res.getResponse().getContentAsString();
        assertThat(res.getResponse().getStatus()).as(body).isEqualTo(200);
        JsonNode list = JSON.readTree(body);
        assertThat(list).anyMatch(n -> n.get("id").asInt() == active.getId());
        assertThat(list).noneMatch(n -> n.get("id").asInt() == gone.getId());
    }
}
