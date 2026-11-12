package com.moovpark.moovparkbackend.integration.whatsapp;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.Map;

/**
 * Gửi tin chữ qua WhatsApp Cloud API ({@code POST /{phone-number-id}/messages}, Bearer token).
 *
 * <p>Meta trả lỗi trong body với HTTP 4xx ({@code error.code}); mã 131047 nghĩa là đã hết cửa sổ 24 giờ nên không thử lại.
 * Mạng, 429 và 5xx là lỗi tạm. Nội dung tin và số người nhận không được ghi log.</p>
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.crm.whatsapp.provider", havingValue = "whatsapp")
public class HttpWhatsAppGateway implements WhatsAppGateway {

    /** Meta báo "re-engagement message" / hết cửa sổ trả lời: gửi lại cũng vô ích. */
    private static final int REENGAGEMENT_CODE = 131047;

    private final RestClient client;
    private final String phoneNumberId;
    private final String accessToken;

    public HttpWhatsAppGateway(
            @Value("${app.crm.whatsapp.api-base-url:https://graph.facebook.com/v21.0}") String baseUrl,
            @Value("${app.crm.whatsapp.phone-number-id:}") String phoneNumberId,
            @Value("${app.crm.whatsapp.access-token:}") String accessToken,
            @Value("${app.crm.whatsapp.connect-timeout-ms:5000}") long connectTimeoutMs,
            @Value("${app.crm.whatsapp.read-timeout-ms:20000}") long readTimeoutMs) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
        this.phoneNumberId = phoneNumberId;
        this.accessToken = accessToken;
    }

    @Override
    public SendResult sendText(String waUserId, String text) {
        if (phoneNumberId == null || phoneNumberId.isBlank() || accessToken == null || accessToken.isBlank()) {
            throw new WhatsAppGatewayException("Thiếu phone-number-id hoặc access-token của WhatsApp", false);
        }
        try {
            JsonNode response = client.post().uri("/{phoneNumberId}/messages", phoneNumberId)
                    .header("Authorization", "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "messaging_product", "whatsapp",
                            "recipient_type", "individual",
                            "to", waUserId,
                            "type", "text",
                            "text", Map.of("preview_url", false, "body", text)))
                    .retrieve().body(JsonNode.class);
            JsonNode message = response == null ? null : response.path("messages").path(0);
            String id = message == null ? null : message.path("id").asText(null);
            if (id == null || id.isBlank()) {
                throw new WhatsAppGatewayException("WhatsApp không trả message id", false);
            }
            return new SendResult(id);
        } catch (RestClientResponseException ex) {
            int code = errorCode(ex);
            boolean retryable = ex.getStatusCode().value() == 429 || ex.getStatusCode().is5xxServerError();
            // 131047: hết cửa sổ 24 giờ. Không thử lại dù HTTP có thể là 400.
            if (code == REENGAGEMENT_CODE) retryable = false;
            log.warn("[CRM-WHATSAPP] Meta trả HTTP {} code={}", ex.getStatusCode().value(), code);
            throw new WhatsAppGatewayException("WhatsApp từ chối tin (HTTP " + ex.getStatusCode().value() + ", mã " + code + ")",
                    retryable, ex);
        } catch (ResourceAccessException ex) {
            throw new WhatsAppGatewayException("Không kết nối được WhatsApp", true, ex);
        } catch (RestClientException ex) {
            // Phản hồi không đọc được: tin có thể đã đi. Không thử lại để khỏi nhắn khách hai lần.
            throw new WhatsAppGatewayException("Không đọc được phản hồi của WhatsApp", false, ex);
        }
    }

    private static int errorCode(RestClientResponseException ex) {
        try {
            JsonNode body = com.fasterxml.jackson.databind.json.JsonMapper.builder().build()
                    .readTree(ex.getResponseBodyAsString());
            return body.path("error").path("code").asInt(-1);
        } catch (Exception ignored) {
            return -1;
        }
    }
}
