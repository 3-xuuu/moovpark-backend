package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.CertificateStudent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Notification;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertFalse;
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

    // ─────────────────────── 7–9. Thông báo trong cùng tenant (21/09/2026) ───────────────────────
    //
    // Phát hiện khi rà Lô 1: bộ lọc DANH SÁCH thông báo chỉ khoá theo tenant, không khoá theo
    // audience (type) / lớp / chi nhánh cho mọi persona. markAsRead thì có kiểm
    // (NotificationServiceImpl.assertNotificationVisible) — list và mark lệch nhau.

    private Notification notif(Partner root, String type, String title, Integer classId, Integer branchId) {
        Notification n = new Notification();
        n.setPartnerId(root.getId());
        n.setType(type);
        n.setTitle(title);
        n.setMessage("m");
        n.setClassId(classId);
        n.setBranchId(branchId);
        return notificationRepository.save(n);
    }

    private ClassEntity classOf(Partner node) {
        ClassEntity c = new ClassEntity();
        c.setPartnerId(node.getId());
        c.setClassName("Class " + uid());
        c.setNumberOfSessions(10);
        return classRepository.save(c);
    }

    @Test
    @DisplayName("7. TEACHER gọi GET /api/notifications (paginated) không được thấy thông báo audience staff hoặc lớp mình không dạy")
    void teacherPagedListIsScopedToAudienceAndClasses() throws Exception {
        Partner a = rootCenter("A");
        User teacherA = teacherOf(a);
        ClassEntity otherClass = classOf(a); // lớp GV này không dạy
        String staffMarker = "STAFF-ONLY-" + uid();
        String otherClassMarker = "OTHER-CLASS-" + uid();
        notif(a, "staff", staffMarker, null, null);
        notif(a, "teacher", otherClassMarker, otherClass.getId(), null);

        MvcResult r = mockMvc.perform(get("/api/notifications")
                        .header("Authorization", bearer(teacherA)))
                .andReturn();

        boolean leakedStaff = body(r).contains(staffMarker);
        boolean leakedClass = body(r).contains(otherClassMarker);
        System.out.println("[7] status=" + r.getResponse().getStatus()
                + " leakedStaffAudience=" + leakedStaff + " leakedOtherClass=" + leakedClass + " body=" + body(r));
        assertFalse(leakedStaff, "Giáo viên không được thấy thông báo dành cho nhân viên/chủ trường");
        assertFalse(leakedClass, "Giáo viên không được thấy thông báo nhắm lớp mình không dạy");
    }

    @Test
    @DisplayName("8. TEACHER gọi GET /api/notifications/all không truyền type không được thấy thông báo audience staff/parent")
    void teacherLegacyListEnforcesAudienceByIdentityNotByClientParam() throws Exception {
        Partner a = rootCenter("A");
        User teacherA = teacherOf(a);
        String staffMarker = "STAFF-ONLY-" + uid();
        String parentMarker = "PARENT-ONLY-" + uid();
        notif(a, "staff", staffMarker, null, null);
        notif(a, "parent", parentMarker, null, null);

        MvcResult r = mockMvc.perform(get("/api/notifications/all")
                        .header("Authorization", bearer(teacherA)))
                .andReturn();

        boolean leaked = body(r).contains(staffMarker) || body(r).contains(parentMarker);
        System.out.println("[8] status=" + r.getResponse().getStatus() + " leaked=" + leaked + " body=" + body(r));
        assertFalse(leaked, "Audience phải suy từ danh tính (teacher), không từ tham số type client gửi hay bỏ trống");
    }

    @Test
    @DisplayName("9. Nhân viên chi nhánh Z1 gọi GET /api/notifications/all không được thấy thông báo chi nhánh Z2 gửi cho lớp của Z2")
    void branchStaffLegacyListIsIsolatedFromSiblingBranch() throws Exception {
        Partner a = rootCenter("A");
        Partner z1 = branchOf(a, "Z1");
        Partner z2 = branchOf(a, "Z2");
        User receptionZ1 = staffOf(z1, StaffRole.RECEPTION);
        ClassEntity classZ2 = classOf(z2);
        String marker = "NOTIF-OF-Z2-" + uid();
        notif(a, "parent", marker, classZ2.getId(), z2.getId());

        MvcResult r = mockMvc.perform(get("/api/notifications/all")
                        .header("Authorization", bearer(receptionZ1)))
                .andReturn();

        boolean leaked = body(r).contains(marker);
        System.out.println("[9] status=" + r.getResponse().getStatus() + " leaked=" + leaked + " body=" + body(r));
        assertFalse(leaked, "Nhân viên chi nhánh Z1 không được thấy thông báo chi nhánh Z2 gửi cho lớp của Z2");
    }
}
