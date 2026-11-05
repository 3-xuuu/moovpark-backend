package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.services.social.MetaWebhookService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Controller phải phân biệt chữ ký sai (403) với lead CRM lỗi cần Meta retry (500). */
class MetaWebhookControllerTest {

    private MetaWebhookService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(MetaWebhookService.class);
        mvc = MockMvcBuilders.standaloneSetup(new MetaWebhookController(service)).build();
    }

    @Test
    @DisplayName("Lead CRM lỗi → 500 RETRY_LATER để Meta gửi lại")
    void failedLeadReturns500() throws Exception {
        when(service.handleEventResult(anyString(), anyString())).thenReturn(new MetaWebhookService.Result(true, 1));

        mvc.perform(post("/api/public/meta/webhook").header("X-Hub-Signature-256", "sha256=x")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isInternalServerError());
    }

    @Test
    @DisplayName("Chữ ký sai → 403, không retry")
    void badSignatureReturns403() throws Exception {
        when(service.handleEventResult(anyString(), anyString())).thenReturn(new MetaWebhookService.Result(false, 0));

        mvc.perform(post("/api/public/meta/webhook").header("X-Hub-Signature-256", "sha256=x")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Xử lý xong → 200")
    void successReturns200() throws Exception {
        when(service.handleEventResult(anyString(), anyString())).thenReturn(new MetaWebhookService.Result(true, 0));

        mvc.perform(post("/api/public/meta/webhook").header("X-Hub-Signature-256", "sha256=x")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk());
    }
}
