package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Đợt F4 (23/09/2026) — {@code GET /api/partner/tuition-payment-provider}
 * (trạng thái kết nối vendor thu học phí) trước đây KHÔNG có {@code @PreAuthorize}
 * nào, chỉ dựa vào {@code AUTHENTICATED_FALLBACK_ROUTES} (mở cho cả 14 role kể cả
 * PARENT/TEACHER) — khác 4 endpoint ghi/xoá còn lại trong cùng controller đã có
 * {@code @PreAuthorize} đúng. Thêm {@code @PreAuthorize} hẹp còn STAFF_ROLES.
 */
class TuitionPaymentProviderStatusStaffOnlyIT extends RoleAuditTestSupport {

    @Test
    @DisplayName("PARENT xem trạng thái tuition-payment-provider -> 403 (trước đây mở cho mọi role đăng nhập)")
    void parent_getStatus_forbidden() throws Exception {
        Partner root = rootCenter("F4A");
        User parent = parentOf(root);

        MvcResult r = mockMvc.perform(get("/api/partner/tuition-payment-provider")
                        .header("Authorization", bearer(parent)))
                .andReturn();

        assertEquals(403, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("CENTER (owner) xem trạng thái tuition-payment-provider -> vẫn 200 (không đổi hành vi)")
    void owner_getStatus_stillAllowed() throws Exception {
        Partner root = rootCenter("F4B");

        MvcResult r = mockMvc.perform(get("/api/partner/tuition-payment-provider")
                        .header("Authorization", bearer(ownerUserOf(root))))
                .andReturn();

        assertEquals(200, r.getResponse().getStatus());
    }
}
