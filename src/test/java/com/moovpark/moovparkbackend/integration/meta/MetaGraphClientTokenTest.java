package com.moovpark.moovparkbackend.integration.meta;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Graph hay ném URL kèm access_token; message phải sạch trước khi lên log/response. */
class MetaGraphClientTokenTest {

    @Test
    @DisplayName("Lược token thô, URL-encoded và mọi query access_token")
    void redactsAllTokenForms() {
        String token = "EAA+secret/with chars";
        String encoded = URLEncoder.encode(token, StandardCharsets.UTF_8);
        String message = "POST /subscribed_apps?access_token=" + token + "&copy=" + encoded;

        String safe = MetaGraphClient.redactToken(message, token);

        assertFalse(safe.contains(token), safe);
        assertFalse(safe.contains(encoded), safe);
        assertTrue(safe.contains("access_token=***"), safe);
    }

    @Test
    @DisplayName("Lược page ID khỏi URL lỗi subscribe")
    void redactsPageId() {
        String pageId = "900000000000123";
        String safe = MetaGraphClient.redactPageId(
                "POST https://graph.facebook.com/v21.0/" + pageId + "/subscribed_apps", pageId);

        assertFalse(safe.contains(pageId), safe);
        assertTrue(safe.contains("9000****0123"), safe);
    }
}
