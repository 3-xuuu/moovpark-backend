package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.JobCategory;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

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
}
