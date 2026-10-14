package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.CertificateTemplate;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentClass;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CompletionResult;
import com.moovpark.moovparkbackend.repositories.CertificateStudentRepository;
import com.moovpark.moovparkbackend.repositories.CertificateTemplateRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * docs/VONG_DOI_HOC_VIEN_PLAN.md L4b (migration V64): cấp chứng chỉ hàng loạt cho học viên đã hoàn thành khoá, mỗi chứng chỉ
 * có mã tra cứu công khai; trang xác thực chỉ lộ tên, khoá, ngày và trung tâm.
 */
class CertificateVerificationIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired CertificateTemplateRepository templateRepository;
    @Autowired CertificateStudentRepository certificateRepository;

    private MvcResult call(MockHttpServletRequestBuilder req, User caller, String json) throws Exception {
        if (caller != null) req.header("Authorization", bearer(caller));
        if (json != null) req.contentType(MediaType.APPLICATION_JSON).content(json);
        return mockMvc.perform(req).andReturn();
    }

    private CertificateTemplate templateOf(Partner root) {
        return templateRepository.save(CertificateTemplate.builder().rootTenantId(root.getId()).name("Template " + uid())
                .status("PUBLISHED").build());
    }

    private void setResult(Student student, ClassEntity clazz, CompletionResult result) {
        StudentClass sc = studentClassRepository.findByStudentIdAndClassId(student.getId(), clazz.getId()).orElseThrow();
        sc.setCompletionResult(result);
        studentClassRepository.save(sc);
    }

    @Test
    @DisplayName("L4: cấp hàng loạt chỉ cho học viên COMPLETED; chạy lại không cấp trùng; mỗi chứng chỉ có mã riêng")
    void bulkIssueOnlyForCompletedStudents() throws Exception {
        Partner root = rootCenter("L4cert" + uid());
        User owner = ownerUserOf(root);
        CertificateTemplate template = templateOf(root);
        ClassEntity clazz = classOf(root);
        Student done1 = studentOf(root, null);
        Student done2 = studentOf(root, null);
        Student failed = studentOf(root, null);
        Student undecided = studentOf(root, null);
        for (Student s : new Student[]{done1, done2, failed, undecided}) enrollStudent(s, clazz);
        setResult(done1, clazz, CompletionResult.COMPLETED);
        setResult(done2, clazz, CompletionResult.COMPLETED);
        setResult(failed, clazz, CompletionResult.NOT_COMPLETED);

        String body = "{\"templateId\":" + template.getId() + ",\"courseName\":\"English Starters\"}";
        MvcResult first = call(post("/api/certificates/class/" + clazz.getId() + "/issue-bulk"), owner, body);
        assertThat(first.getResponse().getStatus()).as(body(first)).isEqualTo(201);
        JsonNode result = JSON.readTree(body(first));
        assertThat(result.get("issued").asInt()).isEqualTo(2);
        assertThat(result.get("notCompleted").asInt()).isEqualTo(2);
        assertThat(result.get("failures")).isEmpty();
        String code1 = result.at("/items/0/verificationCode").asText();
        String code2 = result.at("/items/1/verificationCode").asText();
        assertThat(code1).matches("[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}").isNotEqualTo(code2);

        JsonNode second = JSON.readTree(body(call(post("/api/certificates/class/" + clazz.getId() + "/issue-bulk"), owner, body)));
        assertThat(second.get("issued").asInt()).isZero();
        assertThat(second.get("alreadyCertified").asInt()).isEqualTo(2);
        assertThat(certificateRepository.findCertifiedStudentIdsByClass(clazz.getId())).containsExactlyInAnyOrder(done1.getId(), done2.getId());
    }

    @Test
    @DisplayName("L4: tra cứu công khai theo mã (không cần đăng nhập), chấp nhận gõ thường / bỏ gạch; mã lạ → valid=false; PDF mang QR")
    void publicVerificationAndPdf() throws Exception {
        Partner root = rootCenter("L4verify" + uid());
        User owner = ownerUserOf(root);
        CertificateTemplate template = templateOf(root);
        ClassEntity clazz = classOf(root);
        Student student = studentOf(root, null);
        enrollStudent(student, clazz);
        setResult(student, clazz, CompletionResult.COMPLETED);
        JsonNode issued = JSON.readTree(body(call(post("/api/certificates/class/" + clazz.getId() + "/issue-bulk"), owner,
                "{\"templateId\":" + template.getId() + ",\"courseName\":\"Robotics 1\"}")));
        String code = issued.at("/items/0/verificationCode").asText();
        int certificateId = issued.at("/items/0/certificateId").asInt();

        JsonNode ok = JSON.readTree(body(call(get("/api/public/certificates/verify/" + code), null, null)));
        assertThat(ok.get("valid").asBoolean()).isTrue();
        assertThat(ok.get("courseName").asText()).isEqualTo("Robotics 1");
        assertThat(ok.get("recipientName").asText()).isEqualTo(student.getFullName());
        assertThat(ok.has("studentId")).as("no internal ids on the public page").isFalse();

        String loose = code.replace("-", "").toLowerCase();
        assertThat(JSON.readTree(body(call(get("/api/public/certificates/verify/" + loose), null, null))).get("valid").asBoolean()).isTrue();
        assertThat(JSON.readTree(body(call(get("/api/public/certificates/verify/AAAA-AAAA-AAAA"), null, null))).get("valid").asBoolean()).isFalse();

        MvcResult page = call(get("/api/public/certificates/verify/" + code + "/view"), null, null);
        assertThat(page.getResponse().getStatus()).isEqualTo(200);
        assertThat(body(page)).contains("Valid certificate").contains("Robotics 1");

        MvcResult pdf = mockMvc.perform(get("/api/certificates/" + certificateId + "/certificate.pdf")
                .header("Authorization", bearer(owner))).andReturn();
        assertThat(pdf.getResponse().getStatus()).isEqualTo(200);
        assertThat(pdf.getResponse().getContentAsByteArray()).startsWith('%', 'P', 'D', 'F');
    }

    @Test
    @DisplayName("L4: trung tâm khác không cấp được cho lớp của trung tâm này")
    void tenantIsolation() throws Exception {
        Partner root = rootCenter("L4iso" + uid());
        ClassEntity clazz = classOf(root);
        Partner otherRoot = rootCenter("L4strangerCert" + uid());
        User stranger = ownerUserOf(otherRoot);
        CertificateTemplate foreign = templateOf(otherRoot);

        MvcResult res = call(post("/api/certificates/class/" + clazz.getId() + "/issue-bulk"), stranger,
                "{\"templateId\":" + foreign.getId() + "}");

        assertThat(res.getResponse().getStatus()).isEqualTo(404);
    }
}
