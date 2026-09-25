package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.AcademyCertificate;
import com.moovpark.moovparkbackend.models.JobCategory;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.AcademyCertificateRepository;
import com.moovpark.moovparkbackend.services.StaffService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * {@code GlobalExceptionHandler.handleDataIntegrityViolation} — phân loại theo SQLState,
 * kiểm QUA API THẬT (filter chain + JWT + advice thật, DB Postgres thật của profile test).
 *
 * <p>Nằm trong package {@code security} chỉ để dùng lại fixture {@link RoleAuditTestSupport}
 * (package-private): root center, staff, JWT thật, MockMvc.</p>
 *
 * <p>Hai test 409 email/username đi ĐÚNG đường code thật, không mock:
 * <ul>
 *   <li>Email: {@code StaffServiceImpl.updateStaff} KHÔNG gọi {@code validateEmailNotTaken}
 *       (chỉ {@code createStaff} gọi) — đổi email nhân viên sang email của user khác đi
 *       thẳng tới {@code UNIQUE(users.email_hash)} (V1). Trước V1 đường này tạo trùng
 *       âm thầm.</li>
 *   <li>Username: {@code createStaff} chỉ check {@code existsByEmail(email)} rồi lưu
 *       {@code username = email}. User đã có {@code username = X} nhưng email khác →
 *       check qua, DB chặn ở {@code UNIQUE(users.username_hash)}.</li>
 * </ul>
 *
 * <p>Hai test còn lại (FK → 500, UNIQUE bảng khác → 409 chung) KHÔNG có API nào tự nhiên
 * đi tới đúng ràng buộc đó với dữ liệu client gửi lên (certificate được cấp từ enrollment,
 * không nhận course_id từ client). Cách làm: lấy exception THẬT từ DB thật (đúng case
 * {@code SchemaConstraintGuardIT} — cùng insert, cùng PSQLException, cùng SQLState/tên
 * constraint driver trả về), rồi cho {@link StaffService} (spy, vẫn là bean thật) ném
 * đúng object đó khi API được gọi. Phần được kiểm — advice phân loại exception thật ra
 * mã HTTP nào — vẫn là code thật; chỉ điểm phát sinh exception là được nối tắt.</p>
 */
class DataIntegrityViolationHandlerIT extends RoleAuditTestSupport {

    @Autowired AcademyCertificateRepository academyCertificateRepository;

    /** Spy (không phải mock): mọi test không stub vẫn chạy StaffServiceImpl thật. */
    @MockitoSpyBean StaffService staffService;

    private static final String MSG_EMAIL = "Email already exists.";
    private static final String MSG_USERNAME = "Username already exists.";
    private static final String MSG_GENERIC = "Duplicate data or constraint violation.";
    private static final String MSG_500 = "An unexpected error occurred. Please try again later.";

