package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Report;
import com.moovpark.moovparkbackend.models.ReportTemplate;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.ReportTemplateRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;

/**
 * docs/HOC_BA_DIEN_TU_PLAN.md §1.2 L1 (tạm thời, tới khi khung đánh giá có phiên bản ở H2): sửa cấu trúc mẫu làm id mục
 * đổi nên phiếu cũ mất kết quả → mẫu đã có phiếu dùng (phiếu theo buổi, phiếu kỳ, hoặc bản chụp đã phát hành) không sửa
 * được. Cũng kiểm lỗi L2/L3 của phiếu theo buổi không đổi hành vi, và TERM bị từ chối ở /api/reports.
 */
class ReportTemplateInUseIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired ReportTemplateRepository templateRepository;
    @Autowired CourseRepository courseRepository;
    @Autowired AcademicProgramRepository programRepository;

    private static final String STRUCTURE = """
            {"title":"Edited","status":"PUBLISHED","sections":[{"heading":"S","criteria":[{"label":"C","ratingType":"CHECK"}]}]}""";

    private MvcResult send(MockHttpServletRequestBuilder request, User caller, String json) throws Exception {
        request.header("Authorization", bearer(caller));
        if (json != null) request.contentType(MediaType.APPLICATION_JSON).content(json);
        return mockMvc.perform(request).andReturn();
    }

    private ReportTemplate templateOf(Partner root) {
        return templateRepository.save(ReportTemplate.builder().rootTenantId(root.getId())
                .title("T " + uid()).status("PUBLISHED").build());
    }

    @Test
    @DisplayName("L1: mẫu chưa có phiếu dùng → sửa cấu trúc được; có phiếu theo buổi dùng → 409")
    void templateUsedByASessionReportCannotBeRestructured() throws Exception {
        Partner root = rootCenter("L1session");
        User owner = ownerUserOf(root);
        ReportTemplate free = templateOf(root);
        assertThat(send(put("/api/report-templates/" + free.getId() + "/structured"), owner, STRUCTURE)
                .getResponse().getStatus()).isEqualTo(200);

        ReportTemplate used = templateOf(root);
        ClassEntity clazz = classOf(root);
        Student student = studentOf(root, null);
        reportRepository.save(Report.builder().rootTenantId(root.getId()).classId(clazz.getId())
                .studentId(student.getId()).reportTemplateId(used.getId()).sessionDate(LocalDate.now()).build());

        assertThat(send(put("/api/report-templates/" + used.getId() + "/structured"), owner, STRUCTURE)
                .getResponse().getStatus()).isEqualTo(409);
    }

    @Test
    @DisplayName("L1: mẫu chỉ còn nằm trong bản chụp đã phát hành của phiếu kỳ (phiếu đã đổi sang mẫu khác) → vẫn 409")
    void templateOnlyReferencedByARevisionIsStillProtected() throws Exception {
        Partner root = rootCenter("L1revision");
        User owner = ownerUserOf(root);
        User teacher = teacherOf(root);
        ReportTemplate oldTemplate = templateOf(root);
        ReportTemplate newTemplate = templateOf(root);

        AcademicProgram program = programRepository.save(AcademicProgram.builder()
                .partnerId(root.getId()).name("P " + uid()).build());
        Course course = courseRepository.save(Course.builder().partnerId(root.getId()).programId(program.getId())
                .title("C " + uid()).level("L1").build());
        ClassEntity clazz = classOf(root);
        clazz.setCourseId(course.getId());
        classRepository.save(clazz);
        Student student = studentOf(root, null);
        enrollStudent(student, clazz);

        int typeId = JSON.readTree(body(send(post("/api/period-types"), owner,
                "{\"code\":\"T" + uid() + "\",\"label\":{\"vi\":\"Kỳ\"}}"))).get("id").asInt();
        int periodId = JSON.readTree(body(send(post("/api/academic-periods"), owner,
                "{\"periodTypeId\":" + typeId + ",\"name\":{\"vi\":\"K\"},\"startDate\":\"2026-09-01\",\"endDate\":\"2026-12-20\"}")))
                .get("id").asInt();
        send(post("/api/academic-periods/" + periodId + "/classes"), owner, "{\"classIds\":[" + clazz.getId() + "]}");
        send(patch("/api/academic-periods/" + periodId + "/status"), owner, "{\"status\":\"GRADING\"}");

        int reportId = JSON.readTree(body(send(post("/api/period-reports"), teacher,
                "{\"periodId\":" + periodId + ",\"classId\":" + clazz.getId() + ",\"studentId\":" + student.getId()
                        + ",\"reportTemplateId\":" + oldTemplate.getId() + ",\"comment\":\"x\"}"))).get("summary").get("id").asInt();
        send(post("/api/period-reports/" + reportId + "/submit"), teacher, null);
        send(post("/api/period-reports/" + reportId + "/approve"), owner, null);
        // Đính chính và đổi sang mẫu mới: dòng đang sửa không còn mẫu cũ, nhưng bản đã phát hành vẫn còn.
        send(post("/api/period-reports/" + reportId + "/reopen"), owner, "{\"reason\":\"đổi mẫu\"}");
        send(put("/api/period-reports/" + reportId), teacher, "{\"reportTemplateId\":" + newTemplate.getId() + "}");

        assertThat(send(put("/api/report-templates/" + oldTemplate.getId() + "/structured"), owner, STRUCTURE)
                .getResponse().getStatus()).isEqualTo(409);
    }

    @Test
    @DisplayName("Phiếu theo buổi: gửi periodType TERM tới /api/reports → 400 kèm chỉ dẫn sang /api/period-reports")
    void termReportsAreRejectedOnTheSessionEndpoint() throws Exception {
        Partner root = rootCenter("L1term");
        User owner = ownerUserOf(root);
        ClassEntity clazz = classOf(root);
        Student student = studentOf(root, null);
        enrollStudent(student, clazz);
        String data = "{\"studentId\":" + student.getId() + ",\"classId\":" + clazz.getId()
                + ",\"periodType\":\"TERM\",\"comment\":\"x\"}";

        MvcResult result = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .multipart("/api/reports")
                .file(new org.springframework.mock.web.MockMultipartFile("data", "", "application/json", data.getBytes()))
                .header("Authorization", bearer(owner))).andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(400);
        assertThat(body(result)).contains("period-reports");
        assertThat(reportRepository.findAll().stream().filter(r -> clazz.getId().equals(r.getClassId()))).isEmpty();
    }
}
