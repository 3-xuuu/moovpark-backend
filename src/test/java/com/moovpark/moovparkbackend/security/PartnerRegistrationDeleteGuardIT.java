package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;

/**
 * Đợt F1 (23/09/2026) — {@code DELETE /api/partner/registrations/{id}} trước đây:
 * (1) mở cho cả 5 role staff thường (CENTER/COMPLEX/PARTNER/RECEPTION/SALES) qua
 * {@code @PreAuthorize} tầng class, (2) hard-delete KHÔNG kiểm status — xoá được
 * cả đơn PAID/CONFIRMED (mất dấu vết tiền đã thu, mất record đã vào lớp), trong
 * khi FE (registrations-client.tsx) chỉ hiện nút Xoá cho PENDING/CANCELLED — hạn
 * chế đó CHỈ ở client, backend không enforce, gọi thẳng API vẫn xoá được.
 *
 * <p>Vá: hẹp còn owner-only (CENTER/COMPLEX/PARTNER — bỏ RECEPTION/SALES) +
 * chặn PAID/CONFIRMED ở tầng service (403, không phải xoá xong mới báo lỗi).
 * CONFIRMED đã có lối thoát thật ({@code PATCH /{id}/cancel}); PAID hiện CHƯA có
 * transition huỷ nào (chỉ có {@code approve}: PENDING→PAID và
 * {@code confirmInvoice}: PAID→CONFIRMED, không có PAID→CANCELLED) — ghi nhận
 * đây là khoảng trống nghiệp vụ có sẵn, KHÔNG tự thêm transition mới ở đợt này
 * (chạm ledger/revenue, cần quyết riêng) — chỉ chặn xoá, thông báo rõ trong
 * message lỗi.</p>
 */
class PartnerRegistrationDeleteGuardIT extends RoleAuditTestSupport {

    private RegistrationRequest regWithStatus(Partner root, Student student, ClassEntity clazz,
                                               RegistrationStatus status) {
        RegistrationRequest r = RegistrationRequest.builder()
                .studentId(student.getId())
                .classId(clazz.getId())
                .partnerId(root.getId())
                .status(status)
                .build();
        return registrationRequestRepository.save(r);
    }

    @Test
    @DisplayName("SALES xoá đơn PAID -> 403 (trước đây SALES xoá được MỌI status, đây là ca cụ thể được yêu cầu)")
    void sales_deletePaid_forbidden() throws Exception {
        Partner root = rootCenter("F1RegA");
        User sales = staffOf(root, StaffRole.SALES);
        Student student = studentOf(root, null);
        ClassEntity clazz = classOf(root);
        RegistrationRequest reg = regWithStatus(root, student, clazz, RegistrationStatus.PAID);

        MvcResult r = mockMvc.perform(delete("/api/partner/registrations/" + reg.getId())
                        .header("Authorization", bearer(sales)))
                .andReturn();

        assertEquals(403, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("RECEPTION xoá đơn PENDING -> 403 (hẹp còn owner-only, trước đây RECEPTION xoá được)")
    void reception_deletePending_forbiddenByRoleNarrowing() throws Exception {
        Partner root = rootCenter("F1RegB");
        User reception = staffOf(root, StaffRole.RECEPTION);
        Student student = studentOf(root, null);
        ClassEntity clazz = classOf(root);
        RegistrationRequest reg = regWithStatus(root, student, clazz, RegistrationStatus.PENDING);

        MvcResult r = mockMvc.perform(delete("/api/partner/registrations/" + reg.getId())
                        .header("Authorization", bearer(reception)))
                .andReturn();

        assertEquals(403, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("CENTER (owner) xoá đơn CONFIRMED -> 403 (status guard chặn cả owner, phải dùng /cancel)")
    void owner_deleteConfirmed_forbiddenByStatusGuard() throws Exception {
        Partner root = rootCenter("F1RegC");
        Student student = studentOf(root, null);
        ClassEntity clazz = classOf(root);
        RegistrationRequest reg = regWithStatus(root, student, clazz, RegistrationStatus.CONFIRMED);

        MvcResult r = mockMvc.perform(delete("/api/partner/registrations/" + reg.getId())
                        .header("Authorization", bearer(ownerUserOf(root))))
                .andReturn();

        assertEquals(403, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("CENTER (owner) xoá đơn PENDING -> vẫn được (chưa có tiền/enrollment, không đổi hành vi)")
    void owner_deletePending_stillAllowed() throws Exception {
        Partner root = rootCenter("F1RegD");
        Student student = studentOf(root, null);
        ClassEntity clazz = classOf(root);
        RegistrationRequest reg = regWithStatus(root, student, clazz, RegistrationStatus.PENDING);

        MvcResult r = mockMvc.perform(delete("/api/partner/registrations/" + reg.getId())
                        .header("Authorization", bearer(ownerUserOf(root))))
                .andReturn();

        assertEquals(204, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("CENTER (owner) xoá đơn CANCELLED -> vẫn được (terminal, không có gì để mất dấu)")
    void owner_deleteCancelled_stillAllowed() throws Exception {
        Partner root = rootCenter("F1RegE");
        Student student = studentOf(root, null);
        ClassEntity clazz = classOf(root);
        RegistrationRequest reg = regWithStatus(root, student, clazz, RegistrationStatus.CANCELLED);

        MvcResult r = mockMvc.perform(delete("/api/partner/registrations/" + reg.getId())
                        .header("Authorization", bearer(ownerUserOf(root))))
                .andReturn();

        assertEquals(204, r.getResponse().getStatus());
    }
}
