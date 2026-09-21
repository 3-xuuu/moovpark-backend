package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.JobCategory;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.Notification;
import com.moovpark.moovparkbackend.models.TranslationReview;
import com.moovpark.moovparkbackend.models.enums.TranslationStatus;
import com.moovpark.moovparkbackend.models.CertificateStudent;
import com.moovpark.moovparkbackend.models.Report;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Regression cho các lỗ hổng ROLE-AUDIT ĐÃ vá. Chạy trong job CI chính — phải xanh.
 * Lịch sử: docs/ROLE-FIX-LOG.md.
 */
class RoleAuditRegressionIT extends RoleAuditTestSupport {

    // ─────────────────────────── 5. H5 ───────────────────────────

    @Test
    @DisplayName("5. H5 — HR tạo nhân viên với vai trò ACCOUNTANT phải bị 403")
    void hrCannotCreateAccountant() throws Exception {
        Partner a = rootCenter("A");
        User hrA = staffOf(a, StaffRole.HR);

        JobCategory cat = new JobCategory();
        cat.setGroupCode("OFFICE");
        cat.setCode("ACCOUNTANT-" + uid());
        cat.setSlug("accountant-" + uid());
        cat.setName("Kế toán");
        cat.setNeedsSystemAccount(true);
        cat.setActive(true);
        cat.setSortOrder(0);
        cat = jobCategoryRepository.save(cat);

        String newEmail = "new-accountant-" + uid() + "@test.local";
        String json = """
                {"fullName":"Kế toán do HR tạo","email":"%s","phone":"0900000000",
                 "position":"Accountant","role":"ACCOUNTANT","jobCategoryId":%d}
                """.formatted(newEmail, cat.getId());

        MvcResult r = mockMvc.perform(post("/api/partners/" + a.getId() + "/staff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json)
                        .header("Authorization", bearer(hrA)))
                .andReturn();

        boolean created = staffRepository.findWithUserByPartnerId(a.getId()).stream()
                .anyMatch(s -> s.getRole() == StaffRole.ACCOUNTANT);
        System.out.println("[5] status=" + r.getResponse().getStatus()
                + " accountantCreated=" + created + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus(), "HR không được cấp vai trò ACCOUNTANT");
        assertFalse(created, "Không được có nhân viên ACCOUNTANT do HR tạo");
    }

    // ─────────────────────────── 6. H1a ───────────────────────────

    @Test
    @DisplayName("6. H1a — POST /api/partner/registrations với status=CONFIRMED phải tạo đơn ở PENDING")
    void registrationStatusFromClientIsIgnored() throws Exception {
        Partner a = rootCenter("A");
        User receptionA = staffOf(a, StaffRole.RECEPTION);
        Student student = studentOf(a, null);

        ClassEntity clazz = new ClassEntity();
        clazz.setPartnerId(a.getId());
        clazz.setClassName("Class " + uid());
        clazz.setNumberOfSessions(10);
        clazz = classRepository.save(clazz);

        String json = """
                {"studentId":%d,"classId":%d,"status":"CONFIRMED","note":"client-supplied status"}
                """.formatted(student.getId(), clazz.getId());

        MvcResult r = mockMvc.perform(post("/api/partner/registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json)
                        .header("Authorization", bearer(receptionA)))
                .andReturn();

        final Integer studentId = student.getId();
        final Integer classId = clazz.getId();
        RegistrationRequest saved = registrationRequestRepository.findAll().stream()
                .filter(x -> studentId.equals(x.getStudentId()) && classId.equals(x.getClassId()))
                .findFirst().orElse(null);

        System.out.println("[6] status=" + r.getResponse().getStatus()
                + " savedStatus=" + (saved == null ? null : saved.getStatus()) + " body=" + body(r));
        assertEquals(201, r.getResponse().getStatus(), "Tạo đơn phải thành công (201)");
        assertEquals(RegistrationStatus.PENDING, saved.getStatus(),
                "Trạng thái đơn mới phải luôn là PENDING bất kể client gửi gì");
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
    @DisplayName("3. H11-R1 — GET /api/partners/center/sub-partners: centerId client gửi bị bỏ qua, chỉ thấy chi nhánh của mình")
    void ownerCannotListBranchesOfAnotherCenter() throws Exception {
        Partner a = rootCenter("A");
        Partner b = rootCenter("B");
        Partner branchA = branchOf(a, "A-branch");
        Partner branchB = branchOf(b, "B-branch");
        User ownerA = ownerUserOf(a);

        // Contract sau P0-2 (21/09/2026): endpoint KHÔNG nhận centerId; server lấy root từ JWT.
        // Vẫn gửi centerId=B như kẻ tấn công để chứng minh nó bị bỏ qua.
        MvcResult r = mockMvc.perform(get("/api/partners/center/sub-partners")
                        .param("centerId", String.valueOf(b.getId()))
                        .header("Authorization", bearer(ownerA)))
                .andReturn();

        boolean leaked = body(r).contains(branchB.getName());
        System.out.println("[3] status=" + r.getResponse().getStatus()
                + " leaked=" + leaked + " body=" + body(r));
        assertEquals(200, r.getResponse().getStatus());
        assertFalse(leaked, "Chủ trung tâm A không được thấy chi nhánh của trung tâm B");
        assertTrue(body(r).contains(branchA.getName()), "Phải thấy chi nhánh của chính mình");
    }

    @Test
    @DisplayName("3b. H11-R1 — chủ chi nhánh gọi center/sub-partners phải bị 403 (chi nhánh không có chi nhánh con)")
    void branchOwnerCannotListBranches() throws Exception {
        Partner a = rootCenter("A");
        Partner branchA = branchOf(a, "A-branch");
        User branchOwner = ownerUserOf(branchA);

        MvcResult r = mockMvc.perform(get("/api/partners/center/sub-partners")
                        .header("Authorization", bearer(branchOwner)))
                .andReturn();

        System.out.println("[3b] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus());
    }

    // ─────────────────────────── 4. H11-R2 ───────────────────────────

    @Test
    @DisplayName("4. H11-R2 — GET /api/notifications?partnerId=B: nhân viên tenant A chỉ thấy thông báo của A")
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
        String markerA = "NOTIF-OF-A-" + uid();
        Notification nA = new Notification();
        nA.setPartnerId(a.getId());
        nA.setTitle(markerA);
        nA.setMessage("internal message of A");
        nA.setType("General");
        notificationRepository.save(nA);

        // Contract sau P0-1 (21/09/2026): partnerId client gửi KHÔNG phải phạm vi — server lấy
        // root từ Staff → Partner. Gửi partnerId=B để chứng minh nó bị bỏ qua.
        MvcResult r = mockMvc.perform(get("/api/notifications")
                        .param("partnerId", String.valueOf(b.getId()))
                        .header("Authorization", bearer(receptionA)))
                .andReturn();

        boolean leaked = body(r).contains(marker);
        System.out.println("[4] status=" + r.getResponse().getStatus()
                + " leaked=" + leaked + " body=" + body(r));
        assertEquals(200, r.getResponse().getStatus());
        assertFalse(leaked, "Nhân viên tenant A không được đọc thông báo của tenant B");
        assertTrue(body(r).contains(markerA), "Phải thấy thông báo của chính tenant A");
    }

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

    @Test
    @DisplayName("1b. PARENT đọc GET /api/reports/{id} của con mình (APPROVED) → 200; của con người khác → 403")
    void parentReadsOwnChildReportOnly() throws Exception {
        Partner a = rootCenter("A");
        User parentA = parentOf(a);
        Integer parentId = parentRepository.findByUserId(parentA.getId()).orElseThrow().getId();
        Student ownChild = studentOf(a, parentId);
        Student otherChild = studentOf(a, null);
        Report own = reportRepository.save(Report.builder()
                .rootTenantId(a.getId()).studentId(ownChild.getId()).status("APPROVED").build());
        Report other = reportRepository.save(Report.builder()
                .rootTenantId(a.getId()).studentId(otherChild.getId()).status("APPROVED").build());

        MvcResult rOwn = mockMvc.perform(get("/api/reports/" + own.getId())
                .header("Authorization", bearer(parentA))).andReturn();
        MvcResult rOther = mockMvc.perform(get("/api/reports/" + other.getId())
                .header("Authorization", bearer(parentA))).andReturn();

        System.out.println("[1b] own=" + rOwn.getResponse().getStatus() + " other=" + rOther.getResponse().getStatus());
        assertEquals(200, rOwn.getResponse().getStatus(), "Đường đọc báo cáo của con mình phải còn sống sau P0-4/P0-5");
        assertEquals(403, rOther.getResponse().getStatus());
    }

    @Test
    @DisplayName("1c. PARENT đọc GET /api/certificates/{id} của con mình → 200; của con người khác → 403")
    void parentReadsOwnChildCertificateOnly() throws Exception {
        Partner a = rootCenter("A");
        User parentA = parentOf(a);
        Integer parentId = parentRepository.findByUserId(parentA.getId()).orElseThrow().getId();
        Student ownChild = studentOf(a, parentId);
        Student otherChild = studentOf(a, null);
        CertificateStudent own = new CertificateStudent();
        own.setStudentId(ownChild.getId()); own.setTitle("own"); own = certificateStudentRepository.save(own);
        CertificateStudent other = new CertificateStudent();
        other.setStudentId(otherChild.getId()); other.setTitle("other"); other = certificateStudentRepository.save(other);

        MvcResult rOwn = mockMvc.perform(get("/api/certificates/" + own.getId())
                .header("Authorization", bearer(parentA))).andReturn();
        MvcResult rOther = mockMvc.perform(get("/api/certificates/" + other.getId())
                .header("Authorization", bearer(parentA))).andReturn();

        System.out.println("[1c] own=" + rOwn.getResponse().getStatus() + " other=" + rOther.getResponse().getStatus());
        assertEquals(200, rOwn.getResponse().getStatus(), "Đường đọc chứng chỉ của con mình phải còn sống sau P0-4/P0-5");
        assertEquals(403, rOther.getResponse().getStatus());
    }

    @Test
    @DisplayName("1d. PARENT gọi GET /api/reports?partnerId=A (danh sách) → 403 ngay tại tầng route")
    void parentCannotListReports() throws Exception {
        Partner a = rootCenter("A");
        User parentA = parentOf(a);
        MvcResult r = mockMvc.perform(get("/api/reports").param("partnerId", String.valueOf(a.getId()))
                .header("Authorization", bearer(parentA))).andReturn();
        System.out.println("[1d] status=" + r.getResponse().getStatus());
        assertEquals(403, r.getResponse().getStatus());
    }
}