    @Test
    @DisplayName("23505 uq_users_email_hash — PUT staff đổi email trùng user khác → 409 'Email already exists.'")
    void duplicateEmailThroughRealUpdateStaff_is409WithEmailMessage() throws Exception {
        Partner a = rootCenter("A");
        User owner = ownerUserOf(a);
        User staffUser = staffOf(a, StaffRole.RECEPTION);
        Staff staff = staffRepository.findByUserId(staffUser.getId()).orElseThrow();
        User other = user("other", UserRole.PARENT); // email của người này sẽ bị "mượn"

        String json = """
                {"email":"%s"}
                """.formatted(other.getEmail());

        MvcResult r = mockMvc.perform(put("/api/partners/" + a.getId() + "/staff/" + staff.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json)
                        .header("Authorization", bearer(owner)))
                .andReturn();

        System.out.println("[email-409] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(409, r.getResponse().getStatus(), "UNIQUE(users.email_hash) phải ra 409, không phải 500");
        assertTrue(body(r).contains(MSG_EMAIL), "Phải là câu riêng cho email, body=" + body(r));

        User unchanged = userRepository.findById(staffUser.getId()).orElseThrow();
        assertEquals(staffUser.getEmail(), unchanged.getEmail(), "Email nhân viên không được đổi (transaction rollback)");
    }

    @Test
    @DisplayName("23505 uq_users_username_hash — POST staff với email = username sẵn có của user khác → 409 'Username already exists.'")
    void duplicateUsernameThroughRealCreateStaff_is409WithUsernameMessage() throws Exception {
        Partner a = rootCenter("A");
        User owner = ownerUserOf(a);

        // username = X, email ≠ X → existsByEmail(X) = false, nhưng createUserAccount lưu username = X.
        String takenUsername = "taken-" + uid() + "@test.local";
        userRepository.save(User.builder()
                .username(takenUsername)
                .email("different-" + uid() + "@test.local")
                .password("{noop}x")
                .fullName("Username holder")
                .isActive(true)
                .roles(Set.of(UserRole.PARENT))
                .build());

        JobCategory cat = accountCategory();
        String json = """
                {"fullName":"Lễ tân","email":"%s","phone":"0900000000",
                 "position":"Reception","role":"RECEPTION","jobCategoryId":%d}
                """.formatted(takenUsername, cat.getId());

        MvcResult r = mockMvc.perform(post("/api/partners/" + a.getId() + "/staff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json)
                        .header("Authorization", bearer(owner)))
                .andReturn();

        System.out.println("[username-409] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(409, r.getResponse().getStatus(), "UNIQUE(users.username_hash) phải ra 409, không phải 500");
        assertTrue(body(r).contains(MSG_USERNAME), "Phải là câu riêng cho username, body=" + body(r));
    }

    @Test
    @DisplayName("23503 FK academy_certificates.course_id (case SchemaConstraintGuardIT) qua API → 500, KHÔNG phải 409")
    void foreignKeyViolationThroughApi_is500NotConflict() throws Exception {
        // Exception THẬT từ DB thật — đúng insert của SchemaConstraintGuardIT.foreignKeyToNonExistentCourseRejectedByDatabase.
        AcademyCertificate orphan = AcademyCertificate.builder()
                .enrollmentId(900_000_000 + (int) (Math.random() * 1_000_000))
                .userId(1)
                .courseId(999_999_999)
                .certificateNo("SG-" + UUID.randomUUID().toString().substring(0, 8))
                .build();
        DataIntegrityViolationException fkViolation = assertThrows(DataIntegrityViolationException.class,
                () -> academyCertificateRepository.saveAndFlush(orphan));

        Partner a = rootCenter("A");
        User owner = ownerUserOf(a);
        doThrow(fkViolation).when(staffService).createStaff(any(), anyInt(), any());

        MvcResult r = mockMvc.perform(post("/api/partners/" + a.getId() + "/staff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateStaffJson())
                        .header("Authorization", bearer(owner)))
                .andReturn();

        System.out.println("[fk-500] status=" + r.getResponse().getStatus() + " body=" + body(r)
                + " root=" + fkViolation.getMostSpecificCause().getMessage());
        assertEquals(500, r.getResponse().getStatus(),
                "FK violation là bug code, phải giữ 500 như trước commit 889047e");
        assertTrue(body(r).contains(MSG_500), "Body phải là câu 500 chung, body=" + body(r));
    }

    @Test
    @DisplayName("23505 constraint khác (uc_staff_user_partner) qua API → 409 thông báo chung, không nhận nhầm là email/username")
    void otherUniqueViolationThroughApi_is409WithGenericMessage() throws Exception {
        Partner a = rootCenter("A");
        User owner = ownerUserOf(a);
        User staffUser = staffOf(a, StaffRole.RECEPTION);

        // Cùng (user_id, partner_id) lần 2 → UNIQUE uc_staff_user_partner (V0) — exception thật.
        Staff duplicate = Staff.builder()
                .userId(staffUser.getId())
                .partnerId(a.getId())
                .role(StaffRole.RECEPTION)
                .position("dup")
                .isActive(true)
                .build();
        DataIntegrityViolationException otherUnique = assertThrows(DataIntegrityViolationException.class,
                () -> staffRepository.saveAndFlush(duplicate));

        doThrow(otherUnique).when(staffService).createStaff(any(), anyInt(), any());

        MvcResult r = mockMvc.perform(post("/api/partners/" + a.getId() + "/staff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateStaffJson())
                        .header("Authorization", bearer(owner)))
                .andReturn();

        System.out.println("[other-unique-409] status=" + r.getResponse().getStatus() + " body=" + body(r)
                + " root=" + otherUnique.getMostSpecificCause().getMessage());
        assertEquals(409, r.getResponse().getStatus());
        assertTrue(body(r).contains(MSG_GENERIC), "Phải là thông báo chung, body=" + body(r));
        assertTrue(!body(r).contains(MSG_EMAIL) && !body(r).contains(MSG_USERNAME),
                "Không được gán nhầm câu email/username cho constraint khác");
    }

    // ─────────────────────────── helpers ───────────────────────────

    private JobCategory accountCategory() {
        JobCategory cat = new JobCategory();
        cat.setGroupCode("OFFICE");
        cat.setCode("RECEPTION-" + uid());
        cat.setSlug("reception-" + uid());
        cat.setName("Lễ tân");
        cat.setNeedsSystemAccount(true);
        cat.setActive(true);
        cat.setSortOrder(0);
        return jobCategoryRepository.save(cat);
    }

    /** Body hợp lệ qua @Valid — với spy đã stub thì service không chạy tới, chỉ cần qua validate. */
    private String validCreateStaffJson() {
        return """
                {"fullName":"Lễ tân","email":"new-%s@test.local","phone":"0900000000",
                 "position":"Reception","role":"RECEPTION","jobCategoryId":%d}
                """.formatted(uid(), accountCategory().getId());
    }
}
