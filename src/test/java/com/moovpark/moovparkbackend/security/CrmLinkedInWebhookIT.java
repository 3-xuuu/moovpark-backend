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
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Webhook LinkedIn qua filter chain: chỉ nhận HMAC đúng; payload thiếu email vẫn 200 nhưng không tạo khách. */
@TestPropertySource(properties = {"app.crm.linkedin.enabled=true", "app.crm.linkedin.webhook-secret=li-secret-test",
        "app.crm.reminders.enabled=false"})
class CrmLinkedInWebhookIT extends RoleAuditTestSupport {

    private static final String URL = "/api/public/webhooks/linkedin";

    @Autowired CrmContactRepository contactRepository;

    private static String body(String leadId, String email) {
        return "{\"leadId\":\"" + leadId + "\",\"formId\":\"form-1\",\"email\":\"" + email
                + "\",\"firstName\":\"Lan\",\"lastName\":\"Nguyen\"}";
    }

    private static String sign(String raw) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec("li-secret-test".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return Base64.getEncoder().encodeToString(mac.doFinal(raw.getBytes(StandardCharsets.UTF_8)));
    }

    private int call(String raw, String signature) throws Exception {
        var request = post(URL).contentType(MediaType.APPLICATION_JSON).content(raw);
        if (signature != null) request.header("X-LI-Signature", signature);
        return mockMvc.perform(request).andReturn().getResponse().getStatus();
    }

    @Test
    @DisplayName("Chữ ký đúng → 200 và tạo khách; sai/thiếu chữ ký → 403; gửi lại → 200")
    void onlyValidSignatureIsAccepted() throws Exception {
        String leadId = "li-" + uid();
        String email = "li-" + uid() + "@example.com";
        String good = body(leadId, email);

        assertEquals(403, call(good, sign("khác")));
        assertEquals(403, call(good, null));
        assertTrue(contactRepository.findByEmail(email).isEmpty());

        assertEquals(200, call(good, sign(good)));
        assertTrue(contactRepository.findByEmail(email).isPresent());
        assertEquals(200, call(good, sign(good)));
    }
}
