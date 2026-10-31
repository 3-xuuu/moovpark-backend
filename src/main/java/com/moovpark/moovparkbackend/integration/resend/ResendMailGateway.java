package com.moovpark.moovparkbackend.integration.resend;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.UUID;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Gửi thư qua Resend HTTP API ({@code POST https://api.resend.com/emails}).
 *
 * <p>WHY dùng HTTP API chứ không dùng SMTP của Resend: SMTP không trả về id thư, mà CRM cần id đó để ghép
 * webhook delivered/opened/clicked/bounced về đúng thư. Header {@code Idempotency-Key} (tối đa 256 ký tự,
 * giữ 24 giờ) chống gửi trùng khi job thử lại sau lỗi mạng.</p>
 *
 * <p>Có timeout kết nối và đọc tường minh: {@code RestClient}/{@code RestTemplate} mặc định không có timeout, nên một
 * lần Resend treo kết nối sẽ giữ mãi luồng gửi thư (chỉ có một luồng) và làm đứng cả hàng đợi. Hết giờ được coi là
 * lỗi tạm: thư được thử lại, và {@code Idempotency-Key} bảo đảm không tạo thư thứ hai nếu lần trước thật ra đã đi.</p>
 *
 * <p>Địa chỉ người nhận và nội dung thư không được ghi log.</p>
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.crm.mail.provider", havingValue = "resend")
public class ResendMailGateway implements MailGateway {

    private static final String SEND_PATH = "/emails";

    private final RestClient client;
    private final String apiKey;

    public ResendMailGateway(@Value("${app.crm.mail.resend.base-url:https://api.resend.com}") String baseUrl,
                             @Value("${app.crm.mail.resend.api-key:}") String apiKey,
                             @Value("${app.crm.mail.resend.connect-timeout-ms:5000}") long connectTimeoutMs,
                             @Value("${app.crm.mail.resend.read-timeout-ms:20000}") long readTimeoutMs) {
        if (apiKey == null || apiKey.isBlank()) {
            // Thiếu khoá thì lỗi ngay lúc khởi động, không đợi tới lần gửi đầu tiên mới biết.
            throw new IllegalStateException("app.crm.mail.provider=resend nhưng thiếu app.crm.mail.resend.api-key (env RESEND_API_KEY)");
        }
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
        this.apiKey = apiKey;
    }

    @Override
    public SendResult send(OutboundMail mail) {
        try {
            JsonNode response = client.post().uri(SEND_PATH)
                    .headers(h -> h.setBearerAuth(apiKey))
                    .header("Idempotency-Key", mail.idempotencyKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(toBody(mail))
                    .retrieve()
                    .body(JsonNode.class);
            String id = response == null ? null : response.path("id").asText(null);
            if (id == null || id.isBlank()) {
                throw new MailGatewayException("Resend trả về phản hồi không có id", false);
            }
            return new SendResult(id);
        } catch (RestClientResponseException ex) {
            HttpStatusCode status = ex.getStatusCode();
            // 429 và 5xx là lỗi tạm; còn lại (401 sai khoá, 403 domain chưa xác thực, 422 địa chỉ sai) thử lại vô ích.
            boolean retryable = status.value() == 429 || status.is5xxServerError();
            log.warn("[CRM-MAIL][resend] HTTP {} khi gửi key={} retryable={}", status.value(), mail.idempotencyKey(), retryable);
            throw new MailGatewayException("Resend HTTP " + status.value(), retryable, ex);
        } catch (ResourceAccessException ex) {
            // Gồm cả hết giờ kết nối/đọc. Không đưa ex.getMessage() vào thông báo: có thể chứa URL hay địa chỉ.
            throw new MailGatewayException("Không kết nối được Resend", true, ex);
        } catch (RestClientException ex) {
            // Phản hồi không đọc được (sai content-type, JSON hỏng). Thư có thể đã đi nên cho thử lại, Idempotency-Key lo trùng.
            throw new MailGatewayException("Không đọc được phản hồi của Resend", true, ex);
        }
    }

    private Map<String, Object> toBody(OutboundMail mail) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("from", mail.from());
        body.put("to", List.of(mail.to()));
        body.put("subject", mail.subject());
        body.put("html", mail.html());
        if (mail.text() != null) body.put("text", mail.text());
        if (mail.replyTo() != null) body.put("reply_to", mail.replyTo());
        if (mail.headers() != null && !mail.headers().isEmpty()) body.put("headers", mail.headers());
        if (mail.tags() != null && !mail.tags().isEmpty()) {
            List<Map<String, String>> tags = new ArrayList<>();
            mail.tags().forEach((name, value) -> tags.add(Map.of("name", name, "value", value)));
            body.put("tags", tags);
        }
        return body;
    }

    /**
     * {@code GET /emails/receiving/{id}}. Id đến từ webhook (đã xác thực chữ ký) nhưng vẫn kiểm đúng dạng UUID trước
     * khi ghép vào đường dẫn, để payload lạ không chèn được ký tự đường dẫn.
     *
     * <p>Lỗi 404 coi là lỗi tạm: thư vừa đến có thể chưa kịp có trong API, webhook sẽ được Resend gửi lại.</p>
     */
    @Override
    public ReceivedMail fetchReceived(String providerEmailId) {
        try {
            UUID.fromString(providerEmailId);
        } catch (IllegalArgumentException notUuid) {
            throw new MailGatewayException("Id thư đến không hợp lệ", false);
        }
        try {
            JsonNode body = client.get().uri("/emails/receiving/" + providerEmailId)
                    .headers(h -> h.setBearerAuth(apiKey))
                    .retrieve()
                    .body(JsonNode.class);
            if (body == null) throw new MailGatewayException("Resend trả về phản hồi rỗng", true);

            Map<String, String> flat = new HashMap<>();
            body.path("headers").fields().forEachRemaining(e -> flat.put(e.getKey().toLowerCase(), e.getValue().asText("")));
            return new ReceivedMail(body.path("html").asText(null), body.path("text").asText(null),
                    body.path("message_id").asText(null), flat);
        } catch (RestClientResponseException ex) {
            int code = ex.getStatusCode().value();
            log.warn("[CRM-MAIL][resend] HTTP {} khi lấy thư đến", code);
            throw new MailGatewayException("Resend HTTP " + code, code == 404 || code == 429 || ex.getStatusCode().is5xxServerError(), ex);
        } catch (ResourceAccessException ex) {
            throw new MailGatewayException("Không kết nối được Resend", true, ex);
        } catch (RestClientException ex) {
            throw new MailGatewayException("Không đọc được phản hồi của Resend", true, ex);
        }
    }
}
