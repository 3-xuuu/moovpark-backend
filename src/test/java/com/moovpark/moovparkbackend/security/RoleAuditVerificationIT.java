package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.CertificateStudent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Lỗ hổng ROLE-AUDIT CHƯA vá. Mỗi test assert hành vi an toàn → đỏ là đúng cho tới khi vá.
 * Tag {@code known-vulnerabilities}: task {@code test} loại ra, task {@code knownVulnerabilities}
 * chạy riêng (được phép fail). Vá xong → chuyển test sang {@link RoleAuditRegressionIT}.
 */
@Tag("known-vulnerabilities")
class RoleAuditVerificationIT extends RoleAuditTestSupport {

    // ─────────────────────────── 1. H12 FO-3 ───────────────────────────

    @Test
    @DisplayName("1. H12 FO-3 — PARENT của tenant A đọc GET /api/certificates?partnerId=B phải bị 403")
    void parentCannotListCertificatesOfAnotherTenant() throws Exception {
        Partner a = rootCenter("A");
        Partner b = rootCenter("B");
        User parentA = parentOf(a);

        // Chứng chỉ thuộc tenant B (student.rootTenantId = B).
        Student studentB = studentOf(b, null);
        String marker = "CERT-OF-B-" + uid();
        CertificateStudent cert = new CertificateStudent();
        cert.setStudentId(studentB.getId());
        cert.setTitle(marker);
        certificateStudentRepository.save(cert);

        MvcResult r = mockMvc.perform(get("/api/certificates")
                        .param("partnerId", String.valueOf(b.getId()))
                        .header("Authorization", bearer(parentA)))
                .andReturn();

        System.out.println("[1] status=" + r.getResponse().getStatus()
                + " leaked=" + body(r).contains(marker) + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus(),
                "PARENT của tenant A không được đọc chứng chỉ của tenant B");
    }
}
