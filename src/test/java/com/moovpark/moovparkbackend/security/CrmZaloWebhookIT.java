package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.integration.zalo.ZaloSignatureVerifier;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Webhook Zalo qua toàn bộ filter chain: công khai nhưng chỉ nhận request có chữ ký đúng, đúng ứng dụng và còn mới. */
@TestPropertySource(properties = {"app.crm.zalo.enabled=true", "app.crm.zalo.app-id=app-test", "app.crm.zalo.oa-secret=oa-secret-test",
        "app.crm.reminders.enabled=false"})
class CrmZaloWebhookIT extends RoleAuditTestSupport {

    private static final String URL = "/api/public/webhooks/zalo";

    @Autowired CrmContactRepository contactRepository;

    private static String body(String appId, String senderId, long ts) {
        return "{\"app_id\":\"" + appId + "\",\"event_name\":\"user_send_text\",\"timestamp\":\"" + ts + "\",\"sender\":{\"id\":\"" + senderId
                + "\"},\"recipient\":{\"id\":\"oa\"},\"message\":{\"msg_id\":\"wm-" + senderId + "\",\"text\":\"xin chào\"}}";
    }

    private static String sign(String appId, String raw, long ts, String secret) {
        return "mac=" + ZaloSignatureVerifier.sha256Hex(appId + raw + ts + secret);
    }

    private int call(String raw, String signature) throws Exception {
        var request = post(URL).contentType(MediaType.APPLICATION_JSON).content(raw);
        if (signature != null) request.header("X-ZEvent-Signature", signature);
        return mockMvc.perform(request).andReturn().getResponse().getStatus();
    }

    @Test
    @DisplayName("Chữ ký đúng → 200 và tin được ghi; sai chữ ký, thiếu header, sai app_id, timestamp cũ → 200 nhưng bỏ qua, không ghi gì")
    void onlyValidSignedEventsAreAccepted() throws Exception {
        long now = System.currentTimeMillis();
        String id = "wh" + uid();
        String good = body("app-test", id, now);

        assertEquals(200, call(good, sign("app-test", good, now, "sai-secret")));
        assertEquals(200, call(good, null));
        String otherApp = body("app-khac", id, now);
        assertEquals(200, call(otherApp, sign("app-khac", otherApp, now, "oa-secret-test")));
        long old = now - 10 * 60_000;
        String stale = body("app-test", id, old);
        assertEquals(200, call(stale, sign("app-test", stale, old, "oa-secret-test")));
        assertEquals(200, call("không phải json", "mac=abc"));
        assertTrue(contactRepository.findByZaloUserId(id).isEmpty(), "request không xác thực được không được tạo khách");

        assertEquals(200, call(good, sign("app-test", good, now, "oa-secret-test")));
        assertTrue(contactRepository.findByZaloUserId(id).isPresent());
        assertEquals(200, call(good, sign("app-test", good, now, "oa-secret-test")), "gửi lại cùng tin vẫn 200 (DUPLICATE)");
    }
}
