package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * P1-7 (ROLE-AUDIT PHẦN 4) — {@code /api/payments/checkout/**} chỉ chủ
 * (CENTER/COMPLEX/PARTNER). Trước sửa: path này không khớp bất kỳ nhóm route nào
 * trong {@code Endpoints.java}, rơi thẳng xuống {@code anyRequest().authenticated()}
 * — bất kỳ role đăng nhập nào (kể cả TEACHER/PARENT/RECEPTION) đều gọi được
 * (checkout nâng gói/mua thêm slot là quyết định TIỀN của chủ trường).
 */
class P17PaymentCheckoutOwnerOnlyIT extends RoleAuditTestSupport {

    @Test
    @DisplayName("P1-7: RECEPTION không gọi được POST /api/payments/checkout/top-up — 403")
    void receptionCannotInitCheckout() throws Exception {
        Partner center = rootCenter("A");
        User reception = staffOf(center, StaffRole.RECEPTION);

        MvcResult r = mockMvc.perform(post("/api/payments/checkout/top-up")
                        .param("additionalPartners", "1")
                        .header("Authorization", bearer(reception)))
                .andReturn();

        System.out.println("[P1-7a] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus(),
                "RECEPTION không được khởi tạo checkout (P1-7) — chỉ CENTER/COMPLEX/PARTNER.");
    }

    @Test
    @DisplayName("P1-7: TEACHER không gọi được POST /api/payments/checkout/subscription — 403")
    void teacherCannotInitCheckout() throws Exception {
        Partner center = rootCenter("B");
        User teacher = teacherOf(center);

        String body = "{\"planName\":\"Pro\"}";
        MvcResult r = mockMvc.perform(post("/api/payments/checkout/subscription")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(teacher)))
                .andReturn();

        System.out.println("[P1-7b] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus(),
                "TEACHER không được khởi tạo checkout (P1-7) — chỉ CENTER/COMPLEX/PARTNER.");
    }

    @Test
    @DisplayName("P1-7: chủ trường (CENTER) gọi checkout không bị 403 (đến được tầng nghiệp vụ)")
    void centerOwnerReachesCheckoutBusinessLogic() throws Exception {
        Partner center = rootCenter("C");
        User owner = ownerUserOf(center);

        MvcResult r = mockMvc.perform(post("/api/payments/checkout/top-up")
                        .param("additionalPartners", "1")
                        .header("Authorization", bearer(owner)))
                .andReturn();

        System.out.println("[P1-7c] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertNotEquals(403, r.getResponse().getStatus(),
                "Chủ trường phải KHÔNG bị chặn quyền — P1-7 chỉ chặn staff/mobile role, không đụng chủ.");
    }
}
