package com.moovpark.moovparkbackend.integration.resend;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Bản dev/test: không gửi thật, chỉ ghi log và trả về một id giả.
 *
 * <p>WHY là mặc định ({@code matchIfMissing = true}): thiếu cấu hình thì CRM không thể vô tình gửi thư thật
 * cho khách. Địa chỉ người nhận KHÔNG được ghi log (PII) — chỉ ghi tiêu đề và id thư.</p>
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.crm.mail.provider", havingValue = "log", matchIfMissing = true)
public class LogMailGateway implements MailGateway {

    @Override
    public SendResult send(OutboundMail mail) {
        String providerId = "log-" + UUID.randomUUID();
        log.info("[CRM-MAIL][log] would send subject='{}' key={} -> providerId={}",
                mail.subject(), mail.idempotencyKey(), providerId);
        return new SendResult(providerId);
    }

    /** Bản dev không có hộp thư đến thật, nên không lấy được thư. Test dùng mock gateway thay thế. */
    @Override
    public ReceivedMail fetchReceived(String providerEmailId) {
        throw new MailGatewayException("Provider 'log' không nhận được thư đến", false);
    }
}
