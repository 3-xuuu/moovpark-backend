package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.services.AiServiceClient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Đợt E, Bước 1 MỤC 0 — {@code /api/ai/**} (AiAdminController) trước đây rơi vào
 * {@code anyRequest().authenticated()}: 10/12 endpoint tự chặn non-owner bằng
 * {@code requireOwner()} nội bộ (đúng nhưng chỉ ở tầng service), riêng
 * {@code /chats} và {@code /chats/{id}/messages} KHÔNG có gate nào — bất kỳ vai
 * trò nào (kể cả TEACHER/PARENT, không phải nhân sự trường) gọi được.
 *
 * <p>Test này chọn {@code GET /chats} làm đại diện vì nó là endpoint DUY NHẤT
 * không có {@code requireOwner()} — nếu chỉ thu hẹp role qua {@code Endpoints.
 * AI_ADMIN_ROUTES} → STAFF_ROLES thì TEACHER phải bị chặn NGAY tại tầng Security
 * (trước khi chạm controller), khác hẳn 10 endpoint kia vốn đã đúng dù thiếu khai
 * báo URL.</p>
 */
class AiAdminAccessIT extends RoleAuditTestSupport {

    @MockBean AiServiceClient aiServiceClient;

    @Test
    @DisplayName("Giáo viên (không phải nhân sự trường) đọc lịch sử chat AI của trường -> 403")
    void teacherCannotReadTenantAiChats() throws Exception {
        Partner root = rootCenter("AiAdminA");
        User teacher = teacherOf(root);

        MvcResult r = mockMvc.perform(get("/api/ai/chats")
                        .header("Authorization", bearer(teacher)))
                .andReturn();

        System.out.println("[AiAdmin] teacher status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus(),
                "GV không phải nhân sự trường -> không được xem lịch sử chat AI (Đợt E MỤC 0, AI_ADMIN_ROUTES).");
    }

    @Test
    @DisplayName("Nhân viên lễ tân (RECEPTION) đọc lịch sử chat AI của trường -> vẫn được (đúng ý thiết kế)")
    void receptionStaffCanReadTenantAiChats() throws Exception {
        Partner root = rootCenter("AiAdminB");
        User reception = staffOf(root, StaffRole.RECEPTION);
        when(aiServiceClient.listChats(eq(root.getId()), anyBoolean()))
                .thenReturn(new ObjectMapper().createArrayNode());

        MvcResult r = mockMvc.perform(get("/api/ai/chats")
                        .header("Authorization", bearer(reception)))
                .andReturn();

        System.out.println("[AiAdmin] reception status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(200, r.getResponse().getStatus(),
                "Thu hẹp role về STAFF_ROLES KHÔNG được chặn nhầm RECEPTION — javadoc gốc "
                        + "AiAdminController ghi rõ \"SALES/lễ tân xem lịch sử chat\".");
    }

    @Test
    @DisplayName("Phụ huynh đọc cấu hình trợ lý AI của trường -> 403")
    void parentCannotReadAiSettings() throws Exception {
        Partner root = rootCenter("AiAdminC");
        User parentUser = parentOf(root);

        MvcResult r = mockMvc.perform(get("/api/ai/settings")
                        .header("Authorization", bearer(parentUser)))
                .andReturn();

        System.out.println("[AiAdmin] parent status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("Chủ trường đọc cấu hình trợ lý AI -> vẫn được (không đổi hành vi)")
    void ownerCanReadAiSettings() throws Exception {
        Partner root = rootCenter("AiAdminD");
        User owner = ownerUserOf(root);
        JsonNode settings = new ObjectMapper().createObjectNode().put("tone", "friendly");
        when(aiServiceClient.getSettings(eq(root.getId()))).thenReturn(settings);

        MvcResult r = mockMvc.perform(get("/api/ai/settings")
                        .header("Authorization", bearer(owner)))
                .andReturn();

        System.out.println("[AiAdmin] owner status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(200, r.getResponse().getStatus());
    }
}
