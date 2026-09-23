package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import com.moovpark.moovparkbackend.services.SubscriptionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Đợt E MỤC 0 — 2 controller còn sót lại phát hiện bằng đối chiếu tự động (script
 * đối chiếu 812 endpoint trong toàn repo với mọi {@code requestMatchers} +
 * {@code @PreAuthorize} tại class/method) sau khi vá 5 nhóm route đầu tiên
 * (AI_ADMIN_ROUTES, TENANT_INFO_ROUTES, ACADEMY_LEARNER_ROUTES, SUPPORT_CHAT_*).
 * Chi tiết đối chiếu + danh sách 42 route xem docs/security/ROLE-FIX-LOG.md.
 *
 * <p><b>ChatController</b> ({@code /api/messages/thread}, {@code POST /api/messages},
 * {@code /api/messages/unread-count}) — cả 3 đều tự chặn IDOR đúng (caller phải là
 * 1 trong 2 đầu hội thoại / phải là chính senderId, xem {@code assertSelf}), NHƯNG
 * không có role nào — khác hẳn method chị em {@code listMessages} (cùng nhóm
 * "[WEB] Web endpoints", cùng file) đã có
 * {@code @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACADEMIC','ACCOUNTANT')")}.
 * Vá bằng cách thêm ĐÚNG annotation đó cho 3 method còn lại — nhất quán trong
 * cùng 1 controller, không đổi phạm vi dữ liệu (IDOR guard đã đúng từ trước).</p>
 *
 * <p><b>SubscriptionController</b> (5 GET: {@code /plans}, {@code /top-up/preview},
 * {@code /top-up/students/preview}, {@code /plan-usage}, {@code /addons}) — không
 * có {@code @PreAuthorize} nào, chỉ tự suy {@code partnerId} qua
 * {@code partnerService.findByUserId(caller)} (giống lỗ hổng TenantInfoOwnershipIT
 * đã khoá: không có đường IDOR cross-tenant, nhưng KHÔNG có vai trò nào được khai
 * — mọi role JWT hợp lệ gọi được, dù trong thực tế TEACHER/PARENT/staff không có
 * row trong bảng {@code partners} nên lookup sẽ lỗi). Đây là "chặn nhờ may", không
 * phải thiết kế — cùng dạng rủi ro với {@code /api/payments/checkout/**}
 * (ROLE-AUDIT P1-7: "quyết định TIỀN của trung tâm, chỉ chủ"). Thu hẹp về
 * CENTER/COMPLEX/PARTNER, khớp đúng {@code PAYMENT_CHECKOUT_ROUTES}.</p>
 */
class Muc0RemainingGapsIT extends RoleAuditTestSupport {

    @MockBean SubscriptionService subscriptionService;
    @MockBean FlexibleAddonService flexibleAddonService;

    // ─────────────────────── ChatController ───────────────────────

    @Test
    @DisplayName("GATE_SCANNER đọc thread tin nhắn -> 403 (thiếu vai trò, dù tự-check đã đúng)")
    void gateScannerCannotReadMessageThread() throws Exception {
        Partner root = rootCenter("ChatGapA");
        User gateScanner = staffOf(root, StaffRole.GATE_SCANNER);

        MvcResult r = mockMvc.perform(get("/api/messages/thread")
                        .param("userId1", gateScanner.getId().toString())
                        .param("userId2", gateScanner.getId().toString())
                        .header("Authorization", bearer(gateScanner)))
                .andReturn();

        assertEquals(403, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("GATE_SCANNER gửi tin nhắn web -> 403")
    void gateScannerCannotSendWebMessage() throws Exception {
        Partner root = rootCenter("ChatGapB");
        User gateScanner = staffOf(root, StaffRole.GATE_SCANNER);

        MvcResult r = mockMvc.perform(post("/api/messages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"receiverId\":1,\"messageText\":\"hi\"}")
                        .param("senderId", gateScanner.getId().toString())
                        .param("partnerId", root.getId().toString())
                        .header("Authorization", bearer(gateScanner)))
                .andReturn();

        assertEquals(403, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("GATE_SCANNER đọc số tin chưa đọc -> 403")
    void gateScannerCannotReadUnreadCount() throws Exception {
        Partner root = rootCenter("ChatGapC");
        User gateScanner = staffOf(root, StaffRole.GATE_SCANNER);

        MvcResult r = mockMvc.perform(get("/api/messages/unread-count")
                        .param("userId", gateScanner.getId().toString())
                        .header("Authorization", bearer(gateScanner)))
                .andReturn();

        assertEquals(403, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("RECEPTION (đúng nhóm role như listMessages) vẫn đọc được thread -> 200")
    void receptionCanStillReadMessageThread() throws Exception {
        Partner root = rootCenter("ChatGapD");
        User reception = staffOf(root, StaffRole.RECEPTION);

        MvcResult r = mockMvc.perform(get("/api/messages/thread")
                        .param("userId1", reception.getId().toString())
                        .param("userId2", reception.getId().toString())
                        .header("Authorization", bearer(reception)))
                .andReturn();

        assertEquals(200, r.getResponse().getStatus(),
                "Thu hep role KHONG duoc chan nham RECEPTION - cung nhom voi listMessages.");
    }

    // ─────────────────────── SubscriptionController ───────────────────────

    @Test
    @DisplayName("GATE_SCANNER xem gói cước trung tâm -> 403")
    void gateScannerCannotReadSubscriptionPlans() throws Exception {
        Partner root = rootCenter("SubGapA");
        User gateScanner = staffOf(root, StaffRole.GATE_SCANNER);

        MvcResult r = mockMvc.perform(get("/api/subscription/plans")
                        .header("Authorization", bearer(gateScanner)))
                .andReturn();

        assertEquals(403, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("Giáo viên xem preview top-up -> 403")
    void teacherCannotPreviewTopUp() throws Exception {
        Partner root = rootCenter("SubGapB");
        User teacher = teacherOf(root);

        MvcResult r = mockMvc.perform(get("/api/subscription/top-up/preview")
                        .param("additionalPartners", "1")
                        .header("Authorization", bearer(teacher)))
                .andReturn();

        assertEquals(403, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("Phụ huynh xem preview top-up học sinh -> 403")
    void parentCannotPreviewStudentTopUp() throws Exception {
        Partner root = rootCenter("SubGapC");
        User parentUser = parentOf(root);

        MvcResult r = mockMvc.perform(get("/api/subscription/top-up/students/preview")
                        .param("additionalBlocks", "1")
                        .header("Authorization", bearer(parentUser)))
                .andReturn();

        assertEquals(403, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("Nhân viên RECEPTION xem plan-usage -> 403 (chỉ chủ trường, giống payments/checkout)")
    void receptionCannotReadPlanUsage() throws Exception {
        Partner root = rootCenter("SubGapD");
        User reception = staffOf(root, StaffRole.RECEPTION);

        MvcResult r = mockMvc.perform(get("/api/subscription/plan-usage")
                        .header("Authorization", bearer(reception)))
                .andReturn();

        assertEquals(403, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("Nhân viên SALES xem addons -> 403")
    void salesCannotReadAddons() throws Exception {
        Partner root = rootCenter("SubGapE");
        User sales = staffOf(root, StaffRole.SALES);

        MvcResult r = mockMvc.perform(get("/api/subscription/addons")
                        .header("Authorization", bearer(sales)))
                .andReturn();

        assertEquals(403, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("Chủ trường (CENTER) vẫn xem được gói cước -> 200 (không đổi hành vi)")
    void ownerCanStillReadSubscriptionPlans() throws Exception {
        Partner root = rootCenter("SubGapF");
        User owner = ownerUserOf(root);

        MvcResult r = mockMvc.perform(get("/api/subscription/plans")
                        .header("Authorization", bearer(owner)))
                .andReturn();

        assertEquals(200, r.getResponse().getStatus());
    }
}
