package com.moovpark.moovparkbackend.integration.zalo;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.services.crm.ZaloTokenService;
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
 * Gửi tin tư vấn qua Zalo OA ({@code POST /v3.0/oa/message/cs}, header {@code access_token}).
 *
 * <p>CHƯA kiểm với Zalo thật: đường dẫn, header và dạng body/phản hồi lấy từ mã nguồn cộng đồng, không phải tài liệu chính thức.
 * Zalo trả lỗi trong body với HTTP 200 ({@code error != 0}); ở đây coi là KHÔNG thử lại (sai id người dùng, hết cửa sổ 48 giờ,
 * người dùng đã bỏ theo dõi OA), riêng mạng, 429 và 5xx là lỗi tạm. Nội dung tin và id người dùng không được ghi log.</p>
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.crm.zalo.provider", havingValue = "zalo")
public class HttpZaloGateway implements ZaloGateway {

    private static final String SEND_PATH = "/v3.0/oa/message/cs";

    private final RestClient client;
    private final ZaloTokenService tokens;
    private final java.util.Set<Integer> tokenErrorCodes;

    public HttpZaloGateway(ZaloTokenService tokens,
                           @Value("${app.crm.zalo.api-base-url:https://openapi.zalo.me}") String baseUrl,
                           @Value("${app.crm.zalo.connect-timeout-ms:5000}") long connectTimeoutMs,
                           @Value("${app.crm.zalo.read-timeout-ms:20000}") long readTimeoutMs,
                           // Mã lỗi nghĩa là "token sai/hết hạn". CHƯA kiểm với tài liệu Zalo: giá trị mặc định là phỏng đoán từ mã cộng đồng.
                           @Value("${app.crm.zalo.token-error-codes:-216,-124}") java.util.List<Integer> tokenErrorCodes) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
        this.tokens = tokens;
        this.tokenErrorCodes = java.util.Set.copyOf(tokenErrorCodes);
    }

    @Override
    public SendResult sendText(String zaloUserId, String text) {
        String accessToken = tokens.accessToken();
        try {
            JsonNode response = client.post().uri(SEND_PATH)
                    .header("access_token", accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("recipient", Map.of("user_id", zaloUserId), "message", Map.of("text", text)))
                    .retrieve().body(JsonNode.class);
            int error = response == null ? -1 : response.path("error").asInt(-1);
            if (error != 0) {
                log.warn("[CRM-ZALO] Zalo trả error={}", error);
                if (tokenErrorCodes.contains(error)) {
                    // Token bị Zalo coi là hỏng dù ta nghĩ còn hạn: ép lần sau làm mới và cho thử lại thay vì mất tin của sales.
                    tokens.markStale();
                    throw new ZaloGatewayException("Token Zalo không hợp lệ (mã " + error + "), sẽ làm mới và thử lại", true);
                }
                throw new ZaloGatewayException("Zalo từ chối tin (mã " + error + ")", false);
            }
            return new SendResult(response.path("data").path("message_id").asText(null));
        } catch (RestClientResponseException ex) {
            boolean retryable = ex.getStatusCode().value() == 429 || ex.getStatusCode().is5xxServerError();
            throw new ZaloGatewayException("Zalo HTTP " + ex.getStatusCode().value(), retryable, ex);
        } catch (ResourceAccessException ex) {
            throw new ZaloGatewayException("Không kết nối được Zalo", true, ex);
        } catch (RestClientException ex) {
            // Phản hồi không đọc được: tin có thể đã đi. Không thử lại để khỏi nhắn khách hai lần (Zalo không có Idempotency-Key).
            throw new ZaloGatewayException("Không đọc được phản hồi của Zalo", false, ex);
        }
    }
}
