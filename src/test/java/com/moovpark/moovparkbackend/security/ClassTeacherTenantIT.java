package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Retest production 16/11 (TC-A-12): tenant này gán được giáo viên của tenant khác vào lớp
 * ({@code PUT /api/partner/classes/{id}} với teacherId lạ trả 200) và đọc được tên + email giáo viên đó
 * ({@code GET /api/partner/teachers/{id}}). Cả hai phải là 404, như giáo viên không tồn tại.
 */
class ClassTeacherTenantIT extends RoleAuditTestSupport {

    @Autowired CourseRepository courseRepository;
    @Autowired AcademicProgramRepository programRepository;

    private Integer courseOf(Partner root) {
        AcademicProgram program = programRepository.save(AcademicProgram.builder()
                .partnerId(root.getId()).name("Program " + uid()).build());
        return courseRepository.save(Course.builder().partnerId(root.getId()).programId(program.getId())
                .title("Course " + uid()).level("L1").build()).getId();
    }

    private Integer teacherIdOf(Partner root) {
        return teacherRepository.findByUserId(teacherOf(root).getId()).orElseThrow().getId();
    }

    private MvcResult saveClass(Partner root, Partner branch, Integer classId, Integer teacherId) throws Exception {
        String json = "{\"className\":\"Class " + uid() + "\",\"teacherId\":" + teacherId
                + ",\"capacity\":12,\"courseId\":" + courseOf(root) + "}";
        var request = classId == null ? post("/api/partner/classes") : put("/api/partner/classes/" + classId);
        return mockMvc.perform(request.param("zoneId", String.valueOf(branch.getId()))
                .contentType(MediaType.APPLICATION_JSON).content(json)
                .header("Authorization", bearer(ownerUserOf(root)))).andReturn();
    }

    @Test
    @DisplayName("A-12: tạo và sửa lớp với giáo viên của tenant khác → 404; giáo viên cùng tenant → 2xx")
    void classRejectsTeacherFromAnotherTenant() throws Exception {
        Partner rootA = rootCenter("A12a");
        Partner branchA = branchOf(rootA, "A12a-b");
        Partner rootB = rootCenter("A12b");
        Integer ownTeacher = teacherIdOf(rootA);
        Integer foreignTeacher = teacherIdOf(rootB);

        MvcResult created = saveClass(rootA, branchA, null, ownTeacher);
        assertThat(created.getResponse().getStatus()).isBetween(200, 201);
        Integer classId = com.jayway.jsonpath.JsonPath.read(created.getResponse().getContentAsString(), "$.id");

        assertThat(saveClass(rootA, branchA, null, foreignTeacher).getResponse().getStatus()).isEqualTo(404);
        assertThat(saveClass(rootA, branchA, classId, foreignTeacher).getResponse().getStatus()).isEqualTo(404);
        assertThat(saveClass(rootA, branchA, classId, ownTeacher).getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("A-12: GET /api/partner/teachers/{id} của tenant khác → 404, của tenant mình → 200")
    void teacherDetailIsTenantScoped() throws Exception {
        Partner rootA = rootCenter("A12c");
        Partner rootB = rootCenter("A12d");
        Integer ownTeacher = teacherIdOf(rootA);
        Integer foreignTeacher = teacherIdOf(rootB);
        String tokenA = bearer(ownerUserOf(rootA));

        assertThat(mockMvc.perform(get("/api/partner/teachers/" + ownTeacher).header("Authorization", tokenA))
                .andReturn().getResponse().getStatus()).isEqualTo(200);
        assertThat(mockMvc.perform(get("/api/partner/teachers/" + foreignTeacher).header("Authorization", tokenA))
                .andReturn().getResponse().getStatus()).isEqualTo(404);
    }
}
