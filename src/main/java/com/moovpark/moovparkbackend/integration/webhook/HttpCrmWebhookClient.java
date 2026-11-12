package com.moovpark.moovparkbackend.integration.webhook;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.Map;

/**
 * Gửi webhook Slack/Teams dạng {@code {"text": "..."}}.
 *
 * <p>Slack Incoming Webhook và Teams Incoming Webhook cũ đều nhận trường {@code text}. Không thử lại: thông báo ngoài là
 * kênh phụ, chuông trong app vẫn là nguồn chính; retry có thể gửi trùng. URL webhook là bí mật, không ghi log.</p>
 */
@Slf4j
@Component
public class HttpCrmWebhookClient implements CrmWebhookClient {

    private final RestClient client;

    public HttpCrmWebhookClient(@Value("${app.crm.notifications.external.timeout-ms:5000}") long timeoutMs) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(timeoutMs));
        factory.setReadTimeout(Duration.ofMillis(timeoutMs));
        this.client = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public void post(String url, String text) {
        try {
            client.post().uri(url).contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("text", text))
                    .retrieve().toBodilessEntity();
        } catch (RuntimeException ex) {
            // Không để lỗi webhook ảnh hưởng luồng nghiệp vụ; chỉ ghi loại lỗi, không ghi URL/nội dung.
            log.warn("[CRM-WEBHOOK] gửi thông báo ngoài lỗi: {}", ex.getClass().getSimpleName());
        }
    }
}
