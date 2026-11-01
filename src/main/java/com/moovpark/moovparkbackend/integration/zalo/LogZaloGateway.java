package com.moovpark.moovparkbackend.integration.zalo;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Cổng giả mặc định: chỉ ghi log, không gửi gì. Thiếu cấu hình Zalo thì không thể vô tình nhắn tin cho khách (giống
 * {@code LogMailGateway}). Nội dung tin và id người dùng không được ghi log.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.crm.zalo.provider", havingValue = "log", matchIfMissing = true)
public class LogZaloGateway implements ZaloGateway {

    @Override
    public SendResult sendText(String zaloUserId, String text) {
        log.info("[CRM-ZALO][log] giả lập gửi tin ({} ký tự), không gửi thật", text == null ? 0 : text.length());
        return new SendResult("log-" + UUID.randomUUID());
    }
}
