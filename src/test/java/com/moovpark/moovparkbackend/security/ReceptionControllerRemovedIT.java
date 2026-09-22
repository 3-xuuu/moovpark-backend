package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * P0-6 (ROLE-AUDIT PHẦN 4) — {@code ReceptionController}/{@code ReceptionServiceImpl}
 * xoá hẳn: 0 client (grep toàn bộ moovpark-web/-center-web/-family-web/-mobile/-mobile-rn/
 * -staff-web/-teacher-web/-ai-service/caveman ra rỗng — xem docs/security/ROLE-FIX-LOG.md,
 * 22/09/2026, Đợt C #2), và mọi nghiệp vụ nó làm đã có controller riêng thay thế từ lâu:
 * tạo/tìm học viên → {@code StudentController} ({@code /api/partner/students}); tạo MoovPass
 * → {@code MoovPassKeyController} ({@code /api/moovpass/keys}); đơn đăng ký → controller
 * riêng cho {@code /api/partner/registrations}.
 *
 * <p>Test này canh giữ VIỆC XOÁ, không phải nghiệp vụ: gọi một route cũ của
 * {@code ReceptionController} bằng JWT hợp lệ (CENTER owner) — trước khi xoá, route tồn tại
 * (không phải 404); sau khi xoá, route biến mất hẳn khỏi ứng dụng → 404 qua
 * {@code NoResourceFoundException} handler (không phải 401/403 — đó là còn route, chỉ chặn
 * quyền; ở đây phải là KHÔNG CÒN route nào khớp).</p>
 */
class ReceptionControllerRemovedIT extends RoleAuditTestSupport {

    @Test
    @DisplayName("P0-6: /api/reception/** không còn tồn tại — 404, không phải 401/403/200")
    void receptionRoutesNoLongerExist() throws Exception {
        Partner center = rootCenter("ReceptionGone");
        User owner = ownerUserOf(center);

        MvcResult r = mockMvc.perform(get("/api/reception/registrations")
                        .header("Authorization", bearer(owner)))
                .andReturn();

        System.out.println("[P0-6] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(404, r.getResponse().getStatus(),
                "ReceptionController phải bị xoá hẳn — mọi request tới /api/reception/** "
                        + "phải rơi vào NoResourceFoundException (404), không có handler nào "
                        + "còn khớp đường dẫn này nữa.");
    }
}
