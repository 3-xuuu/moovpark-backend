package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.services.AiServiceClient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Đợt F3 (23/09/2026) — {@code /api/ai/kb/**} + {@code /api/ai/settings} trước đây
 * mở cửa URL cho cả {@code STAFF_ROLES} (khai vội ở Đợt E MỤC 0 để đóng route "mồ
 * côi" gấp), nhưng {@code AiAdminController} tự chốt lại bằng
 * {@code requireOwner()} — chỉ chủ trường qua được, mọi staff khác (kể cả ACADEMIC,
 * dù nội dung AI là việc học vụ) đều 403 ở TẦNG CONTROLLER.
 *
 * <p>Vá 2 lớp cùng lúc: (1) URL hẹp còn CENTER/COMPLEX/PARTNER/ACADEMIC
 * ({@link Endpoints#AI_CONTENT_ROUTES}, đóng cửa sớm hơn cho RECEPTION/SALES/
 * ACCOUNTANT/HR/GATE_SCANNER — trước đây họ vẫn "vào được cửa ngoài" rồi mới bị
 * chặn ở controller, giờ chặn ngay từ URL, cùng kết quả 403 nhưng đúng lớp hơn);
 * (2) {@code requireOwner()} → {@code requireOwnerOrAcademic()} — ACADEMIC giờ
 * THỰC SỰ vào được (trước đây 403, đây là thay đổi hành vi quan sát được).</p>
 */
class AiContentAcademicAccessIT extends RoleAuditTestSupport {

    /** Cô lập khỏi moovpark-ai-service thật (không chạy trong test env — gọi thật
     *  sẽ connection-refused ra 500, che mất tín hiệu của gate vai trò đang kiểm). */
    @MockBean AiServiceClient aiServiceClient;

    private static final JsonNode EMPTY = JsonNodeFactory.instance.objectNode();

    @Test
    @DisplayName("ACADEMIC xem AI settings -> 200 (trước đây 403 ở requireOwner(), giờ requireOwnerOrAcademic() cho qua)")
    void academic_getAiSettings_nowAllowed() throws Exception {
        when(aiServiceClient.getSettings(anyInt())).thenReturn(EMPTY);
        Partner root = rootCenter("F3A");
        User academic = staffOf(root, StaffRole.ACADEMIC);

        MvcResult r = mockMvc.perform(get("/api/ai/settings")
                        .header("Authorization", bearer(academic)))
                .andReturn();

        assertEquals(200, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("ACADEMIC xem AI KB documents -> 200 (trước đây 403, giờ được coi là nội dung học vụ)")
    void academic_getAiKbDocuments_nowAllowed() throws Exception {
        when(aiServiceClient.listKbDocuments(anyInt())).thenReturn(EMPTY);
        Partner root = rootCenter("F3B");
        User academic = staffOf(root, StaffRole.ACADEMIC);

        MvcResult r = mockMvc.perform(get("/api/ai/kb/documents")
                        .header("Authorization", bearer(academic)))
                .andReturn();

        assertEquals(200, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("RECEPTION xem AI settings -> vẫn 403 (không mở rộng, chỉ đổi tầng chặn)")
    void reception_getAiSettings_stillForbidden() throws Exception {
        Partner root = rootCenter("F3C");
        User reception = staffOf(root, StaffRole.RECEPTION);

        MvcResult r = mockMvc.perform(get("/api/ai/settings")
                        .header("Authorization", bearer(reception)))
                .andReturn();

        assertEquals(403, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("CENTER (owner) xem AI settings -> vẫn 200 (không đổi hành vi)")
    void owner_getAiSettings_stillAllowed() throws Exception {
        when(aiServiceClient.getSettings(anyInt())).thenReturn(EMPTY);
        Partner root = rootCenter("F3D");

        MvcResult r = mockMvc.perform(get("/api/ai/settings")
                        .header("Authorization", bearer(ownerUserOf(root))))
                .andReturn();

        assertEquals(200, r.getResponse().getStatus());
    }
}
