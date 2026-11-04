package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnsubscribeTokenServiceTest {

    private static final String SECRET = "test-secret-for-unsubscribe-tokens";
    private final UnsubscribeTokenService tokens = new UnsubscribeTokenService(SECRET, "https://api.example.test/");

    @Test
    @DisplayName("v2: token mang cả khách và chiến dịch; v1: chỉ khách")
    void roundTrip() {
        var v2 = tokens.parse(tokens.sign(42, 7)).orElseThrow();
        assertEquals(42, v2.contactId());
        assertEquals(7, v2.campaignId());

        var v1 = tokens.parse(tokens.sign(42)).orElseThrow();
        assertEquals(42, v1.contactId());
        assertEquals(null, v1.campaignId());

        assertEquals(OptionalInt.of(42), tokens.verify(tokens.sign(42, 7)));
    }

    @Test
    @DisplayName("v3: token mang khách và lượt chuỗi, không lẫn với v2 ba phần")
    void sequenceTokenRoundTrip() {
        var v3 = tokens.parse(tokens.signSequence(42, 9001L)).orElseThrow();
        assertEquals(42, v3.contactId());
        assertEquals(9001L, v3.sequenceEnrollmentId());
        assertEquals(null, v3.campaignId());
        assertEquals(OptionalInt.of(42), tokens.verify(tokens.signSequence(42, 9001L)));
        assertTrue(tokens.urlSequence(42, 9001L).contains("?t=3."));

        // Sửa mã lượt chuỗi làm chữ ký sai.
        String[] parts = tokens.signSequence(42, 9001L).split("\\.");
        Base64.Encoder b64 = Base64.getUrlEncoder().withoutPadding();
        String otherEnrollment = parts[0] + "." + parts[1] + "."
                + b64.encodeToString("9002".getBytes(StandardCharsets.UTF_8)) + "." + parts[3];
        assertTrue(tokens.parse(otherEnrollment).isEmpty());
    }

    @Test
    @DisplayName("Link trong thư đã gửi trước đây (v1, đúng định dạng cũ) vẫn hợp lệ mãi mãi")
    void legacyV1TokenStaysValid() throws Exception {
        Base64.Encoder b64 = Base64.getUrlEncoder().withoutPadding();
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String legacy = b64.encodeToString("42".getBytes(StandardCharsets.UTF_8)) + "."
                + b64.encodeToString(mac.doFinal("unsub:42".getBytes(StandardCharsets.UTF_8)));

        assertEquals(42, tokens.parse(legacy).orElseThrow().contactId());
    }

    @Test
    @DisplayName("Sửa mã chiến dịch hay mã khách làm chữ ký sai: không đổ lượt huỷ sang chiến dịch khác được")
    void tamperingIsRejected() {
        String token = tokens.sign(42, 7);
        String[] parts = token.split("\\.");
        Base64.Encoder b64 = Base64.getUrlEncoder().withoutPadding();
        String otherCampaign = parts[0] + "." + b64.encodeToString("8".getBytes(StandardCharsets.UTF_8)) + "." + parts[2];
        String otherContact = b64.encodeToString("43".getBytes(StandardCharsets.UTF_8)) + "." + parts[1] + "." + parts[2];
        // Chữ ký của v1 gắn thêm mã chiến dịch tự đặt cũng không hợp lệ.
        String v1WithCampaign = parts[0] + "." + b64.encodeToString("7".getBytes(StandardCharsets.UTF_8)) + "." + tokens.sign(42).split("\\.")[1];

        assertTrue(tokens.parse(otherCampaign).isEmpty());
        assertTrue(tokens.parse(otherContact).isEmpty());
        assertTrue(tokens.parse(v1WithCampaign).isEmpty());
    }

    @Test
    @DisplayName("Rác, thiếu phần, thiếu khoá: đều rỗng, không ném lỗi")
    void garbageIsEmpty() {
        for (String bad : new String[]{null, "", ".", "a.b.c.d", "abc", "%%%.%%%", "NDI.@@@"}) {
            assertTrue(tokens.parse(bad).isEmpty(), String.valueOf(bad));
        }
        assertTrue(new UnsubscribeTokenService("", "https://x").parse(tokens.sign(42, 7)).isEmpty());
    }

    @Test
    @DisplayName("Thiếu khoá thì từ chối tạo link (kéo theo từ chối tạo chiến dịch)")
    void missingSecretRefusesToSign() {
        var noSecret = new UnsubscribeTokenService("", "https://x");
        assertThrows(BusinessException.class, () -> noSecret.sign(1, 2));
        assertThrows(BusinessException.class, () -> noSecret.url(1, 2));
    }

    @Test
    @DisplayName("url(): dùng địa chỉ công khai, không có '//' thừa")
    void urlShape() {
        assertTrue(tokens.url(42, 7).startsWith("https://api.example.test/api/public/crm/unsubscribe?t="));
    }
}
