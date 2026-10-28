package com.moovpark.moovparkbackend.integration.resend;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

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
 * <p>Địa chỉ người nhận và nội dung thư không được ghi log.</p>
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.crm.mail.provider", havingValue = "resend")
public class ResendMailGateway implements MailGateway {

    private static final String SEND_PATH = "/emails";

    private final RestTemplate restTemplate;
    private final String baseUrl;
    private final String apiKey;

    public ResendMailGateway(RestTemplate restTemplate,
                             @Value("${app.crm.mail.resend.base-url:https://api.resend.com}") String baseUrl,
                             @Value("${app.crm.mail.resend.api-key:}") String apiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            // Thiếu khoá thì lỗi ngay lúc khởi động, không đợi tới lần gửi đầu tiên mới biết.
            throw new IllegalStateException("app.crm.mail.provider=resend nhưng thiếu app.crm.mail.resend.api-key (env RESEND_API_KEY)");
        }
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
    }

    @Override
    public SendResult send(OutboundMail mail) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(apiKey);
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Idempotency-Key", mail.idempotencyKey());

        try {
            JsonNode response = restTemplate.exchange(baseUrl + SEND_PATH, HttpMethod.POST,
                    new HttpEntity<>(toBody(mail), headers), JsonNode.class).getBody();
            String id = response == null ? null : response.path("id").asText(null);
            if (id == null || id.isBlank()) {
                throw new MailGatewayException("Resend trả về phản hồi không có id", false);
            }
            return new SendResult(id);
        } catch (HttpStatusCodeException ex) {
            HttpStatusCode status = ex.getStatusCode();
            // 429 và 5xx là lỗi tạm; còn lại (401 sai khoá, 403 domain chưa xác thực, 422 địa chỉ sai) thử lại vô ích.
            boolean retryable = status.value() == 429 || status.is5xxServerError();
            log.warn("[CRM-MAIL][resend] HTTP {} khi gửi key={} retryable={}", status.value(), mail.idempotencyKey(), retryable);
            throw new MailGatewayException("Resend HTTP " + status.value(), retryable, ex);
        } catch (ResourceAccessException ex) {
            throw new MailGatewayException("Không kết nối được Resend", true, ex);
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
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(apiKey);
        try {
            JsonNode body = restTemplate.exchange(baseUrl + "/emails/receiving/" + providerEmailId,
                    HttpMethod.GET, new HttpEntity<>(headers), JsonNode.class).getBody();
            if (body == null) throw new MailGatewayException("Resend trả về phản hồi rỗng", true);

            Map<String, String> flat = new HashMap<>();
            body.path("headers").fields().forEachRemaining(e -> flat.put(e.getKey().toLowerCase(), e.getValue().asText("")));
            return new ReceivedMail(body.path("html").asText(null), body.path("text").asText(null),
                    body.path("message_id").asText(null), flat);
        } catch (HttpStatusCodeException ex) {
            int code = ex.getStatusCode().value();
            log.warn("[CRM-MAIL][resend] HTTP {} khi lấy thư đến", code);
            throw new MailGatewayException("Resend HTTP " + code, code == 404 || code == 429 || ex.getStatusCode().is5xxServerError(), ex);
        } catch (ResourceAccessException ex) {
            throw new MailGatewayException("Không kết nối được Resend", true, ex);
        }
    }
}
