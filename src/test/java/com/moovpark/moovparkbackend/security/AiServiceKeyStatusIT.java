package com.moovpark.moovparkbackend.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Đợt E, Bước 1 MỤC 0-A việc 1 — chứng minh qua HTTP THẬT (không unit test handler suông)
 * rằng khách gọi {@code /api/public/ai/credit-wallet/reserve} sai service-key giờ nhận
 * đúng 401, không còn bị {@code GlobalExceptionHandler} ép thành 500 như phát hiện trên
 * prod (xem docs/security/ROLE-FIX-LOG.md). Property riêng {@code app.ai.service-key} để
 * chủ động đưa {@code verify()} vào đúng nhánh "có khoá, sai khoá" — không phụ thuộc
 * {@code APP_AI_SERVICE_KEY} có set trong môi trường chạy test hay không.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "app.ai.service-key=it-test-only-service-key")
class AiServiceKeyStatusIT {

    @Autowired MockMvc mockMvc;

    @Test
    @DisplayName("Sai X-AI-Service-Key -> 401 thật, không còn bị ép 500")
    void wrongServiceKey_returns401_notMaskedAs500() throws Exception {
        MvcResult r = mockMvc.perform(post("/api/public/ai/credit-wallet/reserve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-AI-Service-Key", "wrong-key")
                        .content("{}"))
                .andReturn();

        System.out.println("[AiServiceKeyStatus] status=" + r.getResponse().getStatus()
                + " body=" + r.getResponse().getContentAsString());
        assertEquals(401, r.getResponse().getStatus(),
                "verify() nem 401 that -> GlobalExceptionHandler phai giu nguyen status, khong ep 500.");
    }
}
