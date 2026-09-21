package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.CertificateStudent;
import com.moovpark.moovparkbackend.models.Notification;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.TranslationReview;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.TranslationStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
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

    // ─────────────────────────── 2. H12 FO-2 ───────────────────────────

    @Test
    @DisplayName("2. H12 FO-2 — PARENT gọi GET /api/translation-reviews không được thấy dữ liệu tenant khác")
    void parentCannotSeeTranslationReviewsOfAnotherTenant() throws Exception {
        Partner a = rootCenter("A");
        Partner b = rootCenter("B");
        User parentA = parentOf(a);

        String marker = "REVIEW-OF-B-" + uid();
        TranslationReview review = new TranslationReview();
        review.setEntityType("program");
        review.setEntityId(1);
        review.setFieldName("name");
        review.setPartnerId(b.getId());
        review.setSourceLang("vi");
        review.setSourceText(marker);
        review.setStatus(TranslationStatus.PENDING);
        translationReviewRepository.save(review);

        MvcResult r = mockMvc.perform(get("/api/translation-reviews")
                        .header("Authorization", bearer(parentA)))
                .andReturn();

        int status = r.getResponse().getStatus();
        boolean leaked = body(r).contains(marker);
        System.out.println("[2] status=" + status + " leaked=" + leaked + " body=" + body(r));
        assertFalse(leaked, "PARENT của tenant A không được thấy hàng chờ dịch của tenant B");
        assertTrue(status == 403 || status == 404,
                "PARENT không thuộc trung tâm nào — phải bị từ chối, không phải " + status);
    }

    // ─────────────────────────── 3. H11-R1 ───────────────────────────

    @Test
    @DisplayName("3. H11-R1 — chủ CENTER A gọi GET /api/partners/center/sub-partners?centerId=B phải bị 403")
    void ownerCannotListBranchesOfAnotherCenter() throws Exception {
        Partner a = rootCenter("A");
        Partner b = rootCenter("B");
        Partner branchB = branchOf(b, "B-branch");
        User ownerA = ownerUserOf(a);

        MvcResult r = mockMvc.perform(get("/api/partners/center/sub-partners")
                        .param("centerId", String.valueOf(b.getId()))
                        .header("Authorization", bearer(ownerA)))
                .andReturn();

        System.out.println("[3] status=" + r.getResponse().getStatus()
                + " leaked=" + body(r).contains(branchB.getName()) + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus(),
                "Chủ trung tâm A không được liệt kê chi nhánh của trung tâm B");
    }

    // ─────────────────────────── 4. H11-R2 ───────────────────────────

    @Test
    @DisplayName("4. H11-R2 — nhân viên tenant A gọi GET /api/notifications?partnerId=B phải bị 403")
    void staffCannotReadNotificationsOfAnotherTenant() throws Exception {
        Partner a = rootCenter("A");
        Partner b = rootCenter("B");
        User receptionA = staffOf(a, StaffRole.RECEPTION);

        String marker = "NOTIF-OF-B-" + uid();
        Notification n = new Notification();
        n.setPartnerId(b.getId());
        n.setTitle(marker);
        n.setMessage("internal message of B");
        n.setType("General");
        notificationRepository.save(n);

        MvcResult r = mockMvc.perform(get("/api/notifications")
                        .param("partnerId", String.valueOf(b.getId()))
                        .header("Authorization", bearer(receptionA)))
                .andReturn();

        System.out.println("[4] status=" + r.getResponse().getStatus()
                + " leaked=" + body(r).contains(marker) + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus(),
                "Nhân viên tenant A không được đọc thông báo của tenant B");
    }
}
