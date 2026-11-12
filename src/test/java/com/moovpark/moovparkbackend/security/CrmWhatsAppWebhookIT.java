package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Webhook WhatsApp qua toàn bộ filter chain: GET verify token, POST chỉ nhận chữ ký X-Hub-Signature-256 đúng. */
@TestPropertySource(properties = {"app.crm.whatsapp.enabled=true", "app.crm.whatsapp.verify-token=verify-test",
        "app.crm.whatsapp.app-secret=secret-test", "app.crm.whatsapp.phone-number-id=pn-test",
        "app.crm.reminders.enabled=false"})
class CrmWhatsAppWebhookIT extends RoleAuditTestSupport {

    private static final String URL = "/api/public/webhooks/whatsapp";

    @Autowired CrmContactRepository contactRepository;

    private static String body(String waId) {
        return "{\"object\":\"whatsapp_business_account\",\"entry\":[{\"id\":\"waba\",\"changes\":[{\"field\":\"messages\","
                + "\"value\":{\"messaging_product\":\"whatsapp\",\"metadata\":{\"phone_number_id\":\"pn-test\"},"
                + "\"contacts\":[{\"profile\":{\"name\":\"Lan\"},\"wa_id\":\"" + waId + "\"}],\"messages\":[{\"from\":\"" + waId
                + "\",\"id\":\"wamid-" + waId + "\",\"timestamp\":\"" + System.currentTimeMillis() / 1000
                + "\",\"type\":\"text\",\"text\":{\"body\":\"xin chào\"}}]}}]}]}";
    }

    private static String sign(String raw) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec("secret-test".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return "sha256=" + HexFormat.of().formatHex(mac.doFinal(raw.getBytes(StandardCharsets.UTF_8)));
    }

    private int call(String raw, String signature) throws Exception {
        var request = post(URL).contentType(MediaType.APPLICATION_JSON).content(raw);
        if (signature != null) request.header("X-Hub-Signature-256", signature);
        return mockMvc.perform(request).andReturn().getResponse().getStatus();
    }

    @Test
    @DisplayName("GET chỉ trả challenge khi verify token đúng")
    void verifyOnlyWithCorrectToken() throws Exception {
        assertEquals(200, mockMvc.perform(get(URL).param("hub.mode", "subscribe")
                .param("hub.verify_token", "verify-test").param("hub.challenge", "12345"))
                .andReturn().getResponse().getStatus());
        assertEquals("12345", mockMvc.perform(get(URL).param("hub.mode", "subscribe")
                .param("hub.verify_token", "verify-test").param("hub.challenge", "12345"))
                .andReturn().getResponse().getContentAsString());
        assertEquals(403, mockMvc.perform(get(URL).param("hub.mode", "subscribe")
                .param("hub.verify_token", "sai").param("hub.challenge", "12345"))
                .andReturn().getResponse().getStatus());
    }

    @Test
    @DisplayName("Chữ ký đúng → 200 và ghi tin; sai/thiếu chữ ký → 403, không tạo khách; gửi lại vẫn 200")
    void onlyValidSignedPayloadsAreAccepted() throws Exception {
        String id = "84" + (100000000L + Math.abs(uid().hashCode()) * 1000L);
        String good = body(id);

        assertEquals(403, call(good, sign(good).replace("sha256=", "sha256=00")));
        assertEquals(403, call(good, null));
        assertTrue(contactRepository.findByWhatsAppUserId(id).isEmpty(), "request không xác thực được không được tạo khách");

        assertEquals(200, call(good, sign(good)));
        assertTrue(contactRepository.findByWhatsAppUserId(id).isPresent());
        assertEquals(200, call(good, sign(good)), "gửi lại cùng tin vẫn 200 (DUPLICATE)");
    }
}
