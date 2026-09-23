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
 * (không phải 404).</p>
 *
 * <p><b>Cập nhật Đợt E MỤC 2 (23/09/2026):</b> từ khi {@code anyRequest()} đổi từ
 * {@code authenticated()} sang {@code denyAll()}, MỌI path không khớp
 * {@code requestMatchers} nào đều bị chặn 403 NGAY Ở TẦNG SECURITY FILTER — trước khi
 * Spring MVC kịp tìm handler và tự ném {@code NoResourceFoundException} (404). Điều
 * này đúng ra CÀNG TỐT cho bảo mật (không còn phân biệt được qua status code "route
 * không tồn tại" khỏi "route tồn tại nhưng bị chặn" — giảm khả năng dò URL), nhưng có
 * nghĩa test này không còn phân biệt được "route đã xoá hẳn" khỏi "route tồn tại
 * nhưng thiếu khai role" chỉ bằng status code nữa. Đổi kỳ vọng sang 403 — vẫn đủ
 * chứng minh {@code ReceptionController} không có handler nào phục vụ path này (nếu
 * còn handler thật, response sẽ không phải 403 "denyAll cứng" mà phụ thuộc rule cụ
 * thể của route đó).</p>
 */
class ReceptionControllerRemovedIT extends RoleAuditTestSupport {

    @Test
    @DisplayName("P0-6: /api/reception/** không còn tồn tại — 403 (denyAll, không có rule/handler nào khớp)")
    void receptionRoutesNoLongerExist() throws Exception {
        Partner center = rootCenter("ReceptionGone");
        User owner = ownerUserOf(center);

        MvcResult r = mockMvc.perform(get("/api/reception/registrations")
                        .header("Authorization", bearer(owner)))
                .andReturn();

        System.out.println("[P0-6] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus(),
                "ReceptionController phải bị xoá hẳn — /api/reception/** không khớp bất kỳ "
                        + "requestMatchers nào -> rơi vào anyRequest().denyAll() (403), không có "
                        + "handler/rule riêng nào còn phục vụ path này.");
    }
}
